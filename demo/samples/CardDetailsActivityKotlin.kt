// Reference-only Kotlin sample (not compiled). The runnable demo uses CardDetailsActivity.java.
// Copy into your app module, enable the Kotlin plugin, and register the activity in the manifest.

package demo

import demo.BuildConfig
import android.graphics.Bitmap
import android.os.Bundle
import android.view.Menu
import android.view.MenuItem
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.AdView
import com.google.android.material.appbar.MaterialToolbar
import com.google.android.material.imageview.ShapeableImageView
import com.google.android.material.textfield.TextInputLayout
import demo.validation.CardExpiryDateValidator
import demo.validation.CardHolderValidator
import demo.validation.CardNumberValidator
import demo.validation.ValidationResult
import demo.widget.CardNumberEditText
import lens24.intent.Card
import lens24.intent.ScanCardCallback

class CardDetailsActivityKotlin : AppCompatActivity() {
    private var mToolbar: MaterialToolbar? = null
    private var mCardNumberField: TextInputLayout? = null
    private var mCardholderField: TextInputLayout? = null
    private var mExpiryField: TextInputLayout? = null
    private var mCardImagePreview: ShapeableImageView? = null
    private var mCardImageContainer: ViewGroup? = null
    private var mCardImageLabel: TextView? = null
    private var mCardNumberValidator: CardNumberValidator? = null
    private var mCardHolderValidator: CardHolderValidator? = null
    private var mExpiryDateValidator: CardExpiryDateValidator? = null

    private val activityResultCallback = ScanCardCallback.Builder()
        .setOnSuccess { card: Card, bitmap: Bitmap? -> setCard(card, bitmap) }
        .setOnBackPressed { /* host app hook */ }
        .setOnManualInput { /* host app hook */ }
        .setOnError { /* host app hook */ }
        .build()

    private val startActivityIntent = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
        activityResultCallback
    )

    private fun setCard(card: Card, bitmap: Bitmap?) {
        mCardNumberField!!.editText!!.setText(card.cardNumber)
        mCardholderField!!.editText!!.setText(card.cardHolderName)
        mExpiryField!!.editText!!.setText(card.expirationDate)
        setValidationResult(ValidationResult.empty())
        showCapturedCardImage(bitmap)
    }

    private fun showCapturedCardImage(bitmap: Bitmap?) {
        if (bitmap != null) {
            mCardImagePreview!!.setImageBitmap(bitmap)
            mCardImageLabel!!.visibility = View.VISIBLE
            mCardImageContainer!!.visibility = View.VISIBLE
        } else {
            mCardImagePreview!!.setImageDrawable(null)
            mCardImageLabel!!.visibility = View.GONE
            mCardImageContainer!!.visibility = View.GONE
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (!BuildConfig.DEBUG) {
            window.setFlags(WindowManager.LayoutParams.FLAG_SECURE, WindowManager.LayoutParams.FLAG_SECURE)
        }
        setContentView(R.layout.activity_card_details)
        findViewById<AdView>(R.id.adView).loadAd(AdRequest.Builder().build())
        mToolbar = findViewById(R.id.lens24_toolbar)
        mCardNumberField = findViewById(R.id.card_number_field)
        mCardholderField = findViewById(R.id.cardholder_field)
        mExpiryField = findViewById(R.id.expiry_date_field)
        mCardImagePreview = findViewById(R.id.card_image_preview)
        mCardImageContainer = findViewById(R.id.card_image_container)
        mCardImageLabel = findViewById(R.id.card_image_label)
        DemoToolbarHelper.setup(this, mToolbar!!)
        findViewById<View>(R.id.scan_button).setOnClickListener { scanCard() }
        if (savedInstanceState == null) {
            scanCard()
        }
    }

    private fun scanCard() {
        startActivityIntent.launch(DemoScanCardIntentFactory.create(this))
    }

    override fun onCreateOptionsMenu(menu: Menu): Boolean {
        menuInflater.inflate(R.menu.demo_card_details_menu, menu)
        return true
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        when (item.itemId) {
            R.id.action_validate -> {
                validateAndShowResult()
                return true
            }
            android.R.id.home -> {
                finish()
                return true
            }
        }
        return super.onOptionsItemSelected(item)
    }

    private fun validateAndShowResult() {
        val card = readForm()
        val validationResult = validateForm(card)
        setValidationResult(validationResult)
        if (validationResult.isValid) {
            Toast.makeText(this, R.string.demo_validation_success, Toast.LENGTH_SHORT).show()
        }
    }

    private fun readForm(): Card {
        val cardNumber = (mCardNumberField!!.editText as CardNumberEditText).cardNumber
        val holder = mCardholderField!!.editText!!.text.toString()
        val expiryDate = mExpiryField!!.editText!!.text.toString()
        return Card(cardNumber, holder, expiryDate)
    }

    private fun validateForm(card: Card): ValidationResult {
        if (mCardNumberValidator == null) {
            mCardNumberValidator = CardNumberValidator()
            mExpiryDateValidator = CardExpiryDateValidator()
            mCardHolderValidator = CardHolderValidator()
        }
        val results = ValidationResult(3)
        results.put(R.id.card_number_field, mCardNumberValidator!!.validate(card.cardNumber))
        results.put(R.id.cardholder_field, mCardHolderValidator!!.validate(card.cardHolderName))
        results.put(R.id.expiry_date_field, mExpiryDateValidator!!.validate(card.expirationDate))
        return results
    }

    private fun setValidationResult(result: ValidationResult) {
        mCardNumberField!!.error = result.getMessage(R.id.card_number_field, resources)
        mCardholderField!!.error = result.getMessage(R.id.cardholder_field, resources)
        mExpiryField!!.error = result.getMessage(R.id.expiry_date_field, resources)
    }
}
