package twitchster.extension.twitch;

/** The player shrunk into the corner of older Twitch (PurpleTV), made larger. */
public final class MiniPlayer {
    private static final float SCALE = 1.4f;

    private MiniPlayer() {
    }

    /** Injection point: the mini player's width or height in pixels. */
    public static int size(int original) {
        try {
            // The size is now drawn larger by PurpleHome.miniScale; the layout keeps the app's size.
            return original;
        } catch (Throwable t) {
            return original;
        }
    }
}
