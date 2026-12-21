package twitchster.extension.twitch;

/**
 * When a stream reaches an ad break, Twitch's app first asks Twitch for an "ad context", which
 * says whether to show the break. PurpleTV's ad blocker answers that question itself with
 * "no ad context", so the app never asks and shows no ad. This does the same.
 */
public final class Ads {
    private Ads() {
    }

    /** Injection point: before the app reads Twitch's ad context answer. True: treat it as no ad context. */
    public static boolean declineAdContext() {
        if (!Settings.on(Settings.DECLINE_ADS)) return false;
        Diagnostics.adDeclines.incrementAndGet();
        return true;
    }
}
