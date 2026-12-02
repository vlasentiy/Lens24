package lens24.camera;

import android.content.Context;
import android.util.Log;

import java.util.Locale;

import lens24.ndk.RecognitionCore;
import lens24.utils.Constants;

class ProcessFrameThread extends Thread {

    private static final boolean DBG = Constants.DEBUG;
    private static final String TAG = "ProcessFrameThread";

    private final RecognitionCore mRecognitionCore;

    private final Callbacks mCallbacks;

    private final FpsCounter mFpsCounter;

    private final FpsCounter mDropFpsCounter;

    private final Object mLock = new Object();

    private boolean mActive = true;

    private volatile byte[] mPendingFrameData;

    private int mFpsNo;

    int mPredBorders = 0;

    public interface Callbacks {
        void onFrameProcessed(int newBorders);
        void onFpsReport(String report);
    }

    void setActive(boolean active) {
        synchronized (mLock) {
            if (active != mActive) {
                mActive = active;
                if (!mActive) {
                    mLock.notifyAll();
                } else {
                    if (mPendingFrameData != null) mLock.notifyAll();
                }
            }
        }
    }

    public void processFrame(byte[] data) {
        if (data == null) {
            throw new IllegalStateException();
        }
        synchronized (mLock) {
            if (mPendingFrameData != null) {
                mPendingFrameData = null;
                if (DBG) tickDropFps();
            }

            mPendingFrameData = data;

            mLock.notifyAll();
        }
    }

    public ProcessFrameThread(Context appContext, Callbacks callbacks) {
        super("ProcessFrameThread");
        mRecognitionCore = RecognitionCore.getInstance(appContext);
        mCallbacks = callbacks;
        if (DBG) {
            mFpsCounter = new FpsCounter();
            mDropFpsCounter = new FpsCounter();
        } else {
            mFpsCounter = null;
            mDropFpsCounter = null;
        }
    }

    @Override
    public void run() {
        byte[] data;

        if (DBG) Log.d(TAG, "Thread started. TID: " + Thread.currentThread().threadId());

        WHILE_TRUE: while (true) {
            synchronized (mLock) {
                if (mPendingFrameData == null) {
                    try {
                        mLock.wait();
                    } catch (InterruptedException e) {
                        if (DBG) Log.d(TAG, "Frame processing loop terminated.", e);
                        break;
                    }
                }

                if (!mActive) {
                    mPendingFrameData = null;
                    break;
                }

                data = mPendingFrameData;
                mPendingFrameData = null;
            }

            if (DBG) tickFps(data);

            if (data == null) {
                if (DBG) Log.e(TAG, "data is null");
                throw new NullPointerException();
            }

            int borders = mRecognitionCore.processFrameYV12(1280, 720, data);
            if (borders != mPredBorders) {
                mPredBorders = borders;
            }

            if (!mActive) {
                break;
            }

            mCallbacks.onFrameProcessed(borders);
        }

        if (DBG) Log.d(TAG, "Thread finished. TID: " + Thread.currentThread().threadId());
    }

    private void tickFps(byte data[]) {
        mFpsCounter.tickFPS();
        mDropFpsCounter.update();
        nextFps();
        if (mFpsNo == 1) {
            if (DBG) Log.d(TAG, "onPreviewFrame() called with: " + "data.length: " + data.length
                    + "; thread: " + Thread.currentThread() + "; ");
        }
    }

    private void tickDropFps() {
        mDropFpsCounter.tickFPS();
        nextFps();
    }

    private void nextFps() {
        mFpsNo += 1;
        if (mFpsNo == 1) {
            mFpsCounter.setUpdateFPSFrames(50);
            mDropFpsCounter.setUpdateFPSFrames(50);
        } else {
            if (DBG && (mFpsNo % 20 == 0)) {
                mCallbacks.onFpsReport(String.format(Locale.US, "%s dropped: %.1f fps", mFpsCounter.toString(),
                        mDropFpsCounter.getLastFPS()));
            }
        }
    }
}
