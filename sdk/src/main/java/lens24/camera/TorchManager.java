package lens24.camera;

import android.util.Log;

import androidx.annotation.RestrictTo;
import androidx.camera.core.CameraControl;
import androidx.camera.core.CameraInfo;
import androidx.camera.core.TorchState;

import lens24.ndk.RecognitionCore;
import lens24.ndk.TorchStatusListener;
import lens24.utils.Constants;

@RestrictTo(RestrictTo.Scope.LIBRARY)
public final class TorchManager {

    private static final boolean DBG = Constants.DEBUG;
    private static final String TAG = "TorchManager";

    private final CameraControl mCameraControl;

    private final CameraInfo mCameraInfo;

    private boolean mPaused;

    private boolean mTorchTurnedOn;

    private final RecognitionCore mRecognitionCore;

    private final TorchStatusListener mTorchStatusListener;

    public TorchManager(RecognitionCore recognitionCore,
                        CameraControl cameraControl,
                        CameraInfo cameraInfo,
                        TorchStatusListener torchStatusListener) {
        mCameraControl = cameraControl;
        mCameraInfo = cameraInfo;
        mRecognitionCore = recognitionCore;
        mTorchStatusListener = torchStatusListener;
    }

    public void pause() {
        if (DBG) Log.d(TAG, "pause()");
        setTorchEnabled(false);
        mPaused = true;
        mRecognitionCore.setTorchListener(null);
    }

    public void resume() {
        if (DBG) Log.d(TAG, "resume()");
        mPaused = false;
        mRecognitionCore.setTorchListener(mRecognitionCoreTorchStatusListener);
        mRecognitionCore.setTorchStatus(mTorchTurnedOn);
    }

    public void destroy() {
        mRecognitionCore.setTorchListener(null);
    }

    private boolean isTorchTurnedOn() {
        Integer torchState = mCameraInfo.getTorchState().getValue();
        return torchState != null && torchState == TorchState.ON;
    }

    public void toggleTorch() {
        if (mPaused) return;
        boolean newStatus = !isTorchTurnedOn();
        if (DBG) Log.d(TAG, "toggleTorch() called with newStatus: " + newStatus);
        mRecognitionCore.setTorchStatus(newStatus);
        setTorchEnabled(newStatus);
    }

    private void setTorchEnabled(boolean enabled) {
        if (!mCameraInfo.hasFlashUnit()) {
            return;
        }
        try {
            mCameraControl.enableTorch(enabled);
        } catch (RuntimeException ignored) {
        }
    }

    private final TorchStatusListener mRecognitionCoreTorchStatusListener = new TorchStatusListener() {

        @Override
        public void onTorchStatusChanged(boolean turnTorchOn) {
            if (DBG) {
                Log.d(TAG, "onTorchStatusChanged() called with: " + "turnTorchOn = [" + turnTorchOn + "]");
            }
            if (turnTorchOn) {
                mTorchTurnedOn = true;
                if (!mPaused) setTorchEnabled(true);
            } else {
                mTorchTurnedOn = false;
                setTorchEnabled(false);
            }
            if (mTorchStatusListener != null) {
                mTorchStatusListener.onTorchStatusChanged(turnTorchOn);
            }
        }
    };
}
