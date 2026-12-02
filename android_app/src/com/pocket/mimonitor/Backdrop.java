package com.pocket.mimonitor;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.RenderEffect;
import android.graphics.Shader;
import android.os.Build;
import android.view.View;

/**
 * 磨砂玻璃的"底"：暖色渐变 + 几个大色斑。
 *
 * <p>磨砂玻璃必须"后面有东西"才像玻璃。这里画一层暖色底 + 暖橙/沙色/白色的大色斑，
 * 卡片是半透明的，色斑会从卡片边缘透出来，形成毛玻璃的通透感。
 *
 * <p>Android 12+ 直接对整层施加真实高斯模糊（RenderEffect），色斑会糊成柔光；
 * 更低版本色斑本身就是径向渐变，视觉上差别很小。
 */
public class Backdrop extends View {

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

    public Backdrop(Context c) {
        super(c);
        // 只有"浅色 + 磨砂"才需要把色斑糊开；深色纯色底没必要挂模糊（还省电）
        if (Ui.STYLE_IOS && !Ui.isDark() && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            try {
                setRenderEffect(RenderEffect.createBlurEffect(
                        60f, 60f, Shader.TileMode.CLAMP));
            } catch (Throwable ignored) {
            }
        }
    }

    @Override
    protected void onDraw(Canvas canvas) {
        int w = getWidth(), h = getHeight();
        if (w <= 0 || h <= 0) return;

        // 经典工业风：纯色底；深色磨砂：也只要纯色，不加任何色斑
        if (!Ui.STYLE_IOS || Ui.isDark()) {
            canvas.drawColor(Ui.BG);
            return;
        }

        // 暖色纵向渐变（上浅下稍深）
        paint.setShader(new LinearGradient(0, 0, 0, h,
                Ui.BG, Ui.darken(Ui.BG, 0.06f), Shader.TileMode.CLAMP));
        canvas.drawRect(0, 0, w, h, paint);
        paint.setShader(null);

        float span = Math.max(w, h);
        // 左上：主色柔光（暖橙）
        blob(canvas, w * 0.16f, h * 0.10f, span * 0.55f, Ui.alpha(Ui.ACCENT, 0.22f));
        // 右上：沙色
        blob(canvas, w * 0.88f, h * 0.28f, span * 0.42f, Ui.alpha(0xFFE8C79A, 0.20f));
        // 底部：一层白，让下半部分更通透
        blob(canvas, w * 0.55f, h * 0.98f, span * 0.60f, Ui.alpha(0xFFFFFFFF, 0.30f));
    }

    private void blob(Canvas canvas, float x, float y, float r, int color) {
        paint.setShader(new RadialGradient(x, y, r, color, 0x00FFFFFF, Shader.TileMode.CLAMP));
        canvas.drawCircle(x, y, r, paint);
        paint.setShader(null);
    }
}
