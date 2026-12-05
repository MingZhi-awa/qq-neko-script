package com.maoyu.qqneko.core;

import android.util.Log;

import com.maoyu.qqneko.hook.HookRouter;
import com.maoyu.qqneko.hook.Probe;
import com.maoyu.qqneko.plugin.PluginManager;

/**
 * 启动流程：探针记录环境 -> 装 hook -> 载脚本。
 * 全在后台线程，DexKit 初始化会扫 dex，不能放主线程。
 */
public final class Boot {

    private static volatile boolean sStarted;

    private Boot() {
    }

    public static void start() {
        if (sStarted) {
            return;
        }
        sStarted = true;
        Thread t = new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    Neko.prepareWithRoot();
                } catch (Throwable e) {
                    Neko.log("root 探测失败: " + e);
                }
                try {
                    Probe.run();
                } catch (Throwable e) {
                    Neko.log("probe fail: " + Log.getStackTraceString(e));
                }
                try {
                    HookRouter.install();
                } catch (Throwable e) {
                    Neko.log("hook install fail: " + Log.getStackTraceString(e));
                }
                try {
                    PluginManager.init();
                } catch (Throwable e) {
                    Neko.log("plugin init fail: " + Log.getStackTraceString(e));
                }
                Neko.log("boot done");
            }
        }, "neko-boot");
        t.setPriority(Thread.MIN_PRIORITY);
        t.start();
    }
}
