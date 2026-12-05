package com.maoyu.qqneko.hook;

import com.maoyu.qqneko.bean.MsgData;
import com.maoyu.qqneko.core.Ref;

import java.util.Collection;
import java.util.List;

/**
 * 把 QQ 的 MsgRecord 反射转成脚本友好的 MsgData。
 * QQ 各版本字段名基本稳定在 kernel nativeinterface 那套，取不到就留空，不抛异常。
 */
public final class MsgMapper {

    private MsgMapper() {
    }

    public static MsgData of(Object record) {
        if (record == null) {
            return null;
        }
        MsgData d = new MsgData();
        d.data = record;
        try {
            d.msgId = asLong(Ref.get(record, "msgId"));
            d.msgType = (int) asLong(Ref.get(record, "msgType"));
            d.time = asLong(Ref.get(record, "msgTime"));
            d.peerUid = str(Ref.get(record, "peerUid"));
            d.userUid = str(Ref.get(record, "senderUid"));

            String peerUin = str(Ref.get(record, "peerUin"));
            d.peerUin = peerUin.length() > 0 ? peerUin : d.peerUid;
            String senderUin = str(Ref.get(record, "senderUin"));
            d.userUin = senderUin.length() > 0 ? senderUin : d.userUid;

            int chatType = (int) asLong(Ref.get(record, "chatType"));
            if (chatType == 1) {
                d.type = 1;
            } else if (chatType == 2) {
                d.type = 2;
            } else {
                d.type = 2;
            }

            Object elements = Ref.get(record, "elements");
            if (elements instanceof Collection) {
                Collection<?> list = (Collection<?>) elements;
                StringBuilder sb = new StringBuilder();
                for (Object el : list) {
                    if (el == null) {
                        continue;
                    }
                    String text = textOf(el);
                    if (text != null) {
                        sb.append(text);
                    }
                    if (d.path.isEmpty()) {
                        String path = mediaPath(el);
                        if (path != null) {
                            d.path = path;
                        }
                    }
                }
                d.msg = sb.toString();
            }
        } catch (Throwable t) {
            // 字段缺失是常态，不打扰脚本
        }
        return d;
    }

    private static String textOf(Object element) {
        Object textElement = Ref.get(element, "textElement");
        if (textElement != null) {
            String content = str(Ref.get(textElement, "content"));
            if (content.length() > 0) {
                return content;
            }
        }
        Object face = Ref.get(element, "faceElement");
        if (face != null) {
            Object faceIndex = Ref.get(face, "faceIndex");
            if (faceIndex != null) {
                return "[表情" + faceIndex + "]";
            }
        }
        return null;
    }

    private static String mediaPath(Object element) {
        for (String holder : new String[]{"picElement", "pttElement", "videoElement", "fileElement"}) {
            Object h = Ref.get(element, holder);
            if (h == null) {
                continue;
            }
            for (String field : new String[]{"sourcePath", "filePath", "fileUuid", "fileName"}) {
                String v = str(Ref.get(h, field));
                if (v.length() > 0) {
                    return v;
                }
            }
        }
        return null;
    }

    public static String str(Object o) {
        return o == null ? "" : String.valueOf(o);
    }

    public static long asLong(Object o) {
        if (o instanceof Number) {
            return ((Number) o).longValue();
        }
        if (o instanceof String) {
            try {
                return Long.parseLong((String) o);
            } catch (Throwable ignored) {
                return 0L;
            }
        }
        return 0L;
    }

    /** 从一个可能装着 MsgRecord 或列表的参数里挖出消息 */
    public static void collect(Object arg, List<MsgData> out) {
        if (arg == null) {
            return;
        }
        if (arg instanceof Collection) {
            for (Object o : (Collection<?>) arg) {
                collect(o, out);
            }
            return;
        }
        if (arg.getClass().isArray()) {
            Object[] arr = (Object[]) arg;
            for (Object o : arr) {
                collect(o, out);
            }
            return;
        }
        if (Ref.get(arg, "msgId") != null) {
            MsgData d = of(arg);
            if (d != null) {
                out.add(d);
            }
        }
    }
}
