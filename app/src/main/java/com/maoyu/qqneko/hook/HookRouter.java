package com.maoyu.qqneko.hook;

import com.maoyu.qqneko.bean.MsgData;
import com.maoyu.qqneko.core.Neko;
import com.maoyu.qqneko.dex.DexFinder;
import com.maoyu.qqneko.plugin.PluginManager;

import org.luckypray.dexkit.result.ClassData;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;

import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;

/**
 * 装事件 hook。全部挂在 IKernelMsgListener 的实现类上：
 * onRecvMsg* -> onMsg，onMsgRecall* -> onRecall。
 * 找得到就挂，找不到就记日志等探针报告。
 */
public final class HookRouter {

    public static final String MSG_LISTENER = "com.tencent.qqnt.kernel.nativeinterface.IKernelMsgListener";

    private static volatile boolean sInstalled;

    private HookRouter() {
    }

    public static synchronized void install() {
        if (sInstalled) {
            return;
        }
        sInstalled = true;
        int hooked = hookListener();
        Neko.log("hook install: " + hooked + " method(s) on IKernelMsgListener impls");
        if (hooked == 0) {
            Neko.log("no msg listener impl found, will rely on probe. dexkit broken=" + DexFinder.bridge());
        }
    }

    private static int hookListener() {
        List<ClassData> impls = DexFinder.implOf(MSG_LISTENER);
        Neko.log("IKernelMsgListener impls: " + impls.size());
        int count = 0;
        for (ClassData cd : impls) {
            Class<?> target;
            try {
                target = cd.getInstance(Neko.loader());
            } catch (Throwable t) {
                Neko.log("load impl failed " + cd.getName() + ": " + t);
                continue;
            }
            for (Method m : target.getDeclaredMethods()) {
                String name = m.getName();
                try {
                    if (name.startsWith("onRecvMsg")) {
                        XposedBridge.hookMethod(m, RECV);
                        count++;
                    } else if (name.startsWith("onMsgRecall") || name.startsWith("onMsgDelete")) {
                        XposedBridge.hookMethod(m, RECALL);
                        count++;
                    }
                } catch (Throwable t) {
                    Neko.log("hook " + name + " failed: " + t);
                }
            }
        }
        return count;
    }

    private static final XC_MethodHook RECV = new XC_MethodHook() {
        @Override
        protected void beforeHookedMethod(MethodHookParam param) {
            try {
                List<MsgData> out = new ArrayList<>();
                for (Object arg : param.args) {
                    MsgMapper.collect(arg, out);
                }
                for (MsgData d : out) {
                    // 自己发出去的消息不重复抛给脚本
                    if (d.msgId == 0 && d.msg.length() == 0) {
                        continue;
                    }
                    PluginManager.dispatch("onMsg", d);
                }
            } catch (Throwable t) {
                Neko.log("recv hook error: " + t);
            }
        }
    };

    private static final XC_MethodHook RECALL = new XC_MethodHook() {
        @Override
        protected void beforeHookedMethod(MethodHookParam param) {
            try {
                List<MsgData> out = new ArrayList<>();
                for (Object arg : param.args) {
                    MsgMapper.collect(arg, out);
                }
                for (MsgData d : out) {
                    d.recall = true;
                    PluginManager.dispatch("onRecall", d);
                }
                if (out.isEmpty()) {
                    Neko.log("recall event with " + param.args.length + " arg(s), unmapped");
                }
            } catch (Throwable t) {
                Neko.log("recall hook error: " + t);
            }
        }
    };
}
