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

        // 蓝白渐变（低饱和版）：上灰蓝 -> 下接近白，但整体压暗一档
        paint.setShader(new LinearGradient(0, 0, 0, h,
                Ui.blend(Ui.BG, 0xFFA9BDD6, 0.42f), 0xFFF2F6FB, Shader.TileMode.CLAMP));
        canvas.drawRect(0, 0, w, h, paint);
        paint.setShader(null);

        float span = Math.max(w, h);
        // 左上：蓝色柔光（压淡，避免抢眼）
        blob(canvas, w * 0.16f, h * 0.10f, span * 0.55f, Ui.alpha(Ui.ACCENT, 0.11f));
        // 右上：灰蓝柔光（降饱和）
        blob(canvas, w * 0.88f, h * 0.28f, span * 0.42f, Ui.alpha(0xFFB7C7DC, 0.14f));
        // 底部不再放白色色斑：它会正好压在底栏边缘，形成色差接缝

    }

    private void blob(Canvas canvas, float x, float y, float r, int color) {
        paint.setShader(new RadialGradient(x, y, r, color, 0x00FFFFFF, Shader.TileMode.CLAMP));
        canvas.drawCircle(x, y, r, paint);
        paint.setShader(null);
    }
}
