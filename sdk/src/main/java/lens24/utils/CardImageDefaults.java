package lens24.utils;

import androidx.annotation.RestrictTo;

/** Card preview encoding shared with the Lens24 Flutter plugin and iOS bridge. */
@RestrictTo(RestrictTo.Scope.LIBRARY)
public final class CardImageDefaults {

    /** JPEG quality (0–100). Matches iOS {@code CardImageEncoder.jpegCompressionQuality} (0.85). */
    public static final int JPEG_QUALITY_PERCENT = 85;

    private CardImageDefaults() {
    }
}
