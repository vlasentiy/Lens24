package demo;

import android.content.Context;

import androidx.annotation.ColorInt;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.StringRes;

import com.google.android.material.card.MaterialCardView;
import com.google.android.material.color.MaterialColors;

import android.widget.TextView;

/**
 * Shows integrators how to surface each {@link lens24.intent.ScanCardCallback} outcome.
 */
final class DemoScanResultBinder {

    private final MaterialCardView mCard;
    private final TextView mHeadline;
    private final TextView mDetail;

    DemoScanResultBinder(@NonNull MaterialCardView card, @NonNull TextView headline, @NonNull TextView detail) {
        mCard = card;
        mHeadline = headline;
        mDetail = detail;
    }

    void showScanning(@NonNull Context context) {
        apply(
                context,
                com.google.android.material.R.attr.colorSurfaceContainerHigh,
                R.string.demo_scan_result_scanning_title,
                context.getString(R.string.demo_scan_result_scanning_detail)
        );
    }

    void showSuccess(@NonNull Context context) {
        apply(
                context,
                com.google.android.material.R.attr.colorPrimaryContainer,
                R.string.demo_scan_result_success_title,
                null
        );
    }

    void showCancelled(@NonNull Context context) {
        apply(
                context,
                com.google.android.material.R.attr.colorSurfaceContainerHigh,
                R.string.demo_scan_result_cancelled_title,
                context.getString(R.string.demo_scan_result_cancelled_detail)
        );
    }

    void showManualInput(@NonNull Context context) {
        apply(
                context,
                com.google.android.material.R.attr.colorSecondaryContainer,
                R.string.demo_scan_result_manual_title,
                context.getString(R.string.demo_scan_result_manual_detail)
        );
    }

    void showError(@NonNull Context context) {
        apply(
                context,
                com.google.android.material.R.attr.colorErrorContainer,
                R.string.demo_scan_result_error_title,
                context.getString(R.string.demo_scan_result_error_detail)
        );
    }

    private void apply(
            @NonNull Context context,
            int containerColorAttr,
            @StringRes int headlineRes,
            @Nullable CharSequence detail
    ) {
        @ColorInt int background = MaterialColors.getColor(context, containerColorAttr, "DemoScanResultBinder");
        mCard.setCardBackgroundColor(background);
        mCard.setVisibility(android.view.View.VISIBLE);
        mHeadline.setText(headlineRes);
        if (detail == null || detail.length() == 0) {
            mDetail.setVisibility(android.view.View.GONE);
        } else {
            mDetail.setVisibility(android.view.View.VISIBLE);
            mDetail.setText(detail);
        }
    }
}
