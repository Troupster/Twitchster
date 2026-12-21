package twitchster.extension.twitch;

import android.content.Context;
import android.content.SharedPreferences;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;

/**
 * The stream quality the player saves and reads again ("video_quality" plus the video type) is
 * kept under one key per connection: "_wifi" for Wi-Fi or Ethernet, "_mobile" otherwise. Until
 * a quality has been picked on a connection, the app's own saved quality is used.
 */
public final class Quality {
    private Quality() {
    }

    /** Injection point: the key the player reads its quality from, with the preferences it reads. */
    public static String readKey(SharedPreferences prefs, String key) {
        try {
            if (!on() || key == null) return key;
            String own = key + suffix();
            return prefs != null && prefs.contains(own) ? own : key;
        } catch (Throwable t) {
            return key;
        }
    }

    /** Injection point: the key the player saves a picked quality under. */
    public static String saveKey(String key) {
        try {
            if (!on() || key == null) return key;
            return key + suffix();
        } catch (Throwable t) {
            return key;
        }
    }

    private static boolean on() {
        return Tweaks.qualityPerNetwork && Settings.on(Settings.QUALITY_PER_NETWORK);
    }

    static String suffix() {
        Context context = Tweaks.appContext();
        if (context == null) return "_wifi";
        ConnectivityManager manager = (ConnectivityManager) context.getSystemService(Context.CONNECTIVITY_SERVICE);
        Network network = manager != null ? manager.getActiveNetwork() : null;
        NetworkCapabilities caps = network != null ? manager.getNetworkCapabilities(network) : null;
        if (caps == null) return "_wifi";
        boolean unmetered = caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)
                || caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET);
        return unmetered ? "_wifi" : "_mobile";
    }
}
