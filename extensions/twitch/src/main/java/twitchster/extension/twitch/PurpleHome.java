package twitchster.extension.twitch;

import android.app.Activity;
import android.content.res.Configuration;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.PopupMenu;
import android.widget.TextView;

/**
 * The home screen of older Twitch (PurpleTV, Twitch 18.2) in landscape, as Twitchster makes the
 * current one: the Following tab's live channels in columns, no Stories row, and the top bar and
 * bottom bar replaced by a menu button at the top right.
 *
 * Its lists ask ContentListViewDelegate how many items fit in a row. For the live channel list
 * (live_channels_gridview) in landscape, where the answer is one, it becomes the chosen number
 * of columns, as many as fit at 280 dp each.
 */
public final class PurpleHome {
    private static final int MIN_COLUMN_DP = 280;
    private static final int MIN_CARD_DP = 200;
    private static final int SAVED_KEY = 0x7e715c09;
    private static final int BUTTON_KEY = 0x7e715c0b;

    private PurpleHome() {
    }

    /** Injection point: the items per row a list worked out, and the list it is for. */
    static volatile String lastAnswer = "none";

    public static int itemsPerRow(int computed, View grid) {
        try {
            if (Tweaks.purpleHome && grid != null && grid.getId() == Tweaks.id(grid.getContext(), "live_channels_gridview")) {
                lastAnswer = computed + " for " + (grid.getId() != 0 ? grid.getResources().getResourceEntryName(grid.getId()) : "no id")
                        + " " + grid.getWidth() + "px";
            }
            if (!Tweaks.purpleHome || grid == null || computed < 1) return computed;
            if (grid.getResources().getConfiguration().orientation != Configuration.ORIENTATION_LANDSCAPE) return computed;
            if (grid.getId() == 0 || grid.getId() != Tweaks.id(grid.getContext(), "live_channels_gridview")) return computed;
            // Right after a rotation the list still has its portrait width: the screen's new width is used.
            int widthDp = grid.getResources().getConfiguration().screenWidthDp;
            // Rows (one per line) need 280 dp; cards, as PurpleTV's tablet layout makes them, 200 dp.
            int fit = Math.max(1, widthDp / (computed == 1 ? MIN_COLUMN_DP : MIN_CARD_DP));
            Diagnostics.liveSpans.incrementAndGet();
            int answer = Math.max(computed, Math.min(Settings.columns(), fit));
            lastAnswer += " -> " + answer;
            return answer;
        } catch (Throwable t) {
            return computed;
        }
    }

    /** After each layout. */
    static void pass(Activity activity, View decor) {
        boolean landscape = activity.getResources().getConfiguration().orientation == Configuration.ORIENTATION_LANDSCAPE;
        stories(activity, decor, landscape && Settings.on(Settings.HIDE_HEADERS));
        clearCamera(activity, decor, landscape);
        cameraTest(activity, decor, landscape);
        pinnedStrip(activity, decor);
        chrome(activity, decor, landscape && Settings.on(Settings.HIDE_NAV));
    }

    /** The Stories title and row of the Following tab take no room. */
    private static void stories(Activity activity, View decor, boolean hide) {
        int gridId = Tweaks.id(activity, "live_channels_gridview");
        View found = gridId != 0 ? decor.findViewById(gridId) : null;
        if (!(found instanceof ViewGroup)) return;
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
            if (stories) flatten(child, hide);
        }
    }

    /**
     * On the home screen in landscape, the strip beside the camera shows black over whatever the
     * app draws there, so the live channel list keeps that much room on that side and every card
     * shows in full. The strip's size comes from the window's cutout insets.
     */
    private static void clearCamera(Activity activity, View decor, boolean landscape) {
        View grid = find(activity, decor, "live_channels_gridview");
        if (grid == null) return;
        int left = 0, right = 0;
        if (landscape && android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R) {
            android.view.WindowInsets insets = decor.getRootWindowInsets();
            if (insets != null) {
                android.graphics.Insets cutout = insets.getInsetsIgnoringVisibility(android.view.WindowInsets.Type.displayCutout());
                left = cutout.left;
                right = cutout.right;
            }
        }
        if (grid.getPaddingLeft() != left || grid.getPaddingRight() != right) {
            grid.setPadding(left, grid.getPaddingTop(), right, grid.getPaddingBottom());
        }
        if (grid instanceof ViewGroup && ((ViewGroup) grid).getClipToPadding()) ((ViewGroup) grid).setClipToPadding(false);
    }

    private static final int TEST_KEY = 0x7e715c0e;

    /**
     * A test, for one build: on the Following screen in landscape a red block covers the strip
     * beside the camera, added as the window's topmost part so nothing in the app can be over it.
     * If it does not show, Android trims that strip from what the app draws.
     */
    private static void cameraTest(Activity activity, View decor, boolean landscape) {
        if (!(decor instanceof FrameLayout)) return;
        View grid = find(activity, decor, "live_channels_gridview");
        View player = Tweaks.player(activity, decor);
        boolean playerFills = player != null && player.getHeight() >= decor.getHeight() * 0.7f;
        int left = 0, right = 0;
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R) {
            android.view.WindowInsets insets = decor.getRootWindowInsets();
            if (insets != null) {
                android.graphics.Insets cutout = insets.getInsetsIgnoringVisibility(android.view.WindowInsets.Type.displayCutout());
                left = cutout.left;
                right = cutout.right;
            }
        }
        boolean show = landscape && grid != null && grid.isShown() && !playerFills && (left > 0 || right > 0);
        View block = (View) decor.getTag(TEST_KEY);
        if (show && block == null) {
            block = new View(activity);
            block.setBackgroundColor(Color.RED);
            decor.setTag(TEST_KEY, block);
            ((FrameLayout) decor).addView(block);
        }
        if (block == null) return;
        if (show) {
            int width = left > 0 ? left : right;
            int gravity = left > 0 ? Gravity.START : Gravity.END;
            FrameLayout.LayoutParams params = (FrameLayout.LayoutParams) block.getLayoutParams();
            if (params == null || params.width != width || params.gravity != (gravity | Gravity.TOP)) {
                block.setLayoutParams(new FrameLayout.LayoutParams(width, ViewGroup.LayoutParams.MATCH_PARENT, gravity | Gravity.TOP));
            }
            if (block.getVisibility() != View.VISIBLE) block.setVisibility(View.VISIBLE);
            ViewGroup parent = (ViewGroup) decor;
            if (parent.getChildAt(parent.getChildCount() - 1) != block) block.bringToFront();
        } else if (block.getVisibility() != View.GONE) {
            block.setVisibility(View.GONE);
        }
    }

    /**
     * Above chat sits a strip for pinned cheers (paid_pinned_chat_container), 30 px tall and gray
     * even when it has nothing to show. While its carousel is empty it takes no room.
     */
    private static void pinnedStrip(Activity activity, View decor) {
        View strip = find(activity, decor, "paid_pinned_chat_container");
        if (strip == null) return;
        boolean empty = true;
        for (String name : new String[]{"games_gridview", "pinned_cheer_carousel_recycler"}) {
            View list = find(activity, decor, name);
            if (list instanceof ViewGroup && ((ViewGroup) list).getChildCount() > 0) empty = false;
        }
        flatten(strip, empty);
    }

    /** The top bar and bottom bar take no room, and a menu button at the top right opens their choices. */
    private static void chrome(Activity activity, View decor, boolean compact) {
        View top = find(activity, decor, "app_bar_layout");
        View bottom = find(activity, decor, "bottom_navigation");
        View host = find(activity, decor, "main_activity__main_wrapper");
        if (bottom == null || !(host instanceof FrameLayout)) return;
        if (top != null) flatten(top, compact);
        flatten(bottom, compact);
        View button = (View) host.getTag(BUTTON_KEY);
        if (compact && button == null) {
            button = menuButton(activity, decor);
            ((FrameLayout) host).addView(button);
            host.setTag(BUTTON_KEY, button);
        }
        if (button != null) {
            int visibility = compact ? View.VISIBLE : View.GONE;
            if (button.getVisibility() != visibility) button.setVisibility(visibility);
        }
    }

    private static View menuButton(Activity activity, View decor) {
        float dp = activity.getResources().getDisplayMetrics().density;
        TextView button = new TextView(activity);
        button.setText("\u2630");
        button.setTextColor(Color.WHITE);
        button.setTextSize(22);
        button.setGravity(Gravity.CENTER);
        GradientDrawable back = new GradientDrawable();
        back.setShape(GradientDrawable.OVAL);
        back.setColor(0xCC18181B);
        button.setBackground(back);
        int size = Math.round(48 * dp);
        FrameLayout.LayoutParams params = new FrameLayout.LayoutParams(size, size, Gravity.TOP | Gravity.END);
        params.topMargin = Math.round(12 * dp);
        params.rightMargin = Math.round(16 * dp);
        button.setLayoutParams(params);
        button.setElevation(8 * dp);
        button.setOnClickListener(v -> menu(activity, decor, v));
        return button;
    }

    /** The bottom bar's tabs, then the top bar's profile, notifications and whispers, each tapped for real. */
    private static void menu(Activity activity, View decor, View anchor) {
        PopupMenu popup = new PopupMenu(activity, anchor);
        java.util.List<View> targets = new java.util.ArrayList<>();
        View bottom = find(activity, decor, "bottom_navigation");
        int container = Tweaks.id(activity, "bottom_navigation_container");
        int title = Tweaks.id(activity, "bottom_navigation_item_title");
        java.util.List<View> tabs = new java.util.ArrayList<>();
        collect(bottom, container, tabs);
        for (View tab : tabs) {
            View text = title != 0 ? tab.findViewById(title) : null;
            CharSequence name = text instanceof TextView ? ((TextView) text).getText() : null;
            if (name == null || name.length() == 0) continue;
            popup.getMenu().add(0, targets.size(), targets.size(), name);
            targets.add(tab);
        }
        // Each item tries its views in turn until one takes the tap; the profile picture's
        // tap is on one of the frames around it.
        String[][] extra = {
                {"Profile", "toolbar_custom_view_container", "profile_pic_toolbar_image_container",
                        "profile_pic_toolbar", "profile_pic_toolbar_image"},
                {"Notifications", "notification_menu_item"},
                {"Whispers", "action_social"},
        };
        java.util.Map<Integer, java.util.List<View>> tries = new java.util.HashMap<>();
        for (String[] item : extra) {
            java.util.List<View> views = new java.util.ArrayList<>();
            for (int i = 1; i < item.length; i++) {
                View view = find(activity, decor, item[i]);
                if (view != null) views.add(view);
            }
            if (views.isEmpty()) continue;
            tries.put(targets.size(), views);
            popup.getMenu().add(0, targets.size(), targets.size(), item[0]);
            targets.add(views.get(0));
        }
        popup.setOnMenuItemClickListener(item -> {
            int at = item.getItemId();
            java.util.List<View> views = tries.get(at);
            if (views != null) {
                for (View view : views) {
                    if (view.hasOnClickListeners() && view.performClick()) return true;
                }
                // None had its own listener: Android's toolbar menu items answer performClick anyway.
                views.get(views.size() - 1).performClick();
            } else if (at >= 0 && at < targets.size()) {
                targets.get(at).performClick();
            }
            return true;
        });
        popup.show();
    }

    private static void collect(View view, int id, java.util.List<View> out) {
        if (view == null || id == 0) return;
        if (view.getId() == id) {
            out.add(view);
            return;
        }
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) collect(group.getChildAt(i), id, out);
        }
    }

    private static View find(Activity activity, View decor, String name) {
        int id = Tweaks.id(activity, name);
        return id != 0 ? decor.findViewById(id) : null;
    }

    /** Height 0 and nothing drawn, or the view as it was. */
    private static void flatten(View view, boolean hide) {
        ViewGroup.LayoutParams params = view.getLayoutParams();
        if (params == null) return;
        if (hide) {
            if (view.getTag(SAVED_KEY) == null) view.setTag(SAVED_KEY, params.height);
            if (params.height != 0) {
                params.height = 0;
                view.setLayoutParams(params);
            }
            if (view.getVisibility() != View.INVISIBLE) view.setVisibility(View.INVISIBLE);
        } else if (view.getTag(SAVED_KEY) != null) {
            params.height = (Integer) view.getTag(SAVED_KEY);
            view.setTag(SAVED_KEY, null);
            view.setLayoutParams(params);
            view.setVisibility(View.VISIBLE);
        }
    }
}
