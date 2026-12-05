package com.maoyu.qqneko.plugin;

import com.maoyu.qqneko.core.Neko;

import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;

/**
 * 每个脚本一份 data.json，脚本里直接用 storage.get / put。
 */
public final class Storage {

    private final File file;
    private final JSONObject data = new JSONObject();

    public Storage(File dir) {
        this.file = new File(dir, "data.json");
        load();
    }

    private synchronized void load() {
        if (!file.isFile()) {
            return;
        }
        try {
            JSONObject o = new JSONObject(read(file));
            for (java.util.Iterator<String> it = o.keys(); it.hasNext(); ) {
                String k = it.next();
                data.put(k, o.opt(k));
            }
        } catch (Throwable t) {
            Neko.log("storage load failed: " + t);
        }
    }

    public synchronized void save() {
        try {
            FileOutputStream fos = new FileOutputStream(file, false);
            try {
                fos.write(data.toString(2).getBytes(StandardCharsets.UTF_8));
            } finally {
                fos.close();
            }
        } catch (Throwable t) {
            Neko.log("storage save failed: " + t);
        }
    }

    public synchronized void put(String key, Object value) {
        try {
            data.put(key, value);
            save();
        } catch (Throwable t) {
            Neko.log("storage put failed: " + t);
        }
    }

    public synchronized String getString(String key, String def) {
        return data.optString(key, def);
    }

    public synchronized int getInt(String key, int def) {
        return data.optInt(key, def);
    }

    public synchronized boolean getBool(String key, boolean def) {
        return data.optBoolean(key, def);
    }

    public synchronized double getDouble(String key, double def) {
        return data.optDouble(key, def);
    }

    public synchronized boolean has(String key) {
        return data.has(key);
    }

    public synchronized void remove(String key) {
        data.remove(key);
        save();
    }

    public synchronized void clear() {
        for (java.util.Iterator<String> it = data.keys(); it.hasNext(); ) {
            data.remove(it.next());
        }
        save();
    }

    public synchronized String all() {
        return data.toString();
    }

    private static String read(File f) throws Exception {
        FileInputStream in = new FileInputStream(f);
        try {
            ByteArrayOutputStream bos = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) {
                bos.write(buf, 0, n);
            }
            return new String(bos.toByteArray(), StandardCharsets.UTF_8);
        } finally {
            in.close();
        }
    }
}
