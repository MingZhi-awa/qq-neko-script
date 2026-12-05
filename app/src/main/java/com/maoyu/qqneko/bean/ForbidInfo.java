package com.maoyu.qqneko.bean;

public class ForbidInfo {

    public String user = "";
    public String userName = "";
    /** 剩余秒数 */
    public long time;
    public long endTime;

    @Override
    public String toString() {
        return "ForbidInfo{" + user + ", " + time + "s}";
    }
}
