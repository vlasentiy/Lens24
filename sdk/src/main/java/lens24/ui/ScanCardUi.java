package lens24.ui;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.drawable.Drawable;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.ColorUtils;
import androidx.core.graphics.drawable.DrawableCompat;

import com.google.android.material.button.MaterialButton;

import lens24.sdk.R;

final class ScanCardUi {

    private static final int MANUAL_INPUT_RIPPLE_ALPHA = 0x33;

    private ScanCardUi() {
    }

    /**
     * {@code lens24_Widget.Button.ScanManualInput} on the scan screen: muted gray so manual
     * entry reads as secondary to the camera scan flow.
     */
    static void applyScanManualInputButtonStyle(@NonNull MaterialButton button) {
        Context context = button.getContext();
        int label = ContextCompat.getColor(context, R.color.lens24_manual_input_label);
        int stroke = ContextCompat.getColor(context, R.color.lens24_manual_input_stroke);
        int fill = ContextCompat.getColor(context, R.color.lens24_manual_input_fill);
        button.setBackgroundTintList(ColorStateList.valueOf(fill));
        button.setStrokeColor(ColorStateList.valueOf(stroke));
        button.setTextColor(label);
        button.setRippleColor(ColorStateList.valueOf(
                ColorUtils.setAlphaComponent(label, MANUAL_INPUT_RIPPLE_ALPHA)));
    }

    @Nullable
    static Drawable tintToolbarIcon(@NonNull Context context, @Nullable Drawable icon) {
        if (icon == null) {
            return null;
        }
        Drawable tinted = DrawableCompat.wrap(icon.mutate());
        DrawableCompat.setTint(tinted, ContextCompat.getColor(context, R.color.lens24_on_primary));
        return tinted;
    }
}
