package com.maoyu.qqneko.plugin;

import com.maoyu.qqneko.bean.ForbidInfo;
import com.maoyu.qqneko.bean.FriendInfo;
import com.maoyu.qqneko.bean.GroupInfo;
import com.maoyu.qqneko.bean.MemberInfo;
import com.maoyu.qqneko.bean.MsgData;
import com.maoyu.qqneko.core.Neko;

import java.util.ArrayList;
import java.util.List;

/**
 * 脚本里叫 api 的那一坨。命名尽量跟 QFun 对齐，方便旧脚本搬过来。
 */
public class API {

    private final ScriptHost host;

    public API(ScriptHost host) {
        this.host = host;
    }

    // ---------- 基础 ----------

    public void log(Object message) {
        Neko.log(host.id(), String.valueOf(message));
    }

    public void toast(Object message) {
        Neko.toast(message);
    }

    public void sleep(long ms) {
        if (ms <= 0) {
            return;
        }
        try {
            Thread.sleep(Math.min(ms, 60000L));
        } catch (InterruptedException ignored) {
        }
    }

    public String version() {
        return Neko.VERSION;
    }

    public String uin() {
        return HostCalls.myUin();
    }

    // ---------- 消息 ----------

    public boolean sendMsg(String peer, String text, int chatType) {
        return HostCalls.sendText(peer, String.valueOf(text), chatType);
    }

    public boolean sendText(String peer, String text) {
        return HostCalls.sendText(peer, String.valueOf(text), 2);
    }

    public boolean sendPic(String peer, String path, int chatType) {
        HostCalls.warn("sendPic");
        return false;
    }

    public boolean sendPtt(String peer, String path, int chatType) {
        HostCalls.warn("sendPtt");
        return false;
    }

    public boolean sendFile(String peer, String path, int chatType) {
        HostCalls.warn("sendFile");
        return false;
    }

    public boolean sendVideo(String peer, String path, int chatType) {
        HostCalls.warn("sendVideo");
        return false;
    }

    public boolean sendCard(String peer, String json, int chatType) {
        HostCalls.warn("sendCard");
        return false;
    }

    public boolean recallMsg(int chatType, String peer, long msgId) {
        return HostCalls.recall(chatType, peer, msgId);
    }

    public List<MsgData> getHistory(String peer, int count) {
        HostCalls.warn("getHistory");
        return new ArrayList<>();
    }

    // ---------- 群 ----------

    public List<GroupInfo> getGroupList() {
        HostCalls.warn("getGroupList");
        return new ArrayList<>();
    }

    public GroupInfo getGroupInfo(String group) {
        HostCalls.warn("getGroupInfo");
        return null;
    }

    public List<MemberInfo> getGroupMemberList(String group) {
        HostCalls.warn("getGroupMemberList");
        return new ArrayList<>();
    }

    public MemberInfo getMemberInfo(String group, String uin) {
        HostCalls.warn("getMemberInfo");
        return null;
    }

    public List<ForbidInfo> getProhibitList(String group) {
        HostCalls.warn("getProhibitList");
        return new ArrayList<>();
    }

    public boolean shutUp(String group, String uin, long seconds) {
        HostCalls.warn("shutUp");
        return false;
    }

    public boolean shutUpAll(String group, boolean enable) {
        HostCalls.warn("shutUpAll");
        return false;
    }

    public boolean kickGroup(String group, String uin, boolean block) {
        HostCalls.warn("kickGroup");
        return false;
    }

    public boolean setGroupAdmin(String group, String uin, boolean admin) {
        HostCalls.warn("setGroupAdmin");
        return false;
    }

    public boolean setGroupMemberTitle(String group, String uin, String title) {
        HostCalls.warn("setGroupMemberTitle");
        return false;
    }

    public boolean changeMemberName(String group, String uin, String name) {
        HostCalls.warn("changeMemberName");
        return false;
    }

    public boolean clockIn(String group) {
        HostCalls.warn("clockIn");
        return false;
    }

    // ---------- 好友 ----------

    public List<FriendInfo> getAllFriend() {
        HostCalls.warn("getAllFriend");
        return new ArrayList<>();
    }

    public boolean isFriend(String uin) {
        HostCalls.warn("isFriend");
        return false;
    }

    public boolean sendZan(String uin, int count) {
        HostCalls.warn("sendZan");
        return false;
    }

    public String getUidFromUin(String uin) {
        HostCalls.warn("getUidFromUin");
        return "";
    }

    public String getUinFromUid(String uid) {
        HostCalls.warn("getUinFromUid");
        return "";
    }

    // ---------- Cookie / 工具 ----------

    public String getSkey() {
        return HostCalls.cookie("skey", "");
    }

    public String getPskey(String domain) {
        return HostCalls.cookie("pskey", domain);
    }

    public String getGtk(String domain) {
        return HostCalls.cookie("gtk", domain);
    }

    public String getGroupRKey() {
        return HostCalls.cookie("rkey", "group");
    }

    public long getBkn(String key) {
        long hash = 5381L;
        for (int i = 0; i < key.length(); i++) {
            hash += (hash << 5) + key.charAt(i);
        }
        return hash & 0x7fffffffL;
    }

    public void reloadScripts() {
        Neko.post(new Runnable() {
            @Override
            public void run() {
                PluginManager.reload();
            }
        });
    }

    public String probe() {
        try {
            com.maoyu.qqneko.hook.Probe.run();
            return Neko.probeDir().getAbsolutePath();
        } catch (Throwable t) {
            return "!ERR " + t;
        }
    }
}
