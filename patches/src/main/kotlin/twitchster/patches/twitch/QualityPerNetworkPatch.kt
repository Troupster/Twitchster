package twitchster.patches.twitch

import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.patch.mutableClassDefByOrNull
import app.morphe.patcher.patch.patch
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction
import com.android.tools.smali.dexlib2.iface.instruction.formats.Instruction35c
import com.android.tools.smali.dexlib2.iface.reference.MethodReference
import twitchster.patches.twitch.Constants.PURPLETV

private const val QUALITY_PREFS = "Ltv/twitch/android/shared/player/VideoQualityPreferences;"
private const val QUALITY = "Ltwitchster/extension/twitch/Quality;"

/**
 * Twitch 18.2 (PurpleTV) keeps the picked stream quality in VideoQualityPreferences: it reads it
 * with SharedPreferences.getString(key, default) in getVideoQualityPref and saves it with
 * Editor.putString(key, value) in saveVideoQualityPref. The key goes through the extension in
 * both, which gives each connection (Wi-Fi, mobile data) its own key.
 */
@Suppress("unused")
val qualityPerNetworkPatch = patch(
    name = "Separate quality for Wi-Fi and mobile data",
    description = "The stream quality you pick is remembered separately on Wi-Fi and on mobile data.",
) {
    compatibleWith(PURPLETV)

    dependsOn(applicationHookPatch)

    execute {
        val prefs = mutableClassDefByOrNull(QUALITY_PREFS) ?: throw PatchException("Quality preferences not found")

        fun hook(methodName: String, call: String, code: (Instruction35c) -> String) {
            val method = prefs.methods.firstOrNull { it.name == methodName }
                ?: throw PatchException("$methodName not found")
            val instructions = method.implementation!!.instructions.toList()
            val at = instructions.indexOfFirst {
                (it.opcode == Opcode.INVOKE_INTERFACE) &&
                    ((it as ReferenceInstruction).reference as MethodReference).name == call
            }
            if (at < 0) throw PatchException("$methodName no longer calls $call")
            method.addInstructions(at, code(instructions[at] as Instruction35c))
        }

        // getString(key, default): registers C = preferences, D = key.
        hook("getVideoQualityPref", "getString") { ins ->
            """
                invoke-static {v${ins.registerC}, v${ins.registerD}}, $QUALITY->readKey(Landroid/content/SharedPreferences;Ljava/lang/String;)Ljava/lang/String;
                move-result-object v${ins.registerD}
            """
        }
        // putString(key, value): registers C = editor, D = key.
        hook("saveVideoQualityPref", "putString") { ins ->
            """
                invoke-static {v${ins.registerD}}, $QUALITY->saveKey(Ljava/lang/String;)Ljava/lang/String;
                move-result-object v${ins.registerD}
            """
        }
        enableFeature("enableQualityPerNetwork")
    }
}
