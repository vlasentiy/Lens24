package lens24.camera;

import android.content.Context;
import android.graphics.SurfaceTexture;
import android.util.Log;
import android.util.Size;
import android.view.Display;
import android.view.Surface;
import android.view.WindowManager;
import android.os.Looper;

import androidx.annotation.Nullable;
import androidx.camera.core.Camera;
import androidx.camera.core.CameraSelector;
import androidx.camera.core.ImageAnalysis;
import androidx.camera.core.Preview;
import androidx.camera.core.SurfaceRequest;
import androidx.camera.core.resolutionselector.ResolutionSelector;
import androidx.camera.core.resolutionselector.ResolutionStrategy;
import androidx.camera.lifecycle.ProcessCameraProvider;
import androidx.core.content.ContextCompat;
import androidx.lifecycle.Lifecycle;
import androidx.lifecycle.LifecycleOwner;
import androidx.lifecycle.LifecycleRegistry;

import com.google.common.util.concurrent.ListenableFuture;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executor;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicReference;

import lens24.ndk.RecognitionCore;
import lens24.ndk.TorchStatusListener;
import lens24.utils.Constants;

class CameraManager {

    private static final boolean DBG = Constants.DEBUG;
    private static final String TAG = "RenderNCamThreadCamera";

    private static final Size PREVIEW_SIZE = new Size(1280, 720);

    private final Context mAppContext;

    private final RecognitionCore mRecognitionCore;

    private final CameraLifecycle mCameraLifecycle = new CameraLifecycle();

    @Nullable
    private Camera mCamera;

    @Nullable
    private ProcessCameraProvider mCameraProvider;

    @Nullable
    private Preview mPreview;

    @Nullable
    private ImageAnalysis mImageAnalysis;

    private AutoFocusManager mAutoFocusManager;

    private TorchManager mTorchManager;

    private volatile ProcessFrameThread mProcessThread;

    private AutoFocusManager.FocusMoveCallback mFocusCallbacks;

    private ProcessFrameThread.Callbacks mProcessFrameCallbacks;

    private boolean mIsResumed;

    private boolean mIsProcessFramesActive;

    private final TorchStatusListener mTorchStatusListener;

    @Nullable
    private SurfaceTexture mPreviewSurfaceTexture;

    private final Executor mAnalysisExecutor = Executors.newSingleThreadExecutor();

    private final Executor mMainExecutor;

    private boolean mIsBound;

    private int mBoundPreviewWidth;

    private int mBoundPreviewHeight;

    public CameraManager(Context context) {
        this(context, null);
    }

    public CameraManager(Context context, TorchStatusListener torchStatusListener) {
        mAppContext = context.getApplicationContext();
        mRecognitionCore = RecognitionCore.getInstance(mAppContext);
        mIsResumed = true;
        mIsProcessFramesActive = true;
        mTorchStatusListener = torchStatusListener;
        mMainExecutor = ContextCompat.getMainExecutor(mAppContext);
    }

    public synchronized boolean isOpen() {
        return mCamera != null;
    }

    public lens24.utils.Size getCurrentPreviewSize() {
        if (mBoundPreviewWidth > 0 && mBoundPreviewHeight > 0) {
            return new lens24.utils.Size(mBoundPreviewWidth, mBoundPreviewHeight);
        }
        return CameraUtils.CAMERA_RESOLUTION.size;
    }

    public int getSensorOrientation() {
        return CameraUtils.getBackCameraSensorOrientation(mAppContext);
    }

    public int calculateDataRotation() {
        Display display = ((WindowManager) mAppContext.getSystemService(Context.WINDOW_SERVICE)).getDefaultDisplay();
        return CameraUtils.getBackCameraDataRotation(display, mAppContext);
    }

    public CameraCapabilities getCameraCapabilities() {
        boolean flashSupported = mCamera != null && mCamera.getCameraInfo().hasFlashUnit();
        lens24.utils.Size size = getCurrentPreviewSize();
        return new CameraCapabilities(size.width, size.height, flashSupported);
    }

    public synchronized void openCamera() throws Exception {
        if (mCamera != null) {
            releaseCamera();
        }
        openCameraInternal();

        if (mCamera == null) {
            throw new RecognitionUnavailableException(RecognitionUnavailableException.ERROR_CAMERA_NOT_SUPPORTED);
        }

        mAutoFocusManager = new AutoFocusManager(mAppContext, mCamera.getCameraControl(), mFocusCallbacks);
        syncAutofocusManager();
        mTorchManager = new TorchManager(
                mRecognitionCore,
                mCamera.getCameraControl(),
                mCamera.getCameraInfo(),
                mTorchStatusListener);
        syncTorchManager();

        syncProcessThread(true);
    }

    public synchronized void releaseCamera() {
        if (DBG) Log.d(TAG, "releaseCamera()");

        stopProcessThread();

        if (mAutoFocusManager != null) {
            mAutoFocusManager.stop();
            mAutoFocusManager = null;
        }
        if (mTorchManager != null) {
            mTorchManager.destroy();
            mTorchManager = null;
        }

        unbindCamera();
        mPreviewSurfaceTexture = null;
        mCamera = null;
        mPreview = null;
        mImageAnalysis = null;
    }

    public void setAutoFocusCallbacks(AutoFocusManager.FocusMoveCallback callback) {
        mFocusCallbacks = callback;
    }

    public void setProcessFrameCallbacks(ProcessFrameThread.Callbacks callbacks) {
        mProcessFrameCallbacks = callbacks;
    }

    public void toggleFlash() {
        if (DBG) Log.d(TAG, "toggleFlash()");
        if (mTorchManager == null) return;
        mTorchManager.toggleTorch();
    }

    public void requestFocus() {
        if (DBG) Log.d(TAG, "requestFocus()");
        if (mAutoFocusManager != null) mAutoFocusManager.requestFocus();
    }

    public synchronized void pause() {
        if (DBG) Log.d(TAG, "pause()");
        if (!mIsResumed) return;
        mIsResumed = false;
        setLifecycleStateOnMainThread(Lifecycle.State.STARTED);
        syncAutofocusManager();
        syncTorchManager();
        syncProcessThread(false);
    }

    public synchronized void resume() {
        if (DBG) Log.d(TAG, "resume(); is resumed already: " + mIsResumed);
        if (mIsResumed) return;
        mIsResumed = true;
        setLifecycleStateOnMainThread(Lifecycle.State.RESUMED);
        syncAutofocusManager();
        syncTorchManager();
        syncProcessThread(false);
    }

    public synchronized void resumeProcessFrames() {
        if (DBG) Log.d(TAG, "resumeProcessFrames(); frames processed already: " + mIsProcessFramesActive);
        if (mIsProcessFramesActive) return;
        mIsProcessFramesActive = true;
        syncAutofocusManager();
        syncTorchManager();
        syncProcessThread(false);
    }

    public synchronized void pauseProcessFrames() {
        if (!mIsProcessFramesActive) return;
        mIsProcessFramesActive = false;
        syncAutofocusManager();
        syncTorchManager();
        syncProcessThread(false);
    }

    void updateDisplayRotation() {
        final Preview preview = mPreview;
        if (preview == null) {
            return;
        }
        final int rotation = getDisplayRotation();
        try {
            runOnMainThreadAndWait(() -> preview.setTargetRotation(rotation));
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    void startPreview(SurfaceTexture texture) {
        if (DBG) Log.d(TAG, "startPreview() called with: " + "texture = [" + texture + "]");
        if (mCamera == null) {
            if (DBG) Log.e(TAG, "Camera is not opened. Skip startPreview()");
            return;
        }
        mPreviewSurfaceTexture = texture;
        final Preview preview = mPreview;
        if (preview != null) {
            try {
                runOnMainThreadAndWait(() -> preview.setSurfaceProvider(this::providePreviewSurface));
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
    }

    private void providePreviewSurface(SurfaceRequest request) {
        if (mPreviewSurfaceTexture == null) {
            request.willNotProvideSurface();
            return;
        }
        final Size resolution = request.getResolution();
        mBoundPreviewWidth = resolution.getWidth();
        mBoundPreviewHeight = resolution.getHeight();
        mPreviewSurfaceTexture.setDefaultBufferSize(mBoundPreviewWidth, mBoundPreviewHeight);
        if (DBG) {
            Log.d(TAG, "providePreviewSurface: " + mBoundPreviewWidth + "x" + mBoundPreviewHeight);
        }
        Surface surface = new Surface(mPreviewSurfaceTexture);
        request.provideSurface(surface, mMainExecutor, result -> surface.release());
    }

    private int getDisplayRotation() {
        Display display = ((WindowManager) mAppContext.getSystemService(Context.WINDOW_SERVICE)).getDefaultDisplay();
        return display.getRotation();
    }

    private void openCameraInternal() throws Exception {
        CameraUtils.generateBestCameraPreviewSize(mAppContext);
        if (!CameraUtils.isCameraSupportedBlocking(mAppContext)) {
            throw new RecognitionUnavailableException(RecognitionUnavailableException.ERROR_CAMERA_NOT_SUPPORTED);
        }

        try {
            ListenableFuture<ProcessCameraProvider> providerFuture =
                    ProcessCameraProvider.getInstance(mAppContext);
            final ProcessCameraProvider provider = providerFuture.get();

            runOnMainThreadAndWait(() -> {
                mCameraProvider = provider;

                ResolutionSelector resolutionSelector = new ResolutionSelector.Builder()
                        .setResolutionStrategy(new ResolutionStrategy(
                                PREVIEW_SIZE,
                                ResolutionStrategy.FALLBACK_RULE_NONE))
                        .build();

                mPreview = new Preview.Builder()
                        .setResolutionSelector(resolutionSelector)
                        .setTargetRotation(getDisplayRotation())
                        .build();
                mPreview.setSurfaceProvider(this::providePreviewSurface);

                mImageAnalysis = new ImageAnalysis.Builder()
                        .setResolutionSelector(resolutionSelector)
                        .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                        .setOutputImageFormat(ImageAnalysis.OUTPUT_IMAGE_FORMAT_YUV_420_888)
                        .build();

                mCameraLifecycle.registry.setCurrentState(Lifecycle.State.CREATED);
                mCameraLifecycle.registry.setCurrentState(Lifecycle.State.STARTED);
                mCameraLifecycle.registry.setCurrentState(Lifecycle.State.RESUMED);

                mCameraProvider.unbindAll();
                mCamera = mCameraProvider.bindToLifecycle(
                        mCameraLifecycle,
                        CameraSelector.DEFAULT_BACK_CAMERA,
                        mPreview,
                        mImageAnalysis);
                mIsBound = true;
            });
        } catch (Exception e) {
            if (DBG) Log.e(TAG, "openCamera() error: ", e);
            releaseCamera();
            throw e;
        }
    }

    private void runOnMainThreadAndWait(Runnable action) throws InterruptedException {
        if (Looper.myLooper() == Looper.getMainLooper()) {
            action.run();
            return;
        }
        final CountDownLatch latch = new CountDownLatch(1);
        final AtomicReference<Exception> error = new AtomicReference<>();
        mMainExecutor.execute(() -> {
            try {
                action.run();
            } catch (Exception e) {
                error.set(e);
            } finally {
                latch.countDown();
            }
        });
        latch.await();
        if (error.get() != null) {
            if (error.get() instanceof RuntimeException) {
                throw (RuntimeException) error.get();
            }
            throw new RuntimeException(error.get());
        }
    }

    private void setLifecycleStateOnMainThread(Lifecycle.State state) {
        mMainExecutor.execute(() -> mCameraLifecycle.registry.setCurrentState(state));
    }

    private void unbindCamera() {
        if (mCameraProvider == null) {
            mIsBound = false;
            return;
        }

        final ProcessCameraProvider provider = mCameraProvider;
        mCameraProvider = null;
        mIsBound = false;

        Runnable unbind = () -> {
            provider.unbindAll();
            mCameraLifecycle.registry.setCurrentState(Lifecycle.State.DESTROYED);
        };
        if (Looper.myLooper() == Looper.getMainLooper()) {
            unbind.run();
        } else {
            // Must not block the render thread here: ScanManager.onPause() joins the render
            // thread on the main thread while unbind must run on the main looper.
            mMainExecutor.execute(unbind);
        }
    }

    private synchronized boolean isTorchManagerShouldBeActive() {
        return (mCamera != null) && mIsResumed && mIsProcessFramesActive;
    }

    private boolean isAutofocusShouldBeActive() {
        return (mCamera != null) && mIsResumed;
    }

    private synchronized void syncTorchManager() {
        if (mTorchManager != null) {
            if (isTorchManagerShouldBeActive()) {
                mTorchManager.resume();
            } else {
                mTorchManager.pause();
            }
        }
    }

    private synchronized void syncAutofocusManager() {
        if (mAutoFocusManager != null) {
            if (isAutofocusShouldBeActive()) {
                mAutoFocusManager.start();
            } else {
                mAutoFocusManager.stop();
            }
        }
    }

    private synchronized void syncProcessThread(boolean forceRestart) {
        if (mIsResumed && mIsProcessFramesActive && (mCamera != null)) {
            if (forceRestart || (mProcessThread == null)) startProcessThread();
        } else {
            if (mProcessThread != null) stopProcessThread();
        }
    }

    private synchronized void startProcessThread() {
        if (mCamera == null || mImageAnalysis == null) {
            if (DBG) Log.e(TAG, "Camera is not opened. Skip startProcessThread()");
            return;
        }
        stopProcessThread();
        mProcessThread = new ProcessFrameThread(mAppContext, new ProcessFrameThread.Callbacks() {
            @Override
            public void onFrameProcessed(int newBorders) {
                if (mProcessFrameCallbacks != null) mProcessFrameCallbacks.onFrameProcessed(newBorders);

            }

            @Override
            public void onFpsReport(String report) {
                if (mProcessFrameCallbacks != null) mProcessFrameCallbacks.onFpsReport(report);

            }
        });
        mProcessThread.start();

        final ProcessFrameThread thread = mProcessThread;
        mImageAnalysis.setAnalyzer(mAnalysisExecutor, image -> {
            if (!mIsProcessFramesActive || !mIsResumed) {
                image.close();
                return;
            }
            try {
                byte[] yv12 = YuvUtils.imageToYv12(image);
                thread.processFrame(yv12);
            } finally {
                image.close();
            }
        });
    }

    private static final long PROCESS_THREAD_JOIN_TIMEOUT_MS = 2000;

    private synchronized void stopProcessThread() {
        if (DBG) Log.d(TAG, "stopProcessThread()");
        if (mProcessThread == null) return;

        final ProcessFrameThread thread = mProcessThread;
        mProcessThread = null;
        if (mImageAnalysis != null) {
            mImageAnalysis.clearAnalyzer();
        }
        thread.setActive(false);
        try {
            thread.join(PROCESS_THREAD_JOIN_TIMEOUT_MS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            if (DBG) Log.w(TAG, "Interrupted while waiting for ProcessFrameThread to stop", e);
        }
    }

    private static final class CameraLifecycle implements LifecycleOwner {

        final LifecycleRegistry registry = new LifecycleRegistry(this);

        @Override
        public Lifecycle getLifecycle() {
            return registry;
        }
    }
}
