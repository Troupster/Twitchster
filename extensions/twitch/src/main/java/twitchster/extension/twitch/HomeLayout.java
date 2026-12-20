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
            if (value && Settings.on(Settings.HIDE_SIDEBAR) && "following_drawer_use_sidebar".equals(resources.getResourceEntryName(id))) {
                Diagnostics.sidebarAnswers.incrementAndGet();
                return false;
            }
        } catch (Throwable ignored) {
        }
        return value;
    }

    /**
     * Injection point: grid units (of 6) one live channel takes on the Following page, from
     * the width of the window as it is now: the chosen number to a row from 840dp, at most
     * three from 600dp, one below.
     * Twitch's own rule reads a window size it does not always refresh after a rotation.
     */
    public static int liveSpan() {
        try {
            Activity activity = Tweaks.current.get();
            Resources resources = activity != null ? activity.getResources() : Resources.getSystem();
            int width = resources.getConfiguration().screenWidthDp;
            int columns = width >= 840 ? Settings.columns() : width >= 600 ? Math.min(Settings.columns(), 3) : 1;
            int span = columns >= 6 ? 1 : columns == 3 ? 2 : columns == 2 ? 3 : 6;
            Diagnostics.liveSpans.incrementAndGet();
            Diagnostics.lastSpan = span;
            return span;
        } catch (Throwable t) {
            return 6;
        }
    }

    /** Injection point: whether the Following list is built from large cards; [twitch] is its own choice. */
    public static boolean largeCards(boolean twitch) {
        Diagnostics.largeCards.incrementAndGet();
        return twitch || Settings.on(Settings.LARGE_CARDS);
    }

    /** Injection point: whether to answer "no" when Twitch asks if this device gets its newer screens. */
    public static boolean classicHome() {
        return Settings.on(Settings.CLASSIC_HOME);
    }
}
