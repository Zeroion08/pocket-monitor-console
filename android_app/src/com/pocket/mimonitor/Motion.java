package com.pocket.mimonitor;

import android.content.Context;
import android.os.Build;
import android.provider.Settings;
import android.view.Choreographer;
import android.view.animation.Interpolator;
import android.view.animation.PathInterpolator;

/**
 * 动效令牌（motion tokens）+ 物理动效工具。
 *
 * <p>参数取自 <a href="https://github.com/guanmo-ai/ui-moments">guanmo-ai/ui-moments</a>
 * （MIT）：它的手感来自「强缓出曲线 + 带速度衔接的阻尼弹簧 + 橡皮筋」，而不是某个框架，
 * 所以这里用纯 Android API 复刻，**不引入任何依赖**（本项目无 Gradle，保持零依赖）。
 *
 * <p>三个东西：
 * <ul>
 *   <li>{@link #EASE_OUT} 状态切换用的强缓出（对应 CSS {@code cubic-bezier(.16,1,.3,1)}）</li>
 *   <li>{@link #spring} 直接操作/松手回弹用的阻尼弹簧（闭式解，可带初速度）</li>
 *   <li>{@link #rubberBand} 拖过边界时的软限位</li>
 * </ul>
 *
 * <p>注意：动画只在交互时跑，静止时必须 {@link #stop()}，别常驻掉帧耗电。
 */
public final class Motion {

    private Motion() {}

    // ---------------- 时长与曲线（对应 ui-moments 的 --d-fast / --d-slow / --ease） ----------------

    /** 短反馈：按下、开关、数值跳动。 */
    public static final int FAST = 200;
    /** 长收尾：面板进出、大范围位移。 */
    public static final int SLOW = 700;
    /** 弹窗进场。 */
    public static final int DIALOG = 380;
    /** 遮罩淡入。 */
    public static final int BACKDROP = 300;

    /** 强缓出（expo out）：绝大部分状态切换都用它，收得干净不拖泥带水。 */
    public static final Interpolator EASE_OUT = new PathInterpolator(0.16f, 1f, 0.3f, 1f);
    /** 标准曲线（Material standard），用于位移类。 */
    public static final Interpolator EASE_STANDARD = new PathInterpolator(0.4f, 0f, 0.2f, 1f);

    /**
     * Back-out 缓动（先冲过头再回落）。翻页牌、弹跳类动效用它才有"曲线感"。
     *
     * @param overshoot 过冲量，1.0 约 10%，1.7 约 18%
     */
    public static final class BackOutInterpolator implements Interpolator {
        private final float s;

        public BackOutInterpolator(float overshoot) {
            this.s = Math.max(0.2f, overshoot);
        }

        @Override
        public float getInterpolation(float t) {
            float u = t - 1f;
            return u * u * ((s + 1f) * u + s) + 1f;
        }
    }

    // ---------------- 弹簧常量（ui-moments 的 springValue） ----------------

    /** 振荡角频率 ω_d = 13 rad/s。 */
    private static final float SPRING_OMEGA = 13f;
    /** 衰减系数 = 15 1/s（阻尼比 ≈ 0.76，轻微过冲）。 */
    private static final float SPRING_DECAY = 15f;
    /** 单次动画最长 0.48s，超时直接落到终值。 */
    private static final float SPRING_MAX_SEC = 0.48f;
    /** 初速度上限，避免甩飞。 */
    private static final float SPRING_MAX_VELOCITY = 1100f;

    // ---------------- 系统「减少动态效果」 ----------------

    /**
     * 用户是否关闭了动画（开发者选项里的「动画时长缩放」= 0）。
     * 等价于 Web 的 prefers-reduced-motion，无障碍必须尊重。
     */
    public static boolean enabled(Context ctx) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.JELLY_BEAN_MR1) {
            try {
                float scale = Settings.Global.getFloat(
                        ctx.getContentResolver(), Settings.Global.ANIMATOR_DURATION_SCALE, 1f);
                return scale > 0f;
            } catch (Exception ignored) {
                return true;
            }
        }
        return true;
    }

    // ---------------- 橡皮筋 ----------------

    /**
     * 把越界位移压成「越拉越难拉」的软限位（ui-moments 同款公式）。
     *
     * @param value 目标值
     * @param min   下界
     * @param max   上界
     * @param limit 软限位系数，默认 28（值越大越「硬」）
     */
    public static float rubberBand(float value, float min, float max, float limit) {
        float edge = Math.max(min, Math.min(max, value));
        float excess = (value - edge) * 0.35f;
        return edge + excess / (1f + Math.abs(excess) / limit);
    }

    public static float rubberBand(float value, float min, float max) {
        return rubberBand(value, min, max, 28f);
    }

    // ---------------- 阻尼弹簧 ----------------

    /** 每帧回调；返回值无需关心，宿主自己 invalidate。 */
    public interface OnSpring {
        void onValue(float value);

        void onEnd(float value);
    }

    /**
     * 从 {@code from} 弹到 {@code to}，可以带初速度（来自手势采样，做甩动衔接）。
     * 返回的对象可随时 {@link Spring#stop()}（例如用户又按下去了）。
     *
     * @param from     起点
     * @param to       终点
     * @param velocity 初速度（单位/秒，可负；通常用 (本次位移)/(用时秒)）
     * @param motionOn 动画是否可用（{@link #enabled(Context)} 的结果）
     */
    public static Spring spring(final float from, final float to, final float velocity,
                                final boolean motionOn, final OnSpring cb) {
        return new Spring(from, to, velocity, motionOn, cb);
    }

    public static final class Spring implements Choreographer.FrameCallback {
        private final float from;
        private final float target;
        private final float velocity;
        private final OnSpring cb;
        private final long startNanos;
        private boolean running = true;

        Spring(float from, float to, float velocity, boolean motionOn, OnSpring cb) {
            this.from = from;
            this.target = to;
            this.velocity = Math.max(-SPRING_MAX_VELOCITY, Math.min(SPRING_MAX_VELOCITY, velocity));
            this.cb = cb;
            if (!motionOn || from == to) {
                this.startNanos = 0L;
                finish();
                return;
            }
            // 起点用 nanoTime：doFrame(frameTimeNanos) 同样是单调时钟，直接相减即可
            this.startNanos = System.nanoTime();
            Choreographer.getInstance().postFrameCallback(this);
        }

        /** 任意时刻的解析解（闭式），所以掉帧也不会漂移。 */
        private float valueAt(float t) {
            float distance = from - target;
            float decay = (float) Math.exp(-SPRING_DECAY * t);
            float cos = (float) Math.cos(SPRING_OMEGA * t);
            float sin = (float) Math.sin(SPRING_OMEGA * t);
            return target + decay * (distance * cos
                    + (velocity + SPRING_DECAY * distance) / SPRING_OMEGA * sin);
        }

        @Override
        public void doFrame(long frameTimeNanos) {
            if (!running) return;
            float t = (frameTimeNanos - startNanos) / 1_000_000_000f;
            if (t >= SPRING_MAX_SEC) {
                finish();
                return;
            }
            if (cb != null) cb.onValue(valueAt(t));
            Choreographer.getInstance().postFrameCallback(this);
        }

        private void finish() {
            running = false;
            if (cb != null) cb.onEnd(target);
        }

        /** 打断（用户重新按下、页面销毁时务必调用）。 */
        public void stop() {
            if (!running) return;
            running = false;
            Choreographer.getInstance().removeFrameCallback(this);
        }

        public boolean isRunning() {
            return running;
        }
    }
}
