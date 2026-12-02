package lens24.camera;

import android.graphics.Rect;

import java.nio.ByteBuffer;

import androidx.annotation.RestrictTo;
import androidx.camera.core.ImageProxy;

@RestrictTo(RestrictTo.Scope.LIBRARY)
final class YuvUtils {

    private YuvUtils() {}

    /**
     * Converts an {@link ImageProxy} in {@link android.graphics.ImageFormat#YUV_420_888} layout to YV12.
     */
    static byte[] imageToYv12(ImageProxy image) {
        final Rect crop = image.getCropRect();
        final int width = crop.width();
        final int height = crop.height();
        final int ySize = width * height;
        final int uvSize = width * height / 4;
        final byte[] out = new byte[ySize + uvSize * 2];

        final ImageProxy.PlaneProxy yPlane = image.getPlanes()[0];
        final ImageProxy.PlaneProxy uPlane = image.getPlanes()[1];
        final ImageProxy.PlaneProxy vPlane = image.getPlanes()[2];

        copyPlane(yPlane, width, height, crop.left, crop.top, out, 0);
        copyPlane(vPlane, width / 2, height / 2, crop.left / 2, crop.top / 2, out, ySize);
        copyPlane(uPlane, width / 2, height / 2, crop.left / 2, crop.top / 2, out, ySize + uvSize);

        return out;
    }

    private static void copyPlane(ImageProxy.PlaneProxy plane, int width, int height,
                                  int cropLeft, int cropTop, byte[] out, int offset) {
        final ByteBuffer buffer = plane.getBuffer().duplicate();
        final int rowStride = plane.getRowStride();
        final int pixelStride = plane.getPixelStride();

        if (pixelStride == 1 && rowStride == width && cropLeft == 0 && cropTop == 0) {
            final int length = width * height;
            if (buffer.capacity() >= length) {
                buffer.position(0);
                buffer.get(out, offset, length);
                return;
            }
        }

        int outputOffset = offset;
        for (int row = 0; row < height; row++) {
            for (int col = 0; col < width; col++) {
                final int index = (row + cropTop) * rowStride + (col + cropLeft) * pixelStride;
                out[outputOffset++] = buffer.get(index);
            }
        }
    }
}
