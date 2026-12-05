package com.maoyu.qqneko.hook;

import android.os.Build;

import com.maoyu.qqneko.core.Neko;
import com.maoyu.qqneko.core.Ref;
import com.maoyu.qqneko.dex.DexFinder;

import org.luckypray.dexkit.result.ClassData;

import java.io.File;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;

/**
 * 探针：把运行环境、关键类是否存在、DexKit 找到的候选类和方法签名全写到
 * /sdcard/NekoScript/probe/probe-*.txt，方便在真机上定位 hook 点。
 */
public final class Probe {

    private static final String[] PEEK = new String[]{
            "com.tencent.qqnt.kernel.nativeinterface.MsgRecord",
            "com.tencent.qqnt.kernel.nativeinterface.MsgElement",
            "com.tencent.qqnt.kernel.nativeinterface.TextElement",
            "com.tencent.qqnt.kernel.nativeinterface.Contact",
            "com.tencent.qqnt.kernel.nativeinterface.IKernelMsgListener",
            "com.tencent.qqnt.kernel.nativeinterface.IKernelGroupListener",
            "com.tencent.qqnt.kernel.api.IKernelService",
            "com.tencent.qqnt.kernel.api.IMsgService",
            "com.tencent.qqnt.kernel.api.IGroupService",
            "com.tencent.mobileqq.qroute.QRoute",
    };

    private static final String[] INTERFACES = new String[]{
            "com.tencent.qqnt.kernel.nativeinterface.IKernelMsgListener",
            "com.tencent.qqnt.kernel.nativeinterface.IKernelGroupListener",
            "com.tencent.qqnt.kernel.api.IMsgService",
            "com.tencent.qqnt.kernel.api.IGroupService",
    };

    private Probe() {
    }

    public static void run() {
        StringBuilder sb = new StringBuilder();
        sb.append("NekoScript probe ").append(Neko.VERSION).append('\n');
        sb.append("time: ").append(Neko.now()).append('\n');
        sb.append("pkg: ").append(Neko.pkg()).append('\n');
        sb.append("android: ").append(Build.VERSION.RELEASE).append(" (api ").append(Build.VERSION.SDK_INT).append(")\n");
        sb.append("device: ").append(Build.MANUFACTURER).append(' ').append(Build.MODEL).append('\n');
        sb.append("loader: ").append(Neko.loader().getClass().getName()).append('\n');
        sb.append("root: ").append(Neko.root().getAbsolutePath()).append("\n\n");

        sb.append("== key classes ==\n");
        for (String name : PEEK) {
            Class<?> c = Ref.find(name);
            sb.append(c == null ? "MISS " : "OK   ").append(name).append('\n');
        }

        sb.append("\n== qroute ==\n");
        sb.append("QRoute.api available: ").append(Ref.findMethod(safe("com.tencent.mobileqq.qroute.QRoute"), "api", new Class<?>[]{Class.class}) != null).append('\n');

        sb.append("\n== dexkit ==\n");
        sb.append("bridge alive: ").append(DexFinder.bridge() != null).append('\n');

        for (String itf : INTERFACES) {
            sb.append("\n-- impls of ").append(itf).append(" --\n");
            List<ClassData> impls = DexFinder.implOf(itf);
            sb.append("count: ").append(impls.size()).append('\n');
            int shown = 0;
            for (ClassData cd : impls) {
                if (shown++ >= 12) {
                    sb.append("...\n");
                    break;
                }
                sb.append(cd.getName()).append('\n');
                try {
                    Class<?> c = cd.getInstance(Neko.loader());
                    if (c != null) {
                        sb.append(Ref.dumpMethods(c));
                    }
                } catch (Throwable t) {
                    sb.append("  <load failed: ").append(t).append(">\n");
                }
            }
        }

        File out = new File(Neko.probeDir(), "probe-" + System.currentTimeMillis() + ".txt");
        try {
            FileOutputStream fos = new FileOutputStream(out, false);
            try {
                fos.write(sb.toString().getBytes(StandardCharsets.UTF_8));
            } finally {
                fos.close();
            }
            Neko.log("probe written: " + out.getAbsolutePath());
        } catch (Throwable t) {
            Neko.log("probe write failed: " + t);
            Neko.log(sb.toString());
        }
    }

    private static Class<?> safe(String name) {
        Class<?> c = Ref.find(name);
        return c == null ? Object.class : c;
    }
}
