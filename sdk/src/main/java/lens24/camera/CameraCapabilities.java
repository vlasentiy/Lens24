package lens24.camera;

import androidx.annotation.RestrictTo;

@RestrictTo(RestrictTo.Scope.LIBRARY)
public final class CameraCapabilities {

    public final int previewWidth;

    public final int previewHeight;

    public final boolean isFlashSupported;

    public CameraCapabilities(int previewWidth, int previewHeight, boolean isFlashSupported) {
        this.previewWidth = previewWidth;
        this.previewHeight = previewHeight;
        this.isFlashSupported = isFlashSupported;
    }
}
