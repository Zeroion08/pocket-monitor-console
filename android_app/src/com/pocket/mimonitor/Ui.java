package com.pocket.mimonitor;

import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;
import android.os.Build;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.TextView;

/** 纯代码构建 UI 的小工具（双风格：iOS 苹果风 / 经典橙色工业风，深浅均可切换）。 */
public final class Ui {

    /** 调色板（可切换）：applyTheme(light, ios) 在构建任何 UI 之前调用。 */
    public static int BG;
    public static int CARD;
    public static int CARD_ALT;
    public static int ACCENT;
    public static int TEXT;
    public static int SUB;
    public static int LINE;
    public static int NAV;

    /** 开关绿色/橙色（thumb）与淡色轨道；随风格切换。 */
    public static int SWITCH_ON;
    public static int SWITCH_TRACK;
    /** 语义色：红 / 绿 / 橙；随风格切换。 */
    public static int RED;
    public static int GREEN;
    public static int ORANGE;

    /**
     * 切换界面配色。light=浅色模式，ios=iOS 苹果风（false 为经典橙色工业风）。
     * 必须在构建任何 UI 之前调用。
     */
    public static void applyTheme(boolean light, boolean ios) {
        if (ios) {
            // iOS Human Interface 系统色
            if (light) {
                BG = Color.parseColor("#F2F2F7");        // systemGroupedBackground
                CARD = Color.parseColor("#FFFFFF");
                CARD_ALT = Color.parseColor("#E5E5EA");
                ACCENT = Color.parseColor("#007AFF");   // iOS 浅色系统蓝
                TEXT = Color.parseColor("#1C1C1E");
                SUB = Color.parseColor("#8E8E93");
                LINE = Color.parseColor("#D1D1D6");
                NAV = Color.parseColor("#F2F2F7");
            } else {
                BG = Color.parseColor("#000000");
                CARD = Color.parseColor("#1C1C1E");
                CARD_ALT = Color.parseColor("#2C2C2E");
                ACCENT = Color.parseColor("#0A84FF");
                TEXT = Color.parseColor("#FFFFFF");
                SUB = Color.parseColor("#98989E");
                LINE = Color.parseColor("#38383A");
                NAV = Color.parseColor("#1C1C1E");
            }
            SWITCH_ON = Color.parseColor("#34C759");
            SWITCH_TRACK = Color.parseColor("#5234C759");
            RED = Color.parseColor("#FF453A");
            GREEN = Color.parseColor("#32D74B");
            ORANGE = Color.parseColor("#FF9F0A");
        } else {
            // 经典橙色工业风
            if (light) {
                BG = Color.parseColor("#F2F3F5");
                CARD = Color.parseColor("#FFFFFF");
                CARD_ALT = Color.parseColor("#ECEEF1");
                ACCENT = Color.parseColor("#F2622F");
                TEXT = Color.parseColor("#1A1D21");
                SUB = Color.parseColor("#6B7280");
                LINE = Color.parseColor("#E2E4E8");
                NAV = Color.parseColor("#FFFFFF");
            } else {
                BG = Color.parseColor("#101216");
                CARD = Color.parseColor("#1B1E24");
                CARD_ALT = Color.parseColor("#242830");
                ACCENT = Color.parseColor("#F2622F");
                TEXT = Color.parseColor("#F3F4F6");
                SUB = Color.parseColor("#8C929D");
                LINE = Color.parseColor("#2C3038");
                NAV = Color.parseColor("#16191E");
            }
            SWITCH_ON = Color.parseColor("#F2622F");
            SWITCH_TRACK = Color.parseColor("#52F2622F");
            RED = Color.parseColor("#FF6B5F");
            GREEN = Color.parseColor("#20C46B");
            ORANGE = Color.parseColor("#D89614");
        }
    }

    private Ui() {
    }

    public static int dp(Context c, float v) {
        return (int) TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v,
                c.getResources().getDisplayMetrics());
    }

    public static LinearLayout card(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable d = new GradientDrawable();
        d.setColor(CARD);
        d.setCornerRadius(dp(c, 24));
        // 1px 发丝描边：让面板有边界，是"仪器感"最便宜的一步
        d.setStroke(Math.max(1, dp(c, 1)), LINE);
        l.setBackground(d);
        int p = dp(c, 16);
        l.setPadding(p, p, p, p);
        return l;
    }

    public static TextView text(Context c, String s, float sp, int color, boolean bold) {
        TextView t = new TextView(c);
        t.setText(s);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        t.setTextColor(color);
        if (bold) t.setTypeface(Typeface.DEFAULT_BOLD);
        return t;
    }

    public static TextView title(Context c, String s) {
        return text(c, s, 15, TEXT, true);
    }

    /** iOS Large Title：每页顶部大号粗标题。 */
    public static TextView largeTitle(Context c, String s) {
        TextView t = text(c, s, 27, TEXT, true);
        t.setPadding(dp(c, 2), dp(c, 10), dp(c, 2), dp(c, 4));
        return t;
    }

    public static TextView hint(Context c, String s) {
        return text(c, s, 12, SUB, false);
    }

    /**
     * 数值文本：等宽字形。多行/多块数值纵向对齐后，扫读速度明显快于比例字体，
     * 这是监控类界面"专业感"的主要来源之一（比加动效有效）。
     */
    public static TextView num(Context c, String s, float sp, int color, boolean bold) {
        TextView t = text(c, s, sp, color, bold);
        t.setTypeface(Typeface.create(Typeface.MONOSPACE, bold ? Typeface.BOLD : Typeface.NORMAL));
        return t;
    }

    /**
     * 按下反馈：按下缩到 96%（200ms 强缓出），松手用阻尼弹簧回弹。
     * 只加视觉，不吞事件 —— 点击监听照常工作。
     *
     * <p>兜底：如果宿主 View 不可点击（收不到 ACTION_UP），600ms 后也会自己弹回来，
     * 不会永久卡在缩小的状态。
     */
    public static void pressFeedback(final View v) {
        v.setOnTouchListener(new View.OnTouchListener() {
            private boolean down;
            private final Runnable safe = new Runnable() {
                @Override
                public void run() {
                    if (down) {
                        down = false;
                        bounceBack(v);
                    }
                }
            };

            @Override
            public boolean onTouch(View view, MotionEvent e) {
                switch (e.getActionMasked()) {
                    case MotionEvent.ACTION_DOWN:
                        down = true;
                        v.setScaleX(1f);
                        v.setScaleY(1f);
                        v.animate().scaleX(.96f).scaleY(.96f)
                                .setDuration(Motion.FAST)
                                .setInterpolator(Motion.EASE_OUT)
                                .start();
                        v.removeCallbacks(safe);
                        v.postDelayed(safe, 600);
                        break;
                    case MotionEvent.ACTION_UP:
                    case MotionEvent.ACTION_CANCEL:
                        down = false;
                        v.removeCallbacks(safe);
                        bounceBack(v);
                        break;
                    default:
                        break;
                }
                return false;   // 不消费事件，点击照常
            }
        });
    }

    /** 松手回弹：从 96% 弹簧回到 100%（带一点点过冲，手感更"活"）。 */
    private static void bounceBack(final View v) {
        v.animate().cancel();
        Motion.spring(.96f, 1f, 2.2f, Motion.enabled(v.getContext()),
                new Motion.OnSpring() {
                    @Override
                    public void onValue(float value) {
                        v.setScaleX(value);
                        v.setScaleY(value);
                    }

                    @Override
                    public void onEnd(float value) {
                        v.setScaleX(1f);
                        v.setScaleY(1f);
                    }
                });
    }

    /** 竖向页面容器（ScrollView 里的 LinearLayout）。 */
    public static LinearLayout page(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.VERTICAL);
        int p = dp(c, 14);
        l.setPadding(p, dp(c, 6), p, dp(c, 20));
        return l;
    }

    public static LinearLayout.LayoutParams cardLp(Context c) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = dp(c, 12);
        return lp;
    }

    public static void setCorner(View v, int color, int radiusPx) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(radiusPx);
        v.setBackground(d);
    }

    /** 胶囊按钮；选中态系统蓝底白字，未选中灰底浅字。 */
    public static TextView chip(Context c, String label, boolean selected) {
        TextView t = new TextView(c);
        t.setText(label);
        t.setGravity(Gravity.CENTER);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        t.setSingleLine(true);
        t.setEllipsize(android.text.TextUtils.TruncateAt.END);
        t.setIncludeFontPadding(false);
        t.setTypeface(selected ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
        t.setTextColor(selected ? Color.WHITE : SUB);
        t.setPadding(dp(c, 12), dp(c, 9), dp(c, 12), dp(c, 9));
        t.setMinWidth(dp(c, 62));
        t.setMinHeight(dp(c, 36));   // 选中加粗后高度不跳变
        setCorner(t, selected ? ACCENT : CARD_ALT, dp(c, 14));
        pressFeedback(t);
        return t;
    }

    /** 一排胶囊；返回容器，调用方负责给每个 child 设点击监听。 */
    public static LinearLayout chipRow(Context c, String[] labels, int selectedIndex) {
        LinearLayout row = new LinearLayout(c);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        for (int i = 0; i < labels.length; i++) {
            TextView chip = chip(c, labels[i], i == selectedIndex);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1);
            lp.rightMargin = i == labels.length - 1 ? 0 : dp(c, 8);
            row.addView(chip, lp);
        }
        return row;
    }

    /** 多行胶囊容器（每行 perRow 个，解决 5~6 个选项挤在一行的问题）。 */
    public static LinearLayout chipGrid(Context c, String[] labels,
                                        int selectedIndex, int perRow) {
        LinearLayout box = new LinearLayout(c);
        box.setOrientation(LinearLayout.VERTICAL);
        LinearLayout row = null;
        for (int i = 0; i < labels.length; i++) {
            if (i % perRow == 0) {
                row = new LinearLayout(c);
                row.setOrientation(LinearLayout.HORIZONTAL);
                row.setGravity(Gravity.CENTER_VERTICAL);
                LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT);
                if (i > 0) rlp.topMargin = dp(c, 8);
                box.addView(row, rlp);
            }
            TextView chip = chip(c, labels[i], i == selectedIndex);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1);
            // 边距只看列位置：最后一列（含占位）不带右边距，保证每行列宽一致
            lp.rightMargin = (i % perRow == perRow - 1) ? 0 : dp(c, 8);
            row.addView(chip, lp);
        }
        // 补齐最后一行的空位（占位与真实格子同边距，保证等宽不错位）
        if (row != null) {
            int filled = labels.length % perRow;
            if (filled != 0) {
                for (int k = filled; k < perRow; k++) {
                    View spacer = new View(c);
                    LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(
                            0, 1, 1);
                    slp.rightMargin = (k == perRow - 1) ? 0 : dp(c, 8);
                    row.addView(spacer, slp);
                }
            }
        }
        return box;
    }

    /** 带标题与数值的滑杆卡片。 */
    public static LinearLayout sliderCard(Context c, String label, int min, int max,
                                          int value, SeekBar.OnSeekBarChangeListener cb) {
        LinearLayout card = card(c);
        card.setClipToPadding(false);   // 允许滑块圆点画进卡片内边距，极值不被裁
        LinearLayout head = new LinearLayout(c);
        head.setOrientation(LinearLayout.HORIZONTAL);
        head.setGravity(Gravity.CENTER_VERTICAL);
        TextView name = title(c, label);
        head.addView(name, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        final TextView val = num(c, String.valueOf(value), 14, ACCENT, true);
        head.addView(val);
        card.addView(head);

        SeekBar bar = new SeekBar(c);
        bar.setMax(max - min);
        bar.setProgress(value - min);
        int thumbPad = dp(c, 14);
        bar.setPadding(thumbPad, dp(c, 12), thumbPad, dp(c, 2));
        // iOS UISlider 风格：白色大圆点 + 细描边
        GradientDrawable thumbD = new GradientDrawable();
        thumbD.setShape(GradientDrawable.OVAL);
        thumbD.setColor(Color.WHITE);
        thumbD.setStroke(dp(c, 1), LINE);
        thumbD.setSize(dp(c, 23), dp(c, 23));
        bar.setThumb(thumbD);
        bar.setProgressTintList(android.content.res.ColorStateList.valueOf(ACCENT));
        bar.setProgressBackgroundTintList(
                android.content.res.ColorStateList.valueOf(LINE));
        bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar s, int p, boolean fromUser) {
                val.setText(String.valueOf(p + min));
            }

            @Override
            public void onStartTrackingTouch(SeekBar s) {
                if (cb != null) cb.onStartTrackingTouch(s);
            }

            @Override
            public void onStopTrackingTouch(SeekBar s) {
                if (cb != null) cb.onStopTrackingTouch(s);
            }
        });
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        blp.leftMargin = -thumbPad;    // 抵消滑块留白，轨道与文字左右对齐
        blp.rightMargin = -thumbPad;
        card.addView(bar, blp);
        card.setTag(bar);
        return card;
    }

    public static SeekBar barOf(LinearLayout card) {
        Object o = card.getTag();
        return o instanceof SeekBar ? (SeekBar) o : null;
    }

    public static TextView bigButton(Context c, String label, boolean primary) {
        TextView t = text(c, label, 15, primary ? Color.WHITE : TEXT, true);
        t.setGravity(Gravity.CENTER);
        t.setPadding(dp(c, 12), dp(c, 15), dp(c, 12), dp(c, 15));
        setCorner(t, primary ? ACCENT : CARD_ALT, dp(c, 22));   // iOS 胶囊按钮
        pressFeedback(t);
        return t;
    }

    /** 紧凑按钮（遥控页用）：更小内边距与字号，一屏塞下方向圆盘。 */
    public static TextView compactButton(Context c, String label, boolean primary) {
        TextView t = text(c, label, 13, primary ? Color.WHITE : TEXT, true);
        t.setGravity(Gravity.CENTER);
        t.setPadding(dp(c, 8), dp(c, 11), dp(c, 8), dp(c, 11));
        setCorner(t, primary ? ACCENT : CARD_ALT, dp(c, 16));
        pressFeedback(t);
        return t;
    }

    public static View divider(Context c) {
        View v = new View(c);
        v.setBackgroundColor(LINE);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Math.max(1, dp(c, 1)));
        lp.topMargin = dp(c, 12);
        lp.bottomMargin = dp(c, 12);
        v.setLayoutParams(lp);
        return v;
    }
}
