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
    public static final String VERSION = "0.1.1";
    public static final String PKG_QQ = "com.tencent.mobileqq";
    public static final String PKG_TIM = "com.tencent.tim";

    private static volatile ClassLoader sLoader;
    private static volatile Context sContext;
    private static volatile String sPkg = "";
    private static volatile File sRoot;
    private static volatile Handler sMain;

    private static final Object LOG_LOCK = new Object();
    private static final long LOG_LIMIT = 512L * 1024L;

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

    private static File resolveRoot(Context ctx) {
        try {
            File base = new File(Environment.getExternalStorageDirectory(), "NekoScript");
            if (!base.exists()) {
                base.mkdirs();
            }
            File probe = new File(base, ".write-test");
            if (probe.exists() || probe.createNewFile()) {
                probe.delete();
                return base;
            }
        } catch (Throwable ignored) {
        }
        try {
            File alt = new File(ctx.getDir("neko", Context.MODE_PRIVATE), "NekoScript");
            alt.mkdirs();
            return alt;
        } catch (Throwable t) {
            return new File("/data/local/tmp/NekoScript");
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
                } finally {
                    fos.close();
                }
            } catch (Throwable ignored) {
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
