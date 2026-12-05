package com.maoyu.qqneko.dex;

import com.maoyu.qqneko.core.Neko;

import org.luckypray.dexkit.DexKitBridge;
import org.luckypray.dexkit.query.FindClass;
import org.luckypray.dexkit.query.enums.StringMatchType;
import org.luckypray.dexkit.query.matchers.ClassMatcher;
import org.luckypray.dexkit.query.matchers.InterfacesMatcher;
import org.luckypray.dexkit.result.ClassData;

import java.util.ArrayList;
import java.util.List;

/**
 * DexKit 封装。QQ 的类名随版本混淆，靠运行时扫 dex 找实现类，
 * 任何一步失败都降级成空列表，不让模块整个挂掉。
 */
public final class DexFinder {

    private static volatile DexKitBridge sBridge;
    private static volatile boolean sBroken;

    private DexFinder() {
    }

    public static synchronized DexKitBridge bridge() {
        if (sBridge == null && !sBroken) {
            try {
                long t0 = System.currentTimeMillis();
                DexKitBridge b = DexKitBridge.create(Neko.loader(), true);
                b.setThreadNum(Math.max(2, Runtime.getRuntime().availableProcessors()));
                sBridge = b;
                Neko.log("dexkit ready in " + (System.currentTimeMillis() - t0) + "ms, dex=" + b.getDexNum());
            } catch (Throwable t) {
                sBroken = true;
                Neko.log("dexkit init failed: " + t);
            }
        }
        return sBridge;
    }

    /** 找出实现了某个接口的类 */
    public static List<ClassData> implOf(String interfaceName) {
        List<ClassData> out = new ArrayList<>();
        DexKitBridge b = bridge();
        if (b == null) {
            return out;
        }
        try {
            ClassMatcher matcher = new ClassMatcher();
            matcher.interfaces(new InterfacesMatcher().add(new ClassMatcher(interfaceName)));
            for (ClassData cd : b.findClass(FindClass.create().matcher(matcher))) {
                out.add(cd);
            }
        } catch (Throwable t) {
            Neko.log("dexkit implOf(" + interfaceName + ") failed: " + t);
        }
        return out;
    }

    /** 找类名里带某个关键词的类（指定包前缀） */
    public static List<ClassData> byName(String packagePrefix, String keyword) {
        List<ClassData> out = new ArrayList<>();
        DexKitBridge b = bridge();
        if (b == null) {
            return out;
        }
        try {
            ClassMatcher matcher = new ClassMatcher();
            matcher.className(keyword, StringMatchType.Contains, false);
            FindClass q = FindClass.create().matcher(matcher);
            if (packagePrefix != null && packagePrefix.length() > 0) {
                q.searchPackages(packagePrefix);
            }
            for (ClassData cd : b.findClass(q)) {
                out.add(cd);
            }
        } catch (Throwable t) {
            Neko.log("dexkit byName(" + keyword + ") failed: " + t);
        }
        return out;
    }

    /** 找引用了某些字符串常量的类，QQ 里用来定位消息/撤回相关类 */
    public static List<ClassData> byStrings(String... strings) {
        List<ClassData> out = new ArrayList<>();
        DexKitBridge b = bridge();
        if (b == null || strings == null || strings.length == 0) {
            return out;
        }
        try {
            ClassMatcher matcher = new ClassMatcher();
            matcher.usingStrings(strings);
            for (ClassData cd : b.findClass(FindClass.create().matcher(matcher))) {
                out.add(cd);
            }
        } catch (Throwable t) {
            Neko.log("dexkit byStrings failed: " + t);
        }
        return out;
    }

    public static List<String> names(List<ClassData> list, int limit) {
        List<String> out = new ArrayList<>();
        if (list == null) {
            return out;
        }
        for (ClassData cd : list) {
            if (out.size() >= limit) {
                break;
            }
            out.add(cd.getName());
        }
        return out;
    }
}
