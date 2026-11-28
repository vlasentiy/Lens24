package lens24.ui;

import android.graphics.Color;
import android.os.Build;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;

import androidx.activity.EdgeToEdge;
import androidx.activity.SystemBarStyle;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.view.WindowInsetsControllerCompat;

import com.google.android.material.appbar.AppBarLayout;

import lens24.sdk.R;

/**
 * Edge-to-edge window setup and inset handling for {@link ScanCardActivity}.
 */
final class Lens24EdgeToEdge {

    private Lens24EdgeToEdge() {
    }

    static void enable(@NonNull AppCompatActivity activity) {
        SystemBarStyle barStyle = SystemBarStyle.dark(Color.TRANSPARENT);
        EdgeToEdge.enable(activity, barStyle, barStyle);
        Window window = activity.getWindow();
        window.setStatusBarColor(Color.TRANSPARENT);
        window.setNavigationBarColor(Color.TRANSPARENT);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            window.setStatusBarContrastEnforced(false);
            window.setNavigationBarContrastEnforced(false);
        }
        WindowInsetsControllerCompat insetsController = WindowCompat.getInsetsController(
                window,
                window.getDecorView()
        );
        insetsController.setAppearanceLightStatusBars(false);
        insetsController.setAppearanceLightNavigationBars(false);
    }

    /**
     * Applies status-bar padding to the scan toolbar and system-bar padding to the screen root
     * (including the bottom manual-input button), matching {@code lens24_fragment_scan_card.xml}.
     */
    static void applyScanCardWindowInsets(@NonNull ViewGroup root) {
        root.setClipToPadding(false);

        AppBarLayout appBarLayout = root.findViewById(R.id.lens24_app_bar);
        if (appBarLayout != null) {
            ViewCompat.setOnApplyWindowInsetsListener(appBarLayout, (v, windowInsets) -> {
                Insets statusBars = windowInsets.getInsets(WindowInsetsCompat.Type.statusBars());
                v.setPadding(v.getPaddingLeft(), statusBars.top, v.getPaddingRight(), v.getPaddingBottom());
                return windowInsets;
            });
        }

        View manualButton = root.findViewById(R.id.lens24_bManual);
        if (manualButton != null) {
            final int baseBottomMargin = root.getResources().getDimensionPixelSize(
                    R.dimen.lens24_screen_horizontal_margin
            );
            ViewCompat.setOnApplyWindowInsetsListener(manualButton, (v, windowInsets) -> {
                Insets navigationBars = windowInsets.getInsets(WindowInsetsCompat.Type.navigationBars());
                ViewGroup.MarginLayoutParams layoutParams = (ViewGroup.MarginLayoutParams) v.getLayoutParams();
                layoutParams.bottomMargin = baseBottomMargin + navigationBars.bottom;
                v.setLayoutParams(layoutParams);
                return windowInsets;
            });
        }

        ViewCompat.setOnApplyWindowInsetsListener(root, (v, windowInsets) -> {
            Insets systemBars = windowInsets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, 0, systemBars.right, 0);
            return windowInsets;
        });
        ViewCompat.requestApplyInsets(root);
    }
}
