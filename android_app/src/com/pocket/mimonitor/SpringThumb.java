package com.pocket.mimonitor;

import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.drawable.Drawable;

/**
 * 滑杆拇指（可缩放）：按下放大、松手弹簧回弹。
 *
 * <p>SeekBar 的 thumb 只认 Drawable，没法直接给 View 做 scale，
 * 所以缩放做在 draw 阶段：半径乘 scale，中心点不动。
 */
public class SpringThumb extends Drawable {

    private final Paint corePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint ringPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint haloPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final float ringWidth;
    /** 用户关掉动画时直接跳到目标，不做弹簧。 */
    private final boolean motionOn;
    /** 构建时所在页面的主色（全局主色之后会被还原，所以这里要记住）。 */
    private final int hue;

    private float scale = 1f;
    private Motion.Spring anim;

    public SpringThumb(float density, boolean motionOn) {
        this(density, motionOn, Ui.ACCENT);
    }

    public SpringThumb(float density, boolean motionOn, int hue) {
        this.motionOn = motionOn;
        this.hue = hue;
        ringWidth = Math.max(1f, density * 1.4f);
        corePaint.setColor(Color.WHITE);
        ringPaint.setStyle(Paint.Style.STROKE);
        ringPaint.setStrokeWidth(ringWidth);
        haloPaint.setStyle(Paint.Style.FILL);
    }

    public float getScale() {
        return scale;
    }

    /** 渐变到新的缩放（1.0 = 常态，1.25 = 按下），带弹簧。 */
    public void springTo(float target, float velocity) {
        if (anim != null) anim.stop();
        final float from = scale;
        if (Math.abs(target - from) < 0.001f) return;
        if (!motionOn) {
            scale = target;
            invalidateSelf();
            return;
        }
        anim = Motion.spring(from, target, velocity, true, new Motion.OnSpring() {
            @Override
            public void onValue(float value) {
                // 收缩不小于 1，放大不超过 1.25，避免视觉越界
                scale = Math.max(1f, Math.min(1.25f, value));
                invalidateSelf();
            }

            @Override
            public void onEnd(float value) {
                scale = Math.max(1f, Math.min(1.25f, value));
                invalidateSelf();
            }
        });
    }

    /** 直接归位（页面销毁等场景）。 */
    public void reset() {
        if (anim != null) {
            anim.stop();
            anim = null;
        }
        scale = 1f;
        invalidateSelf();
    }

    @Override
    public void draw(Canvas canvas) {
        Rect b = getBounds();
        if (b.isEmpty()) return;
        float cx = b.exactCenterX(), cy = b.exactCenterY();
        float r = Math.min(b.width(), b.height()) / 2f * scale;

        // 按下时一圈很淡的主色光晕，"被捏起来"的感觉
        haloPaint.setColor(Ui.alpha(hue, 0.16f * (scale - 1f) / 0.25f));
        canvas.drawCircle(cx, cy, r * 1.22f, haloPaint);

        canvas.drawCircle(cx, cy, r, corePaint);
        ringPaint.setColor(Ui.alpha(hue, 0.85f));
        canvas.drawCircle(cx, cy, r - ringWidth, ringPaint);
    }

    @Override
    public void setAlpha(int alpha) {
        corePaint.setAlpha(alpha);
        ringPaint.setAlpha(alpha);
        invalidateSelf();
    }

    @Override
    public void setColorFilter(android.graphics.ColorFilter cf) {
        corePaint.setColorFilter(cf);
        ringPaint.setColorFilter(cf);
        invalidateSelf();
    }

    @Override
    public int getOpacity() {
        return android.graphics.PixelFormat.TRANSLUCENT;
    }

    @Override
    public int getIntrinsicWidth() {
        return (int) (ringWidth * 16);
    }

    @Override
    public int getIntrinsicHeight() {
        return (int) (ringWidth * 16);
    }
}
