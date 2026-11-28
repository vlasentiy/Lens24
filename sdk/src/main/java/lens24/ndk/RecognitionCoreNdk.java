package lens24.ndk;

import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Rect;
import android.os.Handler;
import android.os.Looper;
import android.os.Message;
import android.util.Log;
import androidx.annotation.Keep;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.WorkerThread;
import lens24.ndk.RecognitionConstants.DetectedBorderFlags;
import lens24.ndk.RecognitionConstants.RecognitionMode;

import java.io.IOException;

final class RecognitionCoreNdk implements RecognitionCoreImpl {

    private static final int MESSAGE_RESULT_RECEIVED = 1;

    private static final int MESSAGE_CARD_IMAGE_RECEIVED = 2;

    @SuppressLint("StaticFieldLeak")
    private static volatile RecognitionCoreNdk sInstance;

    private static volatile boolean sNativeDestroyed;

    /** Serializes native frame processing and {@link #shutdown()}. */
    private static final Object NATIVE_LOCK = new Object();

    public static RecognitionCoreNdk getInstance(Context context) {
        if (sInstance == null) {
            synchronized (RecognitionCoreNdk.class) {
                if (sInstance == null) {
                    sNativeDestroyed = false;
                    sInstance = new RecognitionCoreNdk(context.getApplicationContext());
                }
            }
        }
        return sInstance;
    }

    /**
     * Tears down the native recognition core. Must not be called on every scan pause —
     * the singleton must survive between scan sessions in the same process.
     * Use {@link lens24.Lens24#release()} from host apps when Lens24 is no longer needed.
     */
    static void shutdown() {
        synchronized (NATIVE_LOCK) {
            if (sNativeDestroyed) return;
            sNativeDestroyed = true;
            nativeDestroy();
            sInstance = null;
        }
    }

    static {
        System.loadLibrary("data");
    }

    private final Context mAppContext;

    private final Handler mMainThreadHandler;

    private final Rect mCardFrameRect = new Rect(30, 432, 30+660, 432 + 416);

    private DisplayConfiguration mDisplayConfiguration = new DisplayConfigurationImpl();

    @Nullable
    private volatile RecognitionStatusListener mStatusListener;

    @Nullable
    private TorchStatusListenerHandler mTorchStatusListener;

    private RecognitionCoreNdk(Context appContext) {
        nativeInit();
        mAppContext = appContext.getApplicationContext();

        mMainThreadHandler = new Handler(Looper.getMainLooper(), msg -> {
            switch (msg.what) {
                case MESSAGE_RESULT_RECEIVED:
                    if (mStatusListener != null) {
                        RecognitionResult result = (RecognitionResult) msg.obj;
                        mStatusListener.onRecognitionComplete(result);
                    }
                    return true;
                case MESSAGE_CARD_IMAGE_RECEIVED:
                    if (mStatusListener != null) {
                        Bitmap bitmap = (Bitmap) msg.obj;
                        mStatusListener.onCardImageReceived(bitmap);
                    }
                    return true;
            }
            return false;
        });
    }

    private static class TorchStatusListenerHandler extends Handler {

        private static final int MESSAGE_TORCH_STATUS_CHANGED = 3;

        private final TorchStatusListener mListener;

        public TorchStatusListenerHandler(Looper looper, TorchStatusListener listener) {
            super(looper);
            mListener = listener;
        }

        public TorchStatusListenerHandler(TorchStatusListener listener) {
            super(Looper.getMainLooper());
            mListener = listener;
        }

        public void sendStatusChanged(boolean turnTorchOn) {
            removeMessages(MESSAGE_TORCH_STATUS_CHANGED);
            sendMessage(Message.obtain(this, MESSAGE_TORCH_STATUS_CHANGED, turnTorchOn ? 1 : 0, 0));
        }

        public void stop() {
            removeMessages(MESSAGE_TORCH_STATUS_CHANGED);
        }

        @Override
        public void handleMessage(Message msg) {
            if (msg.what == MESSAGE_TORCH_STATUS_CHANGED) {
                mListener.onTorchStatusChanged(msg.arg1 != 0);
            }
            super.handleMessage(msg);
        }
    }

    public void deploy(@RecognitionMode int mode) throws IOException {
        nativeSetRecognitionMode(mode);

        NeuroDataHelper dataHelper = new NeuroDataHelper(mAppContext);
        dataHelper.unpackAssets();
        nativeSetDataPath(dataHelper.getDataBasePath().getAbsolutePath(), mode);
        nativeDeploy();
    }

    public void setStatusListener(@Nullable RecognitionStatusListener listener) {
        this.mStatusListener = listener;
    }

    public void setTorchStatus(boolean isTurnedOn) {
        nativeSetTorchStatus(isTurnedOn);
    }

    public void setTorchListener(@Nullable TorchStatusListener listener) {
        synchronized (this) {
            if (mTorchStatusListener != null && mTorchStatusListener.mListener == listener) {
                return;
            }
            if (mTorchStatusListener != null) {
                mTorchStatusListener.stop();
                mTorchStatusListener = null;
            }
            if (listener != null) {
                mTorchStatusListener = new TorchStatusListenerHandler(Looper.getMainLooper(), listener);
            }
        }
    }

    public synchronized void setRecognitionMode(@RecognitionMode int mode) {
        nativeSetRecognitionMode(mode);
    }

    public synchronized void setDisplayConfiguration(@NonNull DisplayConfiguration configuration) {
        this.mDisplayConfiguration = configuration;
        nativeSetOrientation(mDisplayConfiguration.getNativeDisplayRotation());
        nativeCalcWorkingArea(1280, 720, 32, mCardFrameRect);
    }

    public Rect getCardFrameRect() {
        return new Rect(mCardFrameRect);
    }

    @DetectedBorderFlags
    public int processFrameYV12(int width, int height, byte[] buffer) {
        synchronized (NATIVE_LOCK) {
            if (sNativeDestroyed) return 0;
            int orientation = mDisplayConfiguration.getPreprocessFrameRotation(width, height);
            if (orientation == -1) return 0;

            return nativeProcessFrameYV12(width, height, orientation, buffer);
        }
    }

    public void resetResult() {
        nativeResetResult();
    }

    public void setIdle(boolean isIdle) {
        nativeSetIdle(isIdle);
    }

    public boolean isIdle() {
        return nativeIsIdle();
    }

    // Called from native thread.
    @Keep
    @WorkerThread
    private static void onRecognitionResultReceived(
            boolean isFirst,
            boolean isFinal,
            String number, String date, String name, String nameRaw,
                                                    Bitmap cardImage,
                                                    int numberRectX, int numberRectY, int numberRectWidth, int numberRectHeight
    ) {
        final Rect numberRect;

        if (sInstance == null) return;

        if (numberRectWidth != 0 && numberRectHeight != 0) {
            numberRect = new Rect(numberRectX, numberRectY, numberRectX + numberRectWidth, numberRectY + numberRectHeight);
        } else {
            numberRect = null;
        }

        RecognitionResult result = new RecognitionResult.Builder()
                .setIsFirst(isFirst)
                .setIsFinal(isFinal)
                .setNumber(number)
                .setName(name)
                .setDate(date)
                .setNameRaw(nameRaw)
                .setNumberImageRect(numberRect)
                .setCardImage(cardImage)
                .build();

        Message msg = Message.obtain(sInstance.mMainThreadHandler, MESSAGE_RESULT_RECEIVED, result);
        msg.sendToTarget();
    }

    // Called from native thread.
    @Keep
    @WorkerThread
    private static void onCardImageReceived(Bitmap cardImage) {
        if (sInstance == null) return;
        Message msg = Message.obtain(sInstance.mMainThreadHandler, MESSAGE_CARD_IMAGE_RECEIVED, cardImage);
        msg.sendToTarget();
    }

    @Keep
    @WorkerThread
    // Called from native thread.
    private static void onTorchStatusChanged(boolean status) {
        /// of turn torch on
        synchronized (RecognitionCoreNdk.class) {
            if (sInstance == null) return;
            synchronized (RecognitionCoreNdk.sInstance) {
                if (sInstance.mTorchStatusListener != null) {
                    sInstance.mTorchStatusListener.sendStatusChanged(status);
                }
            }
        }
    }

    static native void nativeInit();

    static native void nativeDestroy();

    native void nativeSetDataPath(String path, @RecognitionMode int recognitionMode);

    native void nativeDeploy();

    native void nativeSetRecognitionMode(@RecognitionMode int recognitionMode);

    native void nativeSetIdle(boolean idle);

    native void nativeSetTorchStatus(boolean isTurnedOn);

    native boolean nativeIsIdle();

    native void nativeCalcWorkingArea(int frameWidth, int frameHeight, int captureAreaWidth, Rect dstRect);

    native void nativeSetOrientation(int workAreaOrientation);

    native void nativeResetResult();

    @DetectedBorderFlags
    native int nativeProcessFrameYV12(int width, int height, int rotation, byte buffer[]);
}
