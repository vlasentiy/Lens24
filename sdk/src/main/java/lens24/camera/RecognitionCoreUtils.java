package lens24.camera;

import android.content.Context;
import android.util.Log;
import androidx.annotation.RestrictTo;

import java.util.concurrent.atomic.AtomicBoolean;

import lens24.ndk.RecognitionConstants.RecognitionMode;
import lens24.ndk.RecognitionCore;

@RestrictTo(RestrictTo.Scope.LIBRARY)
public final class RecognitionCoreUtils {

    private static final String TAG = "RecognitionCoreUtils";

    private static AtomicBoolean deployRecognitionCoreActive = new AtomicBoolean();

    private RecognitionCoreUtils() {
    }

    public static boolean isRecognitionCoreDeployRequired(Context context) {
        //noinspection RedundantIfStatement
        if (!RecognitionAvailabilityChecker.isDeviceHasCamera(context)
                || RecognitionCore.isDeployed()) {
            return false;
        }
        return true;
    }

    public static void deployRecognitionCoreSync(Context context, @RecognitionMode int mode) {
        if (!isRecognitionCoreDeployRequired(context)) return;

        try {
            RecognitionCore.deploy(context, mode);
        } catch (Throwable e) {
            Log.w(TAG, "deployRecognitionCoreSync failed", e);
        }
    }

    public static void startDeployRecognitionCore(Context context, @RecognitionMode int mode) {
        if (!RecognitionCoreUtils.isRecognitionCoreDeployRequired(context)) return;
        if (deployRecognitionCoreActive.get()) return;
        final Context appContext = context.getApplicationContext();
        new Thread() {
            @Override
            public void run() {
                super.run();
                if (deployRecognitionCoreActive.compareAndSet(false, true)) {
                    try {
                        RecognitionCore.deploy(appContext, mode);
                    } catch (Throwable e) {
                        Log.w(TAG, "startDeployRecognitionCore failed", e);
                    } finally {
                        deployRecognitionCoreActive.set(false);
                    }
                }
            }
        }.start();
    }

    public static boolean isScanCardSupported(Context context) {
        RecognitionAvailabilityChecker.Result checkResult = RecognitionAvailabilityChecker.doCheck(context);

        return checkResult.isPassed()
                || checkResult.isAdditionalCheckRequired()
                || checkResult.isFailedOnCameraPermission();
    }

}
