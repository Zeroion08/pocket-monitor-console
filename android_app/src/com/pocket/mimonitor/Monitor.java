package com.pocket.mimonitor;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 红米 G Pro 27U 显示器命令层。
 * 写键方式与桌面版（mtcore/adb.py + monitor_minimal.py）逐条对齐，
 * 保证行为一致：TvService 转发、${IFS} 转义、写键顺序全部复刻。
 */
public class Monitor {

    /** 提供打包进 APK 的 jar 字节（Android 用 AssetManager，桌面测试读文件）。 */
    public interface AssetSource {
        byte[] read(String name) throws IOException;
    }

    public static final String MTK_JAR = "/data/data/mitv.service/cache/MtkDirectTool.jar";
    public static final String LED_JAR = "/data/data/mitv.service/cache/ColorfulLedTool.jar";

    // ---------------- 数据定义（与桌面版一致） ----------------

    public static final int[][] SOURCES = {
            {23}, {24}, {29}, {30},
    };
    public static final String[] SOURCE_NAMES = {"HDMI 1", "HDMI 2", "DP", "USB-C"};

    public static final int[] MODES = {14, 10, 9};
    public static final String[] MODE_NAMES = {"标准", "游戏", "电影"};

    /** 同一组三个模式在 SDR / HDR 信号下各用一套枚举（对齐桌面版 PICTURE_SCENE_NAMES）。 */
    public static final int[] MODE_SDR = {14, 10, 9};
    public static final int[] MODE_HDR = {22, 15, 17};

    /** 桌面版 HDR_TONE_MAPPING_PICTURE_MODES：判定当前图像模式是否属于 HDR。 */
    private static final int[] HDR_MODES = {
            11, 12, 13, 15, 16, 17, 18, 19, 22, 23,
            29, 30, 31, 32, 33, 39, 40, 41, 42, 43, 44
    };

    public static boolean isHdrMode(int v) {
        return inArray(v, HDR_MODES);
    }

    /** 当前模式对应「标准/游戏/电影」哪个槽位；-1 表示不在三模式内。 */
    public static int modeSlot(int v) {
        for (int i = 0; i < MODE_SDR.length; i++) {
            if (MODE_SDR[i] == v || MODE_HDR[i] == v) return i;
        }
        return -1;
    }

    /** 画质参数定义：value/名称成对。 */
    public static final class ParamDef {
        public final String label;
        public final String key;
        public final int[] values;
        public final String[] names;
        ParamDef(String label, String key, int[] values, String[] names) {
            this.label = label; this.key = key; this.values = values; this.names = names;
        }
    }

    public static final ParamDef[] PARAMS = {
            new ParamDef("色温", "picture_color_temperature",
                    new int[]{0, 1, 2, 8, 3},
                    new String[]{"冷色", "标准", "暖色", "原色", "自定义"}),
            new ParamDef("精密控光", "picture_local_dimming",
                    new int[]{0, 1, 2, 3},
                    new String[]{"关", "低", "中", "高"}),
            new ParamDef("HDR 色调映射", "picture_hdr_tone_mapping",
                    new int[]{0, 1, 2, 3},
                    new String[]{"HGiG", "层次", "动态", "明亮"}),
            new ParamDef("动态清晰度", "picture_dynamic_definition",
                    new int[]{0, 1, 2, 3},
                    new String[]{"关", "低", "中", "高"}),
            new ParamDef("灰阶响应时间", "picture_response_time",
                    new int[]{1, 2, 3},
                    new String[]{"普通", "快速", "高速"}),
            new ParamDef("色域", "tv_picture_advanced_video_color_space",
                    new int[]{0, 3, 6, 4, 5, 7},
                    new String[]{"自动", "sRGB", "DCI-P3", "AdobeRGB", "BT2020", "BT709"}),
    };

    // UI 值 ↔ MTK 枚举映射（与桌面版一致）
    private static final int[] HDR_UI_TO_MTK = {5, 0, 2, 1};
    private static final int[] HDR_MTK_TO_UI = reverseMap(HDR_UI_TO_MTK);
    private static final int[] XIAOMI_TO_MTK_TEMP = {1, 2, 3, 0, 0, 0, 0, 0, 6};

    private static int[] reverseMap(int[] fwd) {
        int[] rev = {-1, -1, -1, -1, -1, -1, -1, -1, -1};
        for (int i = 0; i < fwd.length; i++) {
            int v = fwd[i];
            if (v >= 0 && v < rev.length) rev[v] = i;
        }
        return rev;
    }

    private static int mtkHdr(int uiVal) {
        return uiVal >= 0 && uiVal < HDR_UI_TO_MTK.length ? HDR_UI_TO_MTK[uiVal] : 5;
    }

    private static int uiHdr(int mtkVal) {
        return mtkVal >= 0 && mtkVal < HDR_MTK_TO_UI.length ? HDR_MTK_TO_UI[mtkVal] : -1;
    }

    private static int mtkTemp(int xiaomiVal) {
        return xiaomiVal >= 0 && xiaomiVal < XIAOMI_TO_MTK_TEMP.length
                ? XIAOMI_TO_MTK_TEMP[xiaomiVal] : 2;
    }

    // ---------------- TvService 转义（照抄桌面版） ----------------

    private static String tvAppProcess(String jar, String... args) {
        StringBuilder b = new StringBuilder("service call TvService 3 s16 \"sh -c eval\\${IFS}CLASSPATH=");
        b.append(jar)
         .append("\\${IFS}/system/bin/app_process\\${IFS}/data/data/mitv.service/cache");
        for (String a : args) {
            b.append("\\${IFS}").append(a);
        }
        return b.append('"').toString();
    }

    private static String tvShell(String... parts) {
        StringBuilder b = new StringBuilder("service call TvService 3 s16 \"sh -c eval");
        for (String p : parts) {
            b.append("\\${IFS}").append(p);
        }
        return b.append('"').toString();
    }

    // ---------------- 状态 ----------------

    public String model = "";
    public int brightness = 100;
    public int mode = 14;
    public boolean isHdr = false;
    public int source = 23;
    public int lightSensor = 1;
    public final Map<String, Integer> paramValues = new LinkedHashMap<>();
    public final Map<String, Integer> sliderValues = new LinkedHashMap<>();

    // ---------------- 连接与命令 ----------------

    private final AdbConnection conn;
    private final AssetSource assets;

    public Monitor(AdbConnection conn, AssetSource assets) {
        this.conn = conn;
        this.assets = assets;
    }

    public String shell(String cmd) throws IOException {
        return conn.shell(cmd);
    }

    public String get(String k) throws IOException {
        return shell("settings get global " + k).trim();
    }

    /** 批量读取多个 settings 键（一次 shell 往返），按 keys 顺序返回各行文本。 */
    public String[] getMany(String... keys) throws IOException {
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < keys.length; i++) {
            if (i > 0) b.append("; ");
            b.append("settings get global ").append(keys[i]);
        }
        String[] lines = shell(b.toString()).split("\n");
        String[] out = new String[keys.length];
        for (int i = 0; i < keys.length; i++) {
            out[i] = (i < lines.length ? lines[i] : "null").trim();
        }
        return out;
    }

    public void put(String k, Object v) throws IOException {
        shell("settings put global " + k + " " + v);
    }

    public void key(int keycode) throws IOException {
        shell("input keyevent " + keycode);
    }

    /** 用符号名发按键，与桌面版一致（部分 MiTV 固件对数字键码解析有差异）。 */
    public void key(String keyName) throws IOException {
        shell("input keyevent " + keyName);
    }

    public void refreshPq() throws IOException {
        shell("am broadcast -a com.xiaomi.mitv.action.PIC_MODE_CHANGED --ei picmode 7");
    }

    public String jniSet(String key, Object val, int upd) throws IOException {
        return shell(tvAppProcess(MTK_JAR, "MtkDirectTool", "set", key, String.valueOf(val), String.valueOf(upd)));
    }

    private static final String MTK_BATCH_FILE =
            "/sdcard/Download/Mimonitor_Toolbox/.mtk_batch_result.txt";

    /** JNI 批量读取（MtkDirectTool batchGet，1 次往返；g_* 键走 settings get 读不到）。 */
    public java.util.Map<String, Integer> jniBatchGet(String... keys) throws IOException {
        java.util.Map<String, Integer> out = new java.util.HashMap<>();
        if (keys.length == 0) return out;
        String[] argv = new String[keys.length + 2];
        argv[0] = "MtkDirectTool";
        argv[1] = "batchGet";
        System.arraycopy(keys, 0, argv, 2, keys.length);
        String cmd = "mkdir -p /sdcard/Download/Mimonitor_Toolbox; rm -f " + MTK_BATCH_FILE + "; "
                + tvAppProcess(MTK_JAR, argv) + " >/dev/null; "
                + "i=0; while [ $i -lt 30 ] && [ ! -f " + MTK_BATCH_FILE + " ]; do sleep 0.1; i=$((i+1)); done; "
                + "cat " + MTK_BATCH_FILE + " 2>/dev/null";
        String raw = shell(cmd);
        for (String line : raw.split("\n")) {
            line = line.trim();
            int eq = line.indexOf('=');
            if (eq <= 0 || line.startsWith("__")) continue;
            try {
                out.put(line.substring(0, eq).trim(),
                        Integer.parseInt(line.substring(eq + 1).trim()));
            } catch (NumberFormatException ignored) {
            }
        }
        return out;
    }

    public void hdrToneMapping(int val, int upd) throws IOException {
        shell(tvAppProcess(MTK_JAR, "MtkDirectTool", "setHdrToneMapping",
                String.valueOf(val), String.valueOf(upd)));
    }

    /** 确保 MtkDirectTool.jar 在设备上（大小不符则推送 + cp，与桌面版一致）。 */
    public boolean ensureMtkJar() throws IOException {
        byte[] local = assets.read("MtkDirectTool.jar");
        String sd = "/sdcard/MtkDirectTool.jar";
        String cache = MTK_JAR;
        if (local == null) {
            long sdSize = parseSize(shell(
                    "stat -c %s " + sd + " 2>/dev/null || echo 0"));
            return sdSize >= 1000;
        }
        // 桌面版/上一次已推到缓存路径则直接用，免推送
        long cacheSize = parseSize(shell(
                "stat -c %s " + cache + " 2>/dev/null || echo 0"));
        if (cacheSize == local.length) {
            return true;
        }
        long sdSize = parseSize(shell(
                "stat -c %s " + sd + " 2>/dev/null || echo 0"));
        if (sdSize != local.length) {
            try {
                conn.push(local, sd);
            } catch (IOException e) {
                // sync 通道异常时回退：base64 分块经 shell 写入，保证可推送
                pushViaShell(local, sd);
            }
        }
        shell(tvShell("cp", sd, cache));
        return true;
    }

    /** 回退推送：base64 分块 echo 到临时文件再解码（sync 通道不可用时使用）。 */
    private void pushViaShell(byte[] data, String remotePath) throws IOException {
        String b64 = Base64.getEncoder().encodeToString(data);
        String tmp = remotePath + ".b64";
        shell("rm -f " + tmp);
        int chunk = 3000;
        for (int off = 0; off < b64.length(); off += chunk) {
            String part = b64.substring(off, Math.min(off + chunk, b64.length()));
            shell("echo '" + part + "' >> " + tmp);
        }
        shell("base64 -d " + tmp + " > " + remotePath + " && rm -f " + tmp);
    }

    private static long parseSize(String out) {
        String[] lines = out.trim().split("\n");
        String last = lines.length > 0 ? lines[lines.length - 1].trim() : "0";
        try {
            return Long.parseLong(last);
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    // ---------------- ADB 保活守护（AdbGuardian，与桌面版同款 APK） ----------------

    public static final String GUARDIAN_PKG = "com.example.adbguardian";
    public static final String GUARDIAN_MAIN = GUARDIAN_PKG + "/.MainActivity";
    public static final String GUARDIAN_A11Y =
            GUARDIAN_PKG + "/" + GUARDIAN_PKG + ".AdbGuardianAccessibilityService";

    /** 一次性批量读取守护状态（单条 shell，避免多次往返）。 */
    public Map<String, String> guardianStatus() throws IOException {
        String raw = shell("echo I=$(pm path " + GUARDIAN_PKG + " 2>/dev/null | head -n1);"
                + "echo P=$(pidof " + GUARDIAN_PKG + " 2>/dev/null);"
                + "echo A=$(settings get global adb_enabled);"
                + "echo W=$(settings get global adb_wifi_enabled);"
                + "echo S=$(getprop service.adb.tcp.port);"
                + "echo R=$(getprop persist.adb.tcp.port);"
                + "echo D=$(getprop init.svc.adbd);"
                + "echo C=$(settings get secure enabled_accessibility_services 2>/dev/null);"
                + "echo M=$(getprop persist.appcontrol_w_mask);"
                + "echo U=$(dumpsys package " + GUARDIAN_PKG
                + " 2>/dev/null | grep 'User 0:' | head -n1)");
        Map<String, String> s = new LinkedHashMap<>();
        for (String line : raw.split("\n")) {
            int i = line.indexOf('=');
            if (i > 0) {
                s.put(line.substring(0, i).trim(), line.substring(i + 1).trim());
            }
        }
        return s;
    }

    /** 守护是否齐全：安装、进程、ADB 开关、端口、辅助功能、休眠保护、非 stopped。 */
    public static boolean guardianOk(Map<String, String> s) {
        return s.getOrDefault("I", "").contains(GUARDIAN_PKG)
                && !s.getOrDefault("P", "").isEmpty()
                && "1".equals(s.get("A"))
                && "1".equals(s.get("W"))
                && "5555".equals(s.get("S"))
                && "5555".equals(s.get("R"))
                && "running".equals(s.get("D"))
                && s.getOrDefault("C", "").contains(GUARDIAN_A11Y)
                && "-134250497".equals(s.get("M"))
                && s.getOrDefault("U", "").contains("stopped=false");
    }

    /** 部署/修复 ADB 保活守护：装 APK → 授权 → 白名单 → 辅助功能 → 启动。 */
    public Map<String, String> ensureGuardian() throws IOException {
        String installed = shell("pm path " + GUARDIAN_PKG + " 2>/dev/null | head -n1").trim();
        if (!installed.contains(GUARDIAN_PKG)) {
            byte[] apk = assets.read("adbguardian-signed.apk");
            if (apk == null) {
                throw new IOException("APK 内缺少 adbguardian-signed.apk");
            }
            // /data/local/tmp 供 installd 读取（/sdcard 在部分固件会被 SELinux 拦）
            String tmp = "/data/local/tmp/adbguardian-signed.apk";
            try {
                conn.push(apk, tmp);
            } catch (IOException e) {
                pushViaShell(apk, tmp);
            }
            String out = shell("pm install -r -d " + tmp);
            if (!out.contains("Success") && out.contains("UPDATE_INCOMPATIBLE")) {
                // 签名冲突（别人装过异版守护）：卸掉重装，全新机器同样适用
                shell("pm uninstall " + GUARDIAN_PKG + " 2>/dev/null || true");
                out = shell("pm install -r -d " + tmp);
            }
            shell("rm -f " + tmp);
            if (!out.contains("Success")) {
                throw new IOException("守护安装失败：" + out.trim());
            }
        }
        shell("pm grant " + GUARDIAN_PKG
                + " android.permission.WRITE_SECURE_SETTINGS 2>/dev/null || true");
        shell("cmd deviceidle whitelist +" + GUARDIAN_PKG + " 2>/dev/null || true");

        String cur = shell("settings get secure enabled_accessibility_services 2>/dev/null").trim();
        String next;
        if (cur.isEmpty() || "null".equals(cur)) {
            next = GUARDIAN_A11Y;
        } else if (cur.contains(GUARDIAN_A11Y)) {
            next = cur;
        } else {
            next = cur + ":" + GUARDIAN_A11Y;
        }
        shell("settings put secure enabled_accessibility_services '" + next + "'");
        shell("settings put secure accessibility_enabled 1");

        shell("am start -n " + GUARDIAN_MAIN + " >/dev/null");
        shell("am broadcast -a " + GUARDIAN_PKG + ".ACTION_KEEP_ALIVE -p "
                + GUARDIAN_PKG + " >/dev/null");
        // 全新安装后进程拉起/掩码写入略有延迟，轮询确认而不是只读一次
        Map<String, String> s = null;
        for (int i = 0; i < 6; i++) {
            s = guardianStatus();
            if (guardianOk(s)) {
                return s;
            }
            try {
                Thread.sleep(1000);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                break;
            }
        }
        return s != null ? s : guardianStatus();
    }

    // ---------------- 业务操作（写键顺序与桌面版一致） ----------------

    /** 连接并回读全部状态。 */
    /** 连接并回读全部状态（一次批量 shell 读完，解决手动刷新慢的问题）。 */
    public boolean connectAndRead() throws IOException {
        model = shell("getprop ro.product.model").trim();
        if (model.isEmpty()) {
            throw new IOException("无法读取设备型号（shell 无输出）");
        }
        // 一次性读取全部 settings 键（1 次往返；旧版每键一次，刷新慢）
        String[] keys = {
                "picture_backlight", "picture_mode", "mitv.tvplayer.hdmi.last.source",
                "tv_picture_light_sensor",
                "picture_color_temperature", "picture_local_dimming",
                "picture_hdr_tone_mapping", "picture_dynamic_definition",
                "picture_response_time", "tv_picture_advanced_video_color_space",
                "picture_brightness", "picture_contrast", "picture_saturation",
                "picture_hue", "picture_sharpness",
                "front_sight_index", "mt_game_dynamic_ft", "mt_game_scope",
                "mt_game_scope_night", "monitor_menu_fps_counter"
        };
        String[] vals = getMany(keys);
        brightness = clampInt(parseIntOr(vals[0], 100), 1, 100);
        mode = parseIntOr(vals[1], 14);
        if (modeSlot(mode) < 0 && !isHdrMode(mode)) mode = 14;
        isHdr = isHdrMode(mode);
        source = parseIntOr(vals[2], 23);
        if (!inArray(source, new int[]{23, 24, 29, 30})) source = 23;
        lightSensor = "1".equals(vals[3]) ? 1 : 0;
        paramValues.clear();
        int pi = 4;
        for (ParamDef p : PARAMS) {
            int v = parseIntOr(vals[pi++], Integer.MIN_VALUE);
            if (v == Integer.MIN_VALUE) {
                paramValues.put(p.key, null);
                continue;
            }
            if (p.key.equals("picture_hdr_tone_mapping")) {
                v = uiHdr(v);
            }
            paramValues.put(p.key, v);
        }
        sliderValues.clear();
        sliderValues.put("backlight", brightness);
        sliderValues.put("black_level", parseIntOr(vals[pi++], 50));
        sliderValues.put("contrast", parseIntOr(vals[pi++], 50));
        sliderValues.put("saturation", parseIntOr(vals[pi++], 50));
        sliderValues.put("hue", parseIntOr(vals[pi++], 50));
        sliderValues.put("sharpness", parseIntOr(vals[pi++], 1));
        // 游戏页状态回读（供 UI 高亮）
        paramValues.put("front_sight_index", parseIntOr(vals[pi++], Integer.MIN_VALUE));
        paramValues.put("mt_game_dynamic_ft", parseIntOr(vals[pi++], Integer.MIN_VALUE));
        paramValues.put("mt_game_scope", parseIntOr(vals[pi++], Integer.MIN_VALUE));
        paramValues.put("mt_game_scope_night", parseIntOr(vals[pi++], Integer.MIN_VALUE));
        paramValues.put("monitor_menu_fps_counter", parseIntOr(vals[pi++], Integer.MIN_VALUE));
        // 320Hz/FreeSync/MEMC 三个 JNI 键一次批量读（原为 3 次往返，合并为 1 次）
        {
            boolean dp = (source == 29 || source == 30);
            String edidKey = dp ? "g_fusion_picture__dp_edid_version"
                    : "g_fusion_picture__hdmi_edid_version";
            String fsKey = dp ? "g_video__dp_adaptive_sync" : "g_video__freesync_switch";
            java.util.Map<String, Integer> jni =
                    jniBatchGet(edidKey, fsKey, "g_video__vid_mjc_effect");
            Integer ev = jni.get(edidKey);
            Integer fv = jni.get(fsKey);
            Integer mv = jni.get("g_video__vid_mjc_effect");
            paramValues.put("mode_320", ev == null ? 0
                    : (dp ? (ev == 3 ? 1 : 0) : (ev == 6 ? 1 : 0)));
            paramValues.put("freesync", fv == null ? 0
                    : (dp ? (fv == 1 ? 1 : 0) : (fv == 3 ? 1 : 0)));
            paramValues.put("memc", mv != null && mv == 1 ? 1 : 0);
        }
        return true;
    }

    /** 轻量读取信号状态：只读 picture_mode 判定 HDR/SDR（后台轮询用，1 次往返）。
     *  同步刷新 mode/isHdr，保证手动调参记忆进正确的档位桶。 */
    public boolean readHdrState() throws IOException {
        int m = readInt("picture_mode", mode);
        mode = m;
        isHdr = isHdrMode(m);
        return isHdr;
    }

    public void setBrightness(int v) throws IOException {
        v = clampInt(v, 1, 100);
        jniSet("g_disp__disp_back_light", v, 3);
        refreshPq();
        put("picture_backlight", v);
        put("xiaomi_picture_backlight", v);
        brightness = v;
        osd("亮度 · " + v);
    }

    public void setMode(int v) throws IOException {
        put("picture_mode", v);
        refreshPq();
        mode = v;
        isHdr = isHdrMode(v);
        int slot = modeSlot(v);
        osd("图像模式 · " + (slot >= 0 ? MODE_NAMES[slot] : String.valueOf(v)));
    }

    public void setSource(int v) throws IOException {
        shell("am force-stop com.xiaomi.mitv.tvplayer");
        shell("am start -a com.xiaomi.mitv.tvplayer.EXTSRC_PLAY "
                + "-n com.xiaomi.mitv.tvplayer/.ExternalSourceActivity "
                + "--ei input " + v + " -f 0x10000000");
        put("mitv.tvplayer.hdmi.last.source", v);
        refreshPq();
        source = v;
        osd("信号源 · " + sourceName(v));
    }

    /** 桌面版 slider_defs 的 name → settings 键名（black_level 特殊）。 */
    private static String sliderKey(String name) {
        if ("black_level".equals(name)) return "picture_brightness";
        return "picture_" + name;
    }

    public void setSlider(String name, int v) throws IOException {
        if ("backlight".equals(name)) {
            jniSet("g_disp__disp_back_light", v, 3);
            refreshPq();
            put("picture_backlight", v);
            put("xiaomi_picture_backlight", v);
        } else {
            put(sliderKey(name), v);
        }
        sliderValues.put(name, v);
        osd(sliderLabel(name) + " · " + v);
    }

    public void setLightSensor(boolean on) throws IOException {
        jniSet("g_video__light_sensor_switch", on ? 1 : 0, 1);
        put("tv_picture_light_sensor", on ? 1 : 0);
        lightSensor = on ? 1 : 0;
        osd("光线感应 · " + onOff(on ? 1 : 0));
    }

    /** 下发一个画质参数（key 为 settings 键名）。 */
    public void setParam(String key, int val) throws IOException {
        if ("picture_color_temperature".equals(key)) {
            jniSet("g_video__clr_temp", mtkTemp(val), 3);
            put(key, val);
        } else if ("picture_local_dimming".equals(key)) {
            jniSet("g_video__vid_local_dimming", val, 3);
            put("picture_local_dimming", val);
            put("tv_picture_video_local_dimming", val);
        } else if ("picture_hdr_tone_mapping".equals(key)) {
            int mtk = mtkHdr(val);
            hdrToneMapping(mtk, 3);
            put("picture_hdr_tone_mapping", mtk);
        } else if ("picture_dynamic_definition".equals(key)) {
            jniSet("g_video__vid_insert_black", val, 3);
            put(key, val);
        } else if ("picture_response_time".equals(key)) {
            jniSet("g_video__vid_od_response_time", val, 3);
            put(key, val);
        } else if ("tv_picture_advanced_video_color_space".equals(key)) {
            jniSet("g_video__vid_gamut_mapping_mode", val, 3);
            put("tv_picture_advanced_video_color_space", val);
            put("tv_picture_video_color_space", val);
        }
        refreshPq();
        paramValues.put(key, val);
        osd(paramState(key, val));
    }

    public void power() throws IOException {
        key(26);
    }

    /** 关机（完全断电，需按机身电源键重新开机）。 */
    public void shutdown() throws IOException {
        try {
            shell("reboot -p");
        } catch (IOException ignored) {
            // 指令发出后设备立即断电，连接中断属正常
        }
    }

    /** 重启系统。 */
    public void rebootDevice() throws IOException {
        try {
            shell("reboot");
        } catch (IOException ignored) {
        }
    }

    /** 息屏（待机，遥控器/按键可唤醒）。 */
    public void screenOff() throws IOException {
        key("KEYCODE_SLEEP");
    }

    public void volume(int keycode) throws IOException {
        key(keycode);
    }

    // ---------------- 游戏模式功能 ----------------

    /**
     * 游戏特性（准星/动态准星/狙击镜/夜视/FPS 计数器）。对齐桌面版：
     * ① 依赖前置：动态准星需先开准星，夜视需先开狙击镜；
     * ② 写完必须发 refreshPq 广播，否则画质服务不重读设置（无效果的根因）；
     * ③ 准星改值需重触发游戏模式（标准→游戏），OSD 才会重绘准星层。
     * 返回补充提示（如自动开启的依赖项），null 表示无需提示。
     */
    public String setGameFeature(String key, int val) throws IOException {
        // 联动动作（自动切模式/关 320Hz）静音，只弹用户点的那一项
        osdMuted = true;
        try {
            return setGameFeatureInner(key, val);
        } finally {
            osdMuted = false;
            osd(gameState(key, val));
        }
    }

    private String setGameFeatureInner(String key, int val) throws IOException {
        String note = null;
        boolean inGame = isGameMode(mode);
        if (val != 0 && "mt_game_dynamic_ft".equals(key)
                && readInt("front_sight_index", 0) == 0) {
            put("front_sight_index", 1);
            paramValues.put("front_sight_index", 1);
            note = "已自动开启准星 1（动态准星前置）";
        } else if (val != 0 && "mt_game_scope_night".equals(key)
                && readInt("mt_game_scope", 0) == 0) {
            put("mt_game_scope", 1);
            paramValues.put("mt_game_scope", 1);
            note = "已自动开启狙击镜 1.1x（夜视前置）";
        }
        put(key, val);
        paramValues.put(key, val);
        if (val != 0 && !inGame) {
            // 不在游戏模式时启用功能：默认 4K160Hz，自动切到当前信号档的游戏模式
            if (get320() == 1) {
                set320(false);
                note = (note == null ? "" : note + "；") + "已关闭 320Hz（游戏模式默认 4K160Hz）";
            }
            setMode(isHdr ? MODE_HDR[1] : MODE_SDR[1]);
            note = (note == null ? "" : note + "；") + "已自动切换到游戏模式";
        } else if ("front_sight_index".equals(key) && inGame) {
            // 准星改值：重触发游戏模式让 OSD 重绘准星层（保持当前信号档）
            int[] tab = isHdr ? MODE_HDR : MODE_SDR;
            put("picture_mode", tab[0]);
            try {
                Thread.sleep(500);
            } catch (InterruptedException ignored) {
            }
            setMode(tab[1]);
        } else {
            refreshPq();
        }
        return note;
    }

    /** 任意游戏画面模式（SDR/HDR 游戏及变体）均视为游戏模式。 */
    public static boolean isGameMode(int v) {
        return v == 10 || v == 15 || v == 4 || v == 19
                || (v >= 25 && v <= 29);
    }

    /** 320Hz 竞技模式当前状态（按 EDID 版本推断）：1=开（320Hz），0=关（4K160Hz）。 */
    public int get320() throws IOException {
        boolean dp = (source == 29 || source == 30);
        String key = dp ? "g_fusion_picture__dp_edid_version"
                : "g_fusion_picture__hdmi_edid_version";
        Integer v = jniBatchGet(key).get(key);
        if (v == null) return 0;
        return dp ? (v == 3 ? 1 : 0) : (v == 6 ? 1 : 0);
    }

    /** FreeSync 开/关。HDMI 用 g_video__freesync_switch=3/0，DP/USBC 用 g_video__dp_adaptive_sync=1/0。 */
    public void setFreeSync(boolean on) throws IOException {
        if (source == 29 || source == 30) {
            jniSet("g_video__dp_adaptive_sync", on ? 1 : 0, 3);
        } else {
            jniSet("g_video__freesync_switch", on ? 3 : 0, 3);
        }
        refreshPq();
        paramValues.put("freesync", on ? 1 : 0);
        osd("FreeSync · " + onOff(on ? 1 : 0));
    }

    /** 读 FreeSync 当前值：HDMI 读 g_video__freesync_switch==3，DP 读 g_video__dp_adaptive_sync==1。 */
    public int getFreeSync() throws IOException {
        boolean dp = (source == 29 || source == 30);
        String key = dp ? "g_video__dp_adaptive_sync" : "g_video__freesync_switch";
        Integer v = jniBatchGet(key).get(key);
        if (v == null) return 0;
        return dp ? (v == 1 ? 1 : 0) : (v == 3 ? 1 : 0);
    }

    /** 320Hz 竞技模式：切 EDID 版本。HDMI 用 g_fusion_picture__hdmi_edid_version，DP 用 g_fusion_picture__dp_edid_version。 */
    public void set320(boolean on) throws IOException {
        if (source == 29 || source == 30) {
            jniSet("g_fusion_picture__dp_edid_version", on ? 3 : 2, 3);
        } else {
            jniSet("g_fusion_picture__hdmi_edid_version", on ? 6 : 1, 3);
        }
        refreshPq();
        paramValues.put("mode_320", on ? 1 : 0);
        osd("320Hz 竞技 · " + onOff(on ? 1 : 0));
    }

    /** 运动补偿（MEMC/MJC）开/关。硬件键 g_video__vid_mjc_effect=1/0，同步 settings 供 OSD 一致。 */
    public void setMemc(boolean on) throws IOException {
        jniSet("g_video__vid_mjc_effect", on ? 1 : 0, 3);
        // settings 侧同步，保持与机身 OSD 菜单一致
        put("tv_picture_advance_video_memc", on ? 1 : 0);
        put("com.xiaomi.mitv.settings.SAVE_MEMC_VALUE", on ? 1 : 0);
        refreshPq();
        paramValues.put("memc", on ? 1 : 0);
        osd("运动补偿 · " + onOff(on ? 1 : 0));
    }

    /** 读运动补偿当前值（硬件键）：1=开，0=关。 */
    public int getMemc() throws IOException {
        Integer v = jniBatchGet("g_video__vid_mjc_effect").get("g_video__vid_mjc_effect");
        return v != null && v == 1 ? 1 : 0;
    }

    // ---------------- 显示器 OSD 弹出（设置变更时底部胶囊提示） ----------------

    private static final String OSD_PKG = "com.pocket.osd";
    private volatile boolean osdMuted = false;
    private boolean osdReady = false;

    /**
     * 在显示器底部弹出设置状态（依托 osd_apk 的透明活动，2 秒自动消失）。
     * 失败静默，绝不影响控制指令本身。
     */
    private void osd(String text) {
        if (osdMuted || text == null || text.isEmpty()) return;
        try {
            ensureOsd();
            shell("am start -f 0x10000000 -n " + OSD_PKG + "/.OsdActivity --es t '"
                    + text.replace("'", "") + "' >/dev/null 2>&1");
        } catch (Exception ignored) {
        }
    }

    /** 首次使用时静默安装 OSD 助手（与守护 APK 同款 push + pm install）。 */
    private void ensureOsd() throws IOException {
        if (osdReady) return;
        String p = shell("pm path " + OSD_PKG + " 2>/dev/null | head -n1").trim();
        if (!p.contains(OSD_PKG)) {
            byte[] apk = assets.read("osd-signed.apk");
            if (apk == null) return;
            String tmp = "/data/local/tmp/osd-signed.apk";
            try {
                conn.push(apk, tmp);
            } catch (IOException e) {
                pushViaShell(apk, tmp);
            }
            String out = shell("pm install -r -d " + tmp);
            shell("rm -f " + tmp);
            if (!out.contains("Success")) return;
        }
        osdReady = true;
    }

    private static String onOff(int v) {
        return v != 0 ? "开" : "关";
    }

    private static String sliderLabel(String name) {
        if ("backlight".equals(name)) return "亮度";
        if ("black_level".equals(name)) return "黑电平";
        if ("contrast".equals(name)) return "对比度";
        if ("saturation".equals(name)) return "饱和度";
        if ("hue".equals(name)) return "色调";
        if ("sharpness".equals(name)) return "锐度";
        return name;
    }

    /** 画质参数 key+UI 值 → 「标签 · 状态名」（复用 PARAMS 定义表）。 */
    private static String paramState(String key, int val) {
        for (ParamDef d : PARAMS) {
            if (d.key.equals(key)) {
                for (int i = 0; i < d.values.length; i++) {
                    if (d.values[i] == val) return d.label + " · " + d.names[i];
                }
                return d.label + " · " + val;
            }
        }
        return key + " · " + val;
    }

    /** 游戏功能 key+值 → 「名称 · 状态」。 */
    private static String gameState(String key, int val) {
        if ("front_sight_index".equals(key)) {
            return "准星 · " + (val == 0 ? "关" : String.valueOf(val));
        }
        if ("mt_game_dynamic_ft".equals(key)) return "动态准星 · " + onOff(val);
        if ("mt_game_scope_night".equals(key)) return "狙击镜夜视 · " + onOff(val);
        if ("mt_game_scope".equals(key)) {
            int[] v = {0, 1, 3, 5, 7, 10};
            String[] n = {"关", "1.1x", "1.3x", "1.5x", "1.7x", "2.0x"};
            for (int i = 0; i < v.length; i++) {
                if (v[i] == val) return "狙击镜 · " + n[i];
            }
            return "狙击镜 · " + val;
        }
        return key + " · " + val;
    }

    // ---------------- APK 安装 ----------------

    /** 通过无线 ADB 向显示器安装 APK。返回是否成功。 */
    public boolean installApk(byte[] apkData, String fileName) throws IOException {
        String tmp = "/data/local/tmp/" + fileName;
        try {
            conn.push(apkData, tmp);
        } catch (IOException e) {
            pushViaShell(apkData, tmp);
        }
        String out = shell("pm install -r -d " + tmp);
        shell("rm -f " + tmp);
        return out.contains("Success");
    }

    // ---------------- 工具 ----------------

    private int readInt(String k, int dflt) {
        try {
            String raw = get(k);
            String[] lines = raw.trim().split("\n");
            String v = lines[lines.length - 1].trim();
            if (v.isEmpty() || "null".equalsIgnoreCase(v)) {
                return dflt;
            }
            return Integer.parseInt(v);
        } catch (Exception e) {
            return dflt;
        }
    }

    /** 解析批量读取返回的单行值；null/空/非数字 → dflt。 */
    private static int parseIntOr(String raw, int dflt) {
        try {
            String v = raw == null ? "" : raw.trim();
            if (v.isEmpty() || "null".equalsIgnoreCase(v)) return dflt;
            return Integer.parseInt(v);
        } catch (Exception e) {
            return dflt;
        }
    }

    private static int clampInt(int v, int lo, int hi) {
        return Math.max(lo, Math.min(hi, v));
    }

    private static boolean inArray(int v, int[] arr) {
        for (int a : arr) {
            if (a == v) return true;
        }
        return false;
    }

    /** 找到 key 对应的参数定义。 */
    public static ParamDef paramDef(String key) {
        for (ParamDef p : PARAMS) {
            if (p.key.equals(key)) return p;
        }
        return null;
    }

    /** 找到参数值对应的显示名。 */
    public static String paramOptionName(String key, int val) {
        ParamDef p = paramDef(key);
        if (p == null) return String.valueOf(val);
        for (int i = 0; i < p.values.length; i++) {
            if (p.values[i] == val) return p.names[i];
        }
        return String.valueOf(val);
    }

    public static String sourceName(int v) {
        int[][] pairs = {{23, 0}, {24, 1}, {29, 2}, {30, 3}};
        for (int[] p : pairs) {
            if (p[0] == v) return SOURCE_NAMES[p[1]];
        }
        return String.valueOf(v);
    }

    /** 机型友好名：识别已知型号，未知则原样返回。 */
    public static String friendlyName(String model) {
        if (model == null || model.trim().isEmpty()) return "MiTV 显示器";
        String m = model.trim();
        if (m.contains("MFFU")) return "红米 G Pro 27U";
        if (m.contains("MiBOX4") || m.contains("MiBox4")) return "小米盒子 4S";
        if (m.contains("MiBOX") || m.contains("MiBox")) return "小米盒子";
        if (m.contains("MiTV")) return "小米电视 " + m;
        return m;
    }

    public static String modeName(int v) {
        for (int i = 0; i < MODES.length; i++) {
            if (MODES[i] == v) return MODE_NAMES[i];
        }
        return "未知";
    }
}
