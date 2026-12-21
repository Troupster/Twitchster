package twitchster.extension.twitch;

/**
 * When a stream reaches an ad break, Twitch's app first asks Twitch for an "ad context", which
 * says whether to show the break. PurpleTV's ad blocker answers that question itself with
 * "no ad context", so the app never asks and shows no ad. This does the same.
 */
public final class Ads {
    private Ads() {
    }

    /** The last stream playlist address the app built, with Twitch's stream token in it. */
    static volatile String lastStream;
    static volatile long lastStreamAt;

    /** Injection point: the stream playlist address the app just built for its player. */
    public static void recordStream(android.net.Uri address) {
        try {
            if (address == null) return;
            lastStream = address.toString();
            lastStreamAt = System.currentTimeMillis();
        } catch (Throwable ignored) {
        }
    }

    /**
     * The last stream request for the report: every parameter, with the token's signature left
     * out and the token itself reduced to what it says about the player and ads.
     */
    static String describeLastStream() {
        String address = lastStream;
        if (address == null) return "none recorded (open a stream first)";
        try {
            android.net.Uri uri = android.net.Uri.parse(address);
            StringBuilder out = new StringBuilder(uri.getPath() == null ? "" : uri.getPath());
            out.append(", ").append((System.currentTimeMillis() - lastStreamAt) / 1000).append(" s ago\n");
            for (String name : uri.getQueryParameterNames()) {
                if ("sig".equals(name)) continue;
                String value = uri.getQueryParameter(name);
                if ("token".equals(name)) {
                    org.json.JSONObject token = new org.json.JSONObject(value);
                    StringBuilder said = new StringBuilder();
                    for (String key : new String[]{"player_type", "platform", "show_ads", "server_ads", "hide_ads",
                            "turbo", "subscriber", "adblock", "geoblock_reason", "ci_gb"}) {
                        if (token.has(key)) said.append(key).append('=').append(token.get(key)).append(' ');
                    }
                    value = "{" + said.toString().trim() + "}";
                }
                out.append("   ").append(name).append('=').append(value).append('\n');
            }
            return out.toString();
        } catch (Throwable t) {
            return "unreadable: " + t;
        }
    }

    /**
     * Injection point: the player name the app puts in its stream request ("player_backend").
     * PurpleTV with its Exo player sends "Exo2"; this sends the same while the setting is on.
     */
    public static String playerBackend(String original) {
        if (!Settings.on(Settings.EXO_BACKEND)) return original;
        return "Exo2";
    }

    /** Injection point: before the app reads Twitch's ad context answer. True: treat it as no ad context. */
    public static boolean declineAdContext() {
        if (!Settings.on(Settings.DECLINE_ADS)) return false;
        Diagnostics.adDeclines.incrementAndGet();
        return true;
    }
}
