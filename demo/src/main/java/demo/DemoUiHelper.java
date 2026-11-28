package demo;

import android.view.View;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.view.WindowInsetsControllerCompat;

import androidx.activity.EdgeToEdge;

final class DemoUiHelper {

    private DemoUiHelper() {
    }

    static void configureWindow(@NonNull AppCompatActivity activity) {
        EdgeToEdge.enable(activity);
        boolean lightBars = (activity.getResources().getConfiguration().uiMode
                & android.content.res.Configuration.UI_MODE_NIGHT_MASK)
                != android.content.res.Configuration.UI_MODE_NIGHT_YES;
        WindowInsetsControllerCompat insetsController = WindowCompat.getInsetsController(
                activity.getWindow(),
                activity.getWindow().getDecorView()
        );
        insetsController.setAppearanceLightStatusBars(lightBars);
        insetsController.setAppearanceLightNavigationBars(lightBars);
    }

    /**
     * Applies status-bar (and optionally navigation-bar) insets as padding on {@code target}.
     */
    static void applySystemBarPadding(
            @NonNull View target,
            boolean applyTop,
            boolean applyBottom
    ) {
        ViewCompat.setOnApplyWindowInsetsListener(target, (view, windowInsets) -> {
            Insets insets = windowInsets.getInsets(WindowInsetsCompat.Type.systemBars());
            view.setPadding(
                    insets.left,
                    applyTop ? insets.top : view.getPaddingTop(),
                    insets.right,
                    applyBottom ? insets.bottom : view.getPaddingBottom()
            );
            return windowInsets;
        });
        ViewCompat.requestApplyInsets(target);
    }

    /**
     * Adds bottom padding while the IME is visible so fields stay above the keyboard.
     * Navigation-bar insets should be handled by a separate bottom bar, not the scroller.
     */
    static void applyKeyboardPadding(@NonNull View scrollable) {
        final int paddingStart = scrollable.getPaddingStart();
        final int paddingTop = scrollable.getPaddingTop();
        final int paddingEnd = scrollable.getPaddingEnd();
        final int paddingBottom = scrollable.getPaddingBottom();
        ViewCompat.setOnApplyWindowInsetsListener(scrollable, (view, windowInsets) -> {
            Insets ime = windowInsets.getInsets(WindowInsetsCompat.Type.ime());
            view.setPaddingRelative(
                    paddingStart,
                    paddingTop,
                    paddingEnd,
                    paddingBottom + ime.bottom
            );
            return windowInsets;
        });
        ViewCompat.requestApplyInsets(scrollable);
    }
}
