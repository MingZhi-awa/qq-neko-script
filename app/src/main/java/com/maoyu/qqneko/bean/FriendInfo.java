package com.maoyu.qqneko.bean;

public class FriendInfo {

    public String uin = "";
    public String uid = "";
    public String name = "";
    public String remark = "";

    @Override
    public String toString() {
        return "FriendInfo{" + uin + ", " + name + "}";
    }
}
