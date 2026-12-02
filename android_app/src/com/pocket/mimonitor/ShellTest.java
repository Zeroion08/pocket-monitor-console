package com.pocket.mimonitor;
import java.nio.file.*;
/** 临时调试入口：连接显示器执行任意 shell 命令。用法: ShellTest <ip> [cmd] */
public class ShellTest {
    public static void main(String[] a) throws Exception {
        Path kf = Paths.get("adb_key.txt");
        AuthKeys keys = new AuthKeys(new AuthKeys.Storage() {
            public String loadKeys() { try { return Files.exists(kf) ? new String(Files.readAllBytes(kf), "UTF-8") : null; } catch (Exception e) { return null; } }
            public void saveKeys(String s) {}
        });
        String ip = a.length > 0 ? a[0] : "192.168.1.8";
        StringBuilder cmd = new StringBuilder();
        for (int i = 1; i < a.length; i++) { if (i > 1) cmd.append(' '); cmd.append(a[i]); }
        try (AdbConnection c = new AdbConnection(ip, 5555, 120000, keys)) {
            System.out.println("model=" + c.shell("getprop ro.product.model").trim());
            if (cmd.length() > 0) {
                System.out.println(c.shell(cmd.toString()));
            }
        }
    }
}
