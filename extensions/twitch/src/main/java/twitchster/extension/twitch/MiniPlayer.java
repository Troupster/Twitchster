package twitchster.extension.twitch;

/** The player shrunk into the corner of older Twitch (PurpleTV), made larger. */
public final class MiniPlayer {
    private static final float SCALE = 1.4f;

    private MiniPlayer() {
    }

    /** Injection point: the mini player's width or height in pixels. */
    public static int size(int original) {
        try {
            if (!Tweaks.bigMini || !Settings.on(Settings.BIG_MINI) || original <= 0) return original;
            return Math.round(original * SCALE);
        } catch (Throwable t) {
            return original;
        }
    }
}
