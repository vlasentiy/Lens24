package lens24.utils;

import android.content.Intent;
import android.os.Bundle;
import android.os.Parcelable;

import androidx.annotation.Nullable;
import androidx.annotation.RestrictTo;
import androidx.core.content.IntentCompat;
import androidx.core.os.BundleCompat;

@RestrictTo(RestrictTo.Scope.LIBRARY)
public final class IntentUtils {

    private IntentUtils() {
    }

    @Nullable
    public static <T extends Parcelable> T getParcelableExtra(Intent intent, String key, Class<T> clazz) {
        return IntentCompat.getParcelableExtra(intent, key, clazz);
    }

    @Nullable
    public static <T extends Parcelable> T getParcelable(Bundle bundle, String key, Class<T> clazz) {
        if (bundle == null) {
            return null;
        }
        return BundleCompat.getParcelable(bundle, key, clazz);
    }
}
