package com.pocket.mimonitor;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;

/**
 * 圆环方向触控板（iOS 风格圆盘）：
 * - 点按上/右/下/左四个扇区 → 对应方向键；点按中心 → OK
 * - 手指绕圈滑动 → 模拟齿轮，每约 16° 一格，发 DPAD_UP/DOWN 翻页，每格轻微振动
 */
public class CirclePad extends View {

    public interface Listener {
        void onKey(String keyName);
    }

    /** 齿轮一格的弧度（≈16°）。 */
    private static final float STEP = 0.28f;
    /** 连发节流：按键间至少间隔（ms），振动不受限（每格都振）。 */
    private static final long MIN_EMIT_INTERVAL = 70;
    private static final long TAP_TIMEOUT = 500;

    private static final String[] KEYS = {
            "KEYCODE_DPAD_UP", "KEYCODE_DPAD_RIGHT",
            "KEYCODE_DPAD_DOWN", "KEYCODE_DPAD_LEFT"
    };

    private Listener listener;
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint text = new Paint(Paint.ANTI_ALIAS_FLAG);

    /** 0=上 1=右 2=下 3=左 4=OK；-1=未按下。 */
    private int pressedZone = -1;
    private boolean rotating;
    private float lastAngle, accum, currentAngle;
    private float startX, startY;
    private long downTime, lastEmit;
    private final int touchSlop;
    /** 构建时所在页面的主色（之后全局主色会被还原，所以这里要记住）。 */
    private final int hue;

    public CirclePad(Context c) {
        super(c);
        touchSlop = ViewConfiguration.get(c).getScaledTouchSlop();
        hue = Ui.ACCENT;
        line.setStyle(Paint.Style.STROKE);
        line.setStrokeWidth(Ui.dp(c, 2));
        text.setTextAlign(Paint.Align.CENTER);
        text.setTypeface(Typeface.DEFAULT_BOLD);
    }

    public void setListener(Listener l) {
        this.listener = l;
    }

    @Override
    protected void onMeasure(int widthSpec, int heightSpec) {
        int w = MeasureSpec.getSize(widthSpec);
        if (w == 0) w = Ui.dp(getContext(), 280);
        setMeasuredDimension(w, w);   // 正方形
    }

    @Override
    protected void onDraw(Canvas canvas) {
        float cx = getWidth() / 2f, cy = getHeight() / 2f;
        float outerR = Math.min(cx, cy) - Ui.dp(getContext(), 6);
        float innerR = outerR * 0.38f;

        // 外圈底
        fill.setColor(Ui.CARD_ALT);
        canvas.drawCircle(cx, cy, outerR, fill);
        line.setColor(Ui.LINE);
        canvas.drawCircle(cx, cy, outerR, line);

        // 36 格刻度环（每 10°）：旋转时指针附近那格点亮，做出机械旋钮的刻度感
        float tickW = Ui.dp(getContext(), 2);
        line.setStrokeWidth(Math.max(1, Ui.dp(getContext(), 1)));
        for (int i = 0; i < 36; i++) {
            double a = Math.toRadians(-90 + i * 10);
            boolean hot = rotating && Math.abs(angleDelta((float) a, currentAngle)) < Math.toRadians(6);
            line.setColor(hot ? hue : Ui.LINE);
            float r1 = outerR * (hot ? 0.90f : 0.95f);
            float r2 = outerR * 0.985f;
            canvas.drawLine(
                    cx + r1 * (float) Math.cos(a), cy + r1 * (float) Math.sin(a),
                    cx + r2 * (float) Math.cos(a), cy + r2 * (float) Math.sin(a), line);
        }
        line.setStrokeWidth(tickW);

        // 四个扇区
        RectF big = new RectF(cx - outerR, cy - outerR, cx + outerR, cy + outerR);
        RectF small = new RectF(cx - innerR, cy - innerR, cx + innerR, cy + innerR);
        String[] labels = {"上", "右", "下", "左"};
        text.setTextSize(Ui.dp(getContext(), 15));
        Paint.FontMetrics fm = text.getFontMetrics();
        for (int i = 0; i < 4; i++) {
            float start = -135f + 90f * i;
            Path p = new Path();
            p.arcTo(big, start, 90f);
            p.arcTo(small, start + 90f, -90f);
            p.close();
            fill.setColor(pressedZone == i ? hue : Ui.CARD_ALT);
            canvas.drawPath(p, fill);
            text.setColor(pressedZone == i ? Color.WHITE : Ui.TEXT);
            float mid = (float) Math.toRadians(start + 45f);
            float lr = (innerR + outerR) / 2f;
            canvas.drawText(labels[i],
                    cx + lr * (float) Math.cos(mid),
                    cy + lr * (float) Math.sin(mid) - (fm.ascent + fm.descent) / 2f,
                    text);
        }

        // 中心 OK
        fill.setColor(pressedZone == 4 ? hue : Ui.LINE);
        canvas.drawCircle(cx, cy, innerR, fill);
        text.setColor(pressedZone == 4 ? Color.WHITE : Ui.TEXT);
        text.setTextSize(Ui.dp(getContext(), 16));
        fm = text.getFontMetrics();
        canvas.drawText("OK", cx, cy - (fm.ascent + fm.descent) / 2f, text);

        // 转动指示点
        if (rotating) {
            fill.setColor(hue);
            float mr = (innerR + outerR) / 2f;
            canvas.drawCircle(
                    cx + mr * (float) Math.cos(currentAngle),
                    cy + mr * (float) Math.sin(currentAngle),
                    Ui.dp(getContext(), 5), fill);
        }
    }

    @Override
    public boolean onTouchEvent(MotionEvent ev) {
        float cx = getWidth() / 2f, cy = getHeight() / 2f;
        float x = ev.getX(), y = ev.getY();

        switch (ev.getActionMasked()) {
            case MotionEvent.ACTION_DOWN: {
                float dx = x - cx, dy = y - cy;
                float outerR = Math.min(cx, cy);
                if (Math.sqrt(dx * dx + dy * dy) > outerR) return false;
                startX = x;
                startY = y;
                downTime = System.currentTimeMillis();
                lastAngle = (float) Math.atan2(dy, dx);
                currentAngle = lastAngle;
                accum = 0;
                rotating = false;
                pressedZone = zoneAt(dx, dy);
                invalidate();
                return true;
            }
            case MotionEvent.ACTION_MOVE: {
                if (!rotating
                        && Math.hypot(x - startX, y - startY) > touchSlop * 1.5f) {
                    rotating = true;
                    pressedZone = -1;
                }
                if (rotating) {
                    float ang = (float) Math.atan2(y - cy, x - cx);
                    float d = ang - lastAngle;
                    while (d > Math.PI) d -= 2 * Math.PI;
                    while (d < -Math.PI) d += 2 * Math.PI;
                    lastAngle = ang;
                    currentAngle = ang;
                    accum += d;
                    while (accum >= STEP) {
                        accum -= STEP;
                        emitScroll(true);    // 顺时针 → 下
                    }
                    while (accum <= -STEP) {
                        accum += STEP;
                        emitScroll(false);   // 逆时针 → 上
                    }
                    invalidate();
                }
                return true;
            }
            case MotionEvent.ACTION_UP: {
                if (!rotating && pressedZone >= 0
                        && System.currentTimeMillis() - downTime < TAP_TIMEOUT) {
                    if (pressedZone == 4) {
                        Haptics.confirm();
                        send("KEYCODE_DPAD_CENTER");
                    } else {
                        Haptics.tap();
                        send(KEYS[pressedZone]);
                    }
                }
                pressedZone = -1;
                rotating = false;
                invalidate();
                return true;
            }
            case MotionEvent.ACTION_CANCEL: {
                pressedZone = -1;
                rotating = false;
                invalidate();
                return true;
            }
            default:
                return true;
        }
    }

    /** 两个弧度之间的最短夹角（-π..π）。 */
    private static float angleDelta(float a, float b) {
        float d = a - b;
        while (d > Math.PI) d -= 2 * Math.PI;
        while (d < -Math.PI) d += 2 * Math.PI;
        return d;
    }

    private int zoneAt(float dx, float dy) {
        if (Math.sqrt(dx * dx + dy * dy) <= Math.min(getWidth(), getHeight()) / 2f * 0.38f) {
            return 4;   // 中心 OK
        }
        double deg = Math.toDegrees(Math.atan2(dy, dx));
        if (deg >= -45 && deg < 45) return 1;      // 右
        if (deg >= 45 && deg < 135) return 2;      // 下
        if (deg >= -135 && deg < -45) return 0;    // 上
        return 3;                                   // 左
    }

    private void emitScroll(boolean clockwise) {
        Haptics.tick();   // 每格必振（齿轮感）
        long now = System.currentTimeMillis();
        if (now - lastEmit < MIN_EMIT_INTERVAL) return;
        lastEmit = now;
        send(clockwise ? "KEYCODE_DPAD_DOWN" : "KEYCODE_DPAD_UP");
    }

    private void send(String keyName) {
        if (listener != null) listener.onKey(keyName);
    }
}
