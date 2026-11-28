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

    private ScanCardUi() {
    }

    static void applyManualInputButtonStyle(@NonNull MaterialButton button, @ColorInt int mainColor) {
        Context context = button.getContext();
        if (mainColor == 0) {
            mainColor = ContextCompat.getColor(context, R.color.lens24_primary_color);
        }
        int translucentContainer = ColorUtils.setAlphaComponent(mainColor, 0x3D);
        // Opaque tint matching ~24% mainColor over the dark camera preview behind the button.
        int containerColor = ColorUtils.compositeColors(translucentContainer, 0xFF000000);
        button.setBackgroundTintList(ColorStateList.valueOf(containerColor));
        button.setTextColor(mainColor);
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
