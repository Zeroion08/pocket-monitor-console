package com.pocket.mimonitor;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.view.View;
import android.animation.ValueAnimator;
import android.animation.Animator;

/**
 * 翻页时钟（split-flap）风格的大数字，但高度压缩，只占一条窄带。
 *
 * <p>外观：每位数字一块圆角色块，块中间有一道横向接缝（上下两半），数字等宽加粗。
 * 变化时做一次"上下翻页"：上半片先压扁，再用下半片展开新数字。
 *
 * <p>尺寸由布局高度决定（外面给 56dp 左右），总宽度按位数自适应，不会撑高页面。
 */
public class FlipNumber extends View {

    private final Paint tilePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint seamPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();
    private final Rect clip = new Rect();

    private int min = 0, max = 100;
    private String text = "0";
    private String prevText = "0";
    private int digits = 1;

    /** 0..1 翻页进度；-1 表示没有在翻。 */
    private float flip = -1f;
    private ValueAnimator anim;
    private boolean pending = false;

    public FlipNumber(android.content.Context c) {
        super(c);
        textPaint.setTextAlign(Paint.Align.CENTER);
        textPaint.setTypeface(Typeface.create(Typeface.MONOSPACE, Typeface.BOLD));
        seamPaint.setStrokeWidth(Math.max(1f, getResources().getDisplayMetrics().density * 1.2f));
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
            flip = -1f;
            invalidate();
            return;
        }
        cancelAnim();
        pending = true;
        anim = ValueAnimator.ofFloat(0f, 1f);
        anim.setDuration(Motion.FAST + 100);
        anim.setInterpolator(Motion.EASE_OUT);
        anim.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            @Override
            public void onAnimationUpdate(ValueAnimator a) {
                flip = (float) a.getAnimatedValue();
                invalidate();
            }
        });
        anim.addListener(new Animator.AnimatorListener() {
            @Override
            public void onAnimationStart(Animator a) {
                pending = false;
            }

            @Override
            public void onAnimationEnd(Animator a) {
                flip = -1f;
                invalidate();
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

        int radius = Ui.dp(getContext(), 12);
        textPaint.setTextSize(tileH * 0.62f);
        Paint.FontMetrics fm = textPaint.getFontMetrics();
        float baseline = seamY - (fm.ascent + fm.descent) / 2f;

        for (int i = 0; i < digits; i++) {
            float x = left + i * (tileW + gap);
            rect.set(x, top, x + tileW, top + tileH);

            // 色块：半透明玻璃片，压深一点点才像翻页牌
            tilePaint.setColor(Ui.alpha(Ui.blend(Ui.CARD, Ui.TEXT, 0.06f), Ui.STYLE_IOS ? 0.85f : 1f));
            canvas.drawRoundRect(rect, radius, radius, tilePaint);
            tilePaint.setStyle(Paint.Style.STROKE);
            tilePaint.setStrokeWidth(Math.max(1f, getResources().getDisplayMetrics().density));
            tilePaint.setColor(Ui.alpha(Ui.TEXT, 0.10f));
            canvas.drawRoundRect(rect, radius, radius, tilePaint);
            tilePaint.setStyle(Paint.Style.FILL);

            // 中间接缝（翻页牌的折线）
            seamPaint.setColor(Ui.alpha(Ui.TEXT, 0.12f));
            canvas.drawLine(x + radius * 0.4f, seamY, x + tileW - radius * 0.4f, seamY, seamPaint);

            char cur = padded.charAt(i);
            char old = paddedPrev.charAt(i);
            if (cur == ' ') continue;

            boolean changing = flip >= 0f && cur != old;
            if (!changing) {
                drawDigit(canvas, cur, x + tileW / 2f, baseline);
                continue;
            }

            // 翻页：前一半上半片压扁（旧数字），后一半下半片展开（新数字）
            if (flip < 0.5f) {
                float k = 1f - flip * 2f;
                drawDigit(canvas, old, x + tileW / 2f, baseline);          // 底片保持旧值
                // 上半片压扁
                canvas.save();
                clip.set(Math.round(rect.left), Math.round(rect.top),
                        Math.round(rect.right), Math.round(seamY));
                canvas.clipRect(clip);
                canvas.scale(1f, Math.max(0.05f, k), x + tileW / 2f, seamY);
                drawDigit(canvas, old, x + tileW / 2f, baseline);
                canvas.restore();
            } else {
                float k = (flip - 0.5f) * 2f;
                drawDigit(canvas, cur, x + tileW / 2f, baseline);          // 上半片已是新值
                canvas.save();
                clip.set(Math.round(rect.left), Math.round(seamY),
                        Math.round(rect.right), Math.round(rect.bottom));
                canvas.clipRect(clip);
                canvas.scale(1f, Math.max(0.05f, k), x + tileW / 2f, seamY);
                drawDigit(canvas, cur, x + tileW / 2f, baseline);
                canvas.restore();
            }
        }
    }

    private void drawDigit(Canvas canvas, char ch, float cx, float baseline) {
        textPaint.setColor(Ui.TEXT);
        canvas.drawText(String.valueOf(ch), cx, baseline, textPaint);
    }

    /** 左侧补空格，保证宽度不变（数字位数变化时不跳）。 */
    private String pad(String s) {
        StringBuilder sb = new StringBuilder();
        for (int i = s.length(); i < digits; i++) sb.append(' ');
        sb.append(s);
        return sb.toString();
    }
}
