package twitchster.extension.twitch;

import android.app.Activity;
import android.content.res.Configuration;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.SystemClock;
import android.view.Gravity;
import android.view.Menu;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.widget.FrameLayout;
import android.widget.PopupMenu;
import android.widget.TextView;

import java.util.WeakHashMap;

/**
 * The compact landscape home: on Twitch's classic home activity, in landscape, the tab row
 * (viewer_landing_appbar and the appbar_guideline spacer that keeps the list below it), the
 * Following tab's section titles (the rows holding following_tab_section_header) and the
 * bottom bar (viewer_landing_bottom_navigation_group) are taken away, and a small button at
 * the top right opens the bottom bar's places as a menu. Portrait is left as Twitch made it,
 * and everything taken away is put back when the phone is turned or a switch is turned off.
 */
final class HomeChrome {
    private static final long SEARCH_INTERVAL_MS = 300;
    private static final String[] PLACES = {"Home", "Browse", "Activity", "Profile"};
    private static final String[] PLACE_IDS = {
            "viewer_bottom_nav_home", "viewer_bottom_nav_explore", "viewer_bottom_nav_activity", "viewer_bottom_nav_profile"};

    private final Activity activity;
    private final View decor;
    /** Views this class hid, with the visibility or height they had. */
    private final WeakHashMap<View, Integer> hidden = new WeakHashMap<>();
    private final WeakHashMap<View, Integer> flattened = new WeakHashMap<>();
    private TextView button;
    private long searchedAt;

    HomeChrome(Activity activity, View decor) {
        this.activity = activity;
        this.decor = decor;
    }

    void pass() {
        long now = SystemClock.uptimeMillis();
        if (now - searchedAt < SEARCH_INTERVAL_MS) return;
        searchedAt = now;

        boolean landscape = activity.getResources().getConfiguration().orientation == Configuration.ORIENTATION_LANDSCAPE
                && !(Build.VERSION.SDK_INT >= Build.VERSION_CODES.N && activity.isInPictureInPictureMode());
        boolean headers = landscape && Settings.on(Settings.HIDE_HEADERS);
        boolean nav = landscape && Settings.on(Settings.HIDE_NAV);

        hide(find("viewer_landing_appbar"), headers);
        hide(find("appbar_guideline"), headers);
        View list = find("following_list_recycler_view");
        int title = Tweaks.id(activity, "following_tab_section_header");
        if (list instanceof ViewGroup && title != 0) {
            ViewGroup rows = (ViewGroup) list;
            for (int i = 0; i < rows.getChildCount(); i++) {
                View row = rows.getChildAt(i);
                if (row.findViewById(title) != null) flatten(row, headers);
            }
        }
        hide(find("viewer_landing_bottom_navigation_group"), nav);
        button(nav);
    }

    private View find(String name) {
        int id = Tweaks.id(activity, name);
        return id != 0 ? decor.findViewById(id) : null;
    }

    private void hide(View view, boolean hide) {
        if (view == null) return;
        if (hide) {
            if (view.getVisibility() != View.GONE) {
                if (!hidden.containsKey(view)) hidden.put(view, view.getVisibility());
                view.setVisibility(View.GONE);
            }
        } else {
            Integer was = hidden.remove(view);
            if (was != null) view.setVisibility(was);
        }
    }

    /** A list row cannot be hidden, the list would keep its place: it is given no height instead. */
    private void flatten(View row, boolean flat) {
        ViewGroup.LayoutParams params = row.getLayoutParams();
        if (params == null) return;
        if (flat) {
            if (params.height != 0) {
                if (!flattened.containsKey(row)) flattened.put(row, params.height);
                params.height = 0;
                row.setLayoutParams(params);
            }
        } else {
            Integer was = flattened.remove(row);
            if (was != null) {
                params.height = was;
                row.setLayoutParams(params);
            }
        }
    }

    /** The menu button, a child of the home's own frame so that the player, which lies over it, covers it. */
    private void button(boolean show) {
        if (button == null) {
            if (!show) return;
            View frame = find("drawer_layout");
            if (!(frame instanceof FrameLayout)) return;
            float dp = activity.getResources().getDisplayMetrics().density;
            TextView view = new TextView(activity);
            view.setText("\u2630");
            view.setTextSize(18);
            view.setTextColor(Color.WHITE);
            view.setGravity(Gravity.CENTER);
            GradientDrawable background = new GradientDrawable();
            background.setShape(GradientDrawable.OVAL);
            background.setColor(0xB0202024);
            view.setBackground(background);
            view.setContentDescription("Menu");
            view.setOnClickListener(v -> menu());
            int size = (int) (40 * dp);
            FrameLayout.LayoutParams params = new FrameLayout.LayoutParams(size, size, Gravity.TOP | Gravity.END);
            ((FrameLayout) frame).addView(view, Math.min(1, ((FrameLayout) frame).getChildCount()), params);
            button = view;
        }
        if (show) place();
        int visibility = show ? View.VISIBLE : View.GONE;
        if (button.getVisibility() != visibility) button.setVisibility(visibility);
    }

    /** Clear of the status bar and of a navigation bar at the side. */
    private void place() {
        float dp = activity.getResources().getDisplayMetrics().density;
        int top = 0, right = 0;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            WindowInsets insets = decor.getRootWindowInsets();
            if (insets != null) {
                android.graphics.Insets bars = insets.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
                top = bars.top;
                right = bars.right;
            }
        }
        FrameLayout.LayoutParams params = (FrameLayout.LayoutParams) button.getLayoutParams();
        int topMargin = top + (int) (6 * dp), rightMargin = right + (int) (10 * dp);
        if (params.topMargin != topMargin || params.rightMargin != rightMargin) {
            params.topMargin = topMargin;
            params.rightMargin = rightMargin;
            button.setLayoutParams(params);
        }
    }

    private void menu() {
        try {
            PopupMenu popup = new PopupMenu(activity, button);
            Menu menu = popup.getMenu();
            for (int i = 0; i < PLACES.length; i++) menu.add(Menu.NONE, i, i, PLACES[i]);
            menu.add(Menu.NONE, PLACES.length, PLACES.length, "Twitchster settings");
            popup.setOnMenuItemClickListener(item -> {
                int index = item.getItemId();
                if (index >= PLACES.length) {
                    SettingsDialog.show(activity);
                } else {
                    // A tap on the hidden bar's own item, so Twitch does the navigating.
                    View place = find(PLACE_IDS[index]);
                    if (place != null) place.performClick();
                }
                return true;
            });
            popup.show();
        } catch (Throwable t) {
            android.util.Log.w(Tweaks.TAG, "menu failed", t);
        }
    }
}
