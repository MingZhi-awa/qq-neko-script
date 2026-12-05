package com.maoyu.qqneko.plugin;

import android.util.Log;

import com.maoyu.qqneko.core.Neko;

import java.io.File;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * 脚本管理：扫 plugins 目录、载入、分发事件。
 * 事件统一丢给单线程池，保证脚本回调顺序，也不会卡住 QQ 自己的线程。
 */
public final class PluginManager {

    private static final Map<String, ScriptHost> PLUGINS = new LinkedHashMap<>();
    private static final ExecutorService WORKER = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "neko-script");
        t.setPriority(Thread.NORM_PRIORITY - 1);
        return t;
    });

    private PluginManager() {
    }

    public static void init() {
        File dir = Neko.pluginDir();
        if (!dir.exists() && !dir.mkdirs()) {
            Neko.log("plugin dir unavailable: " + dir.getAbsolutePath());
            return;
        }
        File[] children = dir.listFiles();
        if (children == null) {
            return;
        }
        for (File child : children) {
            if (child.isDirectory()) {
                load(child);
            }
        }
        Neko.log("plugins: " + ids());
    }

    public static void load(File dir) {
        try {
            ScriptHost host = new ScriptHost(dir);
            host.init();
            synchronized (PLUGINS) {
                PLUGINS.put(host.id(), host);
            }
            Neko.log("plugin loaded: " + host.id());
        } catch (Throwable t) {
            Neko.log("plugin load failed (" + dir.getName() + "): " + Log.getStackTraceString(t));
        }
    }

    public static void reload() {
        List<ScriptHost> old;
        synchronized (PLUGINS) {
            old = new ArrayList<>(PLUGINS.values());
            PLUGINS.clear();
        }
        for (ScriptHost h : old) {
            h.dispose();
        }
        init();
    }

    public static List<String> ids() {
        synchronized (PLUGINS) {
            return new ArrayList<>(PLUGINS.keySet());
        }
    }

    private static List<ScriptHost> snapshot() {
        synchronized (PLUGINS) {
            return new ArrayList<>(PLUGINS.values());
        }
    }

    /** 异步分发事件，参数按顺序传给脚本里的同名函数 */
    public static void dispatch(final String fn, final Object... args) {
        final List<ScriptHost> hosts = snapshot();
        if (hosts.isEmpty()) {
            return;
        }
        try {
            WORKER.submit(() -> {
                for (ScriptHost h : hosts) {
                    h.invoke(fn, args);
                }
            });
        } catch (Throwable t) {
            Neko.log("dispatch " + fn + " failed: " + t);
        }
    }

    /** 同步分发，用于"发送前改写"这种必须拿到返回值的场景 */
    public static String dispatchString(String fn, Object... args) {
        Object last = null;
        for (ScriptHost h : snapshot()) {
            Object r = h.invoke(fn, args);
            if (r != null) {
                last = r;
            }
        }
        return last == null ? null : String.valueOf(last);
    }
}
