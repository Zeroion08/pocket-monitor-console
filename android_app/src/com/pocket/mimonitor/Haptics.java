package com.pocket.mimonitor;

import android.content.Context;
import android.os.Build;
import android.os.VibrationEffect;
import android.os.Vibrator;

/**
 * 线性马达触感反馈：按键轻触（tap）为主。
 *
 * 安全约定：所有方法 try/catch 兜底（振动失败绝不影响控制台本体）；
 * 新 API 调用隔离在独立内部类（避免任何机型类验证问题）。
 */
public final class Haptics {

    private static Vibrator vibrator;

    private Haptics() {
    }

    public static void init(Context c) {
        try {
            if (Build.VERSION.SDK_INT >= 31) {
                Vibrator v = Api31.get(c);
                if (v != null) vibrator = v;
            }
        } catch (Throwable ignored) {
        }
        if (vibrator == null) {
            try {
                Object o = c.getSystemService(Context.VIBRATOR_SERVICE);
                if (o instanceof Vibrator) vibrator = (Vibrator) o;
            } catch (Throwable ignored) {
            }
        }
    }

    /** 普通按键：轻触回弹感。 */
    public static void tap() {
        buzz(130, 14);
    }

    /** 齿轮刻度：极轻短振（圆盘转圈每格）。 */
    public static void tick() {
        buzz(60, 8);
    }

    /** 确认键：稍强一击。 */
    public static void confirm() {
        buzz(210, 18);
    }

    private static void buzz(int amplitude, long ms) {
        try {
            Vibrator v = vibrator;
            if (v == null || !v.hasVibrator()) return;
            if (Build.VERSION.SDK_INT >= 26) {
                Api26.vibrate(v, ms, amplitude);
            } else {
                v.vibrate(ms);
            }
        } catch (Throwable ignored) {
        }
    }

    /** API 26+ 细振幅（线性马达层级感的关键）。 */
    private static class Api26 {
        static void vibrate(Vibrator v, long ms, int amplitude) {
            v.vibrate(VibrationEffect.createOneShot(ms, amplitude));
        }
    }

    /** API 31+ VibratorManager 入口（注意：服务名是 VIBRATOR_MANAGER_SERVICE）。 */
    private static class Api31 {
        static Vibrator get(Context c) {
            android.os.VibratorManager vm = (android.os.VibratorManager)
                    c.getSystemService(Context.VIBRATOR_MANAGER_SERVICE);
            return vm == null ? null : vm.getDefaultVibrator();
        }
    }
}
