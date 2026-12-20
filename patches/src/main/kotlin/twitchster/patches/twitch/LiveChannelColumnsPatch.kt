package twitchster.patches.twitch

import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.patch.classDefForEach
import app.morphe.patcher.patch.mutableClassDefBy
import app.morphe.patcher.patch.patch
import com.android.tools.smali.dexlib2.AccessFlags
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.iface.instruction.OneRegisterInstruction
import com.android.tools.smali.dexlib2.iface.instruction.TwoRegisterInstruction
import twitchster.patches.twitch.Constants.TWITCH_CHECKED

private const val FOLLOWING_PAGE =
    "Ltv/twitch/android/feature/discovery/feed/following/DiscoveryFeedFollowingPageFragment;"
private const val LIVE_STREAM_MODEL = "Ltv/twitch/android/models/streams/StreamModelWithGuestStarInfoModel;"

/**
 * The Following page is a grid of 6 units. Its span rule gives offline channels and videos
 * 6, 3 or 2 units (1, 2 or 3 per row, by window width: under 600dp, under 840dp, wider) and
 * every other item, live channels included, the full row.
 *
 * The rule starts with "is this an offline channel" (instance-of) and loads the constant 6
 * right after. A second instance-of for the live channel item is OR-ed into that first
 * answer, using the constant's register, which is not yet in use at that point.
 *
 * Both classes have obfuscated names, so they are found by shape: the rule is the only class
 * whose single field is the Following page fragment and that has an (int)int method; the
 * live channel item is the only class constructed from (Context, live stream model, ...).
 */
@Suppress("unused")
val liveChannelColumnsPatch = patch(
    name = "Live channels in columns",
    description = "On the Following tab, shows live channels two or three to a row on wide screens and in " +
        "landscape, as Twitch already does for offline channels, instead of one per row.",
) {
    compatibleWith(TWITCH_CHECKED)

    execute {
        val rules = mutableListOf<String>()
        val items = mutableListOf<String>()
        classDefForEach { classDef ->
            val fields = classDef.fields.filter { !AccessFlags.STATIC.isSet(it.accessFlags) }
            if (fields.size == 1 && fields[0].type == FOLLOWING_PAGE &&
                classDef.methods.any { it.returnType == "I" && it.parameterTypes.map { p -> p.toString() } == listOf("I") }
            ) {
                rules += classDef.type
            }
            if (classDef.methods.any { method ->
                    val parameters = method.parameterTypes.map { it.toString() }
                    method.name == "<init>" && parameters.size >= 2 &&
                        parameters[0] == "Landroid/content/Context;" && parameters[1] == LIVE_STREAM_MODEL
                }
            ) {
                items += classDef.type
            }
        }
        val rule = rules.singleOrNull() ?: throw PatchException("Following page span rule: ${rules.size} candidates")
        val item = items.singleOrNull() ?: throw PatchException("Live channel item: ${items.size} candidates")

        val method = mutableClassDefBy(rule).methods.single {
            it.returnType == "I" && it.parameterTypes.map { p -> p.toString() } == listOf("I")
        }
        val code = method.implementation?.instructions?.toList() ?: throw PatchException("Span rule has no code")
        val first = code.indexOfFirst { it.opcode == Opcode.INSTANCE_OF }
        if (first < 0 || first + 1 >= code.size) throw PatchException("Span rule has no item type check")
        val check = code[first] as TwoRegisterInstruction
        val next = code[first + 1]
        if (next.opcode != Opcode.CONST_4 && next.opcode != Opcode.CONST_16 && next.opcode != Opcode.CONST) {
            throw PatchException("Span rule changed: no constant after the item type check")
        }
        val spare = (next as OneRegisterInstruction).registerA
        if (spare == check.registerA || spare == check.registerB || spare > 15) {
            throw PatchException("Span rule changed: no spare register")
        }
        method.addInstructions(
            first + 1,
            """
                instance-of v$spare, v${check.registerB}, $item
                or-int/2addr v${check.registerA}, v$spare
            """,
        )
    }
}
