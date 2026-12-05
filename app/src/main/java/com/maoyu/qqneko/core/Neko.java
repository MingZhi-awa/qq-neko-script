package com.maoyu.qqneko.core;

import android.content.Context;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;

import java.io.File;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

import de.robv.android.xposed.XposedBridge;

/**
 * 全局上下文：宿主 ClassLoader / Context / 目录 / 日志。
 * 所有模块内的静态入口都从这里取宿主环境，避免到处传参。
 */
public final class Neko {

    public static final String TAG = "NekoScript";
    public static final String VERSION = "0.1.3";
    public static final String PKG_QQ = "com.tencent.mobileqq";
    public static final String PKG_TIM = "com.tencent.tim";

    private static volatile ClassLoader sLoader;
    private static volatile Context sContext;
    private static volatile String sPkg = "";
    private static volatile File sRoot;
    private static volatile Handler sMain;

    private static final Object LOG_LOCK = new Object();
    private static final long LOG_LIMIT = 512L * 1024L;
    private static volatile boolean sRootReady;

    private Neko() {
    }

    public static synchronized void init(ClassLoader loader, Context ctx, String pkg) {
        sLoader = loader;
        sContext = ctx;
        sPkg = pkg == null ? "" : pkg;
        if (sRoot == null) {
            sRoot = resolveRoot(ctx);
        }
        for (String name : new String[]{"plugins", "logs", "probe"}) {
            File dir = new File(sRoot, name);
            if (!dir.exists() && !dir.mkdirs() && !dir.isDirectory()) {
                log("warn: cannot create dir " + dir);
            }
        }
        log("init pkg=" + sPkg + " ver=" + VERSION + " root=" + sRoot.getAbsolutePath());
    }

    public static boolean rootReady() {
        return sRootReady;
    }

    public static void setRootReady(boolean ready) {
        sRootReady = ready;
    }

    /**
     * 挑一个真能写的目录。注意这里的身份是宿主进程（QQ），不是模块自己，
     * 所以权限取决于 QQ 有没有「所有文件访问」，不能假设 /sdcard 根目录可写。
     * root 可用时先把候选目录建好、权限放开，省得 QQ 那边因权限吃瘪。
     */
    private static File resolveRoot(Context ctx) {
        boolean root = sRootReady;

        // 1. /sdcard/NekoScript —— QQ 拿到 MANAGE_EXTERNAL_STORAGE 时才成功，最好找
        File direct = new File(Environment.getExternalStorageDirectory(), "NekoScript");
        if (root) {
            Root.mkdirs(direct);
            Root.openUp(direct);
        }
        if (writable(direct)) {
            return direct;
        }
        // 2. /sdcard/Android/data/<pkg>/files/NekoScript —— 几乎一定可写，不用任何权限
        try {
            File ext = ctx.getExternalFilesDir(null);
            if (ext != null) {
                File f = new File(ext, "NekoScript");
                if (root) {
                    Root.mkdirs(f);
                    Root.openUp(f);
                }
                if (writable(f)) {
                    return f;
                }
            }
        } catch (Throwable ignored) {
        }
        // 3. /data/data/<pkg>/app_neko/NekoScript —— 私有目录，只能 adb 或 root 看
        try {
            File priv = new File(ctx.getDir("neko", Context.MODE_PRIVATE), "NekoScript");
            if (writable(priv)) {
                return priv;
            }
        } catch (Throwable ignored) {
        }
        // 4. 兜底
        File tmp = new File("/data/local/tmp/NekoScript");
        writable(tmp);
        return tmp;
    }

    private static boolean writable(File dir) {
        try {
            if (!dir.exists() && !dir.mkdirs() && !dir.isDirectory()) {
                return false;
            }
            File test = new File(dir, ".write-test");
            if (test.exists() || test.createNewFile()) {
                test.delete();
                return true;
            }
        } catch (Throwable ignored) {
        }
        return false;
    }

    /**
     * root 探测完之后重跑一次目录选择：root 能把 /sdcard/NekoScript 建出来并放开权限，
     * 宿主进程就有机会用上更好找的路径。
     */
    public static synchronized void prepareWithRoot() {
        Context ctx = sContext;
        if (ctx == null) {
            return;
        }
        sRootReady = Root.available();
        File chosen = resolveRoot(ctx);
        if (chosen == null) {
            return;
        }
        if (!chosen.getAbsolutePath().equals(sRoot.getAbsolutePath())) {
            sRoot = chosen;
            log("目录切换到 " + chosen.getAbsolutePath());
        }
        if (sRootReady) {
            Root.openUp(sRoot);
            log("已用 root 放开 " + sRoot.getAbsolutePath() + " 的权限");
        }
        for (String name : new String[]{"plugins", "logs", "probe"}) {
            File dir = new File(sRoot, name);
            dir.mkdirs();
            if (sRootReady) {
                Root.openUp(dir);
            }
        }
    }

    public static ClassLoader loader() {
        ClassLoader cl = sLoader;
        return cl != null ? cl : Neko.class.getClassLoader();
    }

    public static Context context() {
        return sContext;
    }

    public static String pkg() {
        return sPkg;
    }

    public static File root() {
        File r = sRoot;
        return r != null ? r : new File("/sdcard/NekoScript");
    }

    public static File pluginDir() {
        return new File(root(), "plugins");
    }

    public static File logDir() {
        return new File(root(), "logs");
    }

    public static File probeDir() {
        return new File(root(), "probe");
    }

    public static Handler main() {
        Handler h = sMain;
        if (h == null) {
            synchronized (Neko.class) {
                if (sMain == null) {
                    sMain = new Handler(Looper.getMainLooper());
                }
                h = sMain;
            }
        }
        return h;
    }

    public static void post(Runnable r) {
        try {
            main().post(r);
        } catch (Throwable t) {
            r.run();
        }
    }

    public static String now() {
        return new SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS", Locale.getDefault()).format(new Date());
    }

    public static void log(String msg) {
        log("main", msg);
    }

    public static void log(String tag, String msg) {
        String line = now() + " [" + tag + "] " + msg;
        try {
            XposedBridge.log(TAG + ": " + line);
        } catch (Throwable ignored) {
        }
        append(new File(logDir(), "neko.log"), line);
    }

    public static void append(File file, String line) {
        boolean written = false;
        synchronized (LOG_LOCK) {
            try {
                File parent = file.getParentFile();
                if (parent != null && !parent.exists()) {
                    parent.mkdirs();
                }
                if (file.length() > LOG_LIMIT) {
                    File old = new File(file.getAbsolutePath() + ".old");
                    if (old.exists()) {
                        old.delete();
                    }
                    file.renameTo(old);
                }
                FileOutputStream fos = new FileOutputStream(file, true);
                try {
                    fos.write((line + "\n").getBytes(StandardCharsets.UTF_8));
                    fos.flush();
                    written = true;
                } finally {
                    fos.close();
                }
            } catch (Throwable ignored) {
            }
            if (!written && sRootReady) {
                Root.write(file, line + "\n", true);
            }
        }
    }

    public static void toast(Object text) {
        final String s = String.valueOf(text);
        post(new Runnable() {
            @Override
            public void run() {
                try {
                    android.widget.Toast.makeText(sContext, s, android.widget.Toast.LENGTH_SHORT).show();
                } catch (Throwable t) {
                    log("toast fail: " + t);
                }
            }
        });
    }
}
