package twitchster.extension.twitch;

import android.content.res.Resources;

/**
 * Twitch's home shows the followed channels as a permanent side panel when the window is at
 * least 1024dp wide (bool following_drawer_use_sidebar), which a large phone reaches in
 * landscape. Below that width the same list is a drawer opened from the navigation rail.
 * Answering "false" for that one resource keeps the drawer at every width.
 */
@SuppressWarnings("unused")
public final class HomeLayout {

    private HomeLayout() {
    }

    /** Injection point: replaces Resources.getBoolean(int) in the home activity. */
    public static boolean getBoolean(Resources resources, int id) {
        boolean value = resources.getBoolean(id);
        try {
            if (value && "following_drawer_use_sidebar".equals(resources.getResourceEntryName(id))) return false;
        } catch (Throwable ignored) {
        }
        return value;
    }
}
