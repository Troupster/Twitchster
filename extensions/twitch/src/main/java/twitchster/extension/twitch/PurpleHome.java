package twitchster.extension.twitch;

import android.app.Activity;
import android.content.res.Configuration;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

/**
 * The Following tab of older Twitch (PurpleTV, Twitch 18.2): live channels in columns in
 * landscape, and no Stories row. Its lists ask ContentListViewDelegate how many items fit in a
 * row; for the live channel list (live_channels_gridview) in landscape the answer becomes the
 * chosen number of columns, as many as fit at 280 dp each.
 */
public final class PurpleHome {
    private static final int MIN_COLUMN_DP = 280;

    private PurpleHome() {
    }

    /** Injection point: the items per row a list section computed, and the list it is for. */
    public static int itemsPerRow(int computed, View grid) {
        try {
            if (!Tweaks.purpleHome || grid == null) return computed;
            if (grid.getResources().getConfiguration().orientation != Configuration.ORIENTATION_LANDSCAPE) return computed;
            if (grid.getId() == 0 || grid.getId() != Tweaks.id(grid.getContext(), "live_channels_gridview")) return computed;
            float density = grid.getResources().getDisplayMetrics().density;
            int width = grid.getWidth() > 0 ? grid.getWidth() : grid.getResources().getDisplayMetrics().widthPixels;
            int fit = Math.max(1, (int) (width / density / MIN_COLUMN_DP));
            int wanted = Math.min(Settings.columns(), fit);
            Diagnostics.liveSpans.incrementAndGet();
            return Math.max(computed, wanted);
        } catch (Throwable t) {
            return computed;
        }
    }

    /** After each layout: in landscape, the Stories title and row of the Following tab take no room. */
    static void pass(Activity activity, View decor) {
        if (!Settings.on(Settings.HIDE_HEADERS)) return;
        int gridId = Tweaks.id(activity, "live_channels_gridview");
        View found = gridId != 0 ? decor.findViewById(gridId) : null;
        if (!(found instanceof ViewGroup)) return;
        boolean landscape = activity.getResources().getConfiguration().orientation == Configuration.ORIENTATION_LANDSCAPE;
        ViewGroup grid = (ViewGroup) found;
        int header = Tweaks.id(activity, "header_container");
        int title = Tweaks.id(activity, "header_text");
        int row = Tweaks.id(activity, "horizontal_list");
        for (int i = 0; i < grid.getChildCount(); i++) {
            View child = grid.getChildAt(i);
            boolean stories = false;
            if (child.getId() == row && row != 0) {
                stories = true;
            } else if (child.getId() == header && header != 0) {
                View text = title != 0 ? child.findViewById(title) : null;
                stories = text instanceof TextView && "Stories".contentEquals(((TextView) text).getText());
            }
            if (stories) flatten(child, landscape);
        }
    }

    private static final int SAVED_KEY = 0x7e715c09;

    private static void flatten(View view, boolean hide) {
        ViewGroup.LayoutParams params = view.getLayoutParams();
        if (params == null) return;
        if (hide) {
            if (view.getTag(SAVED_KEY) == null) view.setTag(SAVED_KEY, params.height);
            if (params.height != 0) {
                params.height = 0;
                view.setLayoutParams(params);
            }
        } else if (view.getTag(SAVED_KEY) != null) {
            params.height = (Integer) view.getTag(SAVED_KEY);
            view.setTag(SAVED_KEY, null);
            view.setLayoutParams(params);
        }
    }
}
