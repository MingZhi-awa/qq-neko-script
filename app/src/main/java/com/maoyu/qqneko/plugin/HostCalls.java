package com.maoyu.qqneko.plugin;

import com.maoyu.qqneko.core.Neko;
import com.maoyu.qqneko.core.Ref;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;

/**
 * 和 QQ 内部打交道的唯一出口。
 * 目前只把"有把握的那部分"真正接上：服务定位、发文本、撤回。
 * 其余接口先留成空实现并只警告一次，等真机探针报告回来再逐个标定。
 */
public final class HostCalls {

    public static final String KERNEL_SERVICE = "com.tencent.qqnt.kernel.api.IKernelService";
    public static final String QROUTE = "com.tencent.mobileqq.qroute.QRoute";
    public static final String MSG_ELEMENT = "com.tencent.qqnt.kernel.nativeinterface.MsgElement";
    public static final String TEXT_ELEMENT = "com.tencent.qqnt.kernel.nativeinterface.TextElement";

    private static final Set<String> WARNED = new HashSet<>();

    private static volatile Object sKernel;
    private static volatile Object sMsgService;

    private HostCalls() {
    }

    public static void warn(String what) {
        synchronized (WARNED) {
            if (WARNED.add(what)) {
                Neko.log("未标定接口: " + what + "（等探针报告）");
            }
        }
    }

    public static Object kernelService() {
        Object cached = sKernel;
        if (cached != null) {
            return cached;
        }
        try {
            Class<?> iface = Ref.must(KERNEL_SERVICE);
            Object inst = Ref.callStatic(QROUTE, "api", iface);
            if (inst != null) {
                sKernel = inst;
            }
            return inst;
        } catch (Throwable t) {
            Neko.log("定位 IKernelService 失败: " + t);
            return null;
        }
    }

    public static Object msgService() {
        Object cached = sMsgService;
        if (cached != null) {
            return cached;
        }
        try {
            Object kernel = kernelService();
            if (kernel == null) {
                return null;
            }
            Object svc = Ref.call(kernel, "getMsgService");
            if (svc != null) {
                sMsgService = svc;
            }
            return svc;
        } catch (Throwable t) {
            Neko.log("取 IMsgService 失败: " + t);
            return null;
        }
    }

    public static String myUin() {
        for (String holder : new String[]{
                "com.tencent.mobileqq.app.QQAppInterface",
                "com.tencent.common.app.BaseApplicationImpl",
        }) {
            try {
                Object v = Ref.getStatic(holder, "sAccount");
                if (v != null) {
                    return String.valueOf(v);
                }
            } catch (Throwable ignored) {
            }
        }
        return "";
    }

    /** 发纯文本。QQ 的 MsgRecord / MsgElement 构造在各版本略有差异，失败就当没发出去。 */
    public static boolean sendText(String peer, String text, int chatType) {
        Object svc = msgService();
        if (svc == null) {
            Neko.log("sendText: IMsgService 不可用");
            return false;
        }
        try {
            Object element = textElement(text);
            if (element == null) {
                return false;
            }
            ArrayList<Object> elements = new ArrayList<>();
            elements.add(element);
            long msgId = ThreadLocalRandom.current().nextLong(1L, Long.MAX_VALUE / 2);
            Ref.call(svc, "sendMsg", msgId, peer, chatType, elements, new HashMap<String, Object>());
            return true;
        } catch (Throwable t) {
            Neko.log("sendText 失败: " + t);
            return false;
        }
    }

    private static Object textElement(String text) {
        try {
            Class<?> elementClass = Ref.must(MSG_ELEMENT);
            Object element = elementClass.getDeclaredConstructor().newInstance();
            Class<?> textClass = Ref.find(TEXT_ELEMENT);
            if (textClass == null) {
                Neko.log("TextElement 类不存在");
                return null;
            }
            Object textElement;
            try {
                textElement = textClass.getDeclaredConstructor(String.class).newInstance(text);
            } catch (Throwable t) {
                textElement = textClass.getDeclaredConstructor().newInstance();
                Ref.set(textElement, "content", text);
            }
            if (!Ref.set(element, "textElement", textElement)) {
                Neko.log("MsgElement.textElement 赋值失败");
                return null;
            }
            return element;
        } catch (Throwable t) {
            Neko.log("构造文本元素失败: " + t);
            return null;
        }
    }

    public static boolean recall(int chatType, String peer, long msgId) {
        Object svc = msgService();
        if (svc == null) {
            return false;
        }
        try {
            Ref.call(svc, "recallMsg", chatType, peer, msgId);
            return true;
        } catch (Throwable t) {
            Neko.log("recall 失败: " + t);
            return false;
        }
    }

    public static String cookie(String kind, String domain) {
        warn("cookie:" + kind);
        return "";
    }

    public static List<Object> emptyList() {
        return new ArrayList<>();
    }
}
