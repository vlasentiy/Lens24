package lens24.ui;

import android.Manifest;
import android.annotation.SuppressLint;
import android.content.Context;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import com.google.android.material.button.MaterialButton;

import java.lang.ref.WeakReference;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import androidx.activity.OnBackPressedCallback;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.RestrictTo;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import lens24.camera.RecognitionAvailabilityChecker;
import lens24.camera.RecognitionCoreUtils;
import lens24.camera.RecognitionUnavailableException;
import lens24.camera.widget.CameraPreviewLayout;
import lens24.intent.ScanCardIntent;
import lens24.ndk.RecognitionCore;
import lens24.ndk.RecognitionModeBuilder;
import lens24.sdk.R;
import lens24.ui.views.ProgressBarIndeterminate;

@RestrictTo(RestrictTo.Scope.LIBRARY)
public final class InitLibraryFragment extends Fragment {

    public static final String TAG = "InitLibraryFragment";

    private static final ExecutorService DEPLOY_EXECUTOR = Executors.newSingleThreadExecutor();

    private InteractionListener mListener;

    private final ActivityResultLauncher<String> mRequestCameraPermissionLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestPermission(), isGranted -> {
                if (!isAdded()) {
                    return;
                }
                if (isGranted) {
                    subscribeToInitCore(requireContext());
                } else if (mListener != null) {
                    mListener.onInitLibraryFailed(new RecognitionUnavailableException(
                            RecognitionUnavailableException.ERROR_NO_CAMERA_PERMISSION));
                }
            });

    private ProgressBarIndeterminate mProgressBar;
    private CameraPreviewLayout mCameraPreviewLayout;
    private ViewGroup mMainContent;
    private MaterialButton bEnterManually;

    private Future<?> mDeployFuture;
    private volatile boolean mDeployCancelled;

    private ScanCardRequest mScanCardRequest;

    public InitLibraryFragment() {
        this.mScanCardRequest = ScanCardRequest.getDefault();
    }

    public InitLibraryFragment(ScanCardRequest scanCardRequest) {
        this.mScanCardRequest = scanCardRequest;
    }

    @Override
    public void onAttach(@NonNull Context context) {
        super.onAttach(context);
        try {
            mListener = (InteractionListener) getActivity();
        } catch (ClassCastException ex) {
            throw new RuntimeException("Parent must implement " + InteractionListener.class.getSimpleName());
        }
    }

    @NonNull
    @Override
    public View onCreateView(LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
        View root = inflater.inflate(R.layout.lens24_fragment_scan_card, container, false);

        mMainContent = root.findViewById(R.id.lens24_main_content);
        mProgressBar = root.findViewById(R.id.lens24_progress_bar);
        mCameraPreviewLayout = root.findViewById(R.id.card_recognition_view);
        bEnterManually = root.findViewById(R.id.lens24_bManual);
        ScanCardUi.applyScanManualInputButtonStyle(bEnterManually, mScanCardRequest.getMainColor());
        mProgressBar.setColor(mScanCardRequest.getMainColor());

        bEnterManually.setOnClickListener(v -> {
            if (mListener != null)
                mListener.onScanCardCanceled(ScanCardIntent.ADD_MANUALLY_PRESSED);
        });
        return root;
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        showLoader(false);
        mMainContent.setVisibility(View.VISIBLE);
        mCameraPreviewLayout.setVisibility(View.VISIBLE);
        mCameraPreviewLayout.getSurfaceView().setVisibility(View.GONE);
        mCameraPreviewLayout.setBackgroundColor(Color.BLACK);
        mCameraPreviewLayout.setMainColor(mScanCardRequest.getMainColor());

        RecognitionAvailabilityChecker.Result checkResult = RecognitionAvailabilityChecker.doCheck(requireContext());
        if (checkResult.isFailedOnCameraPermission()) {
            requestCameraPermissionIfNeeded();
        } else {
            subscribeToInitCore(requireContext());
        }

        Lens24EdgeToEdge.applyScanCardWindowInsets((ViewGroup) view);

        requireActivity().getOnBackPressedDispatcher().addCallback(getViewLifecycleOwner(),
                new OnBackPressedCallback(true) {
                    @Override
                    public void handleOnBackPressed() {
                        mDeployCancelled = true;
                        if (mDeployFuture != null) {
                            mDeployFuture.cancel(true);
                            mDeployFuture = null;
                        }
                        if (mListener != null) {
                            mListener.onScanCardCanceled(ScanCardIntent.BACK_PRESSED);
                        }
                    }
                });
    }

    private void requestCameraPermissionIfNeeded() {
        if (ContextCompat.checkSelfPermission(requireContext(), Manifest.permission.CAMERA)
                == PackageManager.PERMISSION_GRANTED) {
            subscribeToInitCore(requireContext());
            return;
        }
        mRequestCameraPermissionLauncher.launch(Manifest.permission.CAMERA);
    }

    private void showLoader(boolean enable) {
        if (enable) {
            mProgressBar.setVisibility(View.VISIBLE);
        } else {
            mProgressBar.hideSlow();
        }
    }

    private void subscribeToInitCore(Context context) {
        showLoader(true);
        mDeployCancelled = false;
        if (mDeployFuture != null) {
            mDeployFuture.cancel(true);
        }

        final WeakReference<InitLibraryFragment> fragmentRef = new WeakReference<>(this);
        @SuppressLint("StaticFieldLeak")
        final Context appContext = context.getApplicationContext();
        final int recognitionMode = RecognitionModeBuilder.fromScanCardRequest(mScanCardRequest);

        mDeployFuture = DEPLOY_EXECUTOR.submit(() -> {
            Throwable error = null;
            if (!mDeployCancelled) {
                try {
                    RecognitionAvailabilityChecker.Result checkResult = RecognitionAvailabilityChecker.doCheck(appContext);
                    if (checkResult.isFailed()) {
                        throw new RecognitionUnavailableException();
                    }
                    RecognitionCoreUtils.deployRecognitionCoreSync(appContext, recognitionMode);
                    if (!RecognitionCore.getInstance(appContext).isDeviceSupported()) {
                        throw new RecognitionUnavailableException();
                    }
                } catch (RecognitionUnavailableException e) {
                    error = e;
                }
            }

            if (mDeployCancelled) {
                return;
            }

            final Throwable deployError = error;
            new Handler(Looper.getMainLooper()).post(() -> {
                InitLibraryFragment fragment = fragmentRef.get();
                if (fragment == null
                        || fragment.mDeployCancelled
                        || fragment.mProgressBar == null
                        || fragment.mListener == null) {
                    return;
                }

                fragment.showLoader(false);
                if (deployError == null) {
                    fragment.mListener.onInitLibraryComplete();
                } else {
                    fragment.mListener.onInitLibraryFailed(deployError);
                }
            });
        });
    }

    @Override
    public void onStop() {
        super.onStop();
        mDeployCancelled = true;
        if (mDeployFuture != null) {
            mDeployFuture.cancel(true);
            mDeployFuture = null;
        }
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        mProgressBar = null;
    }

    @Override
    public void onDetach() {
        super.onDetach();
        mListener = null;
    }

    public interface InteractionListener {
        void onScanCardCanceled(@ScanCardIntent.CancelReason int actionId);

        void onInitLibraryFailed(Throwable e);

        void onInitLibraryComplete();
    }
}
