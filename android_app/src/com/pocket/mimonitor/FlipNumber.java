package com.pocket.mimonitor;

import android.animation.Animator;
import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.view.View;
import android.view.animation.Interpolator;

/**
 * 翻页时钟（split-flap）风格的大数字。
 *
 * <p>每位数字一块圆角色块，中间一道横向接缝；数值变化时：
 * <ol>
 *   <li>上半片按 {@link #EASE_IN} 压扁（旧数字下沉），带一层渐深阴影</li>
 *   <li>下半片按 {@link #EASE_BACK} 展开（新数字回弹上来，略微过冲）</li>
 *   <li>多个数位之间错峰 45ms，像真正的翻页牌从左到右依次翻</li>
 *   <li>整体再补一次弹簧"回弹"，做出重量感</li>
 * </ol>
 */
public class FlipNumber extends View {

    /** 单个数位翻页时长。 */
    private static final long FLIP_MS = 380;
    /** 数位之间的错峰。 */
    private static final long STAGGER_MS = 45;

    /** 前半段：加速下坠（旧数字的上半片压扁）。 */
    private static final Interpolator EASE_IN =
            new android.view.animation.AccelerateInterpolator(1.6f);
    /** 后半段：回弹展开（新数字的下半片，带过冲，这就是"曲线感"）。 */
    private static final Interpolator EASE_BACK = new Motion.BackOutInterpolator(1.6f);

    private final Paint tilePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint seamPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint shadePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();
    private final Rect clip = new Rect();

    private int min = 0, max = 100;
    private String text = "0";
    private String prevText = "0";
    private int digits = 1;

    /** 0..1 全局进度；NaN 表示没有在翻。 */
    private float progress = Float.NaN;
    private long totalMs = FLIP_MS;
    private ValueAnimator anim;
    private Motion.Spring weight;

    public FlipNumber(Context c) {
        super(c);
        textPaint.setTextAlign(Paint.Align.CENTER);
        textPaint.setTypeface(Typeface.create(Typeface.MONOSPACE, Typeface.BOLD));
        seamPaint.setStrokeWidth(Math.max(1f, getResources().getDisplayMetrics().density * 1.2f));
        shadePaint.setColor(0x22000000);
        setLayerType(LAYER_TYPE_HARDWARE, null);
    }

    public void setRange(int min, int max) {
        this.min = min;
        this.max = Math.max(max, min + 1);
        this.digits = String.valueOf(this.max).length();
        invalidate();
    }

    public void setValue(int v) {
        String next = String.valueOf(Math.max(min, Math.min(max, v)));
        if (next.equals(text)) return;
        prevText = text;
        text = next;
        if (!Motion.enabled(getContext())) {
            progress = Float.NaN;
            invalidate();
            return;
        }
        cancelAnim();
        totalMs = FLIP_MS + STAGGER_MS * Math.max(0, digits - 1);
        anim = ValueAnimator.ofFloat(0f, 1f);
        anim.setDuration(totalMs);
        anim.setInterpolator(new android.view.animation.LinearInterpolator());
        anim.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            @Override
            public void onAnimationUpdate(ValueAnimator a) {
                progress = (float) a.getAnimatedValue();
                invalidate();
            }
        });
        anim.addListener(new Animator.AnimatorListener() {
            @Override
            public void onAnimationStart(Animator a) {
            }

            @Override
            public void onAnimationEnd(Animator a) {
                progress = Float.NaN;
                invalidate();
                bump();
            }

            @Override
            public void onAnimationCancel(Animator a) {
            }

            @Override
            public void onAnimationRepeat(Animator a) {
            }
        });
        anim.start();
    }

    /** 翻完之后整块轻轻回弹一下（有重量的感觉）。 */
    private void bump() {
        if (weight != null) weight.stop();
        weight = Motion.spring(0.985f, 1f, 1.6f, true, new Motion.OnSpring() {
            @Override
            public void onValue(float value) {
                setScaleY(Math.min(1f, value));
                setScaleX(1f);
            }

            @Override
            public void onEnd(float value) {
                setScaleX(1f);
                setScaleY(1f);
            }
        });
    }

    private void cancelAnim() {
        if (anim != null) {
            anim.cancel();
            anim = null;
        }
    }

    @Override
    protected void onMeasure(int wSpec, int hSpec) {
        int h = resolveSize(Ui.dp(getContext(), 58), hSpec);
        float tileW = tileWidth(h);
        int gap = Ui.dp(getContext(), 5);
        int width = Math.round(digits * tileW + (digits - 1) * gap) + Ui.dp(getContext(), 2);
        setMeasuredDimension(resolveSize(width, wSpec), h);
    }

    private float tileWidth(int h) {
        return Math.max(Ui.dp(getContext(), 20), (h - Ui.dp(getContext(), 8)) * 0.70f);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        String padded = pad(text);
        String paddedPrev = pad(prevText);
        int h = getHeight();
        float tileH = h - Ui.dp(getContext(), 8);
        float tileW = tileWidth(h);
        float top = (h - tileH) / 2f;
        int gap = Ui.dp(getContext(), 5);
        float totalW = digits * tileW + (digits - 1) * gap;
        float left = (getWidth() - totalW) / 2f;
        float seamY = top + tileH / 2f;

        int radius = Ui.dp(getContext(), 18);       // 与卡片同一档大圆角
        textPaint.setTextSize(tileH * 0.62f);
        Paint.FontMetrics fm = textPaint.getFontMetrics();
        float baseline = seamY - (fm.ascent + fm.descent) / 2f;

        boolean animating = !Float.isNaN(progress);
        int total = Math.round(totalMs);

        for (int i = 0; i < digits; i++) {
            float x = left + i * (tileW + gap);
            rect.set(x, top, x + tileW, top + tileH);

            // 色块
            tilePaint.setColor(Ui.alpha(Ui.blend(Ui.CARD, Ui.TEXT, 0.06f), Ui.STYLE_IOS ? 0.85f : 1f));
            canvas.drawRoundRect(rect, radius, radius, tilePaint);
            tilePaint.setStyle(Paint.Style.STROKE);
            tilePaint.setStrokeWidth(Math.max(1f, getResources().getDisplayMetrics().density));
            tilePaint.setColor(Ui.alpha(Ui.TEXT, 0.10f));
            canvas.drawRoundRect(rect, radius, radius, tilePaint);
            tilePaint.setStyle(Paint.Style.FILL);

            // 中间接缝
            seamPaint.setColor(Ui.alpha(Ui.TEXT, 0.12f));
            canvas.drawLine(x + radius * 0.4f, seamY, x + tileW - radius * 0.4f, seamY, seamPaint);

            char cur = padded.charAt(i);
            char old = paddedPrev.charAt(i);
            if (cur == ' ') continue;

            // 该数位的本地进度（带错峰）
            float local = -1f;
            if (animating) {
                float elapsed = progress * total - i * STAGGER_MS;
                if (elapsed > 0f) local = Math.min(1f, elapsed / FLIP_MS);
            }

            if (local < 0f || cur == old || !animating) {
                drawDigit(canvas, cur, x + tileW / 2f, baseline);
                continue;
            }

            float cx = x + tileW / 2f;
            if (local < 0.5f) {
                // ① 旧数字：整块先画，再把上半片按 EASE_IN 压扁 + 加阴影
                drawDigit(canvas, old, cx, baseline);
                float k = 1f - EASE_IN.getInterpolation(local * 2f);
                canvas.save();
                clip.set(Math.round(rect.left), Math.round(rect.top),
                        Math.round(rect.right), Math.round(seamY));
                canvas.clipRect(clip);
                canvas.scale(1f, Math.max(0.04f, k), cx, seamY);
                drawDigit(canvas, old, cx, baseline);
                shadePaint.setAlpha((int) (0x33 * Math.min(1f, local * 2f)));
                canvas.drawRect(rect, shadePaint);
                canvas.restore();
            } else {
                // ② 新数字：上半片静态；下半片按 EASE_BACK 展开（过冲 = 曲线感）
                drawDigit(canvas, cur, cx, baseline);
                float k = EASE_BACK.getInterpolation((local - 0.5f) * 2f);
                canvas.save();
                clip.set(Math.round(rect.left), Math.round(seamY),
                        Math.round(rect.right), Math.round(rect.bottom));
                canvas.clipRect(clip);
                canvas.scale(1f, Math.max(0.04f, Math.min(1.12f, k)), cx, seamY);
                drawDigit(canvas, cur, cx, baseline);
                shadePaint.setAlpha((int) (0x33 * (1f - Math.min(1f, (local - 0.5f) * 2f))));
                canvas.drawRect(rect, shadePaint);
                canvas.restore();
            }
        }
    }

    private void drawDigit(Canvas canvas, char ch, float cx, float baseline) {
        textPaint.setColor(Ui.TEXT);
        canvas.drawText(String.valueOf(ch), cx, baseline, textPaint);
    }

    /** 左侧补空格，保证宽度不变。 */
    private String pad(String s) {
        StringBuilder sb = new StringBuilder();
        for (int i = s.length(); i < digits; i++) sb.append(' ');
        sb.append(s);
        return sb.toString();
    }
}
