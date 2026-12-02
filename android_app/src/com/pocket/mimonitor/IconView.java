package com.pocket.mimonitor;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.view.View;

/** iOS 风格单色线性图标（Canvas 手绘，24x24 坐标系，1.6dp 圆头细描边）。 */
public class IconView extends View {

    public static final int HOME = 0;
    public static final int DISPLAY = 1;
    public static final int GAME = 2;
    public static final int REMOTE = 3;
    public static final int SOURCE = 4;
    public static final int SETTINGS = 5;

    private final Paint stroke = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private final RectF rect = new RectF();
    private final int kind;

    public IconView(Context c, int kind) {
        super(c);
        this.kind = kind;
        stroke.setStyle(Paint.Style.STROKE);
        stroke.setStrokeWidth(1.6f);
        stroke.setStrokeCap(Paint.Cap.ROUND);
        stroke.setStrokeJoin(Paint.Join.ROUND);
        fill.setStyle(Paint.Style.FILL);
    }

    /** 设置线与填充的统一颜色（选中蓝 / 未选中灰）。 */
    public void setTint(int color) {
        stroke.setColor(color);
        fill.setColor(color);
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        float s = getWidth() / 24f;
        canvas.save();
        canvas.scale(s, s);
        // 描边宽度按坐标系补偿，保证实际线宽恒为 1.6dp
        stroke.setStrokeWidth(1.6f / s);
        path.reset();
        switch (kind) {
            case HOME:
                // 房子：屋顶 + 房身 + 门
                path.moveTo(4f, 11.5f);
                path.lineTo(12f, 4.5f);
                path.lineTo(20f, 11.5f);
                path.moveTo(6.5f, 10.5f);
                path.lineTo(6.5f, 19.5f);
                path.lineTo(17.5f, 19.5f);
                path.lineTo(17.5f, 10.5f);
                path.moveTo(10f, 19.5f);
                path.lineTo(10f, 15f);
                path.lineTo(14f, 15f);
                path.lineTo(14f, 19.5f);
                canvas.drawPath(path, stroke);
                break;
            case DISPLAY:
                // 显示器：圆角屏 + 竖杆 + 底座
                rect.set(3f, 4.5f, 21f, 16.5f);
                path.addRoundRect(rect, 2.5f, 2.5f, Path.Direction.CW);
                path.moveTo(12f, 16.5f);
                path.lineTo(12f, 19.8f);
                path.moveTo(8.5f, 20.5f);
                path.lineTo(15.5f, 20.5f);
                canvas.drawPath(path, stroke);
                break;
            case GAME:
                // 十字方向键（6 单位臂宽）
                path.moveTo(9f, 4f);
                path.lineTo(15f, 4f);
                path.lineTo(15f, 9f);
                path.lineTo(20f, 9f);
                path.lineTo(20f, 15f);
                path.lineTo(15f, 15f);
                path.lineTo(15f, 20f);
                path.lineTo(9f, 20f);
                path.lineTo(9f, 15f);
                path.lineTo(4f, 15f);
                path.lineTo(4f, 9f);
                path.lineTo(9f, 9f);
                path.close();
                canvas.drawPath(path, stroke);
                break;
            case REMOTE:
                // 遥控器：竖长圆角壳 + 圆钮 + 两横条
                rect.set(7.5f, 2.5f, 16.5f, 21.5f);
                path.addRoundRect(rect, 4.5f, 4.5f, Path.Direction.CW);
                canvas.drawPath(path, stroke);
                canvas.drawCircle(12f, 7f, 1.4f, fill);
                path.reset();
                path.moveTo(9.8f, 12.8f);
                path.lineTo(14.2f, 12.8f);
                path.moveTo(9.8f, 16.8f);
                path.lineTo(14.2f, 16.8f);
                canvas.drawPath(path, stroke);
                break;
            case SOURCE:
                // 信号源：圆角框 + 大箭头切入
                rect.set(10f, 5f, 21f, 19f);
                path.addRoundRect(rect, 2.5f, 2.5f, Path.Direction.CW);
                path.moveTo(2.5f, 12f);
                path.lineTo(13.5f, 12f);
                path.moveTo(10f, 8.5f);
                path.lineTo(13.5f, 12f);
                path.lineTo(10f, 15.5f);
                canvas.drawPath(path, stroke);
                break;
            case SETTINGS:
                // 设置：三条滑杆，线断开给滑钮留缺口
                path.moveTo(3.5f, 7f);
                path.lineTo(7f, 7f);
                path.moveTo(11.5f, 7f);
                path.lineTo(20.5f, 7f);
                path.moveTo(3.5f, 12f);
                path.lineTo(13.5f, 12f);
                path.moveTo(18f, 12f);
                path.lineTo(20.5f, 12f);
                path.moveTo(3.5f, 17f);
                path.lineTo(5.5f, 17f);
                path.moveTo(10f, 17f);
                path.lineTo(20.5f, 17f);
                canvas.drawPath(path, stroke);
                canvas.drawCircle(9.25f, 7f, 2f, fill);
                canvas.drawCircle(15.75f, 12f, 2f, fill);
                canvas.drawCircle(7.75f, 17f, 2f, fill);
                break;
        }
        canvas.restore();
    }
}
