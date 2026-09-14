package lens24.camera;

import android.content.Context;
import android.graphics.ImageFormat;
import android.hardware.camera2.CameraCharacteristics;
import android.hardware.camera2.CameraManager;
import android.hardware.camera2.params.StreamConfigurationMap;
import android.text.TextUtils;
import android.util.Size;
import android.view.Display;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.RestrictTo;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

@RestrictTo(RestrictTo.Scope.LIBRARY)
public final class CameraUtils {

    public static final NativeSupportedSize CAMERA_RESOLUTION = NativeSupportedSize.RESOLUTION_1280_X_720;

    private static NativeSupportedSize sBestCameraPreviewSize;

    public static boolean isCameraSupported() throws BlockingOperationException {
        if (sBestCameraPreviewSize != null) {
            return sBestCameraPreviewSize != NativeSupportedSize.RESOLUTION_NO_CAMERA;
        }
        throw new BlockingOperationException();
    }

    public static boolean isCameraSupportedBlocking(Context context) {
        try {
            return isCameraSupported();
        } catch (BlockingOperationException ignore) {
        }

        generateBestCameraPreviewSize(context);

        return sBestCameraPreviewSize != null && sBestCameraPreviewSize != NativeSupportedSize.RESOLUTION_NO_CAMERA;
    }

    @NonNull
    public static NativeSupportedSize findBestCameraSupportedSize(final Iterable<Size> previewSizes) {
        NativeSupportedSize best = NativeSupportedSize.RESOLUTION_NO_CAMERA;

        if (null == previewSizes) {
            return NativeSupportedSize.RESOLUTION_NO_CAMERA;
        }

        for (final Size previewSize : previewSizes) {
            for (final NativeSupportedSize supportedSize : NativeSupportedSize.values()) {
                if (previewSize.getWidth() == supportedSize.size.width
                        && previewSize.getHeight() == supportedSize.size.height) {
                    if (supportedSize.compareTo(best) < 0) {
                        best = supportedSize;
                    }
                    break;
                }
            }
        }

        return best;
    }

    public static void generateBestCameraPreviewSize(Context context) {
        if (sBestCameraPreviewSize != null) {
            return;
        }

        try {
            final CameraManager cameraManager = (CameraManager) context.getApplicationContext()
                    .getSystemService(Context.CAMERA_SERVICE);
            if (cameraManager == null) {
                sBestCameraPreviewSize = NativeSupportedSize.RESOLUTION_NO_CAMERA;
                return;
            }

            for (String cameraId : cameraManager.getCameraIdList()) {
                CameraCharacteristics characteristics = cameraManager.getCameraCharacteristics(cameraId);
                Integer facing = characteristics.get(CameraCharacteristics.LENS_FACING);
                if (facing == null || facing != CameraCharacteristics.LENS_FACING_BACK) {
                    continue;
                }

                StreamConfigurationMap map = characteristics.get(
                        CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP);
                if (map == null) {
                    continue;
                }

                Size[] sizes = map.getOutputSizes(ImageFormat.YUV_420_888);
                if (sizes == null) {
                    sizes = map.getOutputSizes(ImageFormat.YV12);
                }
                if (sizes == null) {
                    sBestCameraPreviewSize = NativeSupportedSize.RESOLUTION_NO_CAMERA;
                } else {
                    sBestCameraPreviewSize = findBestCameraSupportedSize(Arrays.asList(sizes));
                }
                return;
            }
            sBestCameraPreviewSize = NativeSupportedSize.RESOLUTION_NO_CAMERA;
        } catch (Exception ignored) {
            sBestCameraPreviewSize = NativeSupportedSize.RESOLUTION_NO_CAMERA;
        }
    }

    public static String getSupportedSizesDescription(List<Size> sizes) {
        List<String> text = new ArrayList<>(sizes.size());
        for (Size size : sizes) {
            text.add(String.format(Locale.US, "[%dx%d]", size.getWidth(), size.getHeight()));
        }
        return TextUtils.join(", ", text);
    }

    @Nullable
    public static String getBackCameraId(Context context) {
        try {
            final CameraManager cameraManager = (CameraManager) context.getApplicationContext()
                    .getSystemService(Context.CAMERA_SERVICE);
            if (cameraManager == null) {
                return null;
            }
            for (String cameraId : cameraManager.getCameraIdList()) {
                CameraCharacteristics characteristics = cameraManager.getCameraCharacteristics(cameraId);
                Integer facing = characteristics.get(CameraCharacteristics.LENS_FACING);
                if (facing != null && facing == CameraCharacteristics.LENS_FACING_BACK) {
                    return cameraId;
                }
            }
        } catch (Exception ignored) {
        }
        return null;
    }

    public static int getBackCameraSensorOrientation(Context context) {
        try {
            final CameraManager cameraManager = (CameraManager) context.getApplicationContext()
                    .getSystemService(Context.CAMERA_SERVICE);
            if (cameraManager == null) {
                return 0;
            }
            String cameraId = getBackCameraId(context);
            if (cameraId == null) {
                return 0;
            }
            CameraCharacteristics characteristics = cameraManager.getCameraCharacteristics(cameraId);
            Integer orientation = characteristics.get(CameraCharacteristics.SENSOR_ORIENTATION);
            return orientation == null ? 0 : orientation;
        } catch (Exception ignored) {
            return 0;
        }
    }

    public static int getBackCameraDataRotation(Display display, Context context) {
        return getCameraDataRotation(display, getBackCameraSensorOrientation(context), false);
    }

    // http://www.wordsaretoys.com/2013/10/25/roll-that-camera-zombie-rotation-and-coversion-from-yv12-to-yuv420planar/
    private static int getCameraDataRotation(Display display, int cameraOrientation, boolean compensateMirror) {
        int rotation = OrientationHelper.getDisplayRotationDegrees(display);
        return OrientationHelper.getCameraRotationToNatural(rotation, cameraOrientation, compensateMirror);
    }

    @SuppressWarnings("MagicNumber")
    public enum NativeSupportedSize {
        RESOLUTION_1280_X_720(1280, 720),
        RESOLUTION_NO_CAMERA(-1, -1);

        public final lens24.utils.Size size;

        NativeSupportedSize(final int width, final int height) {
            this.size = new lens24.utils.Size(width, height);
        }
    }
}
