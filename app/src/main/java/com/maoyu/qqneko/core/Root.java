package com.maoyu.qqneko.core;

import android.util.Base64;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.TimeUnit;

/**
 * root 通道。注意：su 是从宿主（QQ）进程里发的，KernelSU 会把授权算在 QQ 头上。
 * 所以这里只在必要时用：准备目录、写不进去时兜底、脚本主动要。
 */
public final class Root {

    private static final Object LOCK = new Object();
    private static volatile Boolean sAvailable;

    private Root() {
    }

    public static boolean available() {
        Boolean cached = sAvailable;
        if (cached == null) {
            synchronized (LOCK) {
                if (sAvailable == null) {
                    String out = exec("id", 6);
                    sAvailable = out.contains("uid=0");
                    Neko.log("root 可用: " + sAvailable);
                }
                cached = sAvailable;
            }
        }
        return cached;
    }

    public static String exec(String cmd) {
        return exec(cmd, 20);
    }

    public static String exec(String cmd, int timeoutSec) {
        ProcessBuilder pb = new ProcessBuilder("su", "-c", cmd);
        pb.redirectErrorStream(true);
        Process process = null;
        try {
            process = pb.start();
            final InputStream in = process.getInputStream();
            final ByteArrayOutputStream buffer = new ByteArrayOutputStream();
            Thread reader = new Thread(new Runnable() {
                @Override
                public void run() {
                    try {
                        byte[] buf = new byte[4096];
                        int n;
                        while ((n = in.read(buf)) > 0) {
                            buffer.write(buf, 0, n);
                        }
                    } catch (Throwable ignored) {
                    }
                }
            }, "neko-su-read");
            reader.setDaemon(true);
            reader.start();
            if (!process.waitFor(Math.max(1, timeoutSec), TimeUnit.SECONDS)) {
                process.destroy();
                return "!TIMEOUT";
            }
            reader.join(500);
            return new String(buffer.toByteArray(), StandardCharsets.UTF_8).trim();
        } catch (Throwable t) {
            return "!ERR " + t;
        } finally {
            if (process != null) {
                process.destroy();
            }
        }
    }

    public static String read(File file) {
        return exec("cat " + quote(file.getAbsolutePath()), 15);
    }

    public static boolean write(File file, String content, boolean append) {
        try {
            String parent = file.getParent();
            if (parent != null) {
                exec("mkdir -p " + quote(parent) + " 2>/dev/null", 10);
            }
            String b64 = Base64.encodeToString(content.getBytes(StandardCharsets.UTF_8), Base64.NO_WRAP);
            String out = exec("echo " + b64 + " | base64 -d " + (append ? ">>" : ">") + " " + quote(file.getAbsolutePath()), 20);
            return !out.startsWith("!ERR") && !out.startsWith("!TIMEOUT");
        } catch (Throwable t) {
            return false;
        }
    }

    public static boolean mkdirs(File dir) {
        String out = exec("mkdir -p " + quote(dir.getAbsolutePath()), 10);
        return !out.startsWith("!ERR") && !out.startsWith("!TIMEOUT");
    }

    /** 把目录权限放开，让宿主进程和文件管理器都能读写 */
    public static void openUp(File dir) {
        exec("chmod -R 0777 " + quote(dir.getAbsolutePath()) + " 2>/dev/null", 15);
    }

    public static String quote(String path) {
        return "'" + path.replace("'", "'\\''") + "'";
    }
}
