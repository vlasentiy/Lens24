package lens24.ndk;

import android.content.Context;
import android.graphics.Rect;
import android.hardware.display.DisplayManager;
import android.os.Build;
import android.util.DisplayMetrics;
import android.util.Log;
import android.view.Display;
import android.view.Surface;
import android.view.WindowManager;
import android.view.WindowMetrics;

import androidx.annotation.Nullable;
import androidx.annotation.RestrictTo;

import lens24.sdk.BuildConfig;

@RestrictTo(RestrictTo.Scope.LIBRARY)
public final class DisplayHelper {

    private static final boolean DBG = BuildConfig.DEBUG;
    private static final String TAG = "DisplayHelper";

    private DisplayHelper() {}

    /**
     * Returns the rotation of the screen with the rotation of the camera from its "natural" orientation.
     * @param displayRotation {@link Display#getRotation()} in degrees
     * @param cameraOrientation sensor orientation in degrees
     */
    public static int getCameraRotationToNatural(int displayRotation, int cameraOrientation, boolean compensateMirror) {
        if (DBG) Log.d(TAG, "getCameraRotationToNatural() called with: " +  "displayRotation = [" + displayRotation + "], cameraOrientation = [" + cameraOrientation + "], compensateMirror = [" + compensateMirror + "]");
        int result;
        if (compensateMirror) {
            result = (cameraOrientation + displayRotation) % 360;
            result = (360 - result) % 360;	// compensate the mirror
        } else {
            result = (cameraOrientation - displayRotation + 360) % 360;
        }
        return result;
    }

    public static int getDisplayRotationDegrees(int surfaceRotationVal) {
        switch (surfaceRotationVal) {
            case Surface.ROTATION_0: return 0;
            case Surface.ROTATION_90: return 90;
            case Surface.ROTATION_180: return 180;
            case Surface.ROTATION_270: return 270;
            default: throw new IllegalArgumentException();
        }
    }

    /**
     * Resolves the display for {@code context}. Application and other non-visual contexts
     * fall back to {@link Display#DEFAULT_DISPLAY} via {@link DisplayManager}.
     */
    public static Display getDisplay(Context context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            Display display = getDisplayFromVisualContext(context);
            if (display != null) {
                return display;
            }
        }
        return getDefaultDisplayFallback(context);
    }

    public static int getDisplayRotationDegrees(Context context) {
        return getDisplayRotationDegrees(getDisplay(context).getRotation());
    }

    public static boolean naturalOrientationIsLandscape(Context context) {
        Display display = getDisplay(context);
        int rotation = display.getRotation();

        DisplayMetrics dm = new DisplayMetrics();
        if (!fillWindowMetrics(context, dm)) {
            readDisplaySize(display, dm);
        }

        switch (rotation) {
            case Surface.ROTATION_0:
            case Surface.ROTATION_180:
                return dm.widthPixels > dm.heightPixels;
            case Surface.ROTATION_270:
            case Surface.ROTATION_90:
            default:
                return dm.heightPixels > dm.widthPixels;
        }
    }

    @Nullable
    private static Display getDisplayFromVisualContext(Context context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) {
            return null;
        }
        try {
            return context.getDisplay();
        } catch (UnsupportedOperationException ignored) {
            return null;
        }
    }

    private static Display getDefaultDisplayFallback(Context context) {
        Context appContext = context.getApplicationContext();
        DisplayManager displayManager = (DisplayManager) appContext.getSystemService(Context.DISPLAY_SERVICE);
        if (displayManager != null) {
            Display display = displayManager.getDisplay(Display.DEFAULT_DISPLAY);
            if (display != null) {
                return display;
            }
        }
        WindowManager wm = (WindowManager) appContext.getSystemService(Context.WINDOW_SERVICE);
        if (wm == null) {
            throw new IllegalStateException("No display available");
        }
        return getDisplayFromWindowManager(wm);
    }

    private static void readDisplaySize(Display display, DisplayMetrics dm) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            Display.Mode mode = display.getMode();
            dm.widthPixels = mode.getPhysicalWidth();
            dm.heightPixels = mode.getPhysicalHeight();
            return;
        }
        readDisplaySizeLegacy(display, dm);
    }

    @SuppressWarnings("deprecation")
    private static void readDisplaySizeLegacy(Display display, DisplayMetrics dm) {
        display.getMetrics(dm);
    }

    @SuppressWarnings("deprecation")
    private static Display getDisplayFromWindowManager(WindowManager wm) {
        return wm.getDefaultDisplay();
    }

    /**
     * @return true if metrics were filled from the current window (API 30+ visual context only)
     */
    private static boolean fillWindowMetrics(Context context, DisplayMetrics dm) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) {
            return false;
        }
        if (getDisplayFromVisualContext(context) == null) {
            return false;
        }
        try {
            WindowManager wm = (WindowManager) context.getSystemService(Context.WINDOW_SERVICE);
            if (wm == null) {
                return false;
            }
            WindowMetrics windowMetrics = wm.getCurrentWindowMetrics();
            Rect bounds = windowMetrics.getBounds();
            dm.widthPixels = bounds.width();
            dm.heightPixels = bounds.height();
            return true;
        } catch (RuntimeException e) {
            return false;
        }
    }


}
