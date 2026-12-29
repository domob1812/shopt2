package eu.domob.shopt2;

import android.os.Build;
import androidx.core.view.WindowInsetsCompat;

/**
 * Reserves bottom space for the system navigation bar / IME on a root view.
 *
 * <p>Android 15+ enforces edge-to-edge and no longer resizes the window for
 * the IME, so without this the navigation bar (and keyboard) overlap the
 * bottom of the content. Older versions handle this via
 * {@code windowSoftInputMode="adjustResize"} and the system bars, so insets
 * are only reserved on API 35+.
 */
public final class BottomInsetPadding {

    private BottomInsetPadding() {
    }

    /** Bottom inset to reserve: the larger of the IME and navigation-bar insets on API 35+, else 0. */
    public static int bottomInset(WindowInsetsCompat insets) {
        if (Build.VERSION.SDK_INT < 35) {
            return 0;
        }
        int imeBottom = insets.getInsets(WindowInsetsCompat.Type.ime()).bottom;
        int navBarBottom = insets.getInsets(WindowInsetsCompat.Type.navigationBars()).bottom;
        return Math.max(imeBottom, navBarBottom);
    }
}
