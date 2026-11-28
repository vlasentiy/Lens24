package lens24.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Rect;
import android.util.AttributeSet;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

/**
 * Centered evaluation watermark overlay for the scan UI.
 */
public class EvaluationWatermarkView extends View {

    private final Rect measuredBounds = new Rect();

    public EvaluationWatermarkView(@NonNull Context context) {
        this(context, null);
    }

    public EvaluationWatermarkView(@NonNull Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        float layoutScale = EvaluationWatermark.previewLayoutScale();
        EvaluationWatermark.measureBadgeSize(getContext(), layoutScale, measuredBounds);
        setMeasuredDimension(measuredBounds.width(), measuredBounds.height());
    }

    @Override
    protected void onDraw(@NonNull Canvas canvas) {
        float layoutScale = EvaluationWatermark.previewLayoutScale();
        EvaluationWatermark.drawBadgeCentered(
                canvas, getWidth() * 0.5f, getHeight() * 0.5f, layoutScale, getContext());
    }
}
