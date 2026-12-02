package com.pocket.mimonitor;

import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.animation.Animator;
import android.animation.AnimatorSet;
import android.animation.ObjectAnimator;
import android.animation.ValueAnimator;
import android.content.res.ColorStateList;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.LayerDrawable;
import android.graphics.drawable.RippleDrawable;
import android.graphics.drawable.StateListDrawable;
import android.os.Build;
import android.util.TypedValue;
import java.util.WeakHashMap;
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
    /** 主题自带的主色（applyTheme 决定），切页临时换色后用它还原。 */
    public static int THEME_ACCENT;

    /** 六个页面各自的主色（取自 core-freq-monitor 的低饱和色系）。 */
    private static final int[] HUES_LIGHT = {
            0xFFD9744F,   // 0 主控台 · 暖橙
            0xFF9A7AA8,   // 1 画面   · 柔紫
            0xFFC08A4A,   // 2 游戏   · 琥珀
            0xFF6F9A6A,   // 3 遥控   · 柔绿
            0xFF5F8C8C,   // 4 信号源 · 柔青
            0xFF8B857C,   // 5 设置   · 暖灰
    };
    private static final int[] HUES_DARK = {
            0xFF7EA5D8,   // 0 主控台
            0xFF9D7CC4,   // 1 画面
            0xFFD8A066,   // 2 游戏
            0xFF6FB06F,   // 3 遥控
            0xFF6FB0B0,   // 4 信号源
            0xFF9A9AA4,   // 5 设置
    };
    /** 当前是否深色主题（决定用哪套色相）。 */
    private static boolean DARK;
    /** 是否 iOS 磨砂风格（false = 经典橙色工业风）。决定圆角、透明度、背景。 */
    public static boolean STYLE_IOS = true;

    /** 当前是否深色主题（给 Backdrop 等需要按主题走不同分支的地方用）。 */
    public static boolean isDark() {
        return DARK;
    }

    /** 取第 i 页的主色。 */
    public static int pageHue(int i) {
        int[] hue = DARK ? HUES_DARK : HUES_LIGHT;
        return hue[((i % hue.length) + hue.length) % hue.length];
    }

    /** 把当前主色切成第 i 页（在构建该页 UI 之前调用）。 */
    public static void usePageHue(int i) {
        // 色值本身取自监控项目，已经是低饱和，不再二次压灰
        setAccent(pageHue(i));
        CARD_TINT = 0;
    }

    /** 恢复主题主色（六页都构建完之后调用）。 */
    public static void restoreThemeAccent() {
        if (THEME_ACCENT != 0) setAccent(THEME_ACCENT);
        CARD_TINT = 0;
    }

    /** 换主色：同时把按钮渐变第二色算出来。 */
    public static void setAccent(int color) {
        ACCENT = color;
        ACCENT_2 = lighten(color, 0.16f);
    }

    /** 主色偏亮版本（按钮渐变用）。 */
    public static int ACCENT_2;

    /** 语义色：红 / 绿 / 橙；随风格切换。 */
    public static int RED;
    public static int GREEN;
    public static int ORANGE;

    /**
     * 切换界面配色。light=浅色模式，ios=iOS 苹果风（false 为经典橙色工业风）。
     * 必须在构建任何 UI 之前调用。
     */
    /**
     * 切换界面配色。色值直接取自 core-freq-monitor（电脑监控）那套奶油白/深空灰配色，
     * 它的主色本来就是低饱和的蓝 / 紫 / 琥珀，不会刺眼。
     *
     * @param light 浅色（奶油白）或深色（深空灰）
     * @param ios   iOS 风格走监控项目配色；经典风格保留原来的橙色工业风
     */
    public static void applyTheme(boolean light, boolean ios) {
        DARK = !light;
        STYLE_IOS = ios;
        if (ios) {
            if (light) {
                // 暖奶油底 + 暖橙点缀（参考图的低对比磨砂风）
                BG = Color.parseColor("#f6f1ea");
                CARD = Color.parseColor("#ffffff");
                CARD_ALT = Color.parseColor("#efe9e1");
                ACCENT = Color.parseColor("#d9744f");    // 暖橙
                TEXT = Color.parseColor("#2b2a27");
                SUB = Color.parseColor("#8b857c");
                LINE = Color.parseColor("#e8e0d5");
                NAV = Color.parseColor("#fbf8f4");
            } else {
                BG = Color.parseColor("#17161a");
                CARD = Color.parseColor("#22212a");
                CARD_ALT = Color.parseColor("#312f39");
                ACCENT = Color.parseColor("#e08a63");    // 深色下的暖橙
                TEXT = Color.parseColor("#e9e9ec");
                SUB = Color.parseColor("#9a9aa4");
                LINE = Color.parseColor("#2a2a33");
                NAV = Color.parseColor("#1a1a20");
            }
            SWITCH_ON = Color.parseColor(light ? "#6f9a6a" : "#8fc48a");
            SWITCH_TRACK = Color.parseColor(light ? "#526f9a6a" : "#528fc48a");
            RED = Color.parseColor(light ? "#c0705f" : "#e09080");
            GREEN = Color.parseColor(light ? "#6f9a6a" : "#8fc48a");
            ORANGE = Color.parseColor(light ? "#d9744f" : "#e08a63");
        } else {
            // 经典橙色工业风（保留原样，切换风格时用）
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
        THEME_ACCENT = ACCENT;
        ACCENT_2 = lighten(ACCENT, 0.16f);
        CARD_TINT = 0;
    }

    // ---------------- 颜色小工具 ----------------

    /** 在两色之间线性插值（t=0 取 a，t=1 取 b），忽略 alpha。 */
    public static int blend(int a, int b, float t) {
        t = Math.max(0f, Math.min(1f, t));
        int ar = (a >> 16) & 0xFF, ag = (a >> 8) & 0xFF, ab = a & 0xFF;
        int br = (b >> 16) & 0xFF, bg = (b >> 8) & 0xFF, bb = b & 0xFF;
        return Color.rgb(
                Math.round(ar + (br - ar) * t),
                Math.round(ag + (bg - ag) * t),
                Math.round(ab + (bb - ab) * t));
    }

    /** 往白色方向提亮（保持 alpha）。 */
    public static int lighten(int c, float t) {
        int rgb = blend(c, Color.WHITE, t);
        return (c & 0xFF000000) | (rgb & 0x00FFFFFF);
    }

    /** 往黑色方向压暗（保持 alpha）。 */
    public static int darken(int c, float t) {
        int rgb = blend(c, Color.BLACK, t);
        return (c & 0xFF000000) | (rgb & 0x00FFFFFF);
    }

    /** 加透明度。 */
    public static int alpha(int c, float a) {
        return (c & 0x00FFFFFF) | (Math.round(255 * Math.max(0f, Math.min(1f, a))) << 24);
    }

    /** 滑杆磁吸刻度（百分比）。拖动到这些位置会"咔"一下吸住，方便快速定位。 */
    private static final int[] DETENT_PCT = {20, 50, 75, 100};
    /** 进入吸附的窗口（进度格数）。 */
    private static final int DETENT_ENGAGE = 2;
    /** 脱离吸附需要的移动量（要大于 ENGAGE，形成"停顿"）。 */
    private static final int DETENT_RELEASE = 5;

    /** 卡片渐变轮换计数（同页内交替两级浓度，制造节奏）。 */
    private static int CARD_TINT;

    /**
     * 降低饱和度（保留色相与明度）。k=0 完全变灰，k=1 不变。
     * 纯色主色在深色界面里会"扎眼"，乘 0.5 左右最舒服。
     */
    public static int mute(int color, float k) {
        float[] hsv = new float[3];
        Color.colorToHSV(color, hsv);
        hsv[1] = Math.max(0f, Math.min(1f, hsv[1] * k));
        return Color.HSVToColor(Color.alpha(color), hsv);
    }

    /**
     * 卡片背景：照监控项目的做法 —— 卡片纯色 + 1px 细分线，只用极淡的顶部高光
     * 保留一点玻璃质感（不叠加色晕，奶油白底上会更干净）。
     */
    public static Drawable glassCard(Context c, int radiusPx) {
        if (!STYLE_IOS) {
            // 经典工业风：不透明卡片 + 细描边 + 小圆角
            GradientDrawable flat = new GradientDrawable();
            flat.setColor(CARD);
            flat.setCornerRadius(radiusPx);
            flat.setStroke(Math.max(1, dp(c, 1)), LINE);
            return flat;
        }
        // 磨砂玻璃：半透明面板 + 白色发丝边 + 顶部高光（背景色斑会透出来）
        GradientDrawable base = new GradientDrawable();
        base.setColor(alpha(CARD, DARK ? 0.72f : 0.68f));
        base.setCornerRadius(radiusPx);
        base.setStroke(Math.max(1, dp(c, 1)), alpha(0xFFFFFFFF, DARK ? 0.10f : 0.75f));

        GradientDrawable sheen = new GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{alpha(0xFFFFFFFF, DARK ? 0.06f : 0.35f), Color.TRANSPARENT});
        sheen.setCornerRadius(radiusPx);

        return new LayerDrawable(new Drawable[]{base, sheen});
    }

    /** 每页的同色相极淡色晕（磨砂玻璃需要"后面有点东西"才像玻璃）。 */
    public static Drawable pageWash(Context c, int hue) {
        int top = blend(BG, hue, 0.03f);
        GradientDrawable g = new GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM, new int[]{top, BG, BG});
        return g;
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
        // 大圆角 + 磨砂玻璃（半透明底 + 顶部高光 + 浅色描边）
        l.setBackground(glassCard(c, dp(c, 28)));   // 卡片圆角统一 28dp（描边同半径）
        int p = dp(c, 14);
        l.setPadding(p, p, p, p);
        l.setClipChildren(false);
        l.setClipToPadding(false);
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
        TextView t = text(c, s, 32, TEXT, true);
        // iOS Large Title 的字距是收紧的，视觉上更"整"
        t.setLetterSpacing(-0.02f);
        t.setPadding(dp(c, 2), dp(c, 8), dp(c, 2), dp(c, 10));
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

    /**
     * 松手回弹：从 96% 弹回 100%。
     *
     * <p>注意：缩放在这里**夹到 ≤1.0**。弹簧解算本来会冲到 ~1.06，
     * View 一旦超过自身布局尺寸，父容器就会裁掉边缘，圆角看起来被切平。
     * 夹紧后回弹手感仍在（先缩后放），但绝不会越界。
     */
    private static void bounceBack(final View v) {
        v.animate().cancel();
        Motion.spring(.96f, 1f, 1.2f, Motion.enabled(v.getContext()),
                new Motion.OnSpring() {
                    @Override
                    public void onValue(float value) {
                        float s = Math.min(1f, value);
                        v.setScaleX(s);
                        v.setScaleY(s);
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
        int p = dp(c, 16);
        l.setPadding(p, dp(c, 6), p, dp(c, 24));
        return l;
    }

    public static LinearLayout.LayoutParams cardLp(Context c) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = dp(c, 10);
        return lp;
    }

    /**
     * 画「选中 / 未选中」的胶囊块。点击后的重绘必须走这里 ——
     * 之前 MainActivity.paintChips 自己用 11dp 圆角 + 橙色重画，
     * 所以点一下胶囊就变成橙色小方角矩形。
     */
    public static void paintChip(TextView t, boolean on) {
        if (t == null) return;
        Context c = t.getContext();
        boolean seg = "seg".equals(t.getTag());     // chipRow 里的分段控件
        if (seg) {
            t.setTextColor(on ? TEXT : SUB);
            t.setTypeface(on ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
            setCorner(t, on ? alpha(blend(CARD_ALT, CARD, 0.75f), STYLE_IOS ? 0.96f : 1f)
                            : Color.TRANSPARENT, dp(c, 99));
        } else {
            t.setTextColor(on ? Color.WHITE : SUB);
            t.setTypeface(on ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
            setCorner(t, on ? ACCENT : alpha(CARD_ALT, STYLE_IOS ? 0.66f : 1f), dp(c, 99));
        }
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
        // 初始与点击后走同一套绘制，避免"点一下变方角"
        paintChip(t, selected);
        pressFeedback(t);
        return t;
    }

    /** 一排胶囊；返回容器，调用方负责给每个 child 设点击监听。 */
    /**
     * iOS UISegmentedControl：一条圆角浅色轨道，选中的那一段是白色浮起块。
     * 单行选项（如「标准 / 游戏 / 电影」）用它才有 iOS 味。
     */
    public static LinearLayout chipRow(Context c, String[] labels, int selectedIndex) {
        LinearLayout track = new LinearLayout(c);
        track.setOrientation(LinearLayout.HORIZONTAL);
        track.setGravity(Gravity.CENTER_VERTICAL);
        int pad = dp(c, 3);
        track.setPadding(pad, pad, pad, pad);
        setCorner(track, alpha(CARD_ALT, STYLE_IOS ? 0.66f : 1f), dp(c, 99));
        for (int i = 0; i < labels.length; i++) {
            boolean on = i == selectedIndex;
            TextView chip = chip(c, labels[i], false);
            chip.setTag("seg");   // paintChip 据此走分段画法
            // 选中段：白底（暗色下是更亮的灰）+ 深色字，模拟 UISegmentedControl 的浮起块
            setCorner(chip, on ? alpha(blend(CARD_ALT, CARD, 0.75f), STYLE_IOS ? 0.96f : 1f) : Color.TRANSPARENT,
                    dp(c, 99));
            chip.setTextColor(on ? TEXT : SUB);
            chip.setTypeface(on ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1);
            lp.rightMargin = i == labels.length - 1 ? 0 : pad;
            track.addView(chip, lp);
        }
        return track;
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
        final TextView val = num(c, String.valueOf(value), 16, SUB, true);
        head.addView(val);
        card.addView(head);

        SeekBar bar = new SeekBar(c);
        bar.setMax(max - min);
        bar.setProgress(value - min);
        int thumbPad = dp(c, 14);
        bar.setPadding(thumbPad, dp(c, 12), thumbPad, dp(c, 2));
        // 拇指：白色大圆点 + 主色细环，按下放大 / 松手弹簧回弹
        final SpringThumb thumb = new SpringThumb(c.getResources().getDisplayMetrics().density, Motion.enabled(c));
        thumb.setBounds(0, 0, dp(c, 23), dp(c, 23));
        bar.setThumb(thumb);
        bar.setThumbOffset(dp(c, 0));
        bar.setSplitTrack(false);
        if (STYLE_IOS) {
            // 磨砂模式：圆角粗条（10dp 高胶囊轨道 + 主色填充）
            int trackH = dp(c, 10);
            int radius = trackH / 2;
            GradientDrawable trackD = new GradientDrawable();
            trackD.setColor(alpha(LINE, 0.80f));
            trackD.setCornerRadius(radius);
            GradientDrawable progD = new GradientDrawable();
            progD.setColor(ACCENT);
            progD.setCornerRadius(radius);
            android.graphics.drawable.ClipDrawable clip =
                    new android.graphics.drawable.ClipDrawable(progD, Gravity.LEFT,
                            android.graphics.drawable.ClipDrawable.HORIZONTAL);
            LayerDrawable layers = new LayerDrawable(new Drawable[]{trackD, clip});
            layers.setId(0, android.R.id.background);
            layers.setId(1, android.R.id.progress);
            layers.setLayerHeight(0, trackH);
            layers.setLayerHeight(1, trackH);
            layers.setLayerGravity(0, Gravity.CENTER_VERTICAL);
            layers.setLayerGravity(1, Gravity.CENTER_VERTICAL);
            bar.setProgressDrawable(layers);
            bar.setMinimumHeight(dp(c, 32));
        } else {
            bar.setProgressTintList(android.content.res.ColorStateList.valueOf(ACCENT));
            bar.setProgressBackgroundTintList(
                    android.content.res.ColorStateList.valueOf(alpha(LINE, 0.85f)));
        }
        bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            /** 上一次触发轻震的进度，用来做"每跨 5 格震一下"。 */
            private int lastTick = Integer.MIN_VALUE;
            /** 惯性用的速度采样。 */
            private int lastP = Integer.MIN_VALUE;
            private long lastT = 0L;
            private float velocity = 0f;   // 进度单位 / 秒
            /** 当前吸住的刻度（进度格数），-1 表示没吸住。 */
            private int sticky = -1;
            /** 防止 setProgress 递归。 */
            private boolean snapping = false;

            @Override
            public void onProgressChanged(SeekBar s, int p, boolean fromUser) {
                // ---- 磁吸刻度：20% / 50% / 75% / 100% ----
                if (fromUser && !snapping) {
                    int span = Math.max(1, max - min);
                    int engaged = -1;
                    if (sticky >= 0) {
                        if (Math.abs(p - sticky) <= DETENT_RELEASE) {
                            engaged = sticky;       // 还吸着（手指在窗口内 → 拉不动）
                        } else {
                            sticky = -1;            // 拉出窗口 → 放开
                        }
                    }
                    if (engaged < 0) {
                        for (int pct : DETENT_PCT) {
                            int dv = Math.round(span * pct / 100f);
                            if (Math.abs(p - dv) <= DETENT_ENGAGE) {
                                engaged = dv;
                                sticky = dv;
                                Haptics.tick();     // 吸住的那一刻来一下
                                break;
                            }
                        }
                    }
                    if (engaged >= 0 && p != engaged) {
                        snapping = true;
                        s.setProgress(engaged);     // 吸到刻度上（视觉上的"停顿"）
                        snapping = false;
                        return;                     // setProgress 会回调进来，这里不再重复处理
                    }
                }

                rollTo(val, p + min);
                thumb.springTo(1.25f, 3.0f);      // 拖动中保持"捏起来"的状态
                if (fromUser) {
                    long now = System.currentTimeMillis();
                    if (lastP != Integer.MIN_VALUE && now > lastT) {
                        float inst = (p - lastP) * 1000f / (now - lastT);
                        velocity = velocity * 0.6f + inst * 0.4f;   // 平滑一下
                    }
                    lastP = p;
                    lastT = now;
                    if (lastTick == Integer.MIN_VALUE) {
                        lastTick = p;
                    } else if (Math.abs(p - lastTick) >= 5) {
                        lastTick = p;
                        Haptics.tick();           // 每跨 5 格给一次刻度感
                    }
                }
                if (cb != null) cb.onProgressChanged(s, p, fromUser);
            }

            @Override
            public void onStartTrackingTouch(SeekBar s) {
                lastTick = s.getProgress();
                lastP = s.getProgress();
                lastT = System.currentTimeMillis();
                velocity = 0f;
                sticky = -1;
                snapping = false;
                thumb.springTo(1.25f, 4.0f);
                Haptics.tap();
                if (cb != null) cb.onStartTrackingTouch(s);
            }

            @Override
            public void onStopTrackingTouch(SeekBar s) {
                // 松手：如果离刻度点很近（±6 格），吸附过去，方便快速定位
                int span = Math.max(1, max - min);
                int best = -1;
                int bestDist = 7;
                for (int pct : DETENT_PCT) {
                    int dv = Math.round(span * pct / 100f);
                    int d = Math.abs(s.getProgress() - dv);
                    if (d < bestDist) {
                        bestDist = d;
                        best = dv;
                    }
                }
                if (best >= 0 && s.getProgress() != best) {
                    s.setProgress(best);
                    Haptics.tick();
                }
                sticky = -1;

                thumb.springTo(1f, -2.2f);

                // 惯性：按最后的拖动速度甩出一点，再弹回来
                int prog = s.getProgress();
                int maxP = s.getMax();
                float inertia = Math.max(-1f, Math.min(1f, velocity / 900f)) * dp(c, 16);
                if (prog >= maxP) inertia = Math.max(inertia, dp(c, 14));       // 到头了
                else if (prog <= 0) inertia = Math.min(inertia, -dp(c, 14));     // 到头了
                if (Math.abs(inertia) > dp(c, 2)) bounceThumb(s, c, inertia);

                if (cb != null) cb.onStopTrackingTouch(s);
            }
        });
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        blp.leftMargin = STYLE_IOS ? -thumbPad + dp(c, 2) : -thumbPad;   // 抵消滑块留白
        blp.rightMargin = STYLE_IOS ? -thumbPad + dp(c, 2) : -thumbPad;
        card.addView(bar, blp);
        card.setTag(bar);
        return card;
    }

    /**
     * 滑杆惯性回弹：先把拇指甩到 overshootPx（70ms 强缓出），再用弹簧收回原位。
     * 视觉上就是"松手甩一下、到头了顶一下再弹回来"。
     */
    private static void bounceThumb(final SeekBar bar, Context c, final float overshootPx) {
        if (!Motion.enabled(c)) {
            bar.setThumbOffset(0);
            return;
        }
        final int base = 0;
        ValueAnimator out = ValueAnimator.ofFloat(0f, overshootPx);
        out.setDuration(70);
        out.setInterpolator(Motion.EASE_OUT);
        out.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            @Override
            public void onAnimationUpdate(ValueAnimator a) {
                bar.setThumbOffset(base + Math.round((Float) a.getAnimatedValue()));
            }
        });
        out.addListener(new android.animation.Animator.AnimatorListener() {
            @Override
            public void onAnimationStart(android.animation.Animator a) {
            }

            @Override
            public void onAnimationEnd(android.animation.Animator a) {
                Motion.spring(overshootPx, 0f, -overshootPx * 4f, true, new Motion.OnSpring() {
                    @Override
                    public void onValue(float value) {
                        bar.setThumbOffset(base + Math.round(value));
                    }

                    @Override
                    public void onEnd(float value) {
                        bar.setThumbOffset(base);
                    }
                });
            }

            @Override
            public void onAnimationCancel(android.animation.Animator a) {
            }

            @Override
            public void onAnimationRepeat(android.animation.Animator a) {
            }
        });
        out.start();
    }

    public static SeekBar barOf(LinearLayout card) {
        Object o = card.getTag();
        return o instanceof SeekBar ? (SeekBar) o : null;
    }

    public static TextView bigButton(Context c, String label, boolean primary) {
        TextView t = text(c, label, 15, primary ? Color.WHITE : TEXT, true);
        t.setGravity(Gravity.CENTER);
        t.setPadding(dp(c, 12), dp(c, 15), dp(c, 12), dp(c, 15));
        if (primary) {
            // iOS Filled Button：主色实心、14dp 圆角、白色文字
            GradientDrawable g = new GradientDrawable();
            g.setColor(ACCENT);
            g.setCornerRadius(dp(c, 24));
            t.setBackground(new RippleDrawable(
                    ColorStateList.valueOf(0x33FFFFFF), g, null));
        } else {
            ripple(t, STYLE_IOS ? alpha(CARD_ALT, 0.70f) : CARD_ALT, dp(c, 24));
        }
        pressFeedback(t);
        return t;
    }

    /** 紧凑按钮（遥控页用）：更小内边距与字号，一屏塞下方向圆盘。 */
    public static TextView compactButton(Context c, String label, boolean primary) {
        TextView t = text(c, label, 13, primary ? Color.WHITE : TEXT, true);
        t.setGravity(Gravity.CENTER);
        t.setPadding(dp(c, 8), dp(c, 11), dp(c, 8), dp(c, 11));
        if (primary) {
            GradientDrawable g = new GradientDrawable();
            g.setColor(ACCENT);
            g.setCornerRadius(dp(c, 20));
            t.setBackground(new RippleDrawable(
                    ColorStateList.valueOf(0x33FFFFFF), g, null));
        } else {
            ripple(t, STYLE_IOS ? alpha(CARD_ALT, 0.70f) : CARD_ALT, dp(c, 20));
        }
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

    // ---------------- 涟漪 / 数值滚动 / 进场 / 呼吸 ----------------

    /** 给一个已设好背景色的 View 套上同色相的涟漪（按下时彩色扩散）。 */
    public static void ripple(final View v, int contentColor, int radiusPx) {
        GradientDrawable content = new GradientDrawable();
        content.setColor(contentColor);
        content.setCornerRadius(radiusPx);
        RippleDrawable rd = new RippleDrawable(
                ColorStateList.valueOf(alpha(TEXT, 0.12f)), content, null);
        v.setBackground(rd);
    }

    private static final WeakHashMap<TextView, ValueAnimator> ROLLS = new WeakHashMap<>();

    /** 数值滚动到新值（220ms 强缓出），不是瞬变。 */
    public static void rollTo(final TextView v, final int target) {
        if (v == null) return;
        ValueAnimator old = ROLLS.get(v);
        if (old != null && old.isRunning()) old.cancel();
        int from;
        try {
            from = Integer.parseInt(v.getText().toString().replaceAll("[^0-9-]", ""));
        } catch (Exception e) {
            from = target;
        }
        if (from == target) {
            v.setText(String.valueOf(target));
            return;
        }
        ValueAnimator a = ValueAnimator.ofInt(from, target);
        a.setDuration(Motion.FAST + 20);
        a.setInterpolator(Motion.EASE_OUT);
        a.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            @Override
            public void onAnimationUpdate(ValueAnimator anim) {
                v.setText(String.valueOf(anim.getAnimatedValue()));
            }
        });
        ROLLS.put(v, a);
        a.start();
    }

    /**
     * 切页入场：整页淡入 + 子元素错峰"浮起来"。
     *
     * <p>用 scale 0.985→1 而不是 translationY：缩放始终 ≤1，不会越出父容器边界，
     * 因此父容器可以保持正常裁剪（内容不会窜到底栏上，也就不会闪）。
     */
    public static void enterPage(final ViewGroup page, View root) {
        if (root != null) {
            root.animate().cancel();
            root.setAlpha(0f);
            root.animate().alpha(1f)
                    .setDuration(220).setInterpolator(Motion.EASE_OUT).start();
        }
        if (page == null) return;
        int n = Math.min(page.getChildCount(), 12);
        for (int i = 0; i < n; i++) {
            View ch = page.getChildAt(i);
            if (ch == null) continue;
            ch.animate().cancel();
            ch.setAlpha(0f);
            ch.setScaleX(0.985f);
            ch.setScaleY(0.985f);
            ch.animate().alpha(1f).scaleX(1f).scaleY(1f)
                    .setStartDelay(24L * i)
                    .setDuration(260)
                    .setInterpolator(Motion.EASE_OUT)
                    .start();
        }
    }

    private static final WeakHashMap<View, Animator> BREATHS = new WeakHashMap<>();

    /** 状态点呼吸：on=true 时循环放大/淡出，false 时停止并复位。 */
    public static void breathe(View v, boolean on) {
        if (v == null) return;
        Animator old = BREATHS.remove(v);
        if (old != null) old.cancel();
        if (!on || !Motion.enabled(v.getContext())) {
            v.setScaleX(1f);
            v.setScaleY(1f);
            v.setAlpha(1f);
            return;
        }
        final ObjectAnimator sx = ObjectAnimator.ofFloat(v, "scaleX", 1f, 1.22f);
        final ObjectAnimator sy = ObjectAnimator.ofFloat(v, "scaleY", 1f, 1.22f);
        final ObjectAnimator al = ObjectAnimator.ofFloat(v, "alpha", 1f, 0.55f);
        AnimatorSet set = new AnimatorSet();
        set.playTogether(sx, sy, al);
        set.setDuration(1200);
        set.setStartDelay(0);
        set.setInterpolator(Motion.EASE_STANDARD);
        // 用 repeatCount 实现"呼吸"：通过 ValueAnimator 的重复模式
        sx.setRepeatCount(ObjectAnimator.INFINITE);
        sx.setRepeatMode(ObjectAnimator.REVERSE);
        sy.setRepeatCount(ObjectAnimator.INFINITE);
        sy.setRepeatMode(ObjectAnimator.REVERSE);
        al.setRepeatCount(ObjectAnimator.INFINITE);
        al.setRepeatMode(ObjectAnimator.REVERSE);
        BREATHS.put(v, set);
        set.start();
    }
}
