package com.foodconnect.app.utils;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.view.View;

import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;

import com.foodconnect.app.R;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Lightweight Material 3 Canvas bar chart displaying numeric metrics with zero external dependencies.
 */
public class SimpleBarChartView extends View {

    private final List<ImpactCalculator.BarEntry> entries = new ArrayList<>();
    private final Paint barPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint trackPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint labelPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint valuePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();

    public SimpleBarChartView(Context context) {
        super(context);
        init(context);
    }

    public SimpleBarChartView(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        init(context);
    }

    public SimpleBarChartView(Context context, @Nullable AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        init(context);
    }

    private void init(Context context) {
        float density = context.getResources().getDisplayMetrics().density;
        barPaint.setColor(ContextCompat.getColor(context, R.color.md_theme_primary));
        trackPaint.setColor(ContextCompat.getColor(context, R.color.md_theme_surfaceVariant));

        labelPaint.setColor(ContextCompat.getColor(context, R.color.color_text_secondary));
        labelPaint.setTextSize(11f * density);
        labelPaint.setTextAlign(Paint.Align.CENTER);

        valuePaint.setColor(ContextCompat.getColor(context, R.color.color_text_primary));
        valuePaint.setTextSize(11f * density);
        valuePaint.setFakeBoldText(true);
        valuePaint.setTextAlign(Paint.Align.CENTER);
    }

    public void setData(List<ImpactCalculator.BarEntry> data, int barColorRes) {
        entries.clear();
        if (data != null) {
            entries.addAll(data);
        }
        barPaint.setColor(ContextCompat.getColor(getContext(), barColorRes));
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        if (entries.isEmpty()) {
            return;
        }
        int w = getWidth();
        int h = getHeight();
        float density = getResources().getDisplayMetrics().density;
        float topPad = 20f * density;
        float bottomPad = 24f * density;
        float usableH = Math.max(10f, h - topPad - bottomPad);

        double maxVal = 1.0;
        for (ImpactCalculator.BarEntry e : entries) {
            if (e.value > maxVal) maxVal = e.value;
        }

        int count = entries.size();
        float slotW = (float) w / count;
        float barW = Math.min(36f * density, slotW * 0.52f);
        float radius = 6f * density;

        for (int i = 0; i < count; i++) {
            ImpactCalculator.BarEntry entry = entries.get(i);
            float cx = slotW * i + slotW / 2f;
            float left = cx - barW / 2f;
            float right = cx + barW / 2f;
            float base = h - bottomPad;

            rect.set(left, topPad, right, base);
            canvas.drawRoundRect(rect, radius, radius, trackPaint);

            float fillH = (float) ((entry.value / maxVal) * usableH);
            if (fillH > 0) {
                rect.set(left, Math.max(topPad, base - fillH), right, base);
                canvas.drawRoundRect(rect, radius, radius, barPaint);
            }

            String valText = entry.value == Math.floor(entry.value)
                    ? String.valueOf((long) entry.value)
                    : String.format(Locale.US, "%.1f", entry.value);
            canvas.drawText(valText, cx, Math.max(12f * density, base - fillH - 5f * density), valuePaint);

            String label = entry.label.length() > 10 ? entry.label.substring(0, 9) + "…" : entry.label;
            canvas.drawText(label, cx, h - 6f * density, labelPaint);
        }
    }
}
