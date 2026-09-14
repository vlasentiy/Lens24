package lens24.camera;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;

import androidx.annotation.Nullable;
import androidx.annotation.RestrictTo;
import androidx.camera.core.CameraControl;
import androidx.camera.core.FocusMeteringAction;
import androidx.camera.core.FocusMeteringResult;
import androidx.camera.core.MeteringPoint;
import androidx.camera.core.SurfaceOrientedMeteringPointFactory;
import androidx.core.content.ContextCompat;

import com.google.common.util.concurrent.ListenableFuture;

import java.util.concurrent.Executor;

import lens24.utils.Constants;

@RestrictTo(RestrictTo.Scope.LIBRARY)
public final class AutoFocusManager {

    private static final boolean DBG = Constants.DEBUG;
    private static final String TAG = "AutoFocusManager";

    private static final int FOCUS_RESET_DELAY_MS = 1000;

    private static final String FOCUS_MODE_CONTINUOUS = "continuous";

    private final CameraControl mCameraControl;

    @Nullable
    private final FocusMoveCallback mCallback;

    private final Handler mHandler;

    private final Executor mExecutor;

    private boolean mStarted;

    private boolean mCameraMoving;

    private final Runnable mResetFocusRunnable;

    public interface FocusMoveCallback {
        void onAutoFocusMoving(boolean start, String focusMode);
        void onAutoFocusComplete(boolean success, String focusMode);
    }

    public AutoFocusManager(Context context, CameraControl cameraControl, @Nullable FocusMoveCallback callback) {
        mCameraControl = cameraControl;
        mCallback = callback;
        mHandler = new Handler(Looper.myLooper());
        mExecutor = ContextCompat.getMainExecutor(context.getApplicationContext());
        mResetFocusRunnable = () -> {
            if (!mStarted) {
                return;
            }
            try {
                mCameraControl.cancelFocusAndMetering();
                restartCounter(FOCUS_RESET_DELAY_MS);
            } catch (RuntimeException ignored) {
            }
        };
    }

    public void start() {
        if (mStarted) {
            return;
        }
        mStarted = true;
        if (DBG) Log.d(TAG, "start(): camera continuous focus");
        restartCounter(FOCUS_RESET_DELAY_MS);
    }

    public void stop() {
        if (!mStarted) {
            return;
        }
        mStarted = false;
        mHandler.removeCallbacks(mResetFocusRunnable);
        try {
            mCameraControl.cancelFocusAndMetering();
        } catch (RuntimeException ignored) {
        }
    }

    public boolean isStarted() {
        return mStarted;
    }

    public void requestFocus() {
        if (!mStarted) {
            return;
        }
        if (!mCameraMoving) {
            triggerFocus();
            restartCounter(FOCUS_RESET_DELAY_MS);
        } else if (DBG) {
            Log.d(TAG, "requestFocus(): ignore since camera is moving");
        }
    }

    private void triggerFocus() {
        MeteringPoint point = new SurfaceOrientedMeteringPointFactory(1f, 1f)
                .createPoint(0.5f, 0.5f);
        FocusMeteringAction action = new FocusMeteringAction.Builder(point, FocusMeteringAction.FLAG_AF)
                .build();
        try {
            mCameraControl.cancelFocusAndMetering();
            if (mCallback != null) {
                mCallback.onAutoFocusMoving(true, FOCUS_MODE_CONTINUOUS);
            }
            mCameraMoving = true;
            ListenableFuture<FocusMeteringResult> future = mCameraControl.startFocusAndMetering(action);
            future.addListener(() -> {
                boolean success = false;
                try {
                    success = future.get().isFocusSuccessful();
                } catch (Exception ignored) {
                }
                mCameraMoving = false;
                if (mCallback != null) {
                    mCallback.onAutoFocusComplete(success, FOCUS_MODE_CONTINUOUS);
                }
            }, mExecutor);
        } catch (RuntimeException e) {
            mCameraMoving = false;
            if (mCallback != null) {
                mCallback.onAutoFocusMoving(false, FOCUS_MODE_CONTINUOUS);
            }
        }
    }

    private void restartCounter(int delay) {
        mHandler.removeCallbacks(mResetFocusRunnable);
        if (delay == 0) {
            mHandler.post(mResetFocusRunnable);
        } else {
            mHandler.postDelayed(mResetFocusRunnable, delay);
        }
    }

}
