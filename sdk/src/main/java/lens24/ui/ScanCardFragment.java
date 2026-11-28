package lens24.ui;

import android.content.Context;
import android.graphics.Bitmap;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.text.TextUtils;
import android.transition.Fade;
import android.transition.Transition;
import android.transition.TransitionManager;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.Menu;
import android.view.MenuInflater;
import android.view.MenuItem;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.view.animation.Animation;
import android.widget.TextView;

import java.io.ByteArrayOutputStream;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.RestrictTo;
import androidx.activity.OnBackPressedCallback;
import androidx.appcompat.app.ActionBar;
import androidx.appcompat.app.AppCompatActivity;
import com.google.android.material.appbar.AppBarLayout;
import com.google.android.material.appbar.MaterialToolbar;
import androidx.core.content.ContextCompat;
import com.google.android.material.button.MaterialButton;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.fragment.app.Fragment;
import lens24.camera.CameraCapabilities;
import lens24.camera.ScanManager;
import lens24.camera.widget.CameraPreviewLayout;
import lens24.intent.Card;
import lens24.intent.ScanCardIntent;
import lens24.ndk.RecognitionModeBuilder;
import lens24.ndk.RecognitionResult;
import lens24.sdk.R;
import lens24.utils.CardImageDefaults;
import lens24.utils.CardUtils;
import lens24.utils.Constants;
import lens24.utils.IntentUtils;


@RestrictTo(RestrictTo.Scope.LIBRARY)
public class ScanCardFragment extends Fragment {
    @SuppressWarnings("unused")
    public static final String TAG = "ScanCardFragment";

    private CameraPreviewLayout mCameraPreviewLayout;

    private MaterialButton bManual;

    private ViewGroup mMainContent;

    @Nullable
    private Menu toolbarMenu;

    boolean isFlashSupported = false;

    @Nullable
    private ScanManager mScanManager;

    private InteractionListener mListener;

    private ScanCardRequest mRequest;

    @Override
    public void onAttach(@NonNull Context context) {
        super.onAttach(context);
        try {
            mListener = (InteractionListener) getActivity();
        } catch (ClassCastException ex) {
            throw new RuntimeException("Parent must implement " + InteractionListener.class.getSimpleName());
        }
    }

    @Override
    public void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        mRequest = null;
        mRequest = IntentUtils.getParcelable(getArguments(), ScanCardIntent.KEY_SCAN_CARD_REQUEST, ScanCardRequest.class);
        if (mRequest == null) mRequest = ScanCardRequest.getDefault();
    }

    @Override
    public Animation onCreateAnimation(int transit, boolean enter, int nextAnim) {
        if (Constants.DEBUG)
            Log.d(TAG, "onCreateAnimation() called with: " + "transit = [" + transit + "], enter = [" + enter + "], nextAnim = [" + nextAnim + "]");
        // SurfaceView is hard to animate
        Animation a = new Animation() {
        };
        a.setDuration(0);
        return a;
    }

    @Nullable
    @Override
    public View onCreateView(LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        View root = inflater.inflate(R.layout.lens24_fragment_scan_card, container, false);

        mCameraPreviewLayout = root.findViewById(R.id.card_recognition_view);
        mMainContent = root.findViewById(R.id.lens24_main_content);

        int mainColor = mRequest.getMainColor();
        if (mainColor == 0) {
            mainColor = ContextCompat.getColor(requireContext(), R.color.lens24_primary_color);
        }
        mCameraPreviewLayout.setMainColor(mainColor);

        initView(root);
        showMainContent();
        applyEvaluationWatermark(root);

        return root;
    }


    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        AppBarLayout appBarLayout = view.findViewById(R.id.lens24_app_bar);
        ViewCompat.setOnApplyWindowInsetsListener(appBarLayout, (v, windowInsets) -> {
            Insets statusBars = windowInsets.getInsets(WindowInsetsCompat.Type.statusBars());
            v.setPadding(v.getPaddingLeft(), statusBars.top, v.getPaddingRight(), v.getPaddingBottom());
            return windowInsets;
        });

        ViewCompat.setOnApplyWindowInsetsListener(view, (v, windowInsets) -> {
            Insets insets = windowInsets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(insets.left, 0, insets.right, insets.bottom);
            return windowInsets;
        });
        ViewCompat.requestApplyInsets(view);

        requireActivity().getOnBackPressedDispatcher().addCallback(getViewLifecycleOwner(),
                new OnBackPressedCallback(true) {
                    @Override
                    public void handleOnBackPressed() {
                        if (mListener != null) {
                            mListener.onScanCardCanceled(ScanCardIntent.BACK_PRESSED);
                        }
                        requireActivity().finish();
                    }
                });

        int recognitionMode = RecognitionModeBuilder.fromScanCardRequest(mRequest);
        mScanManager = new ScanManager(recognitionMode, getActivity(), mCameraPreviewLayout, new ScanManager.Callbacks() {

            private byte[] mLastCardImage = null;

            /** When grab-card is on, wait for the image (iOS Lens24 sync result mode). */
            @Nullable
            private Card mPendingCardAwaitingImage = null;

            @Override
            public void onCameraOpened(CameraCapabilities cameraCapabilities) {
                isFlashSupported = cameraCapabilities.isFlashSupported;
                if (getView() == null) return;
                mCameraPreviewLayout.setBackground(null);
                setHasOptionsMenu(isFlashSupported);
            }

            @Override
            public void onOpenCameraError(Exception exception) {
                hideMainContent();
                finishWithError(exception);
            }

            @Override
            public void onRecognitionComplete(RecognitionResult result) {
                if (result.isFirst()) {
                    if (mScanManager != null) mScanManager.freezeCameraPreview();
                    if (mRequest.isVibrationEnabled()) vibrate();
                }
                if (result.isFinal()) {
                    String date = CardUtils.formatExpiryDate(result.getDate());

                    Card card = new Card(result.getNumber(), result.getName(), date);
                    byte[] cardImage = mLastCardImage;
                    if (cardImage == null && result.getCardImage() != null) {
                        cardImage = compressCardImage(result.getCardImage());
                    }
                    if (mRequest.isGrabCardImageEnabled() && cardImage == null) {
                        mPendingCardAwaitingImage = card;
                        return;
                    }
                    mLastCardImage = null;
                    mPendingCardAwaitingImage = null;
                    finishWithResult(card, cardImage);
                }
            }

            @Override
            public void onCardImageReceived(Bitmap cardImage) {
                byte[] jpeg = compressCardImage(cardImage);
                if (mPendingCardAwaitingImage != null) {
                    Card pending = mPendingCardAwaitingImage;
                    mPendingCardAwaitingImage = null;
                    mLastCardImage = null;
                    finishWithResult(pending, jpeg);
                } else {
                    mLastCardImage = jpeg;
                }
            }

            @Override
            public void onFpsReport(String report) {
            }

            @Override
            public void onAutoFocusMoving(boolean start, String cameraFocusMode) {
            }

            @Override
            public void onAutoFocusComplete(boolean success, String cameraFocusMode) {
            }

            @Override
            public void onTorchStatusChanged(boolean turnTorchOn) {
                MenuItem menuItem = toolbarMenu != null ? toolbarMenu.findItem(R.id.flash) : null;
                if (menuItem != null) {
                    new Handler(Looper.getMainLooper()).post(() -> updateFlashMenuItem(menuItem, turnTorchOn));
                }
            }

            @Nullable
            private byte[] compressCardImage(Bitmap img) {
                byte[] result;
                ByteArrayOutputStream stream = new ByteArrayOutputStream();
                if (img.compress(
                        Bitmap.CompressFormat.JPEG,
                        CardImageDefaults.JPEG_QUALITY_PERCENT,
                        stream)) {
                    result = stream.toByteArray();
                } else {
                    result = null;
                }
                return result;
            }
        });
    }

    @Override
    public void onStart() {
        super.onStart();
    }

    @Override
    public void onStop() {
        super.onStop();
    }

    @Override
    public void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
    }

    @Override
    public void onDetach() {
        super.onDetach();
    }

    @Override
    public void onResume() {
        super.onResume();
        if (mScanManager != null) mScanManager.onResume();
    }

    @Override
    public void onPause() {
        super.onPause();
        if (mScanManager != null) mScanManager.onPause();
    }

    private void initView(View view) {
        bManual = view.findViewById(R.id.lens24_bManual);
        bManual.setOnClickListener(v -> {
            if (v.isEnabled()) {
                v.setEnabled(false);
                if (mListener != null) {
                    hide(bManual);
                    mListener.onScanCardCanceled(ScanCardIntent.ADD_MANUALLY_PRESSED);
                }
            }
        });
        ScanCardUi.applyManualInputButtonStyle(bManual, mRequest.getMainColor());
        bManual.setVisibility(mRequest.getManualInputButtonLabel() == null ? View.GONE : View.VISIBLE);
        bManual.setText(mRequest.getManualInputButtonLabel());
        bManual.setEnabled(true);
        TextView mHint = view.findViewById(R.id.tvHint);
        mHint.setText(mRequest.getHint());
        mHint.setVisibility(mRequest.getHint() != null ? View.VISIBLE : View.GONE);
        TextView mBottomHint = view.findViewById(R.id.tvBottomHint);
        mBottomHint.setText(mRequest.getBottomHint());
        mBottomHint.setVisibility(mRequest.getBottomHint() != null ? View.VISIBLE : View.GONE);

        initToolbar(view);
    }

    private void initToolbar(View view) {
        MaterialToolbar mToolbar = view.findViewById(R.id.lens24_toolbar);
        CharSequence title = mRequest.getTitle() == null ? "" : mRequest.getTitle();
        mToolbar.setTitle(title);
        AppCompatActivity appCompatActivity = ((AppCompatActivity) getActivity());
        appCompatActivity.setSupportActionBar(mToolbar);
        ActionBar actionBar = appCompatActivity.getSupportActionBar();
        if (actionBar != null) {
            actionBar.setDisplayHomeAsUpEnabled(true);
            actionBar.setHomeActionContentDescription(androidx.appcompat.R.string.abc_action_bar_up_description);
        }
        mToolbar.setNavigationContentDescription(androidx.appcompat.R.string.abc_action_bar_up_description);

        mToolbar.setNavigationOnClickListener(v -> {
            if (mListener != null) {
                mListener.onScanCardCanceled(ScanCardIntent.BACK_PRESSED);
            }
            requireActivity().finish();
        });

        mToolbar.setOnMenuItemClickListener(item -> {
            if (item.getItemId() == R.id.flash) {
                if (mScanManager != null) mScanManager.toggleFlash();
            }

            return false;
        });
    }

    @Override
    public void onCreateOptionsMenu(@NonNull Menu menu, @NonNull MenuInflater inflater) {
        inflater.inflate(R.menu.lens24_menu, menu);
        toolbarMenu = menu;
        MenuItem flashItem = menu.findItem(R.id.flash);
        if (flashItem != null) {
            updateFlashMenuItem(flashItem, false);
        }
        super.onCreateOptionsMenu(menu, inflater);
    }

    private void updateFlashMenuItem(@NonNull MenuItem menuItem, boolean torchOn) {
        Context context = getContext();
        if (context == null) {
            return;
        }
        int actionLabelRes = torchOn ? R.string.lens24_flash_off : R.string.lens24_flash_on;
        menuItem.setTitle(actionLabelRes);
        menuItem.setContentDescription(context.getString(actionLabelRes));
        menuItem.setIcon(ScanCardUi.tintToolbarIcon(context, ContextCompat.getDrawable(
                context, torchOn ? R.drawable.lens24_ic_flash_on : R.drawable.lens24_ic_flash_off)));
    }

    private void showMainContent() {
        mMainContent.setVisibility(View.VISIBLE);
        mCameraPreviewLayout.setVisibility(View.VISIBLE);
    }

    private void hideMainContent() {
        mMainContent.setVisibility(View.INVISIBLE);
        mCameraPreviewLayout.setVisibility(View.INVISIBLE);
    }

    private void finishWithError(Exception exception) {
        if (mListener != null) mListener.onScanCardFailed(exception);
    }

    private void finishWithResult(Card card, @Nullable byte[] cardImage) {
        if (mListener != null) mListener.onScanCardFinished(card, cardImage);
    }

    private void vibrate() {
        Context context = getContext();
        if (context == null) return;
        Vibrator v = (Vibrator) context.getSystemService(Context.VIBRATOR_SERVICE);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            v.vibrate(VibrationEffect.createOneShot(200, VibrationEffect.DEFAULT_AMPLITUDE));
        } else {
            v.vibrate(200);
        }
    }

    private void applyEvaluationWatermark(View root) {
        if (!mRequest.isWatermarkEnabled() || !(root instanceof FrameLayout)) {
            return;
        }
        TextView watermark = new TextView(requireContext());
        watermark.setText(R.string.lens24_evaluation_watermark);
        watermark.setAlpha(0.35f);
        watermark.setRotation(-24f);
        watermark.setTextSize(28f);
        watermark.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        FrameLayout.LayoutParams params = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.CENTER
        );
        ((FrameLayout) root).addView(watermark, params);
    }

    private void hide(View view) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.KITKAT) {
            Transition transition = new Fade();
            transition.setDuration(900);
            transition.addTarget(view);
            TransitionManager.beginDelayedTransition((ViewGroup) view.getParent(), transition);
            view.setVisibility(View.GONE);
        } else {
            view
                    .animate()
                    .alpha(0f)
                    .withEndAction(() -> view.setVisibility(View.GONE))
                    .setDuration(900)
                    .start();
        }
    }

    public interface InteractionListener {
        void onScanCardCanceled(@ScanCardIntent.CancelReason int cancelReason);

        void onScanCardFailed(Exception e);

        void onScanCardFinished(Card card, byte[] cardImage);
    }
}
