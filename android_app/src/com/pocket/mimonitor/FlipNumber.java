package com.pocket.mimonitor;

import android.animation.Animator;
import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Camera;
import android.graphics.Canvas;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.view.View;
import android.view.animation.Interpolator;

/**
 * 翻页时钟（split-flap）风格的大数字。
 *
 * <p>翻的是**数字字形本身**：把某一位数字的字形按中间接缝切成上下两半，
 * 用 {@link Camera} 绕水平轴做 3D 折叠（带透视），不是翻一块矩形图层。
 *
 * <ul>
 *   <li>上半段：旧数字的上半片沿接缝向下折，边折边变暗</li>
 *   <li>下半段：新数字的下半片从接缝处展开，用 back-out 曲线带回弹</li>
 *   <li>多位数错峰 45ms，从左到右依次翻</li>
 *   <li>翻完整组数字轻微回弹（惯性）</li>
 * </ul>
 */
public class FlipNumber extends View {

    private static final long FLIP_MS = 380;
    private static final long STAGGER_MS = 45;

    /** 折叠到最大角度（90° 就完全立起来了）。 */
    private static final float FOLD_DEG = 82f;

    private static final Interpolator EASE_IN =
            new android.view.animation.AccelerateInterpolator(1.6f);
    private static final Interpolator EASE_BACK = new Motion.BackOutInterpolator(1.6f);

    private final Paint tilePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint seamPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();
    private final Rect glyph = new Rect();
    private final Rect clip = new Rect();
    private final Matrix matrix = new Matrix();
    private final Camera camera = new Camera();

    private int min = 0, max = 100;
    private String text = "0";
    private String prevText = "0";
    private int digits = 1;

    private float progress = Float.NaN;
    private long totalMs = FLIP_MS;
    private ValueAnimator anim;
    private Motion.Spring weight;

    public FlipNumber(Context c) {
        super(c);
        textPaint.setTextAlign(Paint.Align.CENTER);
        textPaint.setTypeface(Typeface.create(Typeface.MONOSPACE, Typeface.BOLD));
        seamPaint.setStrokeWidth(Math.max(1f, getResources().getDisplayMetrics().density * 1.2f));
        camera.setLocation(0f, 0f, -8f * getResources().getDisplayMetrics().density);
        setLayerType(LAYER_TYPE_SOFTWARE, null);   // Camera 矩阵需要软件层，否则可能不显示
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

    private void bump() {
        if (weight != null) weight.stop();
        weight = Motion.spring(0.99f, 1f, 1.4f, true, new Motion.OnSpring() {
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

        int radius = Ui.dp(getContext(), 18);
        textPaint.setTextSize(tileH * 0.62f);
        Paint.FontMetrics fm = textPaint.getFontMetrics();
        float baseline = seamY - (fm.ascent + fm.descent) / 2f;

        boolean animating = !Float.isNaN(progress);
        int total = Math.round(totalMs);

        for (int i = 0; i < digits; i++) {
            float x = left + i * (tileW + gap);
            rect.set(x, top, x + tileW, top + tileH);

            // 数字牌：只是背景，不参与翻页
            tilePaint.setColor(Ui.alpha(Ui.blend(Ui.CARD, Ui.TEXT, 0.06f), Ui.STYLE_IOS ? 0.85f : 1f));
            canvas.drawRoundRect(rect, radius, radius, tilePaint);
            tilePaint.setStyle(Paint.Style.STROKE);
            tilePaint.setStrokeWidth(Math.max(1f, getResources().getDisplayMetrics().density));
            tilePaint.setColor(Ui.alpha(Ui.TEXT, 0.10f));
            canvas.drawRoundRect(rect, radius, radius, tilePaint);
            tilePaint.setStyle(Paint.Style.FILL);

            seamPaint.setColor(Ui.alpha(Ui.TEXT, 0.12f));
            canvas.drawLine(x + radius * 0.4f, seamY, x + tileW - radius * 0.4f, seamY, seamPaint);

            char cur = padded.charAt(i);
            char old = paddedPrev.charAt(i);
            if (cur == ' ') continue;

            float local = -1f;
            if (animating) {
                float elapsed = progress * total - i * STAGGER_MS;
                if (elapsed > 0f) local = Math.min(1f, elapsed / FLIP_MS);
            }

            float cx = x + tileW / 2f;

            if (local < 0f || cur == old || !animating) {
                drawDigit(canvas, cur, cx, baseline);
                continue;
            }

            // 只取"数字字形"的范围，翻的是数字本身，不是矩形图层
            glyphRect(old, cx, baseline, glyph);

            if (local < 0.5f) {
                // 上半段：旧数字下半片先画出来（保持不动），上半片绕接缝向下折
                canvas.save();
                clip.set(Math.round(rect.left), Math.round(seamY),
                        Math.round(rect.right), Math.round(rect.bottom));
                canvas.clipRect(clip);
                drawDigit(canvas, old, cx, baseline);
                canvas.restore();

                float t = EASE_IN.getInterpolation(local * 2f);
                float deg = -FOLD_DEG * t;
                canvas.save();
                // 裁剪到"字形"的上半部分
                clip.set(glyph.left, glyph.top,
                        glyph.right, Math.min(Math.round(seamY), glyph.bottom));
                if (clip.isEmpty()) {
                    drawDigit(canvas, old, cx, baseline);
                    canvas.restore();
                    continue;
                }
                canvas.clipRect(clip);
                camera.save();
                camera.rotateX(deg);
                camera.getMatrix(matrix);
                camera.restore();
                matrix.preTranslate(-cx, -seamY);
                matrix.postTranslate(cx, seamY);
                canvas.concat(matrix);
                textPaint.setAlpha((int) (255 * (1f - 0.55f * t)));
                drawDigit(canvas, old, cx, baseline);
                textPaint.setAlpha(255);
                canvas.restore();
            } else {
                // 下半段：新数字上半片已经就位，下半片从接缝展开（带回弹）
                canvas.save();
                clip.set(Math.round(rect.left), Math.round(rect.top),
                        Math.round(rect.right), Math.round(seamY));
                canvas.clipRect(clip);
                drawDigit(canvas, cur, cx, baseline);
                canvas.restore();

                float t = Math.min(1f, EASE_BACK.getInterpolation((local - 0.5f) * 2f));
                float deg = -FOLD_DEG * (1f - t);
                canvas.save();
                clip.set(glyph.left, Math.max(Math.round(seamY), glyph.top), glyph.right, glyph.bottom);
                if (clip.isEmpty()) {
                    drawDigit(canvas, cur, cx, baseline);
                    canvas.restore();
                    continue;
                }
                canvas.clipRect(clip);
                camera.save();
                camera.rotateX(deg);
                camera.getMatrix(matrix);
                camera.restore();
                matrix.preTranslate(-cx, -seamY);
                matrix.postTranslate(cx, seamY);
                canvas.concat(matrix);
                textPaint.setAlpha((int) (255 * (0.45f + 0.55f * t)));
                drawDigit(canvas, cur, cx, baseline);
                textPaint.setAlpha(255);
                canvas.restore();
            }
        }
    }

    /** 取某一位数字字形的绝对边界（用于只裁剪字形本身，而不是整块矩形）。 */
    private void glyphRect(char ch, float cx, float baseline, Rect out) {
        textPaint.getTextBounds(String.valueOf(ch), 0, 1, out);
        // getTextBounds 是相对「基线原点」的坐标；画的时候以 cx 居中、baseline 为基线
        out.offset(Math.round(cx - out.exactCenterX()), Math.round(baseline));
    }

    private void drawDigit(Canvas canvas, char ch, float cx, float baseline) {
        textPaint.setColor(Ui.TEXT);
        canvas.drawText(String.valueOf(ch), cx, baseline, textPaint);
    }

    private String pad(String s) {
        StringBuilder sb = new StringBuilder();
        for (int i = s.length(); i < digits; i++) sb.append(' ');
        sb.append(s);
        return sb.toString();
    }
}
