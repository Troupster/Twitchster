package twitchster.extension.twitch;

import android.app.Activity;
import android.content.res.Configuration;
import android.os.Build;
import android.view.View;
import android.view.WindowInsets;

/**
 * In landscape, the fullscreen window does not shrink for the keyboard, so the chat box stays
 * under it. While the keyboard is open, chat (chat_wrapper) gets room at its bottom as tall as
 * the part of the chat box the keyboard covers, which lifts the box above the keyboard.
 */
final class ChatKeyboard {
    private static final int SAVED_KEY = 0x7e715c11;

    private ChatKeyboard() {
    }

    static void pass(Activity activity, View decor) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return;
        int wrapperId = Tweaks.id(activity, "chat_wrapper");
        View wrapper = wrapperId != 0 ? decor.findViewById(wrapperId) : null;
        if (wrapper == null) return;
        Object saved = wrapper.getTag(SAVED_KEY);
        int base = saved != null ? (Integer) saved : wrapper.getPaddingBottom();
        int wanted = base;
        boolean landscape = activity.getResources().getConfiguration().orientation == Configuration.ORIENTATION_LANDSCAPE;
        WindowInsets insets = decor.getRootWindowInsets();
        if (landscape && Settings.on(Settings.CHAT_ABOVE_KEYBOARD) && insets != null && wrapper.isShown()) {
            int keyboard = insets.getInsets(WindowInsets.Type.ime()).bottom;
            if (keyboard > 0) {
                int[] at = new int[2];
                wrapper.getLocationInWindow(at);
                int wrapperBottom = at[1] + wrapper.getHeight();
                int visibleBottom = decor.getHeight() - keyboard;
                // Room at the bottom does not move the chat's own edge, so this stays the same
                // from one pass to the next.
                int covered = wrapperBottom - visibleBottom;
                if (covered > 0) wanted = base + covered;
            }
        }
        if (wanted != base && saved == null) wrapper.setTag(SAVED_KEY, base);
        if (wrapper.getPaddingBottom() != wanted) {
            wrapper.setPadding(wrapper.getPaddingLeft(), wrapper.getPaddingTop(), wrapper.getPaddingRight(), wanted);
        }
        if (wanted == base && saved != null) wrapper.setTag(SAVED_KEY, null);
    }
}
