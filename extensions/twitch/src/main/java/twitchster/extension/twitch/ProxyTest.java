package twitchster.extension.twitch;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.SystemClock;
import android.text.InputType;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.Random;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Tests ad-free stream proxies from this phone and its connection. For each server it asks for
 * a live channel's stream playlist the way a player would, then reads the first part of the
 * stream and looks for Twitch's ad markers. A new viewing session usually starts with ads
 * where Twitch serves them, so a server whose session has none is likely ad-free. Twitch
 * itself is tested first, to show the test sees ads where they are.
 *
 * Besides the proxies (those of ViolaTV and PurpleTV 2.4_r2, found in its app), Twitch itself is
 * asked as several kinds of player, among them the way PurpleTV's player asks: Twitch's older
 * Android player type, with the user agent "okhttp/4.9.1" on the stream requests. A tap on a result
 * copies its address, in ViolaTV's custom proxy format, to the clipboard.
 */
final class ProxyTest {
    private static final String QUERY = "?allow_source=true&allow_audio_only=true&fast_bread=true&type=any&player=twitchweb";
    /** Twitch itself, asked as "twitch:platform:player type:user agent of the stream requests". */
    private static final String DIRECT = "twitch:";
    /** The user agent PurpleTV gives Twitch's player for its stream requests. */
    private static final String OKHTTP = "okhttp/4.9.1";
    /** {name, address with {channel}}. */
    private static final String[][] SERVERS = {
            {"Twitch, web player (baseline)", "twitch:web:site:"},
            {"Twitch, Android mobile_player", "twitch:android:mobile_player:"},
            {"Twitch, Android mobile_player + PurpleTV agent", "twitch:android:mobile_player:" + OKHTTP},
            {"Twitch, Android picture-in-picture + PurpleTV agent", "twitch:android:android_pip:" + OKHTTP},
            {"Twitch, Android background audio + PurpleTV agent", "twitch:android:background_audio:" + OKHTTP},
            {"Twitch, Android preview + PurpleTV agent", "twitch:android:preview_theatre_mode:" + OKHTTP},
            {"Twitch, Android autoplay + PurpleTV agent", "twitch:android:autoplay:" + OKHTTP},
            {"Twitch, web player + PurpleTV agent", "twitch:web:site:" + OKHTTP},
            {"Luminous Asia", "https://as.luminous.dev/live/{channel}" + QUERY},
            {"Luminous Europe", "https://eu.luminous.dev/live/{channel}" + QUERY},
            {"Luminous Europe 2", "https://eu2.luminous.dev/live/{channel}" + QUERY},
            {"PerfProd Asia", "https://lb-as.cdn-perfprod.com/live/{channel}" + QUERY},
            {"PerfProd Europe", "https://lb-eu.cdn-perfprod.com/live/{channel}" + QUERY},
            {"PerfProd Europe 2", "https://lb-eu2.cdn-perfprod.com/live/{channel}" + QUERY},
            {"PerfProd Europe 3", "https://lb-eu3.cdn-perfprod.com/live/{channel}" + QUERY},
            {"PerfProd Europe 4", "https://lb-eu4.cdn-perfprod.com/live/{channel}" + QUERY},
            {"PerfProd Europe 5", "https://lb-eu5.cdn-perfprod.com/live/{channel}" + QUERY},
            {"PerfProd North America", "https://lb-na.cdn-perfprod.com/live/{channel}" + QUERY},
            {"PerfProd South America", "https://lb-sa.cdn-perfprod.com/live/{channel}" + QUERY},
    };
    /** Twitch's public web client, as the web player and ViolaTV use for this request. */
    private static final String CLIENT_ID = "kimne78kx3ncx6brgo4mv6wki5h1ko";
    /** Twitch's Android app client, as ViolaTV uses for Android player types. */
    private static final String ANDROID_CLIENT_ID = "kd1unb4b3q4t58fwlpcbzcbnm76a8fp";
    private static final String DEVICE_ID = java.util.UUID.randomUUID().toString().replace("-", "");
    private static final int TIMEOUT_MS = 5000;
    private static final int MOST_BYTES = 512 * 1024;
    private static final Pattern COUNTRY = Pattern.compile("USER-COUNTRY=\"([A-Z]{2})\"");
    private static final String[] AD_MARKERS = {
            "stitched-ad", "twitch-stitched-ad", "Amazon|", "X-TV-TWITCH-AD", "twitch-ad-quartile", "CLASS=\"twitch-ad",
    };
    private static final String PREFERENCE = "proxy_test_channel";

    private static volatile boolean running;

    private ProxyTest() {
    }

    static void show(Activity activity) {
        float dp = activity.getResources().getDisplayMetrics().density;
        int pad = (int) (20 * dp);
        LinearLayout list = new LinearLayout(activity);
        list.setOrientation(LinearLayout.VERTICAL);
        list.setPadding(pad, (int) (8 * dp), pad, (int) (8 * dp));

        TextView intro = text(activity, "Enter a channel that is live now. Each server is asked for the start of "
                + "a new viewing session, where Twitch usually puts its ads. Tap a result to copy its address "
                + "for ViolaTV's custom proxy setting.", 13, 0xFFADADB8);
        list.addView(intro);

        EditText channel = new EditText(activity);
        channel.setHint("channel name");
        channel.setSingleLine(true);
        channel.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        channel.setTextColor(Color.WHITE);
        channel.setHintTextColor(0xFF7A7A85);
        channel.setText(activity.getSharedPreferences("twitchster", Context.MODE_PRIVATE).getString(PREFERENCE, ""));
        list.addView(channel, new LinearLayout.LayoutParams(-1, -2));

        Button run = new Button(activity);
        run.setText("Run test");
        run.setAllCaps(false);
        list.addView(run, new LinearLayout.LayoutParams(-2, -2));

        LinearLayout results = new LinearLayout(activity);
        results.setOrientation(LinearLayout.VERTICAL);
        list.addView(results, new LinearLayout.LayoutParams(-1, -2));

        run.setOnClickListener(v -> {
            String name = channel.getText().toString().trim().toLowerCase(Locale.ROOT).replaceAll("^.*/", "");
            if (!name.matches("[a-z0-9_]{2,25}")) {
                Toast.makeText(activity, "Enter a channel name", Toast.LENGTH_SHORT).show();
                return;
            }
            if (running) return;
            activity.getSharedPreferences("twitchster", Context.MODE_PRIVATE).edit().putString(PREFERENCE, name).apply();
            results.removeAllViews();
            TextView[] rows = new TextView[SERVERS.length];
            for (int i = 0; i < SERVERS.length; i++) {
                TextView row = text(activity, SERVERS[i][0] + "\n   waiting", 14, Color.WHITE);
                row.setPadding(0, (int) (10 * dp), 0, 0);
                String address = SERVERS[i][1];
                if (address.startsWith(DIRECT)) {
                    row.setOnClickListener(r -> Toast.makeText(activity,
                            "Not a proxy: a way of asking Twitch, which needs a patch", Toast.LENGTH_SHORT).show());
                } else {
                    row.setOnClickListener(r -> copy(activity, address));
                }
                results.addView(row);
                rows[i] = row;
            }
            running = true;
            run.setEnabled(false);
            new Thread(() -> {
                try {
                    for (int i = 0; i < SERVERS.length; i++) {
                        int at = i;
                        activity.runOnUiThread(() -> rows[at].setText(SERVERS[at][0] + "\n   testing…"));
                        Result result = test(name, SERVERS[i][1]);
                        activity.runOnUiThread(() -> {
                            rows[at].setText(SERVERS[at][0] + "\n   " + result.text);
                            rows[at].setTextColor(result.color);
                        });
                    }
                } finally {
                    running = false;
                    activity.runOnUiThread(() -> run.setEnabled(true));
                }
            }, "twitchster-proxy-test").start();
        });

        ScrollView scroll = new ScrollView(activity);
        scroll.addView(list);
        new AlertDialog.Builder(activity, android.R.style.Theme_Material_Dialog_Alert)
                .setTitle("Test ad-free proxies")
                .setView(scroll)
                .setPositiveButton("Close", null)
                .show();
    }

    private static final class Result {
        final String text;
        final int color;

        Result(String text, int color) {
            this.text = text;
            this.color = color;
        }
    }

    private static Result test(String channel, String address) {
        long start = SystemClock.uptimeMillis();
        try {
            String masterUrl;
            String agent = null;
            if (address.startsWith(DIRECT)) {
                String[] parts = address.split(":", 4);
                masterUrl = usher(channel, parts[1], parts[2]);
                agent = parts[3].isEmpty() ? null : parts[3];
            } else {
                masterUrl = address.replace("{channel}", channel);
            }
            Response master = get(masterUrl, agent);
            if (master.status != 200) return new Result("error: answered " + master.status + master.hint(), 0xFFFF8A80);
            if (!master.body.startsWith("#EXTM3U")) return new Result("error: not a stream playlist" + master.hint(), 0xFFFF8A80);
            Matcher country = COUNTRY.matcher(master.body);
            String from = country.find() ? "seen from " + country.group(1) + ", " : "";
            String variant = firstVariant(master.body, masterUrl);
            if (variant == null) return new Result("error: no stream in the playlist", 0xFFFF8A80);
            Response media = get(variant, agent);
            if (media.status != 200) return new Result(from + "error: stream answered " + media.status, 0xFFFF8A80);
            long millis = SystemClock.uptimeMillis() - start;
            boolean ads = hasAds(media.body);
            String timing = millis + " ms";
            if (ads) return new Result(from + "ADS in the stream, " + timing, 0xFFFFB74D);
            return new Result(from + "no ads found, " + timing, 0xFF81C784);
        } catch (Throwable t) {
            String message = t.getClass().getSimpleName() + (t.getMessage() != null ? ": " + t.getMessage() : "");
            if (message.length() > 90) message = message.substring(0, 90);
            return new Result("error: " + message, 0xFFFF8A80);
        }
    }

    private static boolean hasAds(String playlist) {
        for (String marker : AD_MARKERS) {
            if (playlist.contains(marker)) return true;
        }
        return false;
    }

    /** The first stream address in a master playlist, made absolute. */
    private static String firstVariant(String master, String base) throws Exception {
        for (String line : master.split("\n")) {
            line = line.trim();
            if (line.isEmpty() || line.startsWith("#")) continue;
            return new URL(new URL(base), line).toString();
        }
        return null;
    }

    /** Twitch's own playlist address for an anonymous viewer of [platform] and [playerType]. */
    private static String usher(String channel, String platform, String playerType) throws Exception {
        String graph = "{ streamPlaybackAccessToken(channelName: " + org.json.JSONObject.quote(channel)
                + ", params: {platform: " + org.json.JSONObject.quote(platform)
                + ", playerBackend: \"mediaplayer\", playerType: " + org.json.JSONObject.quote(playerType)
                + "}) { value signature } }";
        String query = new org.json.JSONObject().put("query", graph).toString();
        boolean android = "android".equals(platform);
        HttpURLConnection connection = (HttpURLConnection) new URL("https://gql.twitch.tv/gql").openConnection();
        connection.setConnectTimeout(TIMEOUT_MS);
        connection.setReadTimeout(TIMEOUT_MS);
        connection.setRequestMethod("POST");
        connection.setDoOutput(true);
        connection.setRequestProperty("Client-ID", android ? ANDROID_CLIENT_ID : CLIENT_ID);
        if (android) connection.setRequestProperty("X-Device-Id", DEVICE_ID);
        connection.setRequestProperty("Content-Type", "text/plain;charset=UTF-8");
        try (OutputStream out = connection.getOutputStream()) {
            out.write(query.getBytes(StandardCharsets.UTF_8));
        }
        String body = read(connection);
        org.json.JSONObject token = new org.json.JSONObject(body).getJSONObject("data")
                .optJSONObject("streamPlaybackAccessToken");
        if (token == null) throw new IllegalStateException("channel is not live or does not exist");
        return "https://usher.ttvnw.net/api/channel/hls/" + channel + ".m3u8"
                + "?allow_source=true&allow_audio_only=true&fast_bread=true&player_backend=mediaplayer"
                + "&playlist_include_framerate=true&p=" + new Random().nextInt(9_999_999)
                + "&sig=" + java.net.URLEncoder.encode(token.getString("signature"), "UTF-8")
                + "&token=" + java.net.URLEncoder.encode(token.getString("value"), "UTF-8");
    }

    private static final class Response {
        final int status;
        final String body;

        Response(int status, String body) {
            this.status = status;
            this.body = body;
        }

        /** The start of an error's text, as servers often say there why they refused. */
        String hint() {
            String start = body.replaceAll("\\s+", " ").trim();
            if (start.isEmpty()) return "";
            return " (" + (start.length() > 60 ? start.substring(0, 60) + "…" : start) + ")";
        }
    }

    private static Response get(String address, String agent) throws Exception {
        HttpURLConnection connection = (HttpURLConnection) new URL(address).openConnection();
        if (agent != null) connection.setRequestProperty("User-Agent", agent);
        connection.setConnectTimeout(TIMEOUT_MS);
        connection.setReadTimeout(TIMEOUT_MS);
        connection.setInstanceFollowRedirects(true);
        int status = connection.getResponseCode();
        return new Response(status, read(connection));
    }

    private static String read(HttpURLConnection connection) throws Exception {
        InputStream in;
        try {
            in = connection.getInputStream();
        } catch (Exception failed) {
            in = connection.getErrorStream();
            if (in == null) return "";
        }
        try (InputStream stream = in) {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buffer = new byte[16384];
            int read;
            while ((read = stream.read(buffer)) > 0 && out.size() < MOST_BYTES) out.write(buffer, 0, read);
            return new String(out.toByteArray(), StandardCharsets.UTF_8);
        } finally {
            connection.disconnect();
        }
    }

    private static void copy(Activity activity, String address) {
        ClipboardManager clipboard = (ClipboardManager) activity.getSystemService(Context.CLIPBOARD_SERVICE);
        clipboard.setPrimaryClip(ClipData.newPlainText("Proxy address", address));
        Toast.makeText(activity, "Address copied", Toast.LENGTH_SHORT).show();
    }

    private static TextView text(Activity activity, String value, int size, int color) {
        TextView view = new TextView(activity);
        view.setText(value);
        view.setTextSize(size);
        view.setTextColor(color);
        return view;
    }
}
