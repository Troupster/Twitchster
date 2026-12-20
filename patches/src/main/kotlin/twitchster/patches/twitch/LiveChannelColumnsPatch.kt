package twitchster.patches.twitch

import app.morphe.patcher.extensions.InstructionExtensions.addInstructionsWithLabels
import app.morphe.patcher.extensions.InstructionExtensions.getInstruction
import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.patch.mutableClassDefBy
import app.morphe.patcher.patch.patch
import app.morphe.patcher.util.smali.ExternalLabel
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction
import com.android.tools.smali.dexlib2.iface.instruction.TwoRegisterInstruction
import com.android.tools.smali.dexlib2.iface.reference.TypeReference
import twitchster.patches.twitch.Constants.HOME_LAYOUT
import twitchster.patches.twitch.Constants.TWITCH_CHECKED

/**
 * The Following page is a grid of 6 units. Twitch's span rule gives offline channels, videos
 * and large live cards 6, 3 or 2 units by a stored window size, and everything else, the
 * compact live channel rows included, the full row.
 *
 * The rule looks the item up and then starts a chain of instance-of checks. Ahead of that
 * chain, a live channel (compact row or large card) now returns the units the extension
 * works out from the window's present width; other items go on to Twitch's rule.
 */
@Suppress("unused")
val liveChannelColumnsPatch = patch(
    name = "Live channels in columns",
    description = "On the Following tab, shows live channels several to a row in landscape and on wide screens " +
        "instead of one per row. The number, six to start with, is chosen in Twitchster's settings.",
) {
    compatibleWith(TWITCH_CHECKED)

    dependsOn(applicationHookPatch, classicHomePatch)

    execute {
        val page = findFollowingPage()
        val method = mutableClassDefBy(page.spanRule).methods.single { it.isSpanRule() }
        val code = method.implementation?.instructions?.toList() ?: throw PatchException("Span rule has no code")
        val checks = code.filter { it.opcode == Opcode.INSTANCE_OF }
        val first = code.indexOfFirst { it.opcode == Opcode.INSTANCE_OF }
        if (first < 0) throw PatchException("Span rule has no item type check")
        val check = code[first] as TwoRegisterInstruction
        val result = check.registerA
        val item = check.registerB
        if (result > 15 || item > 15 || result == item) throw PatchException("Span rule changed: registers")

        // The large live card, if this version's rule knows it.
        val card = checks.map { ((it as ReferenceInstruction).reference as TypeReference).type }
            .firstOrNull { it in page.activityBuilt && it != page.compactItem }
        val cardCheck = if (card == null) "" else """
            instance-of v$result, v$item, $card
            if-nez v$result, :twitchster_columns
        """

        method.addInstructionsWithLabels(
            first,
            """
                instance-of v$result, v$item, ${page.compactItem}
                if-nez v$result, :twitchster_columns
                $cardCheck
                goto :twitchster_original
                :twitchster_columns
                invoke-static {}, $HOME_LAYOUT->liveSpan()I
                move-result v$result
                return v$result
            """,
            ExternalLabel("twitchster_original", method.getInstruction(first)),
        )
        enableFeature("enableLiveColumns")
    }
}
