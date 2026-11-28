package demo;

import android.content.Intent;
import android.graphics.Bitmap;
import android.os.Bundle;
import android.view.MenuItem;
import android.view.View;
import android.view.WindowManager;
import android.widget.TextView;
import com.google.android.material.card.MaterialCardView;
import androidx.activity.result.ActivityResult;
import androidx.activity.result.ActivityResultCallback;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.gms.ads.AdRequest;
import com.google.android.gms.ads.AdView;
import com.google.android.material.imageview.ShapeableImageView;
import com.google.android.material.textfield.TextInputLayout;
import lens24.intent.Card;
import lens24.intent.ScanCardCallback;
import demo.BuildConfig;

public class CardDetailsActivity extends AppCompatActivity {

    private MaterialToolbar mToolbar;

    private TextInputLayout mCardNumberField;

    private TextInputLayout mCardholderField;

    private TextInputLayout mExpiryField;

    private ShapeableImageView mCardImagePreview;

    private MaterialCardView mCardImageCard;

    private DemoScanResultBinder mScanResultBinder;

    private final ActivityResultCallback<ActivityResult> activityResultCallback = new ScanCardCallback.Builder()
            .setOnSuccess(this::onScanSuccess)
            .setOnBackPressed(this::onScanCancelled)
            .setOnManualInput(this::onScanManualInput)
            .setOnError(this::onScanError)
            .build();
    private final ActivityResultLauncher<Intent> startActivityIntent =
            registerForActivityResult(
                    new ActivityResultContracts.StartActivityForResult(),
                    activityResultCallback);

    private void onScanSuccess(@NonNull Card card, @Nullable Bitmap bitmap) {
        setCard(card, bitmap);
        mScanResultBinder.showSuccess(this);
    }

    private void onScanCancelled() {
        mScanResultBinder.showCancelled(this);
    }

    private void onScanManualInput() {
        mScanResultBinder.showManualInput(this);
    }

    private void onScanError() {
        mScanResultBinder.showError(this);
    }

    private void setCard(@NonNull Card card, @Nullable Bitmap bitmap) {
        mCardNumberField.getEditText().setText(card.getCardNumber());
        mCardholderField.getEditText().setText(card.getCardHolderName());
        mExpiryField.getEditText().setText(card.getExpirationDate());
        showCapturedCardImage(bitmap);
    }

    private void resetScanResult() {
        mCardNumberField.getEditText().setText("");
        mCardholderField.getEditText().setText("");
        mExpiryField.getEditText().setText("");
        showCapturedCardImage(null);
        mScanResultBinder.showScanning(this);
    }

    private void showCapturedCardImage(@Nullable Bitmap bitmap) {
        if (bitmap != null) {
            mCardImagePreview.setImageBitmap(bitmap);
            mCardImageCard.setVisibility(View.VISIBLE);
        } else {
            mCardImagePreview.setImageDrawable(null);
            mCardImageCard.setVisibility(View.GONE);
        }
    }

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        DemoUiHelper.configureWindow(this);
        super.onCreate(savedInstanceState);
        if (!BuildConfig.DEBUG) {
            getWindow().setFlags(WindowManager.LayoutParams.FLAG_SECURE, WindowManager.LayoutParams.FLAG_SECURE);
        }
        setContentView(R.layout.activity_card_details);
        DemoUiHelper.applySystemBarPadding(findViewById(R.id.demo_app_bar), true, false);
        DemoUiHelper.applySystemBarPadding(findViewById(R.id.card_details_bottom_bar), false, true);
        DemoUiHelper.applyKeyboardPadding(findViewById(R.id.card_details_scroll));

        AdView mAdView = findViewById(R.id.adView);
        mAdView.loadAd(new AdRequest.Builder().build());

        mToolbar = findViewById(R.id.lens24_toolbar);
        mCardNumberField = findViewById(R.id.card_number_field);
        mCardholderField = findViewById(R.id.cardholder_field);
        mExpiryField = findViewById(R.id.expiry_date_field);
        mCardImagePreview = findViewById(R.id.card_image_preview);
        mCardImageCard = findViewById(R.id.card_image_card);
        MaterialCardView scanResultCard = findViewById(R.id.scan_result_card);
        TextView scanResultHeadline = findViewById(R.id.scan_result_headline);
        TextView scanResultDetail = findViewById(R.id.scan_result_detail);
        mScanResultBinder = new DemoScanResultBinder(scanResultCard, scanResultHeadline, scanResultDetail);
        DemoToolbarHelper.setup(this, mToolbar);

        findViewById(R.id.scan_button).setOnClickListener(view -> scanCard());

        if (savedInstanceState == null) {
            scanCard();
        }
    }

    private void scanCard() {
        resetScanResult();
        startActivityIntent.launch(DemoScanCardIntentFactory.create(this));
    }

    @Override
    public boolean onOptionsItemSelected(@NonNull MenuItem item) {
        if (item.getItemId() == android.R.id.home) {
            finish();
            return true;
        }
        return super.onOptionsItemSelected(item);
    }
}
