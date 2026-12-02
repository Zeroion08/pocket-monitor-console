package com.pocket.mimonitor;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.View;
import android.widget.CompoundButton;

/**
 * iOS 风格开关（UISwitch 比例：51×31 dp，白旋钮 + 主色轨道）。
 *
 * <p>继承 {@link CompoundButton}，所以 setChecked / isChecked /
 * setOnCheckedChangeListener 的用法与原来的 {@code android.widget.Switch} 完全一致，
 * 调用点不用改。开/关切换时用 {@link Motion} 的阻尼弹簧做过渡，并带一次触感反馈。
 */
public class IosSwitch extends CompoundButton {

    private final Paint trackPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint knobPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint shadowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();

    /** 0 = 关，1 = 开（弹簧动画驱动，可能短暂越界一点，画的时候夹紧）。 */
    private float pos;
    private Motion.Spring anim;
    /** 是否是用户手指拨动的（启动时程序回填状态不应该振动）。 */
    private boolean userTouch;

    public IosSwitch(Context c) {
        super(c);
        setClickable(true);
        setFocusable(true);
        // 去掉 Button 自带的背景与内边距，否则会盖在自绘的开关下面
        setBackground(null);
        setPadding(0, 0, 0, 0);
        setMinWidth(0);
        setMinHeight(0);
        knobPaint.setColor(Color.WHITE);
        shadowPaint.setColor(0x33000000);
        pos = isChecked() ? 1f : 0f;
    }

    @Override
    protected void onMeasure(int widthSpec, int heightSpec) {
        int w = Ui.dp(getContext(), 51);
        int h = Ui.dp(getContext(), 31);
        setMeasuredDimension(resolveSize(w, widthSpec), resolveSize(h, heightSpec));
    }

    @Override
    public void setChecked(boolean checked) {
        boolean changed = checked != isChecked();
        super.setChecked(checked);
        if (!changed) return;
        if (userTouch) Haptics.tap();   // 只有手指拨动才振；程序回填状态不振
        animateTo(checked ? 1f : 0f);
    }

    @Override
    public boolean onTouchEvent(android.view.MotionEvent e) {
        if (e.getActionMasked() == android.view.MotionEvent.ACTION_DOWN) {
            userTouch = true;
        }
        return super.onTouchEvent(e);
    }

    private void animateTo(float target) {
        if (anim != null) anim.stop();
        float from = pos;
        anim = Motion.spring(from, target, (target - from) * 12f,
                Motion.enabled(getContext()), new Motion.OnSpring() {
                    @Override
                    public void onValue(float value) {
                        pos = value;
                        invalidate();
                    }

                    @Override
                    public void onEnd(float value) {
                        pos = value;
                        invalidate();
                    }
                });
    }

    /**
     * 兼容原来 {@code android.widget.Switch} 的调用点：自绘开关自己决定颜色，
     * 这两个方法保留为空实现，避免调用方改动。
     */
    public void setThumbTintList(android.content.res.ColorStateList tint) {
        invalidate();
    }

    /** 兼容 android.widget.Switch 的调用点（同上）。 */
    public void setTrackTintList(android.content.res.ColorStateList tint) {
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        float w = getWidth(), h = getHeight();
        if (w <= 0 || h <= 0) return;
        float p = Math.max(0f, Math.min(1f, pos));
        float inset = Ui.dp(getContext(), 1);
        float r = (h - inset * 2) / 2f;

        // 轨道：关 = 灰，开 = iOS 绿（经典主题下是橙），按 pos 插值
        trackPaint.setColor(Ui.blend(Ui.CARD_ALT, Ui.SWITCH_ON, p));
        rect.set(inset, inset, w - inset, h - inset);
        canvas.drawRoundRect(rect, r, r, trackPaint);

        // 旋钮：直径比轨道略小，带一圈很淡的投影
        float kr = r - Ui.dp(getContext(), 2);
        float margin = Ui.dp(getContext(), 3);
        float travel = w - inset * 2 - kr * 2 - margin * 2;
        float cx = inset + margin + kr + Math.max(0f, travel) * p;
        canvas.drawCircle(cx, h / 2f, kr + Ui.dp(getContext(), 1), shadowPaint);
        canvas.drawCircle(cx, h / 2f, kr, knobPaint);
    }
}
