package com.maoyu.qqneko.plugin;

import com.maoyu.qqneko.core.Neko;
import com.maoyu.qqneko.core.Root;

import java.io.File;
import java.nio.charset.StandardCharsets;

/**
 * 脚本里叫 root 的对象：root.exec("命令") 就能用 root 身份干活。
 * 每次调用都是一次 su fork，别在消息回调里高频用。
 */
public class RootApi {

    public boolean available() {
        return Root.available();
    }

    public String exec(String cmd) {
        return Root.exec(cmd, 20);
    }

    public String exec(String cmd, int timeoutSec) {
        return Root.exec(cmd, Math.min(Math.max(timeoutSec, 1), 120));
    }

    public String read(String path) {
        String out = Root.read(new File(path));
        return out;
    }

    public boolean write(String path, String content) {
        return Root.write(new File(path), String.valueOf(content), false);
    }

    public boolean append(String path, String content) {
        return Root.write(new File(path), String.valueOf(content), true);
    }

    public boolean mkdirs(String path) {
        return Root.mkdirs(new File(path));
    }

    public boolean exists(String path) {
        return new File(path).exists() || !Root.exec("ls -d " + Root.quote(path) + " 2>/dev/null", 10).isEmpty();
    }

    public String ls(String path) {
        return Root.exec("ls -l " + Root.quote(path), 15);
    }

    public boolean rm(String path) {
        String out = Root.exec("rm -rf " + Root.quote(path), 15);
        return !out.startsWith("!ERR") && !out.startsWith("!TIMEOUT");
    }

    public boolean copy(String from, String to) {
        String out = Root.exec("cp -af " + Root.quote(from) + " " + Root.quote(to), 30);
        return !out.startsWith("!ERR") && !out.startsWith("!TIMEOUT");
    }

    /** 直接按 UTF-8 写本地文件（不走 su），写不动再走 root */
    public boolean save(String path, String content) {
        File f = new File(path);
        try {
            File parent = f.getParentFile();
            if (parent != null && !parent.exists()) {
                parent.mkdirs();
            }
            java.io.FileOutputStream fos = new java.io.FileOutputStream(f, false);
            try {
                fos.write(String.valueOf(content).getBytes(StandardCharsets.UTF_8));
            } finally {
                fos.close();
            }
            return true;
        } catch (Throwable t) {
            Neko.log("save 直写失败，改走 root: " + t);
            return Root.write(f, String.valueOf(content), false);
        }
    }
}
