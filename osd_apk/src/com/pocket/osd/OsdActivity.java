package com.pocket.osd;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.TextView;

/**
 * 显示器底部胶囊 OSD：
 *   am start -f 0x10000000 -n com.pocket.osd/.OsdActivity --es t '运动补偿 · 开'
 * 纯透明窗口，不抢焦点不拦触摸（电视画面/遥控完全不受影响），2.2 秒自动消失。
 */
public class OsdActivity extends Activity {

    private static final long DISMISS_MS = 2200;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable finisher = new Runnable() {
        @Override
        public void run() {
            finish();
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        Window w = getWindow();
        w.addFlags(WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
                | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN);
        showText(textOf(getIntent()));
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        showText(textOf(intent));
    }

    private static String textOf(Intent in) {
        String t = in != null ? in.getStringExtra("t") : null;
        return (t == null || t.isEmpty()) ? "…" : t;
    }

    private void showText(String text) {
        float d = getResources().getDisplayMetrics().density;
        int pad = (int) (14 * d);

        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTextColor(Color.WHITE);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 21);
        tv.setTypeface(Typeface.DEFAULT_BOLD);
        tv.setIncludeFontPadding(false);
        tv.setPadding((int) (30 * d), pad, (int) (30 * d), pad);

        GradientDrawable bg = new GradientDrawable();
        bg.setColor(0xE6101216);
        bg.setCornerRadius(30 * d);
        bg.setStroke(Math.max(1, (int) (1.5f * d)), 0x40FFFFFF);
        tv.setBackground(bg);

        FrameLayout root = new FrameLayout(this);
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
        lp.bottomMargin = (int) (56 * d);
        root.addView(tv, lp);
        setContentView(root);

        handler.removeCallbacks(finisher);
        handler.postDelayed(finisher, DISMISS_MS);
    }

    @Override
    protected void onDestroy() {
        handler.removeCallbacks(finisher);
        super.onDestroy();
    }
}
