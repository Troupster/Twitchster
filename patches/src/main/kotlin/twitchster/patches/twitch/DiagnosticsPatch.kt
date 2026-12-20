package twitchster.patches.twitch

import app.morphe.patcher.patch.patch
import twitchster.patches.twitch.Constants.TWITCH

@Suppress("unused")
val diagnosticsPatch = patch(
    name = "Twitchster diagnostics",
    description = "For troubleshooting: tapping the screen with three fingers copies a report of what the " +
        "Twitchster patches did and what is on screen to the clipboard.",
    default = false,
) {
    compatibleWith(TWITCH)

    dependsOn(applicationHookPatch)

    execute {
        enableFeature("enableDiagnostics")
    }
}
