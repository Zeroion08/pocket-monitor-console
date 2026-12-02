package com.pocket.mimonitor;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.view.View;

/**
 * 环形仪表（照 core-freq-monitor 那套同心圆风格做的单环版）：
 * 270° 轨道 + 主色弧 + 居中等宽大数字，数值变化时弹簧过渡。
 */
public class RingGauge extends View {

    private final Paint trackPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint arcPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint valuePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint unitPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF oval = new RectF();

    /** 构建时所在页面的主色（全局主色之后会被还原，所以要记住）。 */
    private final int hue;
    /** 刻度（从 135° 起顺时针 270°）。 */
    private static final float START = 135f;
    private static final float SWEEP = 270f;

    private int min = 0, max = 100, value = 0;
    private float shown;
    private Motion.Spring anim;
    private final String unit;

    public RingGauge(Context c, String unit) {
        super(c);
        this.unit = unit == null ? "" : unit;
        this.hue = Ui.ACCENT;
        trackPaint.setStyle(Paint.Style.STROKE);
        trackPaint.setStrokeCap(Paint.Cap.ROUND);
        arcPaint.setStyle(Paint.Style.STROKE);
        arcPaint.setStrokeCap(Paint.Cap.ROUND);
        valuePaint.setTextAlign(Paint.Align.CENTER);
        valuePaint.setTypeface(Typeface.create(Typeface.MONOSPACE, Typeface.BOLD));
        unitPaint.setTextAlign(Paint.Align.CENTER);
    }

    public void setRange(int min, int max) {
        this.min = min;
        this.max = Math.max(max, min + 1);
        invalidate();
    }

    public void setValue(int v) {
        stopAnim();
        this.value = v;
        this.shown = v;
        invalidate();
    }

    /** 数值变化：弹簧跟上（不是瞬变）。 */
    public void animateTo(int v) {
        if (v == value) return;
        this.value = v;
        stopAnim();
        anim = Motion.spring(shown, v, (v - shown) * 6f,
                Motion.enabled(getContext()), new Motion.OnSpring() {
                    @Override
                    public void onValue(float val) {
                        shown = val;
                        invalidate();
                    }

                    @Override
                    public void onEnd(float val) {
                        shown = val;
                        invalidate();
                    }
                });
    }

    private void stopAnim() {
        if (anim != null) {
            anim.stop();
            anim = null;
        }
    }

    @Override
    protected void onMeasure(int widthSpec, int heightSpec) {
        int w = resolveSize(Ui.dp(getContext(), 210), widthSpec);
        setMeasuredDimension(w, Math.round(w * 0.72f));
    }

    @Override
    protected void onDraw(Canvas canvas) {
        float w = getWidth(), h = getHeight();
        if (w <= 0 || h <= 0) return;
        float stroke = Ui.dp(getContext(), 12);
        float pad = stroke / 2f + Ui.dp(getContext(), 4);
        float r = Math.min(w / 2f, h) - pad;
        float cx = w / 2f, cy = pad + r;
        oval.set(cx - r, cy - r, cx + r, cy + r);

        // 轨道
        trackPaint.setStrokeWidth(stroke);
        trackPaint.setColor(Ui.alpha(hue, 0.18f));
        canvas.drawArc(oval, START, SWEEP, false, trackPaint);

        // 进度弧
        float span = Math.max(0f, Math.min(1f, (shown - min) / (float) (max - min)));
        arcPaint.setStrokeWidth(stroke);
        arcPaint.setColor(hue);
        if (span > 0.001f) {
            canvas.drawArc(oval, START, SWEEP * span, false, arcPaint);
        }

        // 数值（等宽，和监控项目一致）
        valuePaint.setColor(Ui.TEXT);
        valuePaint.setTextSize(Ui.dp(getContext(), 34));
        Paint.FontMetrics fm = valuePaint.getFontMetrics();
        float vBaseline = cy - (fm.ascent + fm.descent) / 2f + Ui.dp(getContext(), 2);
        canvas.drawText(String.valueOf(Math.round(shown)), cx, vBaseline, valuePaint);

        // 单位
        if (!unit.isEmpty()) {
            unitPaint.setColor(Ui.SUB);
            unitPaint.setTextSize(Ui.dp(getContext(), 12));
            canvas.drawText(unit, cx, vBaseline + Ui.dp(getContext(), 22), unitPaint);
        }
    }
}
