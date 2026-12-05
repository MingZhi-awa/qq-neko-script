package com.maoyu.qqneko.bean;

public class MemberInfo {

    public String uin = "";
    public String uid = "";
    public String uinName = "";
    public int uinLevel;
    public long joinGroupTime;
    public long lastActiveTime;
    /** OWNER / ADMIN / MEMBER */
    public String role = "MEMBER";
    public Object memberInfo;

    @Override
    public String toString() {
        return "MemberInfo{" + uin + ", " + uinName + ", " + role + "}";
    }
}
