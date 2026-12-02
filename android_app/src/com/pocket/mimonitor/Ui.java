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

    /** 清新界面：六个页面都是蓝色家族的不同明度。 */
    private static final int[] HUES_IOS_LIGHT = {
            0xFF3F6FD8,   // 0 主控台 · 主蓝
            0xFF4C7BE0,   // 1 画面   · 亮一档
            0xFF3A64C8,   // 2 游戏   · 深一档
            0xFF4A73B8,   // 3 遥控   · 灰蓝
            0xFF567FC4,   // 4 信号源 · 中蓝
            0xFF5C6E8C,   // 5 设置   · 蓝灰
    };
    private static final int[] HUES_IOS_DARK = {
            0xFF7EA5E8,   // 0 主控台
            0xFF8FB3F0,   // 1 画面
            0xFF6F98DC,   // 2 游戏
            0xFF87A6D8,   // 3 遥控
            0xFF9BB6E4,   // 4 信号源
            0xFFA8B3C8,   // 5 设置
    };
    /** 普通界面：回到低饱和配色（监控项目那套）。 */
    private static final int[] HUES_CLASSIC_LIGHT = {
            0xFF4A6FA5,   // 0 主控台 · 蓝
            0xFF7A5A9E,   // 1 画面   · 紫
            0xFFB57E42,   // 2 游戏   · 琥珀
            0xFF4D7F4D,   // 3 遥控   · 绿
            0xFF4D7F7F,   // 4 信号源 · 青
            0xFF6E6E68,   // 5 设置   · 中性灰
    };
    private static final int[] HUES_CLASSIC_DARK = {
            0xFF7EA5D8,
            0xFF9D7CC4,
            0xFFD8A066,
            0xFF6FB06F,
            0xFF6FB0B0,
            0xFF9A9AA4,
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
        int[] hue;
        if (STYLE_IOS) {
            hue = DARK ? HUES_IOS_DARK : HUES_IOS_LIGHT;
        } else {
            hue = DARK ? HUES_CLASSIC_DARK : HUES_CLASSIC_LIGHT;
        }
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
        if (STYLE_IOS) {
            // 清新界面：按钮走"蓝色相近色 + 更低明度"的色阶
            BTN_PRIMARY = darken(color, 0.22f);
            BTN_SECONDARY = blend(CARD, color, 0.22f);
            BTN_TEXT = darken(color, 0.40f);
        } else {
            // 普通界面：回到旧样式 —— 主色实心 + 中性浅底 + 常规文字色
            BTN_PRIMARY = color;
            BTN_SECONDARY = CARD_ALT;
            BTN_TEXT = TEXT;
        }
    }

    /** 主色偏亮版本（按钮渐变用）。 */
    public static int ACCENT_2;
    /** 主按钮：蓝色系里明度更低的一档（深蓝）。 */
    public static int BTN_PRIMARY;
    /** 次按钮：淡蓝底。 */
    public static int BTN_SECONDARY;
    /** 次按钮上的文字：深蓝。 */
    public static int BTN_TEXT;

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
                // 蓝白渐变：低饱和灰蓝底 + 白卡片 + 蓝色主色
                BG = Color.parseColor("#e6ebf2");        // 灰蓝（降饱和/降明度）
                CARD = Color.parseColor("#ffffff");
                CARD_ALT = Color.parseColor("#e0e7f1");
                ACCENT = Color.parseColor("#3f6fd8");    // 蓝
                TEXT = Color.parseColor("#1e2633");
                SUB = Color.parseColor("#77839a");
                LINE = Color.parseColor("#d6dee9");
                NAV = Color.parseColor("#eff3f9");
            } else {
                BG = Color.parseColor("#12151c");
                CARD = Color.parseColor("#1b202b");
                CARD_ALT = Color.parseColor("#2a3140");
                ACCENT = Color.parseColor("#7ea5e8");    // 深色下的亮蓝
                TEXT = Color.parseColor("#e9e9ec");
                SUB = Color.parseColor("#9a9aa4");
                LINE = Color.parseColor("#2a2a33");
                NAV = Color.parseColor("#1a1a20");
            }
            SWITCH_ON = Color.parseColor(light ? "#3f6fd8" : "#7ea5e8");
            SWITCH_TRACK = Color.parseColor(light ? "#523f6fd8" : "#527ea5e8");
            RED = Color.parseColor(light ? "#c05a6a" : "#e08898");
            GREEN = Color.parseColor(light ? "#3f6fd8" : "#7ea5e8");   // 状态点也走蓝
            ORANGE = Color.parseColor(light ? "#3a64c8" : "#6f98dc");
        } else {
            // 普通界面：低饱和配色（与 core-freq-monitor 一致）
            if (light) {
                BG = Color.parseColor("#f5f4ef");
                CARD = Color.parseColor("#ffffff");
                CARD_ALT = Color.parseColor("#ecebe5");
                ACCENT = Color.parseColor("#4a6fa5");
                TEXT = Color.parseColor("#1c1c1a");
                SUB = Color.parseColor("#6e6e68");
                LINE = Color.parseColor("#eae8e2");
                NAV = Color.parseColor("#faf9f5");
                SWITCH_ON = Color.parseColor("#4d7f4d");
                SWITCH_TRACK = Color.parseColor("#524d7f4d");
                RED = Color.parseColor("#c05a5a");
                GREEN = Color.parseColor("#4d7f4d");
                ORANGE = Color.parseColor("#b57e42");
            } else {
                BG = Color.parseColor("#141418");
                CARD = Color.parseColor("#1c1c22");
                CARD_ALT = Color.parseColor("#31313b");
                ACCENT = Color.parseColor("#7ea5d8");
                TEXT = Color.parseColor("#e9e9ec");
                SUB = Color.parseColor("#9a9aa4");
                LINE = Color.parseColor("#2a2a33");
                NAV = Color.parseColor("#1a1a20");
                SWITCH_ON = Color.parseColor("#6fb06f");
                SWITCH_TRACK = Color.parseColor("#526fb06f");
                RED = Color.parseColor("#e07878");
                GREEN = Color.parseColor("#6fb06f");
                ORANGE = Color.parseColor("#d8a066");
            }
        }
        THEME_ACCENT = ACCENT;
        setAccent(ACCENT);   // 顺带算好按钮色（按当前风格分蓝色阶 / 旧样式）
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

    /** 滑杆刻度点（百分比）：经过时轻震，松手时小范围对齐，方便快速定位。 */
    private static final int[] DETENT_PCT = {20, 50, 75, 100};
    /** 松手时允许对齐到刻度的最大偏差（格）。 */
    private static final int DETENT_SNAP = 3;
    /** 切页入场时子元素的起始缩放（放大 → 收缩）。 */
    private static final float FROM_SCALE = 1.06f;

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

    /**
     * 带图标的页面标题：图标从左侧滑入并放大淡入，标题稍晚淡入（渐显）。
     *
     * @param iconKind IconView 的图标类型（HOME / DISPLAY / GAME / REMOTE / SOURCE / SETTINGS）
     */
    public static LinearLayout largeTitle(Context c, String s, int iconKind) {
        LinearLayout row = new LinearLayout(c);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(c, 2), dp(c, 8), dp(c, 2), dp(c, 10));

        final IconView icon = new IconView(c, iconKind);
        icon.setTint(ACCENT);
        row.addView(icon, new LinearLayout.LayoutParams(dp(c, 32), dp(c, 32)));

        TextView t = text(c, s, 32, TEXT, true);
        t.setLetterSpacing(-0.02f);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.leftMargin = dp(c, 10);
        row.addView(t, lp);

        final TextView title = t;
        final float dx = dp(c, 8);
        row.post(new Runnable() {
            @Override
            public void run() {
                icon.setAlpha(0f);
                icon.setTranslationX(-dx);
                icon.setScaleX(0.6f);
                icon.setScaleY(0.6f);
                icon.animate().alpha(1f).translationX(0f)
                        .scaleX(1f).scaleY(1f)
                        .setDuration(320).setInterpolator(Motion.EASE_OUT).start();
                title.setAlpha(0f);
                title.animate().alpha(1f).setStartDelay(90)
                        .setDuration(340).setInterpolator(Motion.EASE_OUT).start();
            }
        });
        return row;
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
        // 滑动胶囊容器：胶囊滑动由容器自己负责，这里只触发一次
        Segmented box = segmentedOf(t);
        if (box != null) {
            if (on) box.selectChip(t);
            return;
        }
        Context c = t.getContext();
        boolean seg = "seg".equals(t.getTag());     // chipRow 里的分段控件
        if (seg) {
            t.setTextColor(on ? TEXT : SUB);
            t.setTypeface(on ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
            setCorner(t, on ? alpha(blend(CARD_ALT, CARD, 0.75f), STYLE_IOS ? 0.96f : 1f)
                            : Color.TRANSPARENT, dp(c, 99));
        } else {
            t.setTextColor(on ? Color.WHITE : BTN_TEXT);
            t.setTypeface(on ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
            setCorner(t, on ? BTN_PRIMARY : BTN_SECONDARY, dp(c, 99));
        }
    }

    /** 向上找滑动胶囊容器（最多三层）。 */
    private static Segmented segmentedOf(View v) {
        android.view.ViewParent p = v == null ? null : v.getParent();
        for (int i = 0; i < 3 && p != null; i++) {
            if (p instanceof Segmented) return (Segmented) p;
            p = p.getParent();
        }
        return null;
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
        // 滑动胶囊分段控件：点击后胶囊带惯性滑到目标格
        return new Segmented(c, labels, selectedIndex, labels.length);
    }

    /** 多行胶囊容器（每行 perRow 个，解决 5~6 个选项挤在一行的问题）。 */
    public static LinearLayout chipGrid(Context c, String[] labels,
                                        int selectedIndex, int perRow) {
        // 多行也走同一套滑动胶囊：选中态会在格子之间斜向滑动
        return new Segmented(c, labels, selectedIndex, perRow);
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
        // 点击（不是拖动）滑杆：记录一下，松手时吸附到最近刻度
        final int touchSlop = android.view.ViewConfiguration.get(c).getScaledTouchSlop();
        final boolean[] tapClick = new boolean[1];
        bar.setOnTouchListener(new View.OnTouchListener() {
            private float downX, downY;
            private long downT;
            private boolean moved;

            @Override
            public boolean onTouch(View v, android.view.MotionEvent e) {
                switch (e.getActionMasked()) {
                    case android.view.MotionEvent.ACTION_DOWN:
                        downX = e.getX();
                        downY = e.getY();
                        downT = System.currentTimeMillis();
                        moved = false;
                        tapClick[0] = false;
                        break;
                    case android.view.MotionEvent.ACTION_MOVE:
                        if (Math.abs(e.getX() - downX) > touchSlop
                                || Math.abs(e.getY() - downY) > touchSlop) {
                            moved = true;
                        }
                        break;
                    case android.view.MotionEvent.ACTION_UP:
                    case android.view.MotionEvent.ACTION_CANCEL:
                        tapClick[0] = !moved && (System.currentTimeMillis() - downT) < 320;
                        break;
                    default:
                        break;
                }
                return false;   // 不消费，SeekBar 自己会把进度跳到点击位置
            }
        });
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
            /** 防止磁吸 setProgress 递归。 */
            private boolean magnetizing = false;

            @Override
            public void onProgressChanged(SeekBar s, int p, boolean fromUser) {
                // ---- 刻度点：经过轻震 + ±1 格强磁吸 ----
                // 只修正 1 格：数值看起来仍然跟手，但会有明确的"咔"一下。
                if (fromUser && !magnetizing) {
                    int span = Math.max(1, max - min);
                    if (lastP != Integer.MIN_VALUE && p != lastP) {
                        int lo = Math.min(lastP, p), hi = Math.max(lastP, p);
                        for (int pct : DETENT_PCT) {
                            int dv = Math.round(span * pct / 100f);
                            if (dv > lo && dv <= hi) {
                                Haptics.tick();
                                break;
                            }
                        }
                    }
                    for (int pct : DETENT_PCT) {
                        int dv = Math.round(span * pct / 100f);
                        if (Math.abs(p - dv) == 1) {
                            magnetizing = true;
                            s.setProgress(dv);
                            magnetizing = false;
                            return;
                        }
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
                cancelBounce(s);   // 上一次的回弹还没收完 → 先停掉，避免和拖动抢 thumbOffset
                lastTick = s.getProgress();
                lastP = s.getProgress();
                lastT = System.currentTimeMillis();
                velocity = 0f;
                thumb.springTo(1.25f, 4.0f);
                Haptics.tap();
                if (cb != null) cb.onStartTrackingTouch(s);
            }

            @Override
            public void onStopTrackingTouch(SeekBar s) {
                // 松手：
                //   点击 → 吸附到最近刻度（±10% 内都算"点到附近了"）
                //   拖动 → 只在 ±3 格内做极小校正
                final boolean isTap = tapClick[0];
                tapClick[0] = false;
                int span = Math.max(1, max - min);
                int window = isTap ? Math.max(1, Math.round(span * 0.10f)) : DETENT_SNAP;
                int best = -1;
                int bestDist = Integer.MAX_VALUE;
                for (int pct : DETENT_PCT) {
                    int dv = Math.round(span * pct / 100f);
                    int d = Math.abs(s.getProgress() - dv);
                    if (d < bestDist) {
                        bestDist = d;
                        best = dv;
                    }
                }
                if (best >= 0 && bestDist <= window && s.getProgress() != best) {
                    s.setProgress(best);
                    Haptics.tick();   // 吸附到位"哒"一下
                }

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

    /** 正在跑的回弹动画（每个滑杆一份），新触摸时要取消。 */
    private static final WeakHashMap<SeekBar, Bounce> BOUNCES = new WeakHashMap<>();

    private static final class Bounce {
        ValueAnimator out;
        Motion.Spring spring;

        void stop(SeekBar bar) {
            if (out != null) out.cancel();
            if (spring != null) spring.stop();
            bar.setThumbOffset(0);
        }
    }

    /** 取消该滑杆上未完成的回弹（按下新的一次拖动时调用）。 */
    private static void cancelBounce(SeekBar bar) {
        Bounce b = BOUNCES.remove(bar);
        if (b != null) b.stop(bar);
    }

    /**
     * 滑杆惯性回弹：先把拇指甩到 overshootPx（70ms 强缓出），再用弹簧收回原位。
     * 视觉上就是"松手甩一下、到头了顶一下再弹回来"。
     */
    private static void bounceThumb(final SeekBar bar, Context c, final float overshootPx) {
        cancelBounce(bar);
        if (!Motion.enabled(c)) {
            bar.setThumbOffset(0);
            return;
        }
        final Bounce holder = new Bounce();
        BOUNCES.put(bar, holder);
        final int base = 0;
        ValueAnimator out = ValueAnimator.ofFloat(0f, overshootPx);
        holder.out = out;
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
                holder.spring = Motion.spring(overshootPx, 0f, -overshootPx * 4f, true, new Motion.OnSpring() {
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
        TextView t = text(c, label, 15, primary ? Color.WHITE : BTN_TEXT, true);
        t.setGravity(Gravity.CENTER);
        t.setPadding(dp(c, 12), dp(c, 15), dp(c, 12), dp(c, 15));
        if (primary) {
            // iOS Filled Button：主色实心、14dp 圆角、白色文字
            GradientDrawable g = new GradientDrawable();
            g.setColor(BTN_PRIMARY);
            g.setCornerRadius(dp(c, 24));
            t.setBackground(new RippleDrawable(
                    ColorStateList.valueOf(0x33FFFFFF), g, null));
        } else {
            ripple(t, BTN_SECONDARY, dp(c, 24));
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
            g.setColor(BTN_PRIMARY);
            g.setCornerRadius(dp(c, 20));
            t.setBackground(new RippleDrawable(
                    ColorStateList.valueOf(0x33FFFFFF), g, null));
        } else {
            ripple(t, BTN_SECONDARY, dp(c, 20));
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
                ColorStateList.valueOf(alpha(BTN_TEXT, 0.18f)), content, null);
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
    /** 每个页面的动画代次：新一次切换/归位会作废旧动画，防连点时旧动画继续改透明度。 */
    private static final WeakHashMap<ViewGroup, Integer> PAGE_GEN = new WeakHashMap<>();

    private static int nextPageGen(ViewGroup page) {
        Integer cur = PAGE_GEN.get(page);
        int gen = (cur == null ? 0 : cur) + 1;
        PAGE_GEN.put(page, gen);
        return gen;
    }

    private static boolean pageGenOk(ViewGroup page, int gen) {
        Integer cur = PAGE_GEN.get(page);
        return cur != null && cur == gen;
    }

    public static void enterPage(final ViewGroup page, View root) {
        if (page == null) return;
        final int gen = nextPageGen(page);
        if (root != null) {
            root.animate().cancel();
            root.setAlpha(0f);
            root.setScaleX(1.03f);
            root.setScaleY(1.03f);
            root.animate().alpha(1f).scaleX(1f).scaleY(1f)
                    .setDuration(240).setInterpolator(Motion.EASE_OUT).start();
        }
        final boolean motion = Motion.enabled(page.getContext());
        int n = Math.min(page.getChildCount(), 12);
        for (int i = 0; i < n; i++) {
            final View ch = page.getChildAt(i);
            if (ch == null) continue;
            ch.animate().cancel();
            ch.setAlpha(0f);
            ch.setScaleX(FROM_SCALE);
            ch.setScaleY(FROM_SCALE);
            ch.postDelayed(new Runnable() {
                @Override
                public void run() {
                    if (!pageGenOk(page, gen)) return;   // 已被新的切换接管
                    if (!motion) {
                        ch.setScaleX(1f);
                        ch.setScaleY(1f);
                        ch.setAlpha(1f);
                        return;
                    }
                    // 放大 → 收缩 → 轻微过冲 → 归位（类似安卓返回桌面图标的收缩回弹）
                    Motion.spring(FROM_SCALE, 1f, -2.2f, true, new Motion.OnSpring() {
                        @Override
                        public void onValue(float value) {
                            if (!pageGenOk(page, gen)) return;
                            float s = Math.max(0.96f, Math.min(1.08f, value));
                            ch.setScaleX(s);
                            ch.setScaleY(s);
                            ch.setAlpha(Math.max(0f, Math.min(1f,
                                    (FROM_SCALE - s) / (FROM_SCALE - 1f))));
                        }

                        @Override
                        public void onEnd(float value) {
                            if (!pageGenOk(page, gen)) return;
                            ch.setScaleX(1f);
                            ch.setScaleY(1f);
                            ch.setAlpha(1f);
                        }
                    });
                }
            }, 26L * i);
        }
    }

    /**
     * 跳过入场动画：立刻把页面归位（可见、无缩放、无半透明），并作废进行中的入场动画。
     * 用于底栏连点——用户要的是"只放大缩小，不刷新页面"。
     */
    public static void settlePage(ViewGroup page, View root) {
        if (page == null) return;
        nextPageGen(page);   // 让旧动画失效
        if (root != null) {
            root.animate().cancel();
            root.setAlpha(1f);
            root.setScaleX(1f);
            root.setScaleY(1f);
        }
        int n = page.getChildCount();
        for (int i = 0; i < n; i++) {
            View ch = page.getChildAt(i);
            if (ch == null) continue;
            ch.animate().cancel();
            ch.setAlpha(1f);
            ch.setScaleX(1f);
            ch.setScaleY(1f);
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
