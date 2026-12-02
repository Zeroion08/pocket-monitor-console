package com.pocket.mimonitor;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** 手机端极简控制台：主控台 / 画面 / 游戏 / 遥控 / 信号源 / 设置 六页。 */
public class MainActivity extends Activity {

    private static final String[] TAB_NAMES =
            {"主控台", "画面", "游戏", "遥控", "信号源", "设置"};

    private final LinearLayout[] pages = new LinearLayout[6];
    private final View[] pageViews = new View[6];
    private final TextView[] tabs = new TextView[6];
    private final IconView[] tabIcons = new IconView[6];
    private final List<SliderSpec> sliders = new ArrayList<>();
    private final List<ChipSpec> chips = new ArrayList<>();

    private TextView statusDot, statusText, modelText, subText, headerTitle;
    private EditText ipEdit;
    private TextView connectBtn;
    private IosSwitch lightSwitch;
    private LinearLayout modeRow;
    private TextView modeHintText;
    private TextView signalBadge;
    private TextView remoteSourceText;
    private int lastSource = -1;
    private View hdrToneCard;
    private TextView guardStatusText;
    private boolean currentHdr = false;
    private volatile boolean suppressMemory = false;
    private boolean suppress = false;
    private int currentTab = 0;
    /** 主题切换用的过渡截图（跨 recreate 传递）。 */
    private static Bitmap sThemeSnapshot;
    /** 上一次切页的时间，用来识别"连点"。 */
    private long lastTabSwitchAt = 0L;
    /** 第一次切页（启动）要播入场动画。 */
    private boolean firstTabSwitch = true;

    // HDR/SDR 自动识别轮询（每 2.5s 轻量读 picture_mode，变化即自动切换设置）
    private final android.os.Handler pollHandler = new android.os.Handler(
            android.os.Looper.getMainLooper());
    private boolean pollRunning = false;
    private final Runnable pollTask = new Runnable() {
        @Override
        public void run() {
            if (!pollRunning) return;
            if (!AppState.isConnected()) {
                pollHandler.postDelayed(this, 5000);
                return;
            }
            AppState.exec(m -> m.readHdrState(), (result, err) -> {
                if (!pollRunning) return;
                if (err == null && result instanceof Boolean) {
                    boolean hdr = (Boolean) result;
                    if (hdr != currentHdr) {
                        onSignalChanged(hdr);
                    }
                }
                pollHandler.postDelayed(this, 2500);
            });
        }
    };

    /** 识别到 HDR/SDR 翻转：自动应用对应档位记忆并刷新画面页。 */
    private void onSignalChanged(final boolean hdr) {
        runCmd(m -> {
            applyAllMemory(m, hdr);
            m.connectAndRead();
            return AppState.Snapshot.take(m);
        }, null, (result, err) -> {
            if (result instanceof AppState.Snapshot) {
                applySnapshot((AppState.Snapshot) result);
                toast("检测到信号变为 " + (hdr ? "HDR" : "SDR") + "，已自动应用对应设置");
            }
        });
    }

    private void startPolling() {
        if (pollRunning) return;
        pollRunning = true;
        pollHandler.post(pollTask);
    }

    private void stopPolling() {
        pollRunning = false;
        pollHandler.removeCallbacks(pollTask);
    }

    /** 全局按键振动：任何页面点到可点击控件即触发一次轻触反馈。 */
    @Override
    public boolean dispatchTouchEvent(android.view.MotionEvent ev) {
        if (ev.getActionMasked() == android.view.MotionEvent.ACTION_DOWN) {
            View hit = findClickableAt(getWindow().getDecorView(),
                    (int) ev.getRawX(), (int) ev.getRawY());
            if (hit != null) {
                Haptics.tap();
            }
        }
        return super.dispatchTouchEvent(ev);
    }

    /** 命中测试：找 (x,y) 下最内层的可点击控件。 */
    private View findClickableAt(View root, int x, int y) {
        if (root == null || !root.isShown()) return null;
        if (root instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) root;
            for (int i = g.getChildCount() - 1; i >= 0; i--) {
                View child = g.getChildAt(i);
                android.graphics.Rect r = new android.graphics.Rect();
                if (child.isShown() && child.getGlobalVisibleRect(r) && r.contains(x, y)) {
                    View hit = findClickableAt(child, x, y);
                    if (hit != null) return hit;
                    return child.isClickable() ? child : null;
                }
            }
            return null;
        }
        return root.isClickable() ? root : null;
    }

    // ---------------------------------------------------------------- 生命周期

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        AppState.init(this);
        Haptics.init(this);
        // 界面颜色模式必须在构建任何 UI 前应用
        Ui.applyTheme(AppState.isLightTheme(), AppState.isIosStyle());
        getWindow().setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(Ui.BG));
        final boolean frosted = Ui.STYLE_IOS;
        if (frosted) {
            // 磨砂模式：只让「状态栏」沉浸（Backdrop 铺到最顶上）；
            // 导航栏保持实色 Ui.BG —— 这样最底下那条和底栏是同一块纯色，不会露出背景
            getWindow().setStatusBarColor(Color.TRANSPARENT);
            getWindow().setNavigationBarColor(Ui.BG);
            int flags = View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                    | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN;
            if (AppState.isLightTheme()) {
                flags |= View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR
                        | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
            }
            getWindow().getDecorView().setSystemUiVisibility(flags);
        } else {
            getWindow().setStatusBarColor(Ui.BG);
            getWindow().setNavigationBarColor(Ui.BG);
            if (AppState.isLightTheme()) {
                // 白色主题下状态栏用深色图标
                getWindow().getDecorView().setSystemUiVisibility(
                        View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR
                                | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
            }
        }

        // 磨砂玻璃需要一层"后面的东西"：Backdrop 铺满屏幕，内容全部透明/半透明压在它上面
        FrameLayout screen = new FrameLayout(this);
        screen.addView(new Backdrop(this), new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Color.TRANSPARENT);
        screen.addView(root, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        if (frosted) {
            // 只让开状态栏高度（导航栏已经是不透明的系统栏，内容不会被压到）
            root.setPadding(0, systemBarHeight("status_bar_height", 24), 0, 0);
        }
        setContentView(screen);

        root.addView(buildHeader(), new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        FrameLayout body = new FrameLayout(this);
        // 保持默认裁剪：内容只能画在自己的区域内，不会窜到底栏/顶栏上
        body.setClipChildren(true);
        for (int i = 0; i < 6; i++) {
            ScrollView sv = new ScrollView(this);
            sv.setVerticalScrollBarEnabled(false);
            sv.setClipChildren(true);
            pages[i] = Ui.page(this);
            sv.addView(pages[i], new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT));
            sv.setVisibility(i == 0 ? View.VISIBLE : View.GONE);
            pageViews[i] = sv;
            body.addView(sv, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT));
        }
        root.addView(body, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));

        // 不加渐隐/阴影/分割线：底栏就是一块和背景同色的纯色，直接贴在内容下面
        root.addView(buildNav(), new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        buildHome();
        buildPicture();
        buildGame();
        buildRemote();
        buildSource();
        buildSettings();
        Ui.restoreThemeAccent();

        // recreate（主题切换）后回到原页面；冷启动进入用户设置的默认启动页
        if (savedInstanceState != null) {
            int t = savedInstanceState.getInt("tab", 0);
            if (t >= 0 && t < 6) switchTab(t);
        } else {
            switchTab(AppState.getStartupPage());
        }

        // 主题切换后：把旧画面盖上来再淡出，形成渐变过渡
        if (sThemeSnapshot != null) {
            playThemeTransition(sThemeSnapshot);
            sThemeSnapshot = null;
        }

        // 默认地址已内置，打开即用；失败只在状态栏提示，不打断用户
        String saved = AppState.getIp();
        ipEdit.setText(saved);
        if (AppState.isConnected()) {
            // 主题切换 recreate：连接还在，不重连；onResume 探活会回填状态
            setStatus(true, "已连接");
            connectBtn.setText("断开连接");
            updateDeviceCard(AppState.getModel(), saved);
        } else {
            doConnect(saved, true);
        }
    }

    /** 截取当前窗口画面（半分辨率，内存安全），用于主题切换过渡。 */
    private Bitmap captureThemeSnapshot() {
        // 连点切换时回收上一张，避免大图堆积
        if (sThemeSnapshot != null) {
            try {
                sThemeSnapshot.recycle();
            } catch (Throwable ignored) {
            }
            sThemeSnapshot = null;
        }
        try {
            View decor = getWindow().getDecorView();
            int w = decor.getWidth(), h = decor.getHeight();
            if (w <= 0 || h <= 0) return null;
            int sw = Math.max(1, w / 2), sh = Math.max(1, h / 2);
            Bitmap bmp = Bitmap.createBitmap(sw, sh, Bitmap.Config.ARGB_8888);
            Canvas c = new Canvas(bmp);
            c.scale(sw / (float) w, sh / (float) h);
            decor.draw(c);
            return bmp;
        } catch (Throwable t) {
            return null;
        }
    }

    /** 把旧主题画面盖在最上层，用 420ms 缓出淡掉 → 渐变到新主题。 */
    private void playThemeTransition(Bitmap bmp) {
        if (bmp == null) return;
        try {
            final ViewGroup decor = (ViewGroup) getWindow().getDecorView();
            final ImageView cover = new ImageView(this);
            cover.setScaleType(ImageView.ScaleType.CENTER_CROP);
            cover.setImageBitmap(bmp);
            cover.setAlpha(1f);
            decor.addView(cover, new ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
            cover.animate().alpha(0f)
                    .setDuration(420)
                    .setInterpolator(Motion.EASE_OUT)
                    .withEndAction(new Runnable() {
                        @Override
                        public void run() {
                            try {
                                decor.removeView(cover);
                                bmp.recycle();
                            } catch (Throwable ignored) {
                            }
                        }
                    })
                    .start();
            // 兜底：万一动画被打断（Activity 销毁等），1.2s 后强制移除，避免一直盖着
            cover.postDelayed(new Runnable() {
                @Override
                public void run() {
                    if (cover.getParent() != null) {
                        try {
                            decor.removeView(cover);
                        } catch (Throwable ignored) {
                        }
                    }
                }
            }, 1200L);
        } catch (Throwable ignored) {
        }
    }

    /** 读系统栏高度（状态栏 / 导航栏），取不到就用 dp 兜底。 */
    private int systemBarHeight(String name, int fallbackDp) {
        int id = getResources().getIdentifier(name, "dimen", "android");
        if (id > 0) {
            return getResources().getDimensionPixelSize(id);
        }
        return Ui.dp(this, fallbackDp);
    }

    /** recreate（如主题切换）后恢复当前所在页。 */
    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putInt("tab", currentTab);
    }

    /** 从后台回来时静默探活：连接死了就自动重连，不弹窗不打扰。 */
    @Override
    protected void onResume() {
        super.onResume();
        startPolling();   // HDR/SDR 自动识别
        if (AppState.isConnected() && AppState.hasEverConnected()) {
            // 发一条轻量命令探活；exec() 内部会自动重连并重试
            AppState.exec(new AppState.Task() {
                @Override
                public Object run(Monitor m) throws Exception {
                    m.connectAndRead();
                    return AppState.Snapshot.take(m);
                }
            }, new AppState.Cb() {
                @Override
                public void done(Object result, Exception err) {
                    if (err == null && result instanceof AppState.Snapshot) {
                        applySnapshot((AppState.Snapshot) result);
                        setStatus(true, "已连接");
                        connectBtn.setText("断开连接");
                        checkGuardian();
                    } else if (err instanceof AppState.ConnectionLostException) {
                        setStatus(false, "连接已断开");
                        connectBtn.setText("连接");
                    }
                }
            });
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        stopPolling();
    }

    // ---------------------------------------------------------------- 顶部 / 底部

    private View buildHeader() {
        LinearLayout h = new LinearLayout(this);
        h.setOrientation(LinearLayout.HORIZONTAL);
        h.setGravity(Gravity.CENTER_VERTICAL);
        int p = Ui.dp(this, 16);
        h.setPadding(p, Ui.dp(this, 18), p, Ui.dp(this, 12));

        LinearLayout left = new LinearLayout(this);
        left.setOrientation(LinearLayout.VERTICAL);
        TextView title = Ui.text(this, "红米 G Pro 27U", 20, Ui.TEXT, true);
        headerTitle = title;
        left.addView(title);
        subText = Ui.text(this, "极简控制台 · 手机端", 12, Ui.SUB, false);
        left.addView(subText);
        h.addView(left, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1));

        LinearLayout badge = new LinearLayout(this);
        badge.setOrientation(LinearLayout.HORIZONTAL);
        badge.setGravity(Gravity.CENTER_VERTICAL);
        badge.setPadding(Ui.dp(this, 10), Ui.dp(this, 6),
                Ui.dp(this, 10), Ui.dp(this, 6));
        Ui.setCorner(badge, Ui.alpha(Ui.CARD_ALT, 0.92f), Ui.dp(this, 99));
        statusDot = Ui.text(this, "●", 11, Ui.SUB, false);
        statusDot.setPadding(0, 0, Ui.dp(this, 6), 0);
        badge.addView(statusDot);
        statusText = Ui.text(this, "未连接", 12, Ui.SUB, true);
        badge.addView(statusText);
        h.addView(badge);
        return h;
    }

    private View buildNav() {
        LinearLayout nav = new LinearLayout(this);
        nav.setOrientation(LinearLayout.HORIZONTAL);
        // 磨砂模式：底栏要真的挡住下面的内容（半透明会露出卡片边缘，很脏）
        nav.setBackgroundColor(Ui.STYLE_IOS ? Ui.BG : Ui.NAV);
        nav.setPadding(Ui.dp(this, 6), Ui.dp(this, 8),
                Ui.dp(this, 6), Ui.dp(this, 10));
        int[] iconKinds = {IconView.HOME, IconView.DISPLAY, IconView.GAME,
                IconView.REMOTE, IconView.SOURCE, IconView.SETTINGS};
        for (int i = 0; i < 6; i++) {
            final int idx = i;
            LinearLayout item = new LinearLayout(this);
            item.setOrientation(LinearLayout.VERTICAL);
            item.setGravity(Gravity.CENTER);
            item.setPadding(0, Ui.dp(this, 6), 0, Ui.dp(this, 4));

            IconView icon = new IconView(this, iconKinds[i]);
            icon.setTint(i == 0 ? Ui.ACCENT : Ui.SUB);
            LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(
                    Ui.dp(this, 25), Ui.dp(this, 25));
            ilp.gravity = Gravity.CENTER_HORIZONTAL;
            ilp.bottomMargin = Ui.dp(this, 5);
            item.addView(icon, ilp);
            tabIcons[i] = icon;

            TextView label = Ui.text(this, TAB_NAMES[i], 10,
                    i == 0 ? Ui.ACCENT : Ui.SUB, i == 0);
            label.setGravity(Gravity.CENTER);
            // 垂直 LinearLayout 默认子项宽度 MATCH_PARENT，文字会贴左而非居中，必须显式 WRAP_CONTENT
            LinearLayout.LayoutParams llp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT);
            llp.gravity = Gravity.CENTER_HORIZONTAL;
            item.addView(label, llp);
            tabs[i] = label;
            item.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    switchTab(idx);
                }
            });
            nav.addView(item, new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        }
        return nav;
    }

    private void switchTab(int idx) {
        final boolean sameTab = idx == currentTab;
        final long now = System.currentTimeMillis();
        final boolean rapid = (now - lastTabSwitchAt) < 380L;   // 连点窗口
        // 同一页重复点 / 连点 → 不播页面入场动画，只保留图标弹簧
        final boolean animate = firstTabSwitch || (!sameTab && !rapid);
        firstTabSwitch = false;
        lastTabSwitchAt = now;
        currentTab = idx;
        for (int i = 0; i < 6; i++) {
            pageViews[i].setVisibility(i == idx ? View.VISIBLE : View.GONE);
            // 每个标签用自己页面的色相点亮，不再是全站一种颜色
            int hue = Ui.pageHue(i);
            tabs[i].setTextColor(i == idx ? hue : Ui.SUB);
            tabs[i].setTypeface(i == idx ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
            IconView icon = tabIcons[i];
            if (icon != null) {
                icon.setTint(i == idx ? hue : Ui.SUB);
            }
        }
        // 切页动画：正常切换才播；连点/重复点直接归位，避免页面一直处于"刷新"状态
        if (animate) {
            Ui.enterPage(pages[idx], pageViews[idx]);
        } else {
            Ui.settlePage(pages[idx], pageViews[idx]);
        }
        // 选中的图标弹簧弹一下（按下手感）
        final IconView cur = tabIcons[idx];
        if (cur != null) {
            cur.setScaleX(0.82f);
            cur.setScaleY(0.82f);
            Motion.spring(0.82f, 1f, 1.2f, Motion.enabled(this), new Motion.OnSpring() {
                @Override
                public void onValue(float value) {
                    float v = Math.min(1f, value);   // 同样夹紧，避免越界被裁
                    cur.setScaleX(v);
                    cur.setScaleY(v);
                }

                @Override
                public void onEnd(float value) {
                    cur.setScaleX(1f);
                    cur.setScaleY(1f);
                }
            });
        }
    }

    // ---------------------------------------------------------------- 页面 0：主控台

    private void buildHome() {
        Ui.usePageHue(0);
        LinearLayout pg = pages[0];
        pg.addView(Ui.largeTitle(this, "主控台", IconView.HOME));

        LinearLayout dev = Ui.card(this);
        dev.addView(Ui.hint(this, "当前设备"));
        modelText = Ui.text(this, "尚未连接", 19, Ui.TEXT, true);
        modelText.setPadding(0, Ui.dp(this, 6), 0, Ui.dp(this, 4));
        dev.addView(modelText);
        TextView tip = Ui.hint(this, "同一 WiFi · ADB 5555 · 无需电脑");
        dev.addView(tip);
        TextView refresh = Ui.bigButton(this, "重新读取状态", false);
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rlp.topMargin = Ui.dp(this, 12);
        refresh.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                refreshState();
            }
        });
        dev.addView(refresh, rlp);
        pg.addView(dev, Ui.cardLp(this));

        addSlider(pg, 0, "亮度", "backlight", 1, 100, 100);

        // 主控台第二项改为精密控光（4 档枚举，不用滑杆）
        Monitor.ParamDef dim = Monitor.paramDef("picture_local_dimming");
        LinearLayout dimCard = Ui.card(this);
        dimCard.addView(Ui.title(this, "精密控光"));
        LinearLayout dimRow = Ui.chipRow(this, dim.names, 0);
        dimRow.setLayoutParams(withTop(Ui.dp(this, 12)));
        dimCard.addView(dimRow);
        pg.addView(dimCard, Ui.cardLp(this));
        chips.add(new ChipSpec("param", dim.key, dim.values, dimRow));
        bindChips(dimRow, dim.values, "param", dim.key);

        LinearLayout modeCard = Ui.card(this);
        modeCard.addView(Ui.title(this, "图像模式"));
        modeHintText = Ui.hint(this, "当前信号：检测中…");
        modeCard.addView(modeHintText, withTop(Ui.dp(this, 4)));
        modeRow = Ui.chipRow(this, Monitor.MODE_NAMES, 0);
        modeRow.setLayoutParams(withTop(Ui.dp(this, 12)));
        modeCard.addView(modeRow);
        pg.addView(modeCard, Ui.cardLp(this));
        bindModes(modeRow);

        LinearLayout quick = Ui.card(this);
        quick.addView(Ui.title(this, "快捷控制"));
        LinearLayout swRow = new LinearLayout(this);
        swRow.setOrientation(LinearLayout.HORIZONTAL);
        swRow.setGravity(Gravity.CENTER_VERTICAL);
        swRow.setLayoutParams(withTop(Ui.dp(this, 8)));
        TextView swLabel = Ui.text(this, "自动感光", 14, Ui.TEXT, false);
        swRow.addView(swLabel, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        lightSwitch = new IosSwitch(this);
        lightSwitch.setThumbTintList(
                android.content.res.ColorStateList.valueOf(Ui.SWITCH_ON));
        lightSwitch.setTrackTintList(
                android.content.res.ColorStateList.valueOf(Ui.SWITCH_TRACK));
        swRow.addView(lightSwitch);
        quick.addView(swRow);
        lightSwitch.setOnCheckedChangeListener(
                new android.widget.CompoundButton.OnCheckedChangeListener() {
                    @Override
                    public void onCheckedChanged(
                            android.widget.CompoundButton b, final boolean on) {
                        if (suppress) return;
                        runCmd(new AppState.Task() {
                            @Override
                            public Object run(Monitor m) throws Exception {
                                m.setLightSensor(on);
                                return null;
                            }
                        }, "感光已" + (on ? "开启" : "关闭"));
                    }
                });

        LinearLayout keys = new LinearLayout(this);
        keys.setOrientation(LinearLayout.HORIZONTAL);
        keys.setLayoutParams(withTop(Ui.dp(this, 14)));
        TextView volDown = Ui.bigButton(this, "音量 −", false);
        TextView volUp = Ui.bigButton(this, "音量 +", false);
        TextView power = Ui.bigButton(this, "电源", false);
        LinearLayout.LayoutParams klp = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1);
        klp.rightMargin = Ui.dp(this, 8);
        keys.addView(volDown, klp);
        LinearLayout.LayoutParams klp2 = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1);
        klp2.rightMargin = Ui.dp(this, 8);
        keys.addView(volUp, klp2);
        LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1);
        keys.addView(power, plp);
        quick.addView(keys);
        // 符号键名与桌面版一致，避免部分 MiTV 固件对数字键码解析相反
        volDown.setOnClickListener(keyClick("KEYCODE_VOLUME_DOWN"));
        volUp.setOnClickListener(keyClick("KEYCODE_VOLUME_UP"));
        power.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                new AlertDialog.Builder(MainActivity.this)
                        .setTitle("电源")
                        .setMessage("让显示器进入待机 / 唤醒？")
                        .setNegativeButton("取消", null)
                        .setPositiveButton("确定", (d, w) -> runCmd(m -> {
                            m.power();
                            return null;
                        }, "已发送电源键"))
                        .show();
            }
        });
        pg.addView(quick, Ui.cardLp(this));

        // 电源：关机 / 重启 / 息屏（独立卡片，放首页最底部）
        LinearLayout pwr = Ui.card(this);
        pwr.addView(Ui.title(this, "电源"));
        LinearLayout pwrRow = new LinearLayout(this);
        pwrRow.setOrientation(LinearLayout.HORIZONTAL);
        pwrRow.setLayoutParams(withTop(Ui.dp(this, 12)));
        TextView pwrOff = Ui.bigButton(this, "关机", false);
        TextView pwrReboot = Ui.bigButton(this, "重启", false);
        TextView pwrSleep = Ui.bigButton(this, "息屏", false);
        LinearLayout.LayoutParams w1 = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1);
        w1.rightMargin = Ui.dp(this, 8);
        pwrRow.addView(pwrOff, w1);
        LinearLayout.LayoutParams w2 = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1);
        w2.rightMargin = Ui.dp(this, 8);
        pwrRow.addView(pwrReboot, w2);
        pwrRow.addView(pwrSleep, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        pwr.addView(pwrRow);
        pwr.addView(Ui.hint(this, "关机后需按机身电源键开机 · 息屏可遥控/按键唤醒"),
                withTop(Ui.dp(this, 10)));
        pg.addView(pwr, Ui.cardLp(this));

        pwrOff.setOnClickListener(v -> new AlertDialog.Builder(this)
                .setTitle("关机")
                .setMessage("显示器将完全关闭（断电），之后需按机身电源键开机。确定？")
                .setNegativeButton("取消", null)
                .setPositiveButton("确定", (d, w) -> runCmd(m -> {
                    m.shutdown();
                    return null;
                }, "已发送关机指令"))
                .show());
        pwrReboot.setOnClickListener(v -> new AlertDialog.Builder(this)
                .setTitle("重启")
                .setMessage("显示器将重新启动（约 1 分钟）。确定？")
                .setNegativeButton("取消", null)
                .setPositiveButton("确定", (d, w) -> runCmd(m -> {
                    m.rebootDevice();
                    return null;
                }, "已发送重启指令"))
                .show());
        pwrSleep.setOnClickListener(v -> {
            if (!AppState.isConnected()) {
                toast("请先连接显示器");
                return;
            }
            runCmd(m -> {
                m.screenOff();
                return null;
            }, "已发送息屏指令");
        });
    }

    private View.OnClickListener keyClick(final String keyName) {
        return new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                runCmd(new AppState.Task() {
                    @Override
                    public Object run(Monitor m) throws Exception {
                        m.key(keyName);
                        return null;
                    }
                }, null);
            }
        };
    }

    // ---------------------------------------------------------------- 页面 1：画面

    private void buildPicture() {
        Ui.usePageHue(1);
        LinearLayout pg = pages[1];
        pg.addView(Ui.largeTitle(this, "画面", IconView.DISPLAY));

        // HDR/SDR 状态徽章：实时显示当前信号档位
        LinearLayout badgeCard = Ui.card(this);
        signalBadge = Ui.bigButton(this, "当前信号：检测中…", false);
        badgeCard.addView(signalBadge);
        pg.addView(badgeCard, Ui.cardLp(this));

        TextView cap = Ui.hint(this, "拖动滑杆后松手即生效 · 参数即时下发 · 自动记忆 SDR/HDR 各自调整");
        cap.setPadding(Ui.dp(this, 4), 0, 0, Ui.dp(this, 8));
        pg.addView(cap);

        addSlider(pg, 1, "亮度", "backlight", 1, 100, 100);
        addSlider(pg, 1, "黑电平", "black_level", 0, 100, 50);
        addSlider(pg, 1, "对比度", "contrast", 0, 100, 50);
        addSlider(pg, 1, "饱和度", "saturation", 0, 100, 50);
        addSlider(pg, 1, "色调", "hue", 0, 100, 50);
        addSlider(pg, 1, "锐度", "sharpness", 0, 100, 1);

        for (Monitor.ParamDef def : Monitor.PARAMS) {
            LinearLayout card = Ui.card(this);
            card.addView(Ui.title(this, def.label));
            int selected = 0;
            // ≤4 个选项 → 排成单行（胶囊会同步缩小）；5~6 个仍分两行，避免文字挤爆
            int perRow = def.names.length <= 4 ? def.names.length : 3;
            LinearLayout grid = Ui.chipGrid(this, def.names, selected, perRow);
            grid.setLayoutParams(withTop(Ui.dp(this, 12)));
            card.addView(grid);
            pg.addView(card, Ui.cardLp(this));
            chips.add(new ChipSpec("param", def.key, def.values, grid));
            bindChips(grid, def.values, "param", def.key);
            // HDR 色调映射卡片记下来，SDR 时隐藏
            if ("picture_hdr_tone_mapping".equals(def.key)) {
                hdrToneCard = card;
            }
        }

        // 运动补偿（MEMC）：电视系统的插帧平滑，显示器输入同样可用
        LinearLayout memcCard = Ui.card(this);
        memcCard.addView(Ui.title(this, "运动补偿（MEMC）"));
        memcCard.addView(Ui.hint(this, "插帧平滑运动画面 · 观影/体育建议开 · 竞技游戏建议关（会增加输入延迟）"));
        LinearLayout memcGrid = Ui.chipGrid(this, new String[]{"关", "开"}, 0, 2);
        memcGrid.setLayoutParams(withTop(Ui.dp(this, 12)));
        memcCard.addView(memcGrid);
        pg.addView(memcCard, Ui.cardLp(this));
        chips.add(new ChipSpec("memc", "memc",
                new int[]{0, 1}, memcGrid));
        bindChips(memcGrid, new int[]{0, 1}, "memc", "memc");
    }

    // ---------------------------------------------------------------- 页面 2：游戏

    private void buildGame() {
        Ui.usePageHue(2);
        LinearLayout pg = pages[2];
        pg.addView(Ui.largeTitle(this, "游戏", IconView.GAME));

        // 提示条：非游戏模式时提示功能未生效
        LinearLayout hintCard = Ui.card(this);
        hintCard.addView(Ui.hint(this, "当前不是游戏模式时，下方功能可能不生效。FreeSync 开启会自动切到游戏模式。"));
        pg.addView(hintCard, Ui.cardLp(this));

        // 准星：关/1/2/3/4/5
        LinearLayout fsCard = Ui.card(this);
        fsCard.addView(Ui.title(this, "准星"));
        LinearLayout fsGrid = Ui.chipGrid(this,
                new String[]{"关", "1", "2", "3", "4", "5"}, 0, 6);
        fsGrid.setLayoutParams(withTop(Ui.dp(this, 12)));
        fsCard.addView(fsGrid);
        pg.addView(fsCard, Ui.cardLp(this));
        chips.add(new ChipSpec("game", "front_sight_index",
                new int[]{0, 1, 2, 3, 4, 5}, fsGrid));
        bindChips(fsGrid, new int[]{0, 1, 2, 3, 4, 5}, "game", "front_sight_index");

        // 动态准星 + 狙击镜夜视（两个开关放一行）
        LinearLayout dynCard = Ui.card(this);
        dynCard.addView(Ui.title(this, "动态准星"));
        LinearLayout dynGrid = Ui.chipGrid(this, new String[]{"关", "开"}, 0, 2);
        dynGrid.setLayoutParams(withTop(Ui.dp(this, 12)));
        dynCard.addView(dynGrid);
        pg.addView(dynCard, Ui.cardLp(this));
        chips.add(new ChipSpec("game", "mt_game_dynamic_ft",
                new int[]{0, 1}, dynGrid));
        bindChips(dynGrid, new int[]{0, 1}, "game", "mt_game_dynamic_ft");

        // 狙击镜
        LinearLayout scopeCard = Ui.card(this);
        scopeCard.addView(Ui.title(this, "狙击镜"));
        LinearLayout scopeGrid = Ui.chipGrid(this,
                new String[]{"关", "1.1x", "1.3x", "1.5x", "1.7x", "2.0x"}, 0, 3);
        scopeGrid.setLayoutParams(withTop(Ui.dp(this, 12)));
        scopeCard.addView(scopeGrid);
        pg.addView(scopeCard, Ui.cardLp(this));
        chips.add(new ChipSpec("game", "mt_game_scope",
                new int[]{0, 1, 3, 5, 7, 10}, scopeGrid));
        bindChips(scopeGrid, new int[]{0, 1, 3, 5, 7, 10}, "game", "mt_game_scope");

        // 狙击镜夜视
        LinearLayout nightCard = Ui.card(this);
        nightCard.addView(Ui.title(this, "狙击镜夜视"));
        LinearLayout nightGrid = Ui.chipGrid(this, new String[]{"关", "开"}, 0, 2);
        nightGrid.setLayoutParams(withTop(Ui.dp(this, 12)));
        nightCard.addView(nightGrid);
        pg.addView(nightCard, Ui.cardLp(this));
        chips.add(new ChipSpec("game", "mt_game_scope_night",
                new int[]{0, 1}, nightGrid));
        bindChips(nightGrid, new int[]{0, 1}, "game", "mt_game_scope_night");

        // 320Hz 竞技模式
        LinearLayout hzCard = Ui.card(this);
        hzCard.addView(Ui.title(this, "320Hz 竞技模式"));
        hzCard.addView(Ui.hint(this, "切换 EDID 版本，会连带影响刷新率/FreeSync/画面参数"),
                withTop(Ui.dp(this, 4)));
        LinearLayout hzGrid = Ui.chipGrid(this, new String[]{"关", "开"}, 0, 2);
        hzGrid.setLayoutParams(withTop(Ui.dp(this, 12)));
        hzCard.addView(hzGrid);
        pg.addView(hzCard, Ui.cardLp(this));
        chips.add(new ChipSpec("game320", "mode_320",
                new int[]{0, 1}, hzGrid));
        bindChips(hzGrid, new int[]{0, 1}, "game320", "mode_320");

        // FreeSync Premium Pro
        LinearLayout fsyncCard = Ui.card(this);
        fsyncCard.addView(Ui.title(this, "FreeSync Premium Pro"));
        fsyncCard.addView(Ui.hint(this, "开启后显示器会自动切到游戏模式（固件限制）"),
                withTop(Ui.dp(this, 4)));
        LinearLayout fsyncGrid = Ui.chipGrid(this, new String[]{"关", "开"}, 0, 2);
        fsyncGrid.setLayoutParams(withTop(Ui.dp(this, 12)));
        fsyncCard.addView(fsyncGrid);
        pg.addView(fsyncCard, Ui.cardLp(this));
        chips.add(new ChipSpec("freesync", "freesync",
                new int[]{0, 1}, fsyncGrid));
        bindChips(fsyncGrid, new int[]{0, 1}, "freesync", "freesync");

        // FreeSync 模式记忆
        LinearLayout fsMemCard = Ui.card(this);
        fsMemCard.addView(Ui.title(this, "FreeSync 模式记忆"));
        fsMemCard.addView(Ui.hint(this, "开启后：关 FreeSync 时自动切回之前的画面模式"),
                withTop(Ui.dp(this, 4)));
        IosSwitch fsMemSwitch = new IosSwitch(this);
        fsMemSwitch.setChecked(AppState.isFreeSyncMemoryEnabled());
        fsMemSwitch.setThumbTintList(android.content.res.ColorStateList.valueOf(Ui.SWITCH_ON));
        fsMemSwitch.setTrackTintList(android.content.res.ColorStateList.valueOf(Ui.SWITCH_TRACK));
        fsMemSwitch.setOnCheckedChangeListener((b, on) -> {
            AppState.setFreeSyncMemoryEnabled(on);
            if (on) toast("FreeSync 模式记忆已开启");
            else toast("FreeSync 模式记忆已关闭");
        });
        LinearLayout fsMemRow = new LinearLayout(this);
        fsMemRow.setOrientation(LinearLayout.HORIZONTAL);
        fsMemRow.setGravity(Gravity.CENTER_VERTICAL);
        fsMemRow.addView(fsMemSwitch);
        LinearLayout.LayoutParams fsMlp = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1);
        fsMemCard.addView(fsMemRow, withTop(Ui.dp(this, 8)));
        pg.addView(fsMemCard, Ui.cardLp(this));

        // FPS 计数器
        LinearLayout fpsCard = Ui.card(this);
        fpsCard.addView(Ui.title(this, "FPS 计数器"));
        LinearLayout fpsGrid = Ui.chipGrid(this,
                new String[]{"关", "刷新率", "柱状图"}, 0, 3);
        fpsGrid.setLayoutParams(withTop(Ui.dp(this, 12)));
        fpsCard.addView(fpsGrid);
        pg.addView(fpsCard, Ui.cardLp(this));
        chips.add(new ChipSpec("game", "monitor_menu_fps_counter",
                new int[]{0, 1, 2}, fpsGrid));
        bindChips(fpsGrid, new int[]{0, 1, 2}, "game", "monitor_menu_fps_counter");

        // 秒表
        LinearLayout swCard = Ui.card(this);
        swCard.addView(Ui.title(this, "秒表"));
        LinearLayout swGrid = Ui.chipGrid(this, new String[]{"关", "开"}, 0, 2);
        swGrid.setLayoutParams(withTop(Ui.dp(this, 12)));
        swCard.addView(swGrid);
        pg.addView(swCard, Ui.cardLp(this));
        chips.add(new ChipSpec("game", "monitor_menu_stopwatch",
                new int[]{0, 1}, swGrid));
        bindChips(swGrid, new int[]{0, 1}, "game", "monitor_menu_stopwatch");

        // 定时器
        LinearLayout tmCard = Ui.card(this);
        tmCard.addView(Ui.title(this, "定时器"));
        LinearLayout tmGrid = Ui.chipGrid(this,
                new String[]{"关", "1分钟", "5分钟", "30分钟", "60分钟"}, 0, 3);
        tmGrid.setLayoutParams(withTop(Ui.dp(this, 12)));
        tmCard.addView(tmGrid);
        pg.addView(tmCard, Ui.cardLp(this));
        chips.add(new ChipSpec("game", "monitor_menu_timer",
                new int[]{0, 60, 300, 1800, 3600}, tmGrid));
        bindChips(tmGrid, new int[]{0, 60, 300, 1800, 3600}, "game", "monitor_menu_timer");
    }

    // ---------------------------------------------------------------- 页面 3：遥控器

    private void buildRemote() {
        Ui.usePageHue(3);
        LinearLayout pg = pages[3];
        pg.addView(Ui.largeTitle(this, "遥控", IconView.REMOTE));

        // 电源：息屏 重启 唤醒（置顶，紧凑一行，无标题无提示）
        LinearLayout pwr = Ui.card(this);
        LinearLayout pwrRow = new LinearLayout(this);
        pwrRow.setOrientation(LinearLayout.HORIZONTAL);
        TextView btnSleep = Ui.compactButton(this, "息屏", false);
        TextView btnReboot = Ui.compactButton(this, "重启", false);
        TextView btnWake = Ui.compactButton(this, "唤醒", false);
        pwrRow.addView(btnSleep, padLp(1, Ui.dp(this, 8)));
        pwrRow.addView(btnReboot, padLp(1, Ui.dp(this, 8)));
        pwrRow.addView(btnWake, padLp(1, 0));
        pwr.addView(pwrRow);
        pg.addView(pwr, remoteLp());

        // 息屏直发；重启需确认；唤醒走 WAKEUP 键
        btnSleep.setOnClickListener(v -> {
            if (!AppState.isConnected()) {
                toast("请先连接显示器");
                return;
            }
            runCmd(m -> {
                m.screenOff();
                return null;
            }, "已发送息屏指令");
        });
        btnReboot.setOnClickListener(v -> new AlertDialog.Builder(this)
                .setTitle("重启")
                .setMessage("显示器将重新启动（约 1 分钟）。确定？")
                .setNegativeButton("取消", null)
                .setPositiveButton("确定", (d, w) -> runCmd(m -> {
                    m.rebootDevice();
                    return null;
                }, "已发送重启指令"))
                .show());
        btnWake.setOnClickListener(keyClick("KEYCODE_WAKEUP"));

        // 一键回到目标信号源（长按 = 把当前信号设为目标）
        LinearLayout src = Ui.card(this);
        TextView btnTarget = Ui.compactButton(this, "回到目标信号源", true);
        src.addView(btnTarget);
        remoteSourceText = Ui.hint(this, "");
        src.addView(remoteSourceText, withTop(Ui.dp(this, 6)));
        pg.addView(src, remoteLp());

        btnTarget.setOnClickListener(v -> {
            if (!AppState.isConnected()) {
                toast("请先连接显示器");
                return;
            }
            final int target = AppState.getRemoteTargetSource();
            if (target < 0) {
                toast("尚未设置目标信号源，长按此键可设置");
                return;
            }
            runCmd(m -> {
                m.setSource(target);
                return null;
            }, "已切回 " + Monitor.sourceName(target));
        });
        btnTarget.setOnLongClickListener(v -> {
            if (lastSource < 0) {
                toast("尚未获取当前信号源，请先连接");
                return true;
            }
            AppState.setRemoteTargetSource(lastSource);
            updateRemoteHint();
            toast("已设为目标：" + Monitor.sourceName(lastSource));
            return true;
        });

        // 常用键：返回 菜单 主页 / 音量− 音量+ 语音助手（紧凑，无标题）
        LinearLayout keys = Ui.card(this);
        LinearLayout row1 = new LinearLayout(this);
        row1.setOrientation(LinearLayout.HORIZONTAL);
        row1.addView(padButton("返回", "KEYCODE_BACK"), padLp(1, Ui.dp(this, 8)));
        row1.addView(padButton("菜单", "KEYCODE_MENU"), padLp(1, Ui.dp(this, 8)));
        row1.addView(padButton("主页", "KEYCODE_HOME"), padLp(1, 0));
        keys.addView(row1);

        LinearLayout row2 = new LinearLayout(this);
        row2.setOrientation(LinearLayout.HORIZONTAL);
        row2.setLayoutParams(withTop(Ui.dp(this, 6)));
        row2.addView(padButton("音量 −", "KEYCODE_VOLUME_DOWN"), padLp(1, Ui.dp(this, 8)));
        row2.addView(padButton("音量 +", "KEYCODE_VOLUME_UP"), padLp(1, Ui.dp(this, 8)));
        TextView btnVoice = Ui.compactButton(this, "语音助手", false);
        row2.addView(btnVoice, padLp(1, 0));
        // 语音助手：KEYCODE_VOICE_ASSIST 在部分 MiTV 固件无响应，
        // 改走系统 Assist 通道 + KEYCODE_ASSIST 双保险
        btnVoice.setOnClickListener(v -> runCmd(m -> {
            m.shell("am start -a android.intent.action.ASSIST; input keyevent KEYCODE_ASSIST");
            return null;
        }, "已唤起语音助手"));
        keys.addView(row2);
        pg.addView(keys, Ui.cardLp(this));

        // 方向：圆环触控盘（置底）——点按四向/中键 OK，绕圈滑动翻页
        LinearLayout pad = Ui.card(this);
        pad.addView(Ui.title(this, "方向"));
        CirclePad circle = new CirclePad(this);
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
                Ui.dp(this, 228), Ui.dp(this, 228));
        clp.gravity = Gravity.CENTER_HORIZONTAL;
        clp.topMargin = Ui.dp(this, 8);
        pad.addView(circle, clp);
        circle.setListener(new CirclePad.Listener() {
            @Override
            public void onKey(String keyName) {
                runCmd(m -> {
                    m.key(keyName);
                    return null;
                }, null);
            }
        });
        pg.addView(pad, remoteLp());
    }

    /** 遥控按键：keyName 为 null 时只建按钮不绑按键（电源键自定义行为）。 */
    private TextView padButton(String label, String keyName) {
        TextView t = Ui.compactButton(this, label, false);
        if (keyName != null) {
            t.setOnClickListener(keyClick(keyName));
        }
        return t;
    }

    private LinearLayout.LayoutParams padLp(float weight, int rightMargin) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, weight);
        lp.rightMargin = rightMargin;
        return lp;
    }

    /** 遥控页卡片外边距（比普通卡更紧，保证圆盘一屏露出）。 */
    private LinearLayout.LayoutParams remoteLp() {
        LinearLayout.LayoutParams lp = Ui.cardLp(this);
        lp.bottomMargin = Ui.dp(this, 8);
        return lp;
    }

    // ---------------------------------------------------------------- 页面 4：信号源

    private void buildSource() {
        Ui.usePageHue(4);
        LinearLayout pg = pages[4];
        pg.addView(Ui.largeTitle(this, "信号源", IconView.SOURCE));
        LinearLayout card = Ui.card(this);
        card.addView(Ui.title(this, "输入信号源"));
        card.addView(Ui.hint(this, "切换会重启播放器，属正常现象"),
                withTop(Ui.dp(this, 4)));

        LinearLayout grid = Ui.chipGrid(this, Monitor.SOURCE_NAMES, 0, 2);
        grid.setLayoutParams(withTop(Ui.dp(this, 14)));
        // 信号源按钮做高一点
        for (int r = 0; r < grid.getChildCount(); r++) {
            View row = grid.getChildAt(r);
            if (row instanceof LinearLayout) {
                LinearLayout lr = (LinearLayout) row;
                for (int i = 0; i < lr.getChildCount(); i++) {
                    View child = lr.getChildAt(i);
                    if (child instanceof TextView) {
                        ((TextView) child).setTextSize(16);
                        child.setPadding(Ui.dp(this, 10), Ui.dp(this, 20),
                                Ui.dp(this, 10), Ui.dp(this, 20));
                    }
                }
            }
        }
        card.addView(grid);
        pg.addView(card, Ui.cardLp(this));
        int[] vals = {23, 24, 29, 30};
        chips.add(new ChipSpec("source", null, vals, grid));
        bindChips(grid, vals, "source", null);

        TextView note = Ui.hint(this,
                "提示：切换后显示器需要 1~3 秒重新握手信号，期间黑屏属正常。");
        note.setPadding(Ui.dp(this, 6), Ui.dp(this, 4), Ui.dp(this, 6), 0);
        pg.addView(note);
    }

    // ---------------------------------------------------------------- 页面 5：设置

    private void buildSettings() {
        Ui.usePageHue(5);
        LinearLayout pg = pages[5];
        pg.addView(Ui.largeTitle(this, "设置", IconView.SETTINGS));

        LinearLayout conn = Ui.card(this);
        conn.addView(Ui.title(this, "连接显示器"));
        conn.addView(Ui.hint(this, "显示器 IP 地址（在电视 网络设置 里查看）"),
                withTop(Ui.dp(this, 4)));

        ipEdit = new EditText(this);
        ipEdit.setHint("例如 192.168.1.8");
        ipEdit.setTextColor(Ui.TEXT);
        ipEdit.setHintTextColor(Ui.SUB);
        ipEdit.setInputType(InputType.TYPE_CLASS_TEXT
                | InputType.TYPE_TEXT_VARIATION_URI);
        ipEdit.setSingleLine(true);
        ipEdit.setPadding(Ui.dp(this, 12), Ui.dp(this, 12),
                Ui.dp(this, 12), Ui.dp(this, 12));
        Ui.setCorner(ipEdit, Ui.alpha(Ui.CARD_ALT, 0.9f), Ui.dp(this, 22));
        conn.addView(ipEdit, withTop(Ui.dp(this, 12)));

        connectBtn = Ui.bigButton(this, "连接", true);
        connectBtn.setLayoutParams(withTop(Ui.dp(this, 12)));
        connectBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (AppState.isConnected()) {
                    AppState.disconnect(new AppState.Cb() {
                        @Override
                        public void done(Object r, Exception e) {
                            setStatus(false, "已断开");
                            connectBtn.setText("连接");
                        }
                    });
                } else {
                    String ip = ipEdit.getText().toString().trim();
                    if (ip.isEmpty()) {
                        toast("请先填写显示器 IP");
                        return;
                    }
                    doConnect(ip, false);
                }
            }
        });
        conn.addView(connectBtn);
        pg.addView(conn, Ui.cardLp(this));

        // 自动搜索按钮
        TextView scanBtn = Ui.bigButton(this, "自动搜索设备", false);
        scanBtn.setLayoutParams(withTop(Ui.dp(this, 8)));
        conn.addView(scanBtn);
        scanBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startScan(scanBtn);
            }
        });

        // 界面外观：深 / 浅
        LinearLayout themeCard = Ui.card(this);
        themeCard.addView(Ui.title(this, "界面外观"));
        LinearLayout themeRow = new LinearLayout(this);
        themeRow.setOrientation(LinearLayout.HORIZONTAL);
        themeRow.setGravity(Gravity.CENTER_VERTICAL);
        themeRow.setLayoutParams(withTop(Ui.dp(this, 10)));
        themeRow.addView(Ui.text(this, "白色界面", 14, Ui.TEXT, false),
                new LinearLayout.LayoutParams(0,
                        ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        final IosSwitch themeSwitch = new IosSwitch(this);
        themeSwitch.setChecked(AppState.isLightTheme());
        themeSwitch.setThumbTintList(
                android.content.res.ColorStateList.valueOf(Ui.SWITCH_ON));
        themeSwitch.setTrackTintList(
                android.content.res.ColorStateList.valueOf(Ui.SWITCH_TRACK));
        themeRow.addView(themeSwitch);
        themeCard.addView(themeRow);

        LinearLayout styleRow = new LinearLayout(this);
        styleRow.setOrientation(LinearLayout.HORIZONTAL);
        styleRow.setGravity(Gravity.CENTER_VERTICAL);
        styleRow.setLayoutParams(withTop(Ui.dp(this, 14)));
        styleRow.addView(Ui.text(this, "清新界面", 14, Ui.TEXT, false),
                new LinearLayout.LayoutParams(0,
                        ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        final IosSwitch styleSwitch = new IosSwitch(this);
        styleSwitch.setChecked(AppState.isIosStyle());
        styleSwitch.setThumbTintList(
                android.content.res.ColorStateList.valueOf(Ui.SWITCH_ON));
        styleSwitch.setTrackTintList(
                android.content.res.ColorStateList.valueOf(Ui.SWITCH_TRACK));
        styleRow.addView(styleSwitch);
        themeCard.addView(styleRow);

        themeCard.addView(Ui.hint(this,
                "深色：暗底配色 · 清新界面：蓝白渐变底、半透明卡片、大圆角 / 关掉则是普通界面（低饱和配色）"),
                withTop(Ui.dp(this, 10)));
        themeSwitch.setOnCheckedChangeListener((b, on) -> {
            AppState.setLightTheme(on);
            sThemeSnapshot = captureThemeSnapshot();   // 先留下旧主题的画面
            recreate();                                // 重建 UI 以应用新调色板
        });
        styleSwitch.setOnCheckedChangeListener((b, on) -> {
            AppState.setIosStyle(on);
            sThemeSnapshot = captureThemeSnapshot();
            recreate();   // 重建 UI 以应用新材质与圆角
        });
        pg.addView(themeCard, Ui.cardLp(this));

        // 默认启动页面：每次打开 App 直接进入所选页
        LinearLayout startCard = Ui.card(this);
        startCard.addView(Ui.title(this, "默认启动页面为"));
        startCard.addView(Ui.hint(this, "每次打开 App 时直接进入所选页面"),
                withTop(Ui.dp(this, 4)));
        final LinearLayout startGrid = Ui.chipGrid(this, TAB_NAMES,
                AppState.getStartupPage(), 3);
        startGrid.setLayoutParams(withTop(Ui.dp(this, 12)));
        startCard.addView(startGrid);
        pg.addView(startCard, Ui.cardLp(this));
        List<TextView> startChips = collectChips(startGrid);
        for (int i = 0; i < startChips.size(); i++) {
            final int idx = i;
            startChips.get(i).setOnClickListener(v -> {
                AppState.setStartupPage(idx);
                paintChips(startGrid, idx);
                toast("启动页已设为「" + TAB_NAMES[idx] + "」");
            });
        }

        // ADB 保活守护：防止显示器重启后 ADB 自动关闭
        LinearLayout guard = Ui.card(this);
        guard.addView(Ui.title(this, "ADB 保活守护"));
        guard.addView(Ui.hint(this, "部署到显示器后，重启/待机唤醒不再丢 ADB"),
                withTop(Ui.dp(this, 4)));
        guardStatusText = Ui.text(this, "状态：未检测", 13, Ui.SUB, false);
        guardStatusText.setPadding(0, Ui.dp(this, 10), 0, 0);
        guard.addView(guardStatusText);
        TextView deployBtn = Ui.bigButton(this, "一键部署 / 修复", true);
        deployBtn.setLayoutParams(withTop(Ui.dp(this, 12)));
        deployBtn.setOnClickListener(v -> deployGuardian());
        guard.addView(deployBtn);
        pg.addView(guard, Ui.cardLp(this));

        // 安装 APK 软件包
        LinearLayout install = Ui.card(this);
        install.addView(Ui.title(this, "安装 APK 软件包"));
        install.addView(Ui.hint(this, "通过无线 ADB 向显示器安装应用"),
                withTop(Ui.dp(this, 4)));
        TextView installBtn = Ui.bigButton(this, "选择并安装应用", true);
        installBtn.setLayoutParams(withTop(Ui.dp(this, 12)));
        installBtn.setOnClickListener(v -> pickAndInstallApk());
        install.addView(installBtn);
        pg.addView(install, Ui.cardLp(this));

        LinearLayout about = Ui.card(this);
        about.addView(Ui.title(this, "关于"));
        about.addView(Ui.text(this,
                "手机端直接通过 ADB 协议连接显示器 5555 端口，不依赖电脑、"
                        + "不需要在手机上安装 ADB 工具。\n\n"
                        + "APK 内置了已在显示器上授权的调试密钥，装好即可连接。\n\n"
                        + "若显示器恢复出厂设置导致连接被拒，请在显示器弹出的"
                        + "「允许 USB 调试吗？」对话框中勾选「一律允许」并确认。",
                13, Ui.SUB, false), withTop(Ui.dp(this, 8)));
        pg.addView(about, Ui.cardLp(this));

        LinearLayout ver = Ui.card(this);
        ver.addView(Ui.title(this, "版本"));
        ver.addView(Ui.hint(this, "Pocket Monitor Console 2.25 · 浅深双主题 · HDR/SDR 自动识别"),
                withTop(Ui.dp(this, 6)));
        pg.addView(ver, Ui.cardLp(this));
    }

    // ---------------------------------------------------------------- 控件构造 / 绑定

    private static class SliderSpec {
        String key;
        int min, max;
        SeekBar bar;
        /** 只有首页「亮度」挂了翻页数字。 */
        FlipNumber flip;
    }

    private static class ChipSpec {
        String kind, key;
        int[] values;
        LinearLayout box;

        ChipSpec(String kind, String key, int[] values, LinearLayout box) {
            this.kind = kind;
            this.key = key;
            this.values = values;
            this.box = box;
        }
    }

    private LinearLayout.LayoutParams withTop(int px) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = px;
        return lp;
    }

    private void addSlider(LinearLayout page, int pageIndex, String label,
                           String key, int min, int max, int initial) {
        final SliderSpec spec = new SliderSpec();
        spec.key = key;
        spec.min = min;
        spec.max = max;

        // 首页的亮度：一条窄带 —— 左边「屏幕亮度」，右边翻页时钟式大数字 + %，
        // 高度只有 58dp 左右，不占页面位置（原来的环形仪表显示有 bug，已去掉）
        if (pageIndex == 0 && "backlight".equals(key)) {
            LinearLayout bigCard = Ui.card(this);
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(android.view.Gravity.CENTER_VERTICAL);

            LinearLayout left = new LinearLayout(this);
            left.setOrientation(LinearLayout.VERTICAL);
            left.addView(Ui.title(this, "屏幕亮度"));
            left.addView(Ui.hint(this, "拖动下方滑杆调整"));
            row.addView(left, new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));

            FlipNumber flip = new FlipNumber(this);
            flip.setRange(min, max);
            flip.setValue(initial);
            row.addView(flip, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, Ui.dp(this, 58)));

            android.widget.TextView unit = Ui.num(this, "%", 18, Ui.SUB, true);
            unit.setPadding(Ui.dp(this, 6), 0, 0, 0);
            row.addView(unit);

            bigCard.addView(row);
            page.addView(bigCard, Ui.cardLp(this));
            spec.flip = flip;
        }

        LinearLayout card = Ui.sliderCard(this, label, min, max, initial,
                new SeekBar.OnSeekBarChangeListener() {
                    @Override
                    public void onProgressChanged(SeekBar s, int p, boolean fromUser) {
                        if (spec.flip != null) spec.flip.setValue(p + spec.min);
                    }

                    @Override
                    public void onStartTrackingTouch(SeekBar s) {
                    }

                    @Override
                    public void onStopTrackingTouch(final SeekBar s) {
                        Object tag = s.getTag();
                        if (!(tag instanceof SliderSpec)) return;
                        final SliderSpec sp = (SliderSpec) tag;
                        final int v = s.getProgress() + sp.min;
                        runCmd(new AppState.Task() {
                            @Override
                            public Object run(Monitor m) throws Exception {
                                m.setSlider(sp.key, v);
                                // 手动调滑杆时，把当前信号档位的值记进对应 bucket
                                if (!suppressMemory) {
                                    AppState.setParamMemory(m.isHdr, sp.key, v);
                                }
                                return null;
                            }
                        }, null);
                    }
                });
        spec.bar = Ui.barOf(card);
        if (spec.bar != null) spec.bar.setTag(spec);
        sliders.add(spec);
        page.addView(card, Ui.cardLp(this));
    }

    // ---------------- 图像模式：HDR/SDR 分档 ----------------

    private void bindModes(final LinearLayout box) {
        List<TextView> list = collectChips(box);
        for (int i = 0; i < list.size(); i++) {
            final int slot = i;
            list.get(i).setOnClickListener(v -> {
                if (!AppState.isConnected()) {
                    toast("请先连接显示器");
                    return;
                }
                final int val = currentHdr ? Monitor.MODE_HDR[slot]
                        : Monitor.MODE_SDR[slot];
                final String[] note = new String[1];
                paintChips(box, slot);
                runCmd(m -> {
                    // 切到游戏模式默认关闭 320Hz（4K160Hz，HDR/SDR 游戏按当前信号档）
                    if (slot == 1 && m.get320() == 1) {
                        m.set320(false);
                        note[0] = "已关闭 320Hz（游戏模式默认 4K160Hz）";
                    }
                    m.setMode(val);
                    applyAllMemory(m, null);
                    return AppState.Snapshot.take(m);
                }, null, (result, err) -> {
                    if (err == null && result instanceof AppState.Snapshot) {
                        applySnapshot((AppState.Snapshot) result);
                    }
                    if (err == null && note[0] != null) {
                        toast(note[0]);
                    }
                });
                updateModeCard(Monitor.isHdrMode(val), slot);
            });
        }
    }

    private void updateModeCard(boolean hdr, int selectedSlot) {
        currentHdr = hdr;
        modeHintText.setText(hdr
                ? "当前：HDR 模式 · 标准/游戏/电影 → HDR 显示器/游戏/电影"
                : "当前：SDR 模式 · 标准/游戏/电影 → 标准/游戏/电影");
        if (selectedSlot >= 0 && modeRow != null) paintChips(modeRow, selectedSlot);
        // 同步画面页状态徽章
        if (signalBadge != null) {
            signalBadge.setText(hdr ? "当前信号：HDR" : "当前信号：SDR");
            signalBadge.setTextColor(hdr ? Ui.ACCENT : Ui.SUB);
        }
        // SDR 时隐藏「HDR 色调映射」
        if (hdrToneCard != null) {
            hdrToneCard.setVisibility(hdr ? View.VISIBLE : View.GONE);
        }
    }

    // ---------------- HDR/SDR 全参数记忆（画面页 12 项） ----------------

    /** 在 worker 线程调用：按指定信号档位应用全部 12 项记忆值，并抑制回写。 */
    private void applyAllMemory(Monitor m, Boolean hdrOverride) {
        boolean hdr = hdrOverride != null ? hdrOverride : m.isHdr;
        suppressMemory = true;
        try {
            for (String key : AppState.MEM_KEYS) {
                int v = AppState.getParamMemory(hdr, key);
                if (v == Integer.MIN_VALUE) continue;
                try {
                    // 滑杆 key 走 setSlider，胶囊 key 走 setParam
                    if (isSliderKey(key)) {
                        m.setSlider(key, v);
                    } else {
                        m.setParam(key, v);
                    }
                } catch (Exception ignored) {
                }
            }
        } finally {
            suppressMemory = false;
        }
    }

    /** 判断是否为滑杆 key（6 个滑杆 vs 6 个胶囊参数）。 */
    private static boolean isSliderKey(String key) {
        return "backlight".equals(key) || "black_level".equals(key)
                || "contrast".equals(key) || "saturation".equals(key)
                || "hue".equals(key) || "sharpness".equals(key);
    }

    private void bindChips(LinearLayout box, final int[] values,
                           final String kind, final String key) {
        List<TextView> list = collectChips(box);
        for (int i = 0; i < list.size(); i++) {
            final int idx = i;
            final int value = i < values.length ? values[i] : -1;
            list.get(i).setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    if (!AppState.isConnected()) {
                        toast("请先连接显示器");
                        return;
                    }
                    paintChips(box, idx);
                    final String[] note = new String[1];
                    runCmd(new AppState.Task() {
                        @Override
                        public Object run(Monitor m) throws Exception {
                            if ("source".equals(kind)) {
                                m.setSource(value);
                                // 切信号源后 HDR/SDR 状态可能变化，自动应用对应记忆
                                applyAllMemory(m, null);
                                return null;
                            } else if ("game".equals(kind)) {
                                note[0] = m.setGameFeature(key, value);
                            } else if ("game320".equals(kind)) {
                                m.set320(value == 1);
                            } else if ("freesync".equals(kind)) {
                                boolean on = value == 1;
                                // FreeSync 模式记忆：仅在从关到开时记录，避免重复开启把记忆覆盖成游戏模式
                                if (on && AppState.isFreeSyncMemoryEnabled()
                                        && m.getFreeSync() != 1) {
                                    AppState.setFreeSyncPreviousMode(m.mode);
                                }
                                if (on) {
                                    // 开 FreeSync 默认关闭 320Hz（4K160Hz），并按当前信号档切 HDR/SDR 游戏模式
                                    if (m.get320() == 1) {
                                        m.set320(false);
                                        note[0] = "已关闭 320Hz（FreeSync 默认 4K160Hz）";
                                    }
                                    m.setMode(m.isHdr ? Monitor.MODE_HDR[1]
                                            : Monitor.MODE_SDR[1]);
                                }
                                m.setFreeSync(on);
                                // 关闭 FreeSync 时自动切回之前记住的画面模式
                                if (!on && AppState.isFreeSyncMemoryEnabled()) {
                                    int prev = AppState.getFreeSyncPreviousMode();
                                    if (prev > 0 && prev != m.mode) {
                                        m.setMode(prev);
                                    }
                                }
                            } else if ("memc".equals(kind)) {
                                m.setMemc(value == 1);
                                note[0] = value == 1
                                        ? "运动补偿已开启 · 略增输入延迟，观影更流畅"
                                        : "运动补偿已关闭";
                            } else {
                                m.setParam(key, value);
                                // 手动改任意参数时，把当前信号档位的值记进对应 bucket
                                if ("param".equals(kind) && !suppressMemory) {
                                    AppState.setParamMemory(m.isHdr, key, value);
                                }
                                return null;
                            }
                            // 游戏/320Hz/FreeSync 命令可能联动改了模式与参数，统一快照回刷高亮
                            return AppState.Snapshot.take(m);
                        }
                    }, null, (result, err) -> {
                        if (err == null && result instanceof AppState.Snapshot) {
                            applySnapshot((AppState.Snapshot) result);
                        }
                        if (err == null && note[0] != null && !note[0].isEmpty()) {
                            toast(note[0]);
                        }
                        if (err == null && "param".equals(kind)) {
                            // 主控台与画面页共用同一参数时，两处高亮同步
                            for (ChipSpec other : chips) {
                                if ("param".equals(other.kind) && key.equals(other.key)) {
                                    paintChips(other.box, idx);
                                }
                            }
                        }
                    });
                }
            });
        }
    }

    private List<TextView> collectChips(LinearLayout box) {
        List<TextView> out = new ArrayList<>();
        for (int r = 0; r < box.getChildCount(); r++) {
            View row = box.getChildAt(r);
            if (row instanceof TextView) {          // chipRow：单行直接放 TextView
                out.add((TextView) row);
                continue;
            }
            if (!(row instanceof LinearLayout)) continue;
            LinearLayout lr = (LinearLayout) row;
            for (int i = 0; i < lr.getChildCount(); i++) {
                View child = lr.getChildAt(i);
                if (child instanceof TextView) out.add((TextView) child);
            }
        }
        return out;
    }

    private void paintChips(LinearLayout box, int selected) {
        List<TextView> list = collectChips(box);
        for (int i = 0; i < list.size(); i++) {
            TextView t = list.get(i);
            boolean on = i == selected;
            // 统一交给 Ui.paintChip（胶囊圆角 + 与初始状态一致的配色）
            Ui.paintChip(t, on);
        }
    }

    // ---------------------------------------------------------------- 连接 / 状态

    private void doConnect(final String ip) {
        doConnect(ip, false);
    }

    private void doConnect(final String ip, final boolean silent) {
        setStatus(false, "连接中…");
        connectBtn.setText("连接中…");
        AppState.connect(ip, new AppState.Cb() {
            @Override
            public void done(Object result, Exception err) {
                if (err != null) {
                    setStatus(false, "连接失败");
                    connectBtn.setText("连接");
                    if (!silent) {
                        modelText.setText("连接失败");
                        subText.setText("同一 WiFi · ADB 5555 · 无需电脑");
                        new AlertDialog.Builder(MainActivity.this)
                                .setTitle("无法连接显示器")
                                .setMessage(err.getMessage()
                                        + "\n\n请确认：手机与显示器在同一 WiFi、"
                                        + "显示器已开启 ADB 调试、IP 填写正确。")
                                .setPositiveButton("知道了", null)
                                .show();
                    } else {
                        // 静默连接失败（保存的 IP 失效）→ 自动搜索并连接正确的设备
                        toast("保存的地址不可用，自动搜索设备…");
                        startScan(null, true);
                    }
                    return;
                }
                AppState.Snapshot s = (AppState.Snapshot) result;
                // 静默连接时若连到了非目标设备（如小米盒子占了旧 IP），自动重搜显示器
                if (silent && isWrongDevice(s.model)) {
                    setStatus(false, "设备不匹配，自动搜索显示器…");
                    toast("连接到的是 " + s.model + "，正在搜索显示器…");
                    startScan(null, true);
                    return;
                }
                applySnapshot(s);
                setStatus(true, "已连接");
                connectBtn.setText("断开连接");
                toast("连接成功，状态已同步");
                checkGuardian();
            }
        });
    }

    // ---------------- 自动搜索 ----------------

    private void startScan(final TextView btn) {
        startScan(btn, false);
    }

    /**
     * 扫描局域网 ADB 设备并自动连接。
     * auto=true 为启动兜底（btn 可为空）：静默扫描，优先按型号锁定显示器。
     */
    private void startScan(final TextView btn, final boolean auto) {
        if (!hasWifiPermission()) {
            toast("需要 WiFi 权限才能扫描，请检查权限设置");
            return;
        }
        if (btn != null) {
            btn.setText("扫描中…");
            btn.setEnabled(false);
        }
        setStatus(false, auto ? "自动搜索设备…" : "扫描局域网…");
        AppState.scanLan(new AppState.Cb() {
            @Override
            @SuppressWarnings("unchecked")
            public void done(Object result, Exception err) {
                if (btn != null) {
                    btn.setText("自动搜索设备");
                    btn.setEnabled(true);
                }
                if (err != null) {
                    setStatus(false, "扫描失败");
                    toast("扫描失败：" + err.getMessage());
                    return;
                }
                java.util.List<AdbConnection.ProbeResult> devices =
                        (java.util.List<AdbConnection.ProbeResult>) result;
                if (devices == null || devices.isEmpty()) {
                    setStatus(false, "未找到设备");
                    toast(auto
                            ? "自动搜索未发现任何 ADB 设备，请确认显示器已开机，或手动输入 IP"
                            : "当前网络下未发现任何 ADB 设备，请确认显示器已开机并开启 ADB 调试");
                    return;
                }
                // 先拆出「被占用」主机（TCP 通但 ADB 不响应）——单独提示，
                // 避免用户误以为显示器没开机
                java.util.List<AdbConnection.ProbeResult> alive =
                        new java.util.ArrayList<>();
                int busyCount = 0;
                for (AdbConnection.ProbeResult r : devices) {
                    if (AdbConnection.ProbeResult.BUSY.equals(r.model)) busyCount++;
                    else alive.add(r);
                }
                if (alive.isEmpty()) {
                    setStatus(false, "设备被占用");
                    toast("发现 " + busyCount + " 个 ADB 端口开放但无法握手——"
                            + "很可能正被另一台手机/电脑连接（显示器 ADB 只服务一个客户端）。"
                            + "请关闭其他设备上的连接后重试");
                    return;
                }
                // 统计目标显示器（Redmi G Pro 27U = MiTV-MFFU1），
                // 避免网络里有其他 ADB 设备（如小米盒子）时连错
                AdbConnection.ProbeResult monitor = null;
                int monitorCount = 0;
                for (AdbConnection.ProbeResult r : alive) {
                    if (isMonitorDevice(r)) {
                        monitorCount++;
                        if (monitor == null) monitor = r;
                    }
                }
                // 桌面版式结果报告（含占用提示）
                String busyNote = busyCount > 0 ? "，另有 " + busyCount + " 个端口被占用" : "";
                toast("发现 " + alive.size() + " 台 ADB 设备，其中 "
                        + monitorCount + " 台显示器" + busyNote);
                if (monitor != null) {
                    // 已经连着同一台就不重连
                    if (AppState.isConnected() && monitor.ip.equals(AppState.getIp())) {
                        setStatus(true, "已连接");
                        toast("显示器已连接 · " + monitor.ip + " — " + monitor.model);
                        return;
                    }
                    ipEdit.setText(monitor.ip);
                    doConnect(monitor.ip, false);
                    return;
                }
                // 没有目标显示器：单台兜底直连（型号识别失败时仍可用），多台不乱弹
                if (alive.size() == 1) {
                    AdbConnection.ProbeResult r = alive.get(0);
                    ipEdit.setText(r.ip);
                    doConnect(r.ip, false);
                    toast("未识别到显示器型号，连接唯一的设备 " + r.ip + " — " + r.model);
                } else {
                    setStatus(false, "未找到显示器");
                    showDevicePicker(alive);
                }
            }
        });
    }

    /** 目标设备识别（对齐桌面版 is_mitv_model）：型号含 mitv/MFFU 即显示器（MiTV-MFFU1）。 */
    private static boolean isMonitorDevice(AdbConnection.ProbeResult r) {
        String m = r.model == null ? "" : r.model.toLowerCase();
        return m.contains("mitv") || m.contains("mffu");
    }

    /** 已知的非目标设备（小米盒子等），静默连上时应改搜显示器。 */
    private static boolean isWrongDevice(String model) {
        if (model == null || model.isEmpty()) return false;
        String m = model.toUpperCase();
        return m.contains("MIBOX") || m.contains("BOX") || m.contains("STICK");
    }

    private void showDevicePicker(
            final java.util.List<AdbConnection.ProbeResult> devices) {
        String[] items = new String[devices.size()];
        for (int i = 0; i < devices.size(); i++) {
            items[i] = devices.get(i).toString();
        }
        new AlertDialog.Builder(this)
                .setTitle("未找到目标显示器，手动选择其他设备（共 " + devices.size() + " 台）")
                .setItems(items, new android.content.DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(android.content.DialogInterface d, int which) {
                        AdbConnection.ProbeResult r = devices.get(which);
                        ipEdit.setText(r.ip);
                        doConnect(r.ip, false);
                        toast("连接 " + r.ip + " — " + r.model);
                    }
                })
                .setNegativeButton("取消", null)
                .show();
    }

    private boolean hasWifiPermission() {
        return checkSelfPermission("android.permission.ACCESS_WIFI_STATE")
                == android.content.pm.PackageManager.PERMISSION_GRANTED;
    }

    private void refreshState() {
        if (!AppState.isConnected()) {
            toast("请先连接显示器");
            return;
        }
        runCmd(new AppState.Task() {
            @Override
            public Object run(Monitor m) throws Exception {
                m.connectAndRead();
                return AppState.Snapshot.take(m);
            }
        }, null, new AppState.Cb() {
            @Override
            public void done(Object result, Exception err) {
                if (err == null && result instanceof AppState.Snapshot) {
                    applySnapshot((AppState.Snapshot) result);
                    toast("状态已刷新");
                }
            }
        });
    }

    // ---------------------------------------------------------------- ADB 保活守护

    private void deployGuardian() {
        if (!AppState.isConnected()) {
            toast("请先连接显示器");
            return;
        }
        guardStatusText.setText("状态：正在部署…");
        guardStatusText.setTextColor(Ui.SUB);
        runCmd(m -> m.ensureGuardian(), "ADB 保活守护已部署", (result, err) -> {
            if (err == null && result instanceof Map) {
                applyGuardianStatus((Map<String, String>) result);
            } else if (err != null) {
                guardStatusText.setText("状态：部署失败 - " + err.getMessage());
                guardStatusText.setTextColor(Ui.RED);
            }
        });
    }

    private void checkGuardian() {
        if (!AppState.isConnected()) return;
        AppState.exec(m -> m.guardianStatus(), (result, err) -> {
            if (err == null && result instanceof Map) {
                applyGuardianStatus((Map<String, String>) result);
            }
        });
    }

    @SuppressWarnings("unchecked")
    private void applyGuardianStatus(Map<String, String> s) {
        boolean ok = Monitor.guardianOk(s);
        boolean installed = s.getOrDefault("I", "").contains(Monitor.GUARDIAN_PKG);
        if (ok) {
            guardStatusText.setText("状态：正常运行，ADB 保活已启用");
            guardStatusText.setTextColor(Ui.GREEN);
            return;
        }
        if (!installed) {
            guardStatusText.setText("状态：未安装 AdbGuardian");
            guardStatusText.setTextColor(Ui.RED);
            return;
        }
        StringBuilder miss = new StringBuilder();
        if (s.getOrDefault("P", "").isEmpty()) miss.append("进程未运行");
        if (!s.getOrDefault("C", "").contains(Monitor.GUARDIAN_A11Y)) {
            if (miss.length() > 0) miss.append("，");
            miss.append("辅助功能未启用");
        }
        if (!"-134250497".equals(s.get("M"))) {
            if (miss.length() > 0) miss.append("，");
            miss.append("休眠保护未写入");
        }
        if (!"1".equals(s.get("A")) || !"1".equals(s.get("W"))) {
            if (miss.length() > 0) miss.append("，");
            miss.append("ADB 开关异常");
        }
        if (!"5555".equals(s.get("S")) || !"5555".equals(s.get("R"))) {
            if (miss.length() > 0) miss.append("，");
            miss.append("端口异常");
        }
        guardStatusText.setText("状态：" + (miss.length() > 0 ? miss : "已安装，等待复检"));
        guardStatusText.setTextColor(Ui.ORANGE);
    }

    private void applySnapshot(AppState.Snapshot s) {
        suppress = true;
        // 有快照即处于已连接态：同步状态徽章（防扫描失败等中间态文字残留）
        setStatus(true, "已连接");
        connectBtn.setText("断开连接");
        // 连接状态同步到「当前设备」卡片（主题切换/探活/刷新均经此路径）
        updateDeviceCard(s.model, AppState.getIp());
        updateModeCard(s.hdr, Monitor.modeSlot(s.mode));

        // ① 画面页状态徽章：显示当前信号档位
        if (signalBadge != null) {
            signalBadge.setText(s.hdr ? "当前信号：HDR" : "当前信号：SDR");
            signalBadge.setTextColor(s.hdr ? Ui.ACCENT : Ui.SUB);
        }

        // ①b 遥控页：当前/目标信号源（目标未设置时自动记为当前信号）
        lastSource = s.source;
        if (AppState.getRemoteTargetSource() < 0) {
            AppState.setRemoteTargetSource(s.source);
        }
        updateRemoteHint();

        // ② SDR 时隐藏「HDR 色调映射」卡片（SDR 没有这个参数）
        if (hdrToneCard != null) {
            hdrToneCard.setVisibility(s.hdr ? View.VISIBLE : View.GONE);
        }

        // ③ 有记忆时优先用记忆值覆盖（只覆盖当前档位的 12 项）——记忆常开
        Map<String, Integer> sliderMap = new HashMap<>(s.sliders);
        Map<String, Integer> paramMap = new HashMap<>(s.params);
        for (String key : AppState.MEM_KEYS) {
            int v = AppState.getParamMemory(s.hdr, key);
            if (v == Integer.MIN_VALUE) continue;
            if (isSliderKey(key)) {
                sliderMap.put(key, v);
            } else {
                paramMap.put(key, v);
            }
        }

        for (SliderSpec spec : sliders) {
            Integer v = sliderMap.get(spec.key);
            if (v != null && spec.bar != null) {
                spec.bar.setProgress(Math.max(0,
                        Math.min(spec.max - spec.min, v - spec.min)));
            }
        }
        for (ChipSpec c : chips) {
            int cur = -1;
            if ("source".equals(c.kind)) cur = s.source;
            else {
                Integer v = paramMap.get(c.key);
                cur = v == null ? Integer.MIN_VALUE : v;
            }
            int idx = -1;
            for (int i = 0; i < c.values.length; i++) {
                if (c.values[i] == cur) {
                    idx = i;
                    break;
                }
            }
            if (idx >= 0) paintChips(c.box, idx);
        }
        lightSwitch.setChecked(s.lightSensor == 1);
        suppress = false;
    }

    private void setStatus(boolean on, String label) {
        statusDot.setTextColor(on ? Ui.GREEN : Ui.SUB);
        statusText.setText(label);
        statusText.setTextColor(on ? Ui.GREEN : Ui.SUB);
        // 连接中：状态点呼吸；断开即停
        Ui.breathe(statusDot, on);
    }

    /** 同步首页「当前设备」卡片（设备名 + 连接地址）。 */
    /** 遥控页信号源提示：当前 / 目标 / 设置方法。 */
    private void updateRemoteHint() {
        if (remoteSourceText == null) return;
        int target = AppState.getRemoteTargetSource();
        String cur = lastSource < 0 ? "—" : Monitor.sourceName(lastSource);
        String tgt = target < 0 ? "未设置" : Monitor.sourceName(target);
        remoteSourceText.setText("当前：" + cur + " · 目标：" + tgt
                + " · 长按按钮把当前信号设为目标");
    }

    private void updateDeviceCard(String model, String ip) {
        String name = Monitor.friendlyName(model);
        if (headerTitle != null) {
            headerTitle.setText(name);
        }
        if (modelText == null) return;
        modelText.setText(name);
        subText.setText("已连接 · " + ip + ":5555");
    }

    // ---------------- APK 安装 ----------------

    private static final int REQ_PICK_APK = 1001;

    private void pickAndInstallApk() {
        if (!AppState.isConnected()) {
            toast("请先连接显示器");
            return;
        }
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("application/vnd.android.package-archive");
        intent.putExtra(Intent.EXTRA_MIME_TYPES, new String[]{
                "application/vnd.android.package-archive", "application/octet-stream"});
        try {
            startActivityForResult(intent, REQ_PICK_APK);
        } catch (Exception e) {
            toast("无法打开文件选择器：" + e.getMessage());
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQ_PICK_APK && resultCode == RESULT_OK && data != null) {
            android.net.Uri uri = data.getData();
            if (uri == null) return;
            toast("正在读取 APK…");
            new Thread(() -> {
                try {
                    byte[] apkData = readUri(uri);
                    String name = "install.apk";
                    String path = uri.getLastPathSegment();
                    if (path != null && path.contains("/")) {
                        path = path.substring(path.lastIndexOf('/') + 1);
                    }
                    if (path != null && path.endsWith(".apk")) name = path;
                    byte[] finalData = apkData;
                    String finalName = name;
                    AppState.exec(m -> {
                        boolean ok = m.installApk(finalData, finalName);
                        if (!ok) throw new Exception("pm install 失败（可能是签名冲突）");
                        return finalName;
                    }, new AppState.Cb() {
                        @Override
                        public void done(Object result, Exception err) {
                            if (err != null) {
                                toast("安装失败：" + err.getMessage());
                            } else {
                                toast("安装成功：" + result);
                            }
                        }
                    });
                } catch (Exception e) {
                    runOnUiThread(() -> toast("读取 APK 失败：" + e.getMessage()));
                }
            }).start();
        }
    }

    private byte[] readUri(android.net.Uri uri) throws Exception {
        java.io.InputStream is = getContentResolver().openInputStream(uri);
        if (is == null) throw new Exception("无法读取文件");
        java.io.ByteArrayOutputStream bos = new java.io.ByteArrayOutputStream();
        byte[] buf = new byte[8192];
        int n;
        while ((n = is.read(buf)) > 0) bos.write(buf, 0, n);
        is.close();
        return bos.toByteArray();
    }

    private void runCmd(AppState.Task task, final String okMsg) {
        runCmd(task, okMsg, null);
    }

    private void runCmd(AppState.Task task, final String okMsg, final AppState.Cb extra) {
        AppState.exec(task, new AppState.Cb() {
            @Override
            public void done(Object result, Exception err) {
                if (err != null) {
                    if (err instanceof AppState.ConnectionLostException) {
                        setStatus(false, "连接已断开");
                        connectBtn.setText("连接");
                        toast("连接已断开，点击「连接」重试");
                    } else {
                        toast("命令失败：" + err.getMessage());
                    }
                } else if (okMsg != null) {
                    toast(okMsg);
                }
                if (extra != null) extra.done(result, err);
            }
        });
    }

    private void toast(String s) {
        Toast.makeText(this, s, Toast.LENGTH_SHORT).show();
    }
}
