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

    static final java.util.concurrent.atomic.AtomicInteger swaps = new java.util.concurrent.atomic.AtomicInteger();
    static volatile String lastSwap = "none";
    private static final String ANDROID_CLIENT_ID = "kd1unb4b3q4t58fwlpcbzcbnm76a8fp";
    private static final String DEVICE_ID = java.util.UUID.randomUUID().toString().replace("-", "");
    /** The signature of the token last swapped in, for the "sig" parameter that follows it. */
    private static volatile String[] pending;

    /**
     * Injection point: the stream token the app puts in its stream request ("token"). While the
     * setting is on, it is replaced by a token for the same channel asked for signed out, as
     * PurpleTV's old app asks: Twitch's Android client, no login. Subscribers and Turbo users keep
     * their own token, and so does any stream a signed-out viewer may not watch.
     */
    public static String streamToken(String original) {
        pending = null;
        try {
            if (original == null || !Settings.on(Settings.ANONYMOUS_STREAM)) return original;
            org.json.JSONObject token = new org.json.JSONObject(original);
            if (token.optBoolean("subscriber") || token.optBoolean("turbo") || token.optBoolean("hide_ads")) {
                lastSwap = "kept: subscriber or Turbo";
                return original;
            }
            String channel = token.optString("channel", "");
            if (!channel.matches("[A-Za-z0-9_]{2,25}")) {
                lastSwap = "kept: no channel in token";
                return original;
            }
            String playerType = token.optString("player_type", "mobile_player");
            String[] fresh = new String[2];
            lastSwap = "asking";
            Thread fetch = new Thread(() -> {
                try {
                    String[] got = anonymousToken(channel, playerType);
                    fresh[0] = got[0];
                    fresh[1] = got[1];
                } catch (Throwable t) {
                    lastSwap = "kept: " + (t.getMessage() != null ? t.getMessage() : t.getClass().getSimpleName());
                }
            }, "twitchster-token");
            fetch.start();
            fetch.join(4000);
            if (fresh[0] == null || fresh[1] == null) {
                if (lastSwap.startsWith("kept")) return original;
                lastSwap = "kept: no answer in time";
                return original;
            }
            pending = new String[]{original, fresh[1]};
            swaps.incrementAndGet();
            lastSwap = "swapped for " + channel + " as " + playerType;
            return fresh[0];
        } catch (Throwable t) {
            lastSwap = "kept: " + t.getClass().getSimpleName();
            return original;
        }
    }

    /** Injection point: the token's signature ("sig"), replaced when the token was. */
    public static String streamSignature(String original) {
        String[] swap = pending;
        pending = null;
        return swap != null ? swap[1] : original;
    }

    /** A signed-out viewer's stream token for [channel]: {value, signature}. */
    private static String[] anonymousToken(String channel, String playerType) throws Exception {
        String graph = "{ streamPlaybackAccessToken(channelName: " + org.json.JSONObject.quote(channel)
                + ", params: {platform: \"android\", playerType: " + org.json.JSONObject.quote(playerType)
                + "}) { value signature authorization { forbiddenReasonCode } } }";
        java.net.HttpURLConnection connection =
                (java.net.HttpURLConnection) new java.net.URL("https://gql.twitch.tv/gql").openConnection();
        connection.setConnectTimeout(3000);
        connection.setReadTimeout(3000);
        connection.setRequestMethod("POST");
        connection.setDoOutput(true);
        connection.setRequestProperty("Client-ID", ANDROID_CLIENT_ID);
        connection.setRequestProperty("X-Device-Id", DEVICE_ID);
        connection.setRequestProperty("Content-Type", "text/plain;charset=UTF-8");
        try (java.io.OutputStream out = connection.getOutputStream()) {
            out.write(new org.json.JSONObject().put("query", graph).toString().getBytes(java.nio.charset.StandardCharsets.UTF_8));
        }
        String body;
        try (java.io.InputStream in = connection.getInputStream()) {
            java.io.ByteArrayOutputStream bytes = new java.io.ByteArrayOutputStream();
            byte[] buffer = new byte[8192];
            int read;
            while ((read = in.read(buffer)) > 0) bytes.write(buffer, 0, read);
            body = new String(bytes.toByteArray(), java.nio.charset.StandardCharsets.UTF_8);
        } finally {
            connection.disconnect();
        }
        org.json.JSONObject token = new org.json.JSONObject(body).getJSONObject("data")
                .getJSONObject("streamPlaybackAccessToken");
        org.json.JSONObject authorization = token.optJSONObject("authorization");
        String forbidden = authorization != null ? authorization.optString("forbiddenReasonCode", "NONE") : "NONE";
        if (!"NONE".equals(forbidden) && !forbidden.isEmpty() && !"null".equals(forbidden)) {
            throw new IllegalStateException("signed-out viewers can't watch: " + forbidden);
        }
        return new String[]{token.getString("value"), token.getString("signature")};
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
