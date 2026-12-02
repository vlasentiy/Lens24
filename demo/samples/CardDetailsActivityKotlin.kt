// Reference-only Kotlin sample (not compiled). The runnable demo uses CardDetailsActivity.java.
// Copy into your app module, enable the Kotlin plugin, and register the activity in the manifest.

package demo

import demo.BuildConfig
import android.graphics.Bitmap
import android.os.Bundle
import android.view.MenuItem
import android.view.View
import android.view.WindowManager
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.AdView
import com.google.android.material.appbar.MaterialToolbar
import com.google.android.material.card.MaterialCardView
import com.google.android.material.imageview.ShapeableImageView
import com.google.android.material.textfield.TextInputLayout
import lens24.intent.Card
import lens24.intent.ScanCardCallback

class CardDetailsActivityKotlin : AppCompatActivity() {
    private var mToolbar: MaterialToolbar? = null
    private var mCardNumberField: TextInputLayout? = null
    private var mCardholderField: TextInputLayout? = null
    private var mExpiryField: TextInputLayout? = null
    private var mCardImagePreview: ShapeableImageView? = null
    private var mCardImageCard: MaterialCardView? = null
    private var mScanResultBinder: DemoScanResultBinder? = null

    private val activityResultCallback = ScanCardCallback.Builder()
        .setOnSuccess { card: Card, bitmap: Bitmap? -> onScanSuccess(card, bitmap) }
        .setOnBackPressed { onScanCancelled() }
        .setOnManualInput { onScanManualInput() }
        .setOnError { onScanError() }
        .build()

    private val startActivityIntent = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
        activityResultCallback
    )

    private fun onScanSuccess(card: Card, bitmap: Bitmap?) {
        setCard(card, bitmap)
        mScanResultBinder!!.showSuccess(this)
    }

    private fun onScanCancelled() {
        mScanResultBinder!!.showCancelled(this)
    }

    private fun onScanManualInput() {
        mScanResultBinder!!.showManualInput(this)
    }

    private fun onScanError() {
        mScanResultBinder!!.showError(this)
    }

    private fun setCard(card: Card, bitmap: Bitmap?) {
        mCardNumberField!!.editText!!.setText(card.cardNumber)
        mCardholderField!!.editText!!.setText(card.cardHolderName)
        mExpiryField!!.editText!!.setText(card.expirationDate)
        showCapturedCardImage(bitmap)
    }

    private fun resetScanResult() {
        mCardNumberField!!.editText!!.setText("")
        mCardholderField!!.editText!!.setText("")
        mExpiryField!!.editText!!.setText("")
        showCapturedCardImage(null)
        mScanResultBinder!!.showScanning(this)
    }

    private fun showCapturedCardImage(bitmap: Bitmap?) {
        if (bitmap != null) {
            mCardImagePreview!!.setImageBitmap(bitmap)
            mCardImageCard!!.visibility = View.VISIBLE
        } else {
            mCardImagePreview!!.setImageDrawable(null)
            mCardImageCard!!.visibility = View.GONE
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        DemoUiHelper.configureWindow(this)
        super.onCreate(savedInstanceState)
        if (!BuildConfig.DEBUG) {
            window.setFlags(WindowManager.LayoutParams.FLAG_SECURE, WindowManager.LayoutParams.FLAG_SECURE)
        }
        setContentView(R.layout.activity_card_details)
        DemoUiHelper.applySystemBarPadding(findViewById(R.id.demo_app_bar), true, false)
        DemoUiHelper.applySystemBarPadding(findViewById(R.id.card_details_bottom_bar), false, true)
        DemoUiHelper.applyKeyboardPadding(findViewById(R.id.card_details_scroll))
        findViewById<AdView>(R.id.adView).loadAd(AdRequest.Builder().build())
        mToolbar = findViewById(R.id.lens24_toolbar)
        mCardNumberField = findViewById(R.id.card_number_field)
        mCardholderField = findViewById(R.id.cardholder_field)
        mExpiryField = findViewById(R.id.expiry_date_field)
        mCardImagePreview = findViewById(R.id.card_image_preview)
        mCardImageCard = findViewById(R.id.card_image_card)
        mScanResultBinder = DemoScanResultBinder(
            findViewById(R.id.scan_result_card),
            findViewById(R.id.scan_result_headline),
            findViewById(R.id.scan_result_detail)
        )
        DemoToolbarHelper.setup(this, mToolbar!!)
        findViewById<View>(R.id.scan_button).setOnClickListener { scanCard() }
        if (savedInstanceState == null) {
            scanCard()
        }
    }

    private fun scanCard() {
        resetScanResult()
        startActivityIntent.launch(DemoScanCardIntentFactory.create(this))
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        if (item.itemId == android.R.id.home) {
            finish()
            return true
        }
        return super.onOptionsItemSelected(item)
    }
}
