package twitchster.extension.twitch;

import android.app.Activity;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.res.Configuration;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Toast;

import java.util.concurrent.atomic.AtomicInteger;

/**
 * A text report of what the patches did and what is on screen, copied to the clipboard from
 * the settings screen. For finding out why a patch has no effect on a device.
 */
final class Diagnostics {
    static final AtomicInteger tabLists = new AtomicInteger();
    static final AtomicInteger openings = new AtomicInteger();
    static final AtomicInteger liveSpans = new AtomicInteger();
    static final AtomicInteger largeCards = new AtomicInteger();
    static final AtomicInteger sidebarAnswers = new AtomicInteger();
    static volatile String lastTabs = "-";
    static volatile String lastOpening = "-";
    static volatile int lastSpan = -1;

    private static final int MAX_LINES = 260;

    private Diagnostics() {
    }

    static void copy(Activity activity) {
        try {
            String report = report(activity);
            ClipboardManager clipboard = (ClipboardManager) activity.getSystemService(Context.CLIPBOARD_SERVICE);
            clipboard.setPrimaryClip(ClipData.newPlainText("Twitchster report", report));
            Toast.makeText(activity, "Twitchster report copied", Toast.LENGTH_SHORT).show();
        } catch (Throwable t) {
            Toast.makeText(activity, "Twitchster report failed: " + t, Toast.LENGTH_LONG).show();
        }
    }

    private static String report(Activity activity) {
        StringBuilder out = new StringBuilder("Twitchster report\n");
        Configuration config = activity.getResources().getConfiguration();
        out.append("activity ").append(activity.getClass().getName()).append('\n');
        out.append("screen ").append(config.screenWidthDp).append('x').append(config.screenHeightDp)
                .append("dp orientation ").append(config.orientation).append('\n');
        out.append("on: sideBars=").append(Tweaks.blackSideBars).append(" popup=").append(Tweaks.hideChatModePopup)
                .append(" homeLandscape=").append(Tweaks.homeLandscape).append(" cutout=").append(Tweaks.drawUnderCutout)
                .append(" warnings=").append(Tweaks.hideContentWarnings).append(" topSwipe=").append(Tweaks.topSwipeGuard)
                .append(" classic=").append(Tweaks.classicHome).append(" liveTab=").append(Tweaks.removeLiveTab)
                .append(" sidebar=").append(Tweaks.hideSidebar).append(" cards=").append(Tweaks.largeCards)
                .append(" columns=").append(Tweaks.liveColumns).append('/').append(Settings.columns())
                .append(" compact=").append(Tweaks.compactHome).append('\n');
        out.append("calls: tabLists=").append(tabLists).append(" (").append(lastTabs).append(") openings=")
                .append(openings).append(" (").append(lastOpening).append(") liveSpans=").append(liveSpans)
                .append(" (last ").append(lastSpan).append(") largeCards=").append(largeCards)
                .append(" sidebarAnswers=").append(sidebarAnswers).append('\n');
        int[] lines = {0};
        dump(activity, activity.getWindow().getDecorView(), 0, out, lines, false);
        return out.toString();
    }

    /** Views that have a name, lists, and anything from React Native or Compose; a list's first row in full. */
    private static void dump(Activity activity, View view, int depth, StringBuilder out, int[] lines, boolean all) {
        if (lines[0] >= MAX_LINES || view.getVisibility() != View.VISIBLE) return;
        String type = view.getClass().getName();
        String name = null;
        if (view.getId() > 0) {
            try {
                name = activity.getResources().getResourceEntryName(view.getId());
            } catch (Throwable ignored) {
            }
        }
        boolean list = type.contains("RecyclerView");
        boolean foreign = type.contains("react") || type.contains("React") || type.contains("compose");
        if (all || name != null || list || foreign) {
            lines[0]++;
            for (int i = 0; i < Math.min(depth, 30); i++) out.append(' ');
            out.append(type.substring(type.lastIndexOf('.') + 1));
            if (name != null) out.append(" #").append(name);
            out.append(' ').append(view.getWidth()).append('x').append(view.getHeight())
                    .append(" @").append(view.getLeft()).append(',').append(view.getTop());
            if (list) {
                try {
                    Object manager = view.getClass().getMethod("getLayoutManager").invoke(view);
                    out.append(" manager=").append(manager == null ? "none" : manager.getClass().getName());
                } catch (Throwable ignored) {
                }
                out.append(" children=").append(((ViewGroup) view).getChildCount());
            }
            out.append('\n');
        }
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) {
                // Of a list, the first row with everything in it and the places of the next few.
                if (list && i >= 6) break;
                dump(activity, group.getChildAt(i), depth + 1, out, lines, all && !list || list && i == 0);
            }
        }
    }
}
