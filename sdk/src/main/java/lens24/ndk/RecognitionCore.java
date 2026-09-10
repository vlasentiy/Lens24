package lens24.ndk;

import android.content.Context;
import android.graphics.Rect;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.RestrictTo;

import android.util.Log;

import java.io.IOException;

@RestrictTo(RestrictTo.Scope.LIBRARY)
public final class RecognitionCore {

    private static volatile RecognitionCore sInstance;

    private static volatile boolean sDeployed;

    private static volatile RecognitionCoreImpl sImpl = new RecognitionCoreDummy();

    public static RecognitionCore getInstance(Context context) {
        ensureNativeInitialized(context);
        return sInstance;
    }

    private static void ensureNativeInitialized(Context context) {
        if (sInstance == null) {
            synchronized (RecognitionCore.class) {
                if (sInstance == null) {
                    try {
                        RecognitionCoreNdk ndkImpl = RecognitionCoreNdk.getInstance(context.getApplicationContext());
                        sImpl = ndkImpl;
                    } catch (UnsatisfiedLinkError e) {
                        Log.e("RecognitionCore", "initialization failed", e);
                    } finally {
                        sInstance = new RecognitionCore();
                    }
                }
            }
        }
    }

    public static void deploy(Context context, @RecognitionConstants.RecognitionMode int mode)
            throws IOException, UnsatisfiedLinkError {
        ensureNativeInitialized(context);
        synchronized (RecognitionCore.class) {
            if (sDeployed) return;
            if (sImpl instanceof RecognitionCoreNdk) {
                ((RecognitionCoreNdk) sImpl).deploy(mode);
                sDeployed = true;
            }
        }
    }

    public static boolean isInitialized() {
        synchronized (RecognitionCore.class) {
            return sInstance != null && !(sImpl instanceof RecognitionCoreDummy);
        }
    }

    public static boolean isDeployed() {
        synchronized (RecognitionCore.class) {
            return sDeployed;
        }
    }

    public boolean isDeviceSupported() {
        return !(sImpl instanceof RecognitionCoreDummy);
    }

    public void setStatusListener(@Nullable RecognitionStatusListener listener) {
        sImpl.setStatusListener(listener);
    }

    public void setTorchStatus(boolean isTurnedOn) {
        sImpl.setTorchStatus(isTurnedOn);
    }

    public void setTorchListener(@Nullable TorchStatusListener listener) {
        sImpl.setTorchListener(listener);
    }

    public void setRecognitionMode(@RecognitionConstants.RecognitionMode int mode) {
        sImpl.setRecognitionMode(mode);
    }

    public void setDisplayConfiguration(@NonNull DisplayConfiguration configuration) {
        sImpl.setDisplayConfiguration(configuration);
    }

    public Rect getCardFrameRect() {
        return sImpl.getCardFrameRect();
    }

    @RecognitionConstants.DetectedBorderFlags
    public int processFrameYV12(int width, int height, byte[] buffer) {
        return sImpl.processFrameYV12(width, height, buffer);
    }

    public void resetResult() {
        sImpl.resetResult();
    }

    public void setIdle(boolean isIdle) {
        sImpl.setIdle(isIdle);
    }

    public boolean isIdle() {
        return sImpl.isIdle();
    }

    /**
     * Releases native recognition resources held by the SDK singleton.
     * <p>
     * Call when the host app is done using Lens24 for the remainder of the process
     * (for example from {@code Application.onTerminate()}). Do not call on every
     * Activity pause or scan close — the recognition core must survive between scan
     * sessions so a subsequent scan can start without re-deploying models.
     * <p>
     * Prefer {@link lens24.Lens24#release()} as the public entry point.
     */
    public static void shutdown() {
        synchronized (RecognitionCore.class) {
            if (sImpl instanceof RecognitionCoreNdk) {
                RecognitionCoreNdk.shutdown();
            }
            sDeployed = false;
            sInstance = null;
            sImpl = new RecognitionCoreDummy();
        }
    }
}
