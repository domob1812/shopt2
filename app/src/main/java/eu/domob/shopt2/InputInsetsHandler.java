package eu.domob.shopt2;

import android.content.res.Configuration;
import android.view.View;
import android.widget.EditText;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

/**
 * Handles window insets for a screen with a single item input ({@code root}
 * is the focusable root view, {@code input} the item name field).
 *
 * <p>Two concerns share one insets listener:
 * <ul>
 *   <li>Reserving bottom space for the navigation bar / IME (see
 *       {@link BottomInsetPadding}); otherwise they overlap the list and
 *       hidden items cannot be scrolled into view.</li>
 *   <li>When the user explicitly dismisses the soft keyboard while the input
 *       is focused, dropping focus back to the neutral root view. Without
 *       this, the input keeps focus and the keyboard reopens on the next
 *       resume. Only a visible -&gt; hidden transition while the window still
 *       has focus is treated as an explicit dismissal, so backgrounding with
 *       the keyboard open keeps focus. A physical keyboard is left untouched.</li>
 * </ul>
 *
 * <p>The focus clear is deferred so that an IME hide caused by the activity
 * being paused (which happens right after) can cancel it; see
 * {@link #onPause()}. Only an explicit dismissal while staying in the
 * foreground actually clears the focus.
 */
public final class InputInsetsHandler {

    private final View root;
    private final EditText input;
    private boolean wasImeVisible;
    private boolean isResumed;

    private final Runnable clearInputFocusRunnable;

    public InputInsetsHandler(View root, EditText input) {
        this.root = root;
        this.input = input;
        this.clearInputFocusRunnable = () -> {
            if (isResumed && input.hasFocus()) {
                input.clearFocus();
                root.requestFocus();
            }
        };
    }

    public void install() {
        ViewCompat.setOnApplyWindowInsetsListener(root, (v, insets) -> {
            boolean imeVisible = insets.isVisible(WindowInsetsCompat.Type.ime());
            boolean hasHardKeyboard = root.getContext().getResources().getConfiguration().keyboard
                    != Configuration.KEYBOARD_NOKEYS;
            if (imeVisible) {
                // Keyboard (re)appeared, so any pending clear is stale.
                v.removeCallbacks(clearInputFocusRunnable);
            } else if (wasImeVisible && v.hasWindowFocus()
                    && input.hasFocus() && !hasHardKeyboard) {
                // Visible -> hidden while still foregrounded: the user hid
                // the keyboard.  Defer the clear so a pause/background that
                // hides the IME at the same time can cancel it.
                v.removeCallbacks(clearInputFocusRunnable);
                v.postDelayed(clearInputFocusRunnable, 150);
            }

            int bottomInset = BottomInsetPadding.bottomInset(insets);
            if (v.getPaddingBottom() != bottomInset) {
                v.setPadding(v.getPaddingLeft(), v.getPaddingTop(),
                        v.getPaddingRight(), bottomInset);
            }

            wasImeVisible = imeVisible;
            return insets;
        });
    }

    public void onResume() {
        isResumed = true;
    }

    public void onPause() {
        isResumed = false;
        root.removeCallbacks(clearInputFocusRunnable);
    }
}
