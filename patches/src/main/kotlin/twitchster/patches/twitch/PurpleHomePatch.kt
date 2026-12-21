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

private const val LIST_DELEGATE = "Ltv/twitch/android/shared/ui/elements/list/ContentListViewDelegate;"
private const val PURPLE_HOME = "Ltwitchster/extension/twitch/PurpleHome;"

/**
 * Twitch 18.2 (PurpleTV) keeps its class names. A list asks ContentListViewDelegate.getItemsPerRow
 * how many items fit in a row; for items as wide as the list that is 1. The answer from
 * getItemsPerRowByMaxElementWidthDp goes through the extension with the list itself (field
 * gridView), which answers the chosen number of columns for the live channel list in landscape.
 */
@Suppress("unused")
val purpleHomePatch = patch(
    name = "Following tab in columns",
    description = "In landscape, PurpleTV's Following tab shows live channels in columns and no Stories row.",
) {
    compatibleWith(PURPLETV)

    dependsOn(applicationHookPatch)

    execute {
        val owner = mutableClassDefByOrNull(LIST_DELEGATE) ?: throw PatchException("List delegate not found")
        val method = owner.methods.firstOrNull {
            it.name == "getItemsPerRow" && it.returnType == "I" && it.parameterTypes.size == 2
        } ?: throw PatchException("getItemsPerRow not found")
        val code = method.implementation!!.instructions.toList()
        val call = code.indexOfFirst {
            it.opcode == Opcode.INVOKE_DIRECT &&
                ((it as ReferenceInstruction).reference as MethodReference).name == "getItemsPerRowByMaxElementWidthDp"
        }
        val result = code.getOrNull(call + 1)?.takeIf { call >= 0 && it.opcode == Opcode.MOVE_RESULT }
            ?: throw PatchException("Items per row are no longer worked out as expected")
        val register = (result as OneRegisterInstruction).registerA
        val self = method.implementation!!.registerCount - 3
        // v1 holds only a temporary at this point; checked against Twitch 18.2.0.
        val scratch = 1
        if (register == scratch || self == scratch) throw PatchException("Items per row: registers changed")
        method.addInstructions(
            call + 2,
            """
                iget-object v$scratch, v$self, $LIST_DELEGATE->gridView:Landroidx/recyclerview/widget/RecyclerView;
                invoke-static {v$register, v$scratch}, $PURPLE_HOME->itemsPerRow(ILandroid/view/View;)I
                move-result v$register
            """,
        )
        enableFeature("enablePurpleHome")
    }
}
