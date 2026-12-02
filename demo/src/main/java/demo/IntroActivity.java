package demo;

import com.google.android.gms.ads.MobileAds;

import android.content.Intent;
import android.os.Bundle;

import com.airbnb.lottie.LottieAnimationView;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import lens24.debug.Lens24FrameDump;

public class IntroActivity extends AppCompatActivity {

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        DemoUiHelper.configureWindow(this);
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_intro);
        DemoUiHelper.applySystemBarPadding(findViewById(R.id.intro_root), true, false);
        DemoUiHelper.applySystemBarPadding(findViewById(R.id.intro_bottom_bar), false, true);
        MobileAds.initialize(this, initializationStatus -> {
        });
        findViewById(R.id.button_next).setOnClickListener(view -> goToCardDetails());
        LottieAnimationView lottie = findViewById(R.id.lens24_lottieView);
        lottie.setOnLongClickListener(view -> {
            Lens24FrameDump.setEnabled(!Lens24FrameDump.isEnabled());
            lottie.playAnimation();
            return true;
        });
    }

    private void goToCardDetails() {
        Intent intent = new Intent(this, CardDetailsActivity.class);
        startActivity(intent);
        finish();
    }

}
