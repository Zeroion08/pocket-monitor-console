package com.pocket.mimonitor;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewParent;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

/**
 * 滑动胶囊分段控件。
 *
 * <p>所有"切换同类配置"的选项都放这里：点击某一格，选中胶囊会**带弹簧惯性**从旧位置滑到新位置
 * （多行时是斜向滑动）。单行时外面还有一条圆角轨道，像 iOS 的分段控件。
 *
 * <p>兼容原来的接线方式：子 View 仍然是 TextView，{@code collectChips()} 能正常收集，
 * 点击监听仍由调用方设置在 TextView 上；选中态通过 {@link #select(int)} /
 * {@link #selectChip(TextView)} 驱动。
 */
public class Segmented extends LinearLayout {

    private final List<TextView> chips = new ArrayList<>();
    private final int perRow;
    private int selected;
    private boolean singleRow;

    private final Paint trackPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint pillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF pill = new RectF();
    private final RectF fromRect = new RectF();
    private final RectF toRect = new RectF();
    private final RectF track = new RectF();
    private final RectF tmp = new RectF();

    private boolean inited;
    private float progress = 1f;
    private Motion.Spring anim;

    public Segmented(Context c, String[] labels, int selectedIndex, int perRow) {
        super(c);
        this.perRow = Math.max(1, perRow);
        singleRow = this.perRow >= labels.length;
        setOrientation(singleRow ? HORIZONTAL : VERTICAL);

        int pad = Ui.dp(c, 3);
        setPadding(pad, pad, pad, pad);
        trackPaint.setColor(Ui.BTN_SECONDARY);
        // 列数多（4 列以上）时缩小胶囊：内边距、字号、高度都降一档，保证一行放下
        boolean compact = this.perRow >= 4;
        int hPad = Ui.dp(c, compact ? 4 : 8);
        int vPad = Ui.dp(c, compact ? 7 : 9);
        int textSp = compact ? 12 : 13;
        int minH = Ui.dp(c, compact ? 34 : 36);

        LinearLayout row = null;
        for (int i = 0; i < labels.length; i++) {
            if (!singleRow && i % this.perRow == 0) {
                row = new LinearLayout(c);
                row.setOrientation(HORIZONTAL);
                row.setGravity(Gravity.CENTER_VERTICAL);
                LayoutParams rlp = new LayoutParams(
                        LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
                if (i > 0) rlp.topMargin = Ui.dp(c, 8);
                addView(row, rlp);
            }
            TextView t = new TextView(c);
            t.setText(labels[i]);
            t.setGravity(Gravity.CENTER);
            t.setTextSize(TypedValue.COMPLEX_UNIT_SP, textSp);
            t.setSingleLine(true);
            t.setEllipsize(TextUtils.TruncateAt.END);
            t.setIncludeFontPadding(false);
            t.setPadding(hPad, vPad, hPad, vPad);
            t.setMinHeight(minH);
            chips.add(t);

            LayoutParams lp = new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f);
            boolean lastInRow = (i % this.perRow == this.perRow - 1) || i == labels.length - 1;
            lp.rightMargin = (singleRow || lastInRow) ? 0 : Ui.dp(c, 8);
            if (singleRow) {
                if (i > 0) lp.leftMargin = Ui.dp(c, 4);
                addView(t, lp);
            } else {
                row.addView(t, lp);
            }
        }
        // 最后一行补空位，保证列宽一致
        if (!singleRow && row != null) {
            int filled = labels.length % this.perRow;
            if (filled != 0) {
                for (int k = filled; k < this.perRow; k++) {
                    View spacer = new View(c);
                    LayoutParams slp = new LayoutParams(0, 1, 1f);
                    slp.rightMargin = (k == this.perRow - 1) ? 0 : Ui.dp(c, 8);
                    row.addView(spacer, slp);
                }
            }
        }
        selected = Math.max(0, Math.min(labels.length - 1, selectedIndex));
        style();
        pillPaint.setColor(Ui.BTN_PRIMARY);
    }

    private void style() {
        for (int i = 0; i < chips.size(); i++) {
            TextView t = chips.get(i);
            boolean on = i == selected;
            t.setTextColor(on ? Color.WHITE : Ui.BTN_TEXT);
            t.setTypeface(on ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
        }
    }

    public int getSelectedIndex() {
        return selected;
    }

    /** 按子项选择（带动画）。 */
    public void selectChip(TextView chip) {
        int idx = chips.indexOf(chip);
        if (idx >= 0) select(idx);
    }

    /** 选择第 idx 项：胶囊带弹簧惯性滑过去。 */
    public void select(int idx) {
        if (idx < 0 || idx >= chips.size() || idx == selected) return;
        chipRect(selected, fromRect);
        selected = idx;
        style();
        chipRect(selected, toRect);
        if (!inited || !Motion.enabled(getContext())) {
            pill.set(toRect);
            progress = 1f;
            invalidate();
            return;
        }
        progress = 0f;
        if (anim != null) anim.stop();
        anim = Motion.spring(0f, 1f, 2.6f, true, new Motion.OnSpring() {
            @Override
            public void onValue(float value) {
                progress = Math.max(-0.25f, Math.min(1.25f, value));
                lerpPill();
                invalidate();
            }

            @Override
            public void onEnd(float value) {
                progress = 1f;
                lerpPill();
                anim = null;   // 结束后允许布局变化时重新贴合
                invalidate();
            }
        });
    }

    private void lerpPill() {
        pill.set(
                fromRect.left + (toRect.left - fromRect.left) * progress,
                fromRect.top + (toRect.top - fromRect.top) * progress,
                fromRect.right + (toRect.right - fromRect.right) * progress,
                fromRect.bottom + (toRect.bottom - fromRect.bottom) * progress);
    }

    /** 取第 idx 个选项在自身坐标系里的矩形。 */
    private void chipRect(int idx, RectF out) {
        out.setEmpty();
        if (idx < 0 || idx >= chips.size()) return;
        TextView t = chips.get(idx);
        float x = t.getLeft(), y = t.getTop();
        ViewParent p = t.getParent();
        if (p instanceof View && p != this) {
            x += ((View) p).getLeft();
            y += ((View) p).getTop();
        }
        out.set(x, y, x + t.getWidth(), y + t.getHeight());
    }

    @Override
    protected void dispatchDraw(Canvas canvas) {
        if (!chips.isEmpty()) {
            if (!inited || anim == null) {
                // 首次布局 / 布局变化后：直接贴到目标位置
                chipRect(selected, tmp);
                if (!tmp.isEmpty()) pill.set(tmp);
                if (!inited) {
                    inited = true;
                    progress = 1f;
                }
            }
            // 下层轨道框：
            //   单行 → 整条胶囊；
            //   多行 → 每一行各自一条胶囊（行之间断开），圆角 = 行高一半，
            //          和选中胶囊的圆角完全一致，不会再"圆角不适配"。
            if (singleRow) {
                track.set(getPaddingLeft(), getPaddingTop(),
                        getWidth() - getPaddingRight(), getHeight() - getPaddingBottom());
                float rr = track.height() / 2f;
                canvas.drawRoundRect(track, rr, rr, trackPaint);
            } else {
                for (int i = 0; i < getChildCount(); i++) {
                    View row = getChildAt(i);
                    if (row == null || row.getVisibility() != View.VISIBLE) continue;
                    track.set(getPaddingLeft(), row.getTop(),
                            getWidth() - getPaddingRight(), row.getBottom());
                    if (track.isEmpty()) continue;
                    float rr = track.height() / 2f;
                    canvas.drawRoundRect(track, rr, rr, trackPaint);
                }
            }
            if (!pill.isEmpty()) {
                float pr = pill.height() / 2f;
                canvas.drawRoundRect(pill, pr, pr, pillPaint);
            }
        }
        super.dispatchDraw(canvas);
    }
}
