package lens24.ui;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Paint.FontMetrics;
import android.graphics.Typeface;
import android.util.TypedValue;

import androidx.annotation.NonNull;

import lens24.sdk.R;

/** Evaluation badge drawing aligned with iOS {@code WOEvaluationWatermark}. */
public final class EvaluationWatermark {

    public static final float BLEND_OPACITY = 0.38f;
    /** Badge size multiplier vs. the 512px iOS watermark bitmap baseline. */
    public static final float VISUAL_SCALE = 0.55f;

    private static final float WATERMARK_REFERENCE_PX = 512f;
    /** {@code RecognitionCore::CaptureView()} resize short side (660×416). */
    private static final float CARD_EXPORT_SHORT_SIDE_PX = 416f;
    /** Preview is centered on the full scan window, not the 416px card bitmap. */
    private static final float PREVIEW_SIZE_MULTIPLIER = 1.5f;

    private static final float CARD_WIDTH_TO_HEIGHT_RATIO = 1.586f;
    static final float ROTATION_DEGREES =
            -(float) Math.toDegrees(Math.atan(1.0 / CARD_WIDTH_TO_HEIGHT_RATIO));

    private static final float TEXT_SIZE_SP = 28f;
    private static final float PADDING_H_DP = 22f;
    private static final float PADDING_V_DP = 16f;
    private static final float CORNER_RADIUS_DP = 14f;
    private static final float STROKE_WIDTH_DP = 1f;
    private static final float LETTER_SPACING_EM = 0.6f / TEXT_SIZE_SP;

    private EvaluationWatermark() {
    }

    /** Scan preview overlay (larger than stamp so it reads on the full camera view). */
    public static float previewLayoutScale() {
        return layoutScaleForMinSide(CARD_EXPORT_SHORT_SIDE_PX) * PREVIEW_SIZE_MULTIPLIER;
    }

    public static float stampLayoutScale(int width, int height) {
        return layoutScaleForMinSide(Math.min(width, height));
    }

    /**
     * One scale for preview and stamp: iOS maps a 512px badge into {@code min(w,h)}; here
     * {@code minSide / 512} tracks that for the aligned card bitmap short edge.
     */
    static float layoutScaleForMinSide(float minSidePx) {
        float side = minSidePx < 1f ? CARD_EXPORT_SHORT_SIDE_PX : minSidePx;
        return clampedReferenceScale(WATERMARK_REFERENCE_PX) * (side / WATERMARK_REFERENCE_PX) * VISUAL_SCALE;
    }

    private static float clampedReferenceScale(float referenceMin) {
        float ref = referenceMin < 1f ? WATERMARK_REFERENCE_PX : referenceMin;
        float scale = ref / WATERMARK_REFERENCE_PX;
        return Math.max(0.55f, Math.min(1.35f, scale));
    }

    @NonNull
    public static Bitmap stampCardImage(@NonNull Context context, @NonNull Bitmap source) {
        Bitmap mutable = source;
        if (!mutable.isMutable() || mutable.getConfig() != Bitmap.Config.ARGB_8888) {
            mutable = source.copy(Bitmap.Config.ARGB_8888, true);
        }

        int width = mutable.getWidth();
        int height = mutable.getHeight();
        float layoutScale = stampLayoutScale(width, height);

        Canvas canvas = new Canvas(mutable);
        int alpha = Math.round(BLEND_OPACITY * 255f);
        int saveCount = canvas.saveLayerAlpha(0f, 0f, width, height, alpha);
        drawBadgeCentered(canvas, width * 0.5f, height * 0.5f, layoutScale, context);
        canvas.restoreToCount(saveCount);

        return mutable;
    }

    public static void drawBadgeCentered(
            @NonNull Canvas canvas,
            float centerX,
            float centerY,
            float layoutScale,
            @NonNull Context context) {
        String text = context.getString(R.string.lens24_evaluation_watermark);
        float density = context.getResources().getDisplayMetrics().density;

        float paddingH = dpToPx(context, PADDING_H_DP) * layoutScale;
        float paddingV = dpToPx(context, PADDING_V_DP) * layoutScale;
        float cornerRadius = dpToPx(context, CORNER_RADIUS_DP) * layoutScale;
        float strokeWidth = Math.max(1f, dpToPx(context, STROKE_WIDTH_DP) * layoutScale);

        float textSizePx = TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_SP, TEXT_SIZE_SP, context.getResources().getDisplayMetrics())
                * layoutScale;

        Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        textPaint.setColor(Color.WHITE);
        textPaint.setTextSize(textSizePx);
        textPaint.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));
        textPaint.setTextAlign(Paint.Align.LEFT);
        textPaint.setLetterSpacing(LETTER_SPACING_EM);
        float shadowRadius = 5f * density * layoutScale;
        float shadowDy = 1.5f * density * layoutScale;
        textPaint.setShadowLayer(shadowRadius, 0f, shadowDy, Color.argb(Math.round(0.62f * 255), 0, 0, 0));

        Paint fillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        fillPaint.setStyle(Paint.Style.FILL);
        fillPaint.setColor(Color.argb(Math.round(0.32f * 255), 0, 0, 0));

        Paint strokePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        strokePaint.setStyle(Paint.Style.STROKE);
        strokePaint.setColor(Color.argb(Math.round(0.22f * 255), 255, 255, 255));
        strokePaint.setStrokeWidth(strokeWidth);

        float contentWidth = textPaint.measureText(text);
        FontMetrics fontMetrics = textPaint.getFontMetrics();
        // Full line box (matches iOS sizeWithAttributes), not tight getTextBounds().
        float contentHeight = fontMetrics.descent - fontMetrics.ascent;
        float badgeW = contentWidth + 2f * paddingH;
        float badgeH = contentHeight + 2f * paddingV;
        RectF badgeRect = new RectF();

        canvas.save();
        canvas.translate(centerX, centerY);
        canvas.rotate(ROTATION_DEGREES);

        badgeRect.set(-badgeW * 0.5f, -badgeH * 0.5f, badgeW * 0.5f, badgeH * 0.5f);
        canvas.drawRoundRect(badgeRect, cornerRadius, cornerRadius, fillPaint);
        canvas.drawRoundRect(badgeRect, cornerRadius, cornerRadius, strokePaint);

        float textX = -contentWidth * 0.5f;
        float textBaselineY = -(fontMetrics.ascent + fontMetrics.descent) / 2f;
        canvas.drawText(text, textX, textBaselineY, textPaint);

        canvas.restore();
    }

    static void measureBadgeSize(
            @NonNull Context context,
            float layoutScale,
            @NonNull Rect outBounds) {
        String text = context.getString(R.string.lens24_evaluation_watermark);
        float paddingH = dpToPx(context, PADDING_H_DP) * layoutScale;
        float paddingV = dpToPx(context, PADDING_V_DP) * layoutScale;
        float density = context.getResources().getDisplayMetrics().density;
        float shadowPad = 5f * density * layoutScale;

        float textSizePx = TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_SP, TEXT_SIZE_SP, context.getResources().getDisplayMetrics())
                * layoutScale;

        Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        textPaint.setTextSize(textSizePx);
        textPaint.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));

        FontMetrics fontMetrics = textPaint.getFontMetrics();
        float contentHeight = fontMetrics.descent - fontMetrics.ascent;
        float badgeW = textPaint.measureText(text) + 2f * paddingH;
        float badgeH = contentHeight + 2f * paddingV;

        double radians = Math.toRadians(Math.abs(ROTATION_DEGREES));
        int measuredW = (int) Math.ceil(badgeW * Math.cos(radians) + badgeH * Math.sin(radians));
        int measuredH = (int) Math.ceil(badgeW * Math.sin(radians) + badgeH * Math.cos(radians));
        int pad = (int) Math.ceil(shadowPad);
        outBounds.set(0, 0, measuredW + 2 * pad, measuredH + 2 * pad);
    }

    private static float dpToPx(Context context, float dp) {
        return TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP, dp, context.getResources().getDisplayMetrics());
    }
}
