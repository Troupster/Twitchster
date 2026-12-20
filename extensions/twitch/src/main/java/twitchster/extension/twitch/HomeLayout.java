package twitchster.extension.twitch;

import android.app.Activity;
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
            if (value && "following_drawer_use_sidebar".equals(resources.getResourceEntryName(id))) {
                Diagnostics.sidebarAnswers.incrementAndGet();
                return false;
            }
        } catch (Throwable ignored) {
        }
        return value;
    }

    /**
     * Injection point: grid units (of 6) one live channel takes on the Following page, from
     * the width of the window as it is now: three to a row from 840dp, two from 600dp.
     * Twitch's own rule reads a window size it does not always refresh after a rotation.
     */
    public static int liveSpan() {
        try {
            Activity activity = Tweaks.current.get();
            Resources resources = activity != null ? activity.getResources() : Resources.getSystem();
            int width = resources.getConfiguration().screenWidthDp;
            int span = width >= 840 ? 2 : width >= 600 ? 3 : 6;
            Diagnostics.liveSpans.incrementAndGet();
            Diagnostics.lastSpan = span;
            return span;
        } catch (Throwable t) {
            return 6;
        }
    }

    /** Injection point: whether the Following list is built from large cards. */
    public static boolean largeCards() {
        Diagnostics.largeCards.incrementAndGet();
        return true;
    }
}
