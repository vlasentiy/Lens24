package lens24.ui;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.drawable.Drawable;

import androidx.annotation.ColorInt;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.ColorUtils;
import androidx.core.graphics.drawable.DrawableCompat;

import com.google.android.material.button.MaterialButton;

import lens24.sdk.R;

final class ScanCardUi {

    /** Opaque fill over preview / letterbox; keeps M3 outlined stroke + label from API accent. */
    private static final float MANUAL_INPUT_FILL_BLEND = 0.22f;

    /** ~20% of API accent; matches M3 pressed-state strength without theme {@code colorPrimary}. */
    private static final int MANUAL_INPUT_RIPPLE_ALPHA = 0x33;

    private ScanCardUi() {
    }

    /**
     * {@code lens24_Widget.Button.ScanManualInput} on the scan screen only: M3 outlined
     * with opaque fill; stroke and label use scan API {@code mainColor}
     * ({@link lens24.intent.ScanCardIntent#setMainColor}).
     */
    static void applyScanManualInputButtonStyle(@NonNull MaterialButton button, @ColorInt int mainColor) {
        Context context = button.getContext();
        if (mainColor == 0) {
            mainColor = ContextCompat.getColor(context, R.color.lens24_primary_color);
        }
        mainColor = 0xFF000000 | (mainColor & 0xFFFFFF);
        int base = ContextCompat.getColor(context, R.color.lens24_default_window_background);
        int container = ColorUtils.blendARGB(base, mainColor, MANUAL_INPUT_FILL_BLEND);
        ColorStateList accent = ColorStateList.valueOf(mainColor);
        button.setBackgroundTintList(ColorStateList.valueOf(container));
        button.setStrokeColor(accent);
        button.setTextColor(accent);
        button.setRippleColor(ColorStateList.valueOf(
                ColorUtils.setAlphaComponent(mainColor, MANUAL_INPUT_RIPPLE_ALPHA)));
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
