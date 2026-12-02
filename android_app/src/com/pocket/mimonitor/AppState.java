package com.pocket.mimonitor;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Handler;
import android.os.Looper;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * 全局连接状态与命令调度。
 *
 * ADB 线协议是有状态单通道，所有命令必须串行；Android 又禁止主线程做网络 IO，
 * 因此这里用单线程 Executor 把「连接 / 读状态 / 下发设置」全部排队，
 * 结果通过主线程 Handler 回抛给 UI。
 */
public final class AppState {

    /** 连接成功后回抛给 UI 的状态快照（避免主线程直接读后台线程持有的 Monitor）。 */
    public static class Snapshot {
        public String model;
        public int brightness, mode, source, lightSensor;
        public boolean hdr;
        public final Map<String, Integer> sliders = new HashMap<>();
        public final Map<String, Integer> params = new HashMap<>();

        static Snapshot take(Monitor m) {
            Snapshot s = new Snapshot();
            s.model = m.model;
            s.brightness = m.brightness;
            s.mode = m.mode;
            s.hdr = m.isHdr;
            s.source = m.source;
            s.lightSensor = m.lightSensor;
            s.sliders.putAll(m.sliderValues);
            for (Map.Entry<String, Integer> e : m.paramValues.entrySet()) {
                s.params.put(e.getKey(), e.getValue());
            }
            return s;
        }
    }

    public interface Cb {
        void done(Object result, Exception err);
    }

    public interface Task {
        Object run(Monitor mon) throws Exception;
    }

    private static final String PREF = "pocket_monitor";
    private static final String KEY_IP = "ip";
    private static final String KEY_LIGHT_THEME = "light_theme";
    /** 出厂默认指向用户当前显示器地址，装好即可自动连；可在设置页修改。 */
    public static final String DEFAULT_IP = "192.168.1.8";

    /** 显示器端 adbd 的固定端口（ADB over TCP）。 */
    public static final int ADB_PORT = 5555;
    /** 扫描第二遍之前等一会儿：第一遍刚释放的连接还没完全关掉。 */
    private static final int SCAN_RETRY_DELAY_MS = 1500;
    /** 串行 ADB 验证失败后，重试前的等待。 */
    private static final int PROBE_RETRY_DELAY_MS = 2000;

    /** 连接丢失专用异常，UI 据此更新状态栏。 */
    public static class ConnectionLostException extends IOException {
        public ConnectionLostException(String msg) {
            super(msg);
        }
    }

    private static final ExecutorService worker = Executors.newSingleThreadExecutor();
    private static final Handler ui = new Handler(Looper.getMainLooper());

    private static Context app;
    private static AuthKeys keys;
    private static AdbConnection conn;
    private static Monitor mon;
    private static volatile boolean connected = false;
    private static volatile boolean everConnected = false;
    private static String ip = "";
    private static String model = "";

    private AppState() {
    }

    public static void init(Context c) {
        app = c.getApplicationContext();
        ip = prefs().getString(KEY_IP, DEFAULT_IP);
    }

    private static SharedPreferences prefs() {
        return app.getSharedPreferences(PREF, Context.MODE_PRIVATE);
    }

    public static String getIp() {
        return ip == null || ip.isEmpty() ? DEFAULT_IP : ip;
    }

    public static void setIp(String v) {
        ip = v == null ? "" : v.trim();
        prefs().edit().putString(KEY_IP, ip).apply();
    }

    // ---------------- 界面颜色模式（深色 / 白色） ----------------

    public static boolean isLightTheme() {
        return prefs().getBoolean(KEY_LIGHT_THEME, false);
    }

    public static void setLightTheme(boolean light) {
        prefs().edit().putBoolean(KEY_LIGHT_THEME, light).apply();
    }

    // ---------------- 界面风格（iOS 苹果风 / 经典橙色） ----------------

    public static boolean isIosStyle() {
        return prefs().getBoolean("ui_ios_style", true);
    }

    public static void setIosStyle(boolean ios) {
        prefs().edit().putBoolean("ui_ios_style", ios).apply();
    }

    // ---------------- HDR/SDR 全参数记忆（画面页 12 项） ----------------

    /** 需要 HDR/SDR 分开记忆的全部参数 key（滑杆 6 + 胶囊 6）。 */
    public static final String[] MEM_KEYS = {
            "backlight", "black_level", "contrast", "saturation", "hue", "sharpness",
            "picture_color_temperature", "picture_local_dimming",
            "picture_hdr_tone_mapping", "picture_dynamic_definition",
            "picture_response_time", "tv_picture_advanced_video_color_space"
    };

    /** 返回某参数在指定档位下记忆的值；Integer.MIN_VALUE 表示尚未记忆。 */
    public static int getParamMemory(boolean hdr, String key) {
        return prefs().getInt("mem_" + (hdr ? "hdr_" : "sdr_") + key, Integer.MIN_VALUE);
    }

    public static void setParamMemory(boolean hdr, String key, int v) {
        prefs().edit().putInt("mem_" + (hdr ? "hdr_" : "sdr_") + key, v).apply();
    }

    // ---------------- FreeSync 模式记忆 ----------------

    /** 遥控页「回到目标信号源」的目标值（-1 未设置）。 */
    public static int getRemoteTargetSource() {
        return prefs().getInt("remote_target_source", -1);
    }

    public static void setRemoteTargetSource(int v) {
        prefs().edit().putInt("remote_target_source", v).apply();
    }

    public static boolean isFreeSyncMemoryEnabled() {
        return prefs().getBoolean("fs_mem_on", false);
    }

    public static void setFreeSyncMemoryEnabled(boolean on) {
        prefs().edit().putBoolean("fs_mem_on", on).apply();
    }

    /** FreeSync 开启前记住的画面模式。 */
    public static int getFreeSyncPreviousMode() {
        return prefs().getInt("fs_prev_mode", -1);
    }

    public static void setFreeSyncPreviousMode(int mode) {
        prefs().edit().putInt("fs_prev_mode", mode).apply();
    }

    /** 旧接口兼容：仅精密控光。 */
    public static int getDimmingMemory(boolean hdr) {
        return getParamMemory(hdr, "picture_local_dimming");
    }

    public static void setDimmingMemory(boolean hdr, int v) {
        setParamMemory(hdr, "picture_local_dimming", v);
    }

    public static boolean isConnected() {
        return connected && conn != null && !conn.isClosed();
    }

    /** 是否曾成功连接过（用于判断后台回来后要不要自动重连）。 */
    public static boolean hasEverConnected() {
        return everConnected;
    }

    public static String getModel() {
        return model;
    }

    /** 读取 assets 中内置的 ADB 私钥（与显示器上已授权的公钥配对）。 */
    private static AuthKeys loadKeys() throws IOException {
        if (keys != null) return keys;
        String raw = readAssetText("adb_key.txt");
        if (raw == null || raw.trim().isEmpty()) {
            throw new IOException("APK 缺少内置 ADB 密钥");
        }
        final String fixed = raw.trim();
        keys = new AuthKeys(new AuthKeys.Storage() {
            @Override
            public String loadKeys() {
                return fixed;
            }

            @Override
            public void saveKeys(String both) {
                // 固定密钥：不覆盖
            }
        });
        return keys;
    }

    private static String readAssetText(String name) throws IOException {
        InputStream in = app.getAssets().open(name);
        try {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] b = new byte[4096];
            int n;
            while ((n = in.read(b)) > 0) out.write(b, 0, n);
            return new String(out.toByteArray(), "UTF-8");
        } finally {
            in.close();
        }
    }

    private static Monitor.AssetSource assetSource() {
        return new Monitor.AssetSource() {
            @Override
            public byte[] read(String name) throws IOException {
                InputStream in = app.getAssets().open(name);
                try {
                    ByteArrayOutputStream out = new ByteArrayOutputStream();
                    byte[] b = new byte[8192];
                    int n;
                    while ((n = in.read(b)) > 0) out.write(b, 0, n);
                    return out.toByteArray();
                } finally {
                    in.close();
                }
            }
        };
    }

    /** 异步连接（首次授权给 60 秒，成功后把读超时压回 8 秒）。 */
    public static void connect(final String host, final Cb cb) {
        worker.execute(new Runnable() {
            @Override
            public void run() {
                try {
                    disconnectNow();
                    AuthKeys k = loadKeys();
                    AdbConnection c = new AdbConnection(host, ADB_PORT, 60000, k);
                    c.setReadTimeout(8000);
                    Monitor m = new Monitor(c, assetSource());
                    m.ensureMtkJar();
                    m.connectAndRead();
                    conn = c;
                    mon = m;
                    model = m.model;
                    connected = true;
                    everConnected = true;
                    setIp(host);
                    finish(cb, Snapshot.take(m), null);
                } catch (java.net.SocketTimeoutException e) {
                    disconnectNow();
                    finish(cb, null, new IOException(
                            "连接超时：显示器无响应。若是首次使用，"
                                    + "请在显示器弹出的「允许 USB 调试吗？」中勾选"
                                    + "「一律允许」并确认后重试；"
                                    + "若显示器正被其他手机/电脑连接，"
                                    + "请先断开对方（ADB 只服务一个客户端）再试"));
                } catch (Exception e) {
                    disconnectNow();
                    finish(cb, null, e);
                }
            }
        });
    }

    /** 判断异常是否为连接层故障（Broken pipe / socket closed / reset 等）。 */
    private static boolean isConnDead(Exception e) {
        if (e instanceof java.net.SocketException) return true;
        if (e instanceof IOException) {
            String msg = e.getMessage();
            if (msg == null) return true;
            String l = msg.toLowerCase();
            return l.contains("broken") || l.contains("closed")
                    || l.contains("reset") || l.contains("pipe")
                    || l.contains("failed to connect");
        }
        return false;
    }

    /** 同步重连（已在 worker 线程上）；超时 15 秒（授权早已完成，无需 60 秒等待）。 */
    private static void reconnectNow() throws Exception {
        disconnectNow();
        AuthKeys k = loadKeys();
        AdbConnection c = new AdbConnection(getIp(), ADB_PORT, 15000, k);
        c.setReadTimeout(8000);
        Monitor m = new Monitor(c, assetSource());
        m.ensureMtkJar();
        m.connectAndRead();
        conn = c;
        mon = m;
        model = m.model;
        connected = true;
        everConnected = true;
    }

    /** 异步执行一条命令；连接死掉时自动重连并重试一次。 */
    public static void exec(final Task task, final Cb cb) {
        worker.execute(new Runnable() {
            @Override
            public void run() {
                // 连接已断 → 尝试静默自动重连
                if (!isConnected()) {
                    if (!everConnected) {
                        finish(cb, null, new IOException("尚未连接显示器"));
                        return;
                    }
                    try {
                        reconnectNow();
                    } catch (Exception e) {
                        finish(cb, null, new ConnectionLostException(
                                "连接已断开，请在设置页重新连接"));
                        return;
                    }
                }
                try {
                    finish(cb, task.run(mon), null);
                } catch (Exception e) {
                    if (isConnDead(e)) {
                        // 后台挂久了 socket 假活 → 自动重连 + 重试一次
                        try {
                            reconnectNow();
                            finish(cb, task.run(mon), null);
                        } catch (Exception e2) {
                            disconnectNow();
                            finish(cb, null, new ConnectionLostException(
                                    "连接已断开，请在设置页重新连接"));
                        }
                    } else {
                        if (conn != null && conn.isClosed()) connected = false;
                        finish(cb, null, e);
                    }
                }
            }
        });
    }

    public static void exec(Task task) {
        exec(task, null);
    }

    public static void disconnect(final Cb cb) {
        worker.execute(new Runnable() {
            @Override
            public void run() {
                disconnectNow();
                finish(cb, null, null);
            }
        });
    }

    private static void disconnectNow() {
        connected = false;
        AdbConnection c = conn;
        conn = null;
        mon = null;
        if (c != null) c.close();
    }

    private static void finish(final Cb cb, final Object result, final Exception err) {
        if (cb == null) return;
        ui.post(new Runnable() {
            @Override
            public void run() {
                cb.done(result, err);
            }
        });
    }

    public static void toast(final Context c, final String msg) {
        ui.post(new Runnable() {
            @Override
            public void run() {
                android.widget.Toast.makeText(c, msg,
                        android.widget.Toast.LENGTH_SHORT).show();
            }
        });
    }

    // ---------------- 局域网自动扫描 ----------------

    /**
     * 扫描当前 WiFi 子网内所有 254 个 IP 的 5555 端口，
     * 返回在线设备列表（每台包含 IP 和型号）。
     * 结果通过 Cb 回到 UI 线程。
     */
    public static void scanLan(final Cb cb) {
        worker.execute(new Runnable() {
            @Override
            public void run() {
                try {
                    // 网卡枚举选网段（对齐桌面版）+ 保存 IP 网段兜底
                    java.util.List<String> subnets = getScanSubnets();
                    AuthKeys k = loadKeys();
                    String selfModel = android.os.Build.MODEL;

                    // 待测 IP 全集
                    java.util.LinkedHashSet<String> all = new java.util.LinkedHashSet<>();
                    for (String pre : subnets) {
                        if (pre == null || pre.isEmpty()) continue;
                        for (int i = 1; i <= 254; i++) all.add(pre + "." + i);
                    }
                    java.util.List<String> targets = new java.util.ArrayList<>(all);

                    // 第一轮：TCP 预筛 + 串行验证；若已锁定显示器则直接收工（免 1.5s 复查）
                    java.util.List<String> open1 = AdbConnection.scanTcpOpenOnce(targets, ADB_PORT, 400);
                    android.util.Log.i("MiScan", "pass1 open=" + open1);
                    java.util.List<AdbConnection.ProbeResult> online = probeSerial(open1, k, selfModel);
                    if (hasMitv(online)) {
                        android.util.Log.i("MiScan", "pass1 hit MiTV, done online=" + online.size());
                        finish(cb, online, null);
                        return;
                    }

                    // 第二轮：桌面版同款 1.5 秒后复查首轮未开放地址（慢启动设备兜底）
                    java.util.List<String> closed = new java.util.ArrayList<>(targets);
                    closed.removeAll(open1);
                    if (!closed.isEmpty()) {
                        android.util.Log.i("MiScan", "pass2 retry " + closed.size() + " addrs after 1.5s");
                        try { Thread.sleep(SCAN_RETRY_DELAY_MS); } catch (InterruptedException ignored) {}
                        java.util.List<String> open2 =
                                AdbConnection.scanTcpOpenOnce(closed, ADB_PORT, 400);
                        android.util.Log.i("MiScan", "pass2 open=" + open2);
                        for (AdbConnection.ProbeResult r : probeSerial(open2, k, selfModel)) {
                            online.add(r);
                        }
                    }
                    android.util.Log.i("MiScan", "result online=" + online.size());
                    finish(cb, online, null);
                } catch (Exception e) {
                    finish(cb, null, e);
                }
            }
        });
    }

    /** 逐台串行 ADB 验证 + 失败 2 秒后重试（并行握手在模拟器 NAT 下会互相踩踏）；滤掉自身设备。 */
    private static java.util.List<AdbConnection.ProbeResult> probeSerial(
            java.util.List<String> ips, AuthKeys k, String selfModel) {
        java.util.List<AdbConnection.ProbeResult> out = new java.util.ArrayList<>();
        java.util.List<AdbConnection.ProbeResult> first = new java.util.ArrayList<>();
        for (String ip : ips) {
            first.add(AdbConnection.probe(ip, k));
        }
        java.util.List<AdbConnection.ProbeResult> merged = first;
        boolean anyFail = false;
        for (AdbConnection.ProbeResult r : first) {
            if (!r.reachable) { anyFail = true; break; }
        }
        if (anyFail) {
            try { Thread.sleep(PROBE_RETRY_DELAY_MS); } catch (InterruptedException ignored) {}
            merged = new java.util.ArrayList<>();
            for (AdbConnection.ProbeResult r : first) {
                merged.add(r.reachable ? r : AdbConnection.probe(r.ip, k));
            }
        }
        for (AdbConnection.ProbeResult r : merged) {
            android.util.Log.i("MiScan", "probe " + r.ip
                    + " reachable=" + r.reachable + " model=" + r.model);
            if (!r.reachable) {
                // TCP 开放但 ADB 未响应：保留进结果让 UI 明说「被占用」，
                // 而不是谎报「未发现设备」（老 adbd 单客户端，典型为被其他控制端占着）
                out.add(new AdbConnection.ProbeResult(r.ip,
                        AdbConnection.ProbeResult.BUSY, false));
                continue;
            }
            if (selfModel != null && selfModel.equals(r.model)) continue;
            out.add(r);
        }
        return out;
    }

    /** 结果中是否已出现目标显示器（对齐桌面版 is_mitv_model）。 */
    private static boolean hasMitv(java.util.List<AdbConnection.ProbeResult> list) {
        for (AdbConnection.ProbeResult r : list) {
            String m = r.model == null ? "" : r.model.toLowerCase();
            if (m.contains("mitv") || m.contains("mffu")) return true;
        }
        return false;
    }

    /**
     * 待扫描网段（对齐桌面版网卡枚举思路）：
     * ① 本机各网卡的有效 /24 网段（跳过回环 127.x 与链路本地 169.254.x）
     * ② 保存/默认 IP 所在网段——模拟器等无对应网卡时也能扫到真实局域网
     */
    public static java.util.List<String> getScanSubnets() {
        java.util.LinkedHashSet<String> subs = new java.util.LinkedHashSet<>();
        try {
            java.util.Enumeration<java.net.NetworkInterface> nis =
                    java.net.NetworkInterface.getNetworkInterfaces();
            while (nis != null && nis.hasMoreElements()) {
                java.net.NetworkInterface ni = nis.nextElement();
                if (!ni.isUp() || ni.isLoopback()) continue;
                for (java.net.InterfaceAddress ia : ni.getInterfaceAddresses()) {
                    java.net.InetAddress addr = ia.getAddress();
                    if (!(addr instanceof java.net.Inet4Address)) continue;
                    String ip = addr.getHostAddress();
                    if (ip == null || ip.startsWith("127.") || ip.startsWith("169.254.")) {
                        continue;
                    }
                    int cut = ip.lastIndexOf('.');
                    if (cut > 0) subs.add(ip.substring(0, cut));
                }
            }
        } catch (Exception ignored) {
        }
        // 保存/默认 IP 的网段兜底（默认 192.168.1.x = 显示器原始 IP 网段）
        String saved = getIp();
        if (saved != null && saved.contains(".")) {
            int cut = saved.lastIndexOf('.');
            if (cut > 0) subs.add(saved.substring(0, cut));
        }
        return new java.util.ArrayList<>(subs);
    }

    /** 获取当前连接的 WiFi 子网前缀，如 "192.168.1"；失败返 "192.168.1"。 */
    private static String getWifiSubnet() {
        try {
            android.net.wifi.WifiManager wm = (android.net.wifi.WifiManager)
                    app.getApplicationContext().getSystemService(Context.WIFI_SERVICE);
            if (wm == null) return "192.168.1";
            android.net.wifi.WifiInfo info = wm.getConnectionInfo();
            int ip = info.getIpAddress();
            if (ip == 0) return "192.168.1";
            return (ip & 0xFF) + "." + ((ip >> 8) & 0xFF) + "." + ((ip >> 16) & 0xFF);
        } catch (Exception e) {
            return "192.168.1";
        }
    }

    /** 默认启动页面索引（对应 MainActivity.TAB_NAMES），默认 0（主控台）。 */
    public static int getStartupPage() {
        int v = prefs().getInt("startup_page", 0);
        return (v >= 0 && v < 6) ? v : 0;
    }

    public static void setStartupPage(int index) {
        prefs().edit().putInt("startup_page", index).apply();
    }
}
