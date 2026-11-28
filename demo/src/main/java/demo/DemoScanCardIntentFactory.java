package demo;

import android.content.Context;
import android.content.Intent;

import androidx.annotation.NonNull;

import lens24.intent.ScanCardIntent;

final class DemoScanCardIntentFactory {

    private DemoScanCardIntentFactory() {
    }

    @NonNull
    static Intent create(@NonNull Context context) {
        return new ScanCardIntent.Builder(context)
                .setScanCardHolder(true)
                .setScanExpirationDate(true)
                .setHint(context.getString(R.string.demo_scan_hint))
                .setToolbarTitle(context.getString(R.string.demo_scan_toolbar_title))
                .setSaveCard(true)
                .setVibrationEnabled(true)
                .setManualInputButtonText(context.getString(R.string.demo_scan_manual_input))
                .setBottomHint(context.getString(R.string.demo_scan_bottom_hint))
                .setMainColor(R.color.lens24_primary_color)
                .build();
    }
}
