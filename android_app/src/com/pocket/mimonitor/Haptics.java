package com.pocket.mimonitor;

import android.content.Context;
import android.os.Build;
import android.os.VibrationEffect;
import android.os.Vibrator;

/**
 * 触感反馈。v2.25 起整体加强：振幅接近满格、时长加长、关键动作改成双脉冲，
 * 在真机线性马达上从"几乎感觉不到"变成"清楚的段落感"。
 *
 * <p>安全约定：所有方法 try/catch 兜底（振动失败绝不影响控制台本体）；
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

    /**
     * 普通按键：短促两下的"哒-哒"，比单次短振更明确。
     * 原来是 130 振幅 14ms（几乎感觉不到）。
     */
    public static void tap() {
        if (Build.VERSION.SDK_INT >= 26) {
            pattern(new long[]{0, 22, 26, 16}, new int[]{0, 255, 0, 190});
        } else {
            buzz(48);
        }
    }

    /** 齿轮刻度：单下短振，但振幅提到 200（每格都清楚，仍不吵）。 */
    public static void tick() {
        if (Build.VERSION.SDK_INT >= 26) {
            pattern(new long[]{0, 14}, new int[]{0, 200});
        } else {
            buzz(18);
        }
    }

    /** 确认键：明显的一击（满振幅 35ms + 尾振）。 */
    public static void confirm() {
        if (Build.VERSION.SDK_INT >= 26) {
            pattern(new long[]{0, 35, 45, 22}, new int[]{0, 255, 0, 220});
        } else {
            buzz(70);
        }
    }

    /** 删除 / 危险操作：更重的双击，用来区分于普通确认。 */
    public static void heavy() {
        if (Build.VERSION.SDK_INT >= 26) {
            pattern(new long[]{0, 55, 40, 55}, new int[]{0, 255, 0, 255});
        } else {
            buzz(120);
        }
    }

    private static void pattern(long[] timings, int[] amplitudes) {
        try {
            Vibrator v = vibrator;
            if (v == null || !v.hasVibrator()) return;
            v.vibrate(VibrationEffect.createWaveform(timings, amplitudes, -1));
        } catch (Throwable ignored) {
        }
    }

    private static void buzz(long ms) {
        try {
            Vibrator v = vibrator;
            if (v == null || !v.hasVibrator()) return;
            if (Build.VERSION.SDK_INT >= 26) {
                v.vibrate(VibrationEffect.createOneShot(ms, 255));
            } else {
                v.vibrate(ms);
            }
        } catch (Throwable ignored) {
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
