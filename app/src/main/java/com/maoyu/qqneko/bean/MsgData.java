package com.maoyu.qqneko.bean;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** 脚本层看到的消息对象，字段风格跟 QFun 的 MsgData 对齐 */
public class MsgData {

    /** 1 好友 2 群聊 100 陌生人 */
    public int type = 2;
    public int msgType;
    public String peerUin = "";
    public String peerUid = "";
    public String userUin = "";
    public String userUid = "";
    public long time;
    public long msgId;
    public String msg = "";
    public String path = "";
    public boolean recall;
    public List<String> atList = new ArrayList<>();
    public Map<String, String> atMap = new HashMap<>();
    /** 原始 MsgRecord，高级脚本可以自己反射 */
    public Object data;

    public String text() {
        return msg;
    }

    @Override
    public String toString() {
        return "MsgData{peer=" + peerUin + ", user=" + userUin + ", msgId=" + msgId + ", msg=" + msg + "}";
    }
}
