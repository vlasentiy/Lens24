package lens24.ui;

import android.view.View;

import androidx.activity.EdgeToEdge;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.google.android.material.appbar.AppBarLayout;

import lens24.sdk.R;

/**
 * Edge-to-edge window setup and inset handling for {@link ScanCardActivity}.
 */
final class Lens24EdgeToEdge {

    private Lens24EdgeToEdge() {
    }

    static void enable(@NonNull AppCompatActivity activity) {
        EdgeToEdge.enable(activity);
    }

    /**
     * Applies status-bar padding to the scan toolbar and system-bar padding to the screen root
     * (including the bottom manual-input button), matching {@code lens24_fragment_scan_card.xml}.
     */
    static void applyScanCardWindowInsets(@NonNull View root) {
        AppBarLayout appBarLayout = root.findViewById(R.id.lens24_app_bar);
        if (appBarLayout != null) {
            ViewCompat.setOnApplyWindowInsetsListener(appBarLayout, (v, windowInsets) -> {
                Insets statusBars = windowInsets.getInsets(WindowInsetsCompat.Type.statusBars());
                v.setPadding(v.getPaddingLeft(), statusBars.top, v.getPaddingRight(), v.getPaddingBottom());
                return windowInsets;
            });
        }

        ViewCompat.setOnApplyWindowInsetsListener(root, (v, windowInsets) -> {
            Insets insets = windowInsets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(insets.left, 0, insets.right, insets.bottom);
            return windowInsets;
        });
        ViewCompat.requestApplyInsets(root);
    }
}
