package com.maoyu.qqneko;

import android.app.Application;
import android.content.Context;
import android.content.ContextWrapper;

import com.maoyu.qqneko.core.Boot;
import com.maoyu.qqneko.core.Neko;

import de.robv.android.xposed.IXposedHookLoadPackage;
import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.XposedHelpers;
import de.robv.android.xposed.callbacks.XC_LoadPackage;

/**
 * LSPosed 入口。只在 QQ / TIM 进程里挂载，其余包直接返回。
 */
public class Entry implements IXposedHookLoadPackage {

    @Override
    public void handleLoadPackage(final XC_LoadPackage.LoadPackageParam lp) {
        if (lp == null || lp.packageName == null) {
            return;
        }
        if (!Neko.PKG_QQ.equals(lp.packageName) && !Neko.PKG_TIM.equals(lp.packageName)) {
            return;
        }

        try {
            XposedHelpers.findAndHookMethod(Application.class, "attach", Context.class, new XC_MethodHook() {
                @Override
                protected void afterHookedMethod(MethodHookParam param) {
                    try {
                        Context ctx = null;
                        if (param.args != null && param.args.length > 0 && param.args[0] instanceof Context) {
                            ctx = (Context) param.args[0];
                        }
                        if (ctx == null && param.thisObject instanceof ContextWrapper) {
                            ctx = ((ContextWrapper) param.thisObject).getBaseContext();
                        }
                        if (ctx == null) {
                            ctx = (Context) param.thisObject;
                        }
                        Neko.init(lp.classLoader, ctx, lp.packageName);
                        Boot.start();
                    } catch (Throwable t) {
                        XposedBridge.log(Neko.TAG + ": attach hook failed: " + t);
                    }
                }
            });
        } catch (Throwable t) {
            XposedBridge.log(Neko.TAG + ": hook Application.attach failed: " + t);
        }
    }
}
