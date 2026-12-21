package twitchster.patches.twitch

import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.patch.mutableClassDefByOrNull
import app.morphe.patcher.patch.patch
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.iface.instruction.OneRegisterInstruction
import com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction
import com.android.tools.smali.dexlib2.iface.reference.MethodReference
import twitchster.patches.twitch.Constants.PURPLETV

private const val THEATRE = "Ltv/twitch/android/feature/theatre/TheatreModeViewDelegate;"
private const val MINI_SIZE = "Ltv/twitch/android/feature/theatre/common/MiniPlayerSize;"
private const val MINI = "Ltwitchster/extension/twitch/MiniPlayer;"

/**
 * Twitch 18.2 (PurpleTV) shrinks the player into the corner in TheatreModeViewDelegate.shrinkView,
 * which sets its size from MiniPlayerSize.getWidth() and getHeight(). Each result goes through
 * the extension, which makes it larger while the setting is on.
 */
@Suppress("unused")
val bigMiniPlayerPatch = patch(
    name = "Bigger mini player",
    description = "The player shrunk into the corner is 40% larger.",
) {
    compatibleWith(PURPLETV)

    dependsOn(applicationHookPatch)

    execute {
        val theatre = mutableClassDefByOrNull(THEATRE) ?: throw PatchException("Theatre view not found")
        val method = theatre.methods.firstOrNull { it.name == "shrinkView" }
            ?: throw PatchException("shrinkView not found")
        val code = method.implementation!!.instructions.toList()
        val calls = code.indices.filter {
            code[it].opcode == Opcode.INVOKE_VIRTUAL &&
                ((code[it] as ReferenceInstruction).reference as MethodReference).let { ref ->
                    ref.definingClass == MINI_SIZE && (ref.name == "getWidth" || ref.name == "getHeight")
                } &&
                code.getOrNull(it + 1)?.opcode == Opcode.MOVE_RESULT
        }
        if (calls.size != 2) throw PatchException("The mini player's size is no longer set as expected (${calls.size})")
        calls.reversed().forEach { at ->
            val register = (code[at + 1] as OneRegisterInstruction).registerA
            method.addInstructions(
                at + 2,
                """
                    invoke-static {v$register}, $MINI->size(I)I
                    move-result v$register
                """,
            )
        }
        enableFeature("enableBigMini")
    }
}
