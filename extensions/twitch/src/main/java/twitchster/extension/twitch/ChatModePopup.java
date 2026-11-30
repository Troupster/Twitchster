package twitchster.extension.twitch;

import android.app.Activity;
import android.os.SystemClock;
import android.view.View;
import android.view.ViewGroup;

import java.lang.ref.WeakReference;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;

/**
 * Hides the container of Twitch's chat mode popup ("Changed to Column Chat" / "Next Mode"),
 * the view named chat_mode_snackbar in the theatre layouts. The view name is the one ReTwitch
 * found (GPLv3, see NOTICE).
 *
 * Known containers are checked on every layout pass, which costs nothing; the view tree is
 * searched for new ones (a theatre is laid out again on rotation) at most a few times a second.
 */
final class ChatModePopup {
    private static final long SEARCH_INTERVAL_MS = 300;

    private final Activity activity;
    private final View decor;
    private final List<WeakReference<View>> known = new ArrayList<>();
    private final ArrayDeque<View> stack = new ArrayDeque<>();
    private long searchedAt;
    private boolean searchPending;

    ChatModePopup(Activity activity, View decor) {
        this.activity = activity;
        this.decor = decor;
    }

    void pass() {
        for (int i = known.size() - 1; i >= 0; i--) {
            View view = known.get(i).get();
            if (view == null || !view.isAttachedToWindow()) {
                known.remove(i);
            } else if (view.getVisibility() != View.GONE) {
                view.setVisibility(View.GONE);
            }
        }
        long now = SystemClock.uptimeMillis();
        if (now - searchedAt >= SEARCH_INTERVAL_MS) {
            search(now);
        } else if (!searchPending) {
            searchPending = true;
            decor.postDelayed(() -> {
                searchPending = false;
                try {
                    search(SystemClock.uptimeMillis());
                } catch (Throwable ignored) {
                }
            }, SEARCH_INTERVAL_MS);
        }
    }

    private void search(long now) {
        searchedAt = now;
        int id = Tweaks.id(activity, "chat_mode_snackbar");
        if (id == 0) return;
        stack.clear();
        stack.push(decor);
        while (!stack.isEmpty()) {
            View view = stack.pop();
            if (view.getId() == id) {
                if (view.getVisibility() != View.GONE) view.setVisibility(View.GONE);
                if (!isKnown(view)) known.add(new WeakReference<>(view));
                continue;
            }
            if (view instanceof ViewGroup) {
                ViewGroup group = (ViewGroup) view;
                for (int i = group.getChildCount() - 1; i >= 0; i--) stack.push(group.getChildAt(i));
            }
        }
    }

    private boolean isKnown(View view) {
        for (WeakReference<View> reference : known) {
            if (reference.get() == view) return true;
        }
        return false;
    }
}
