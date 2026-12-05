package com.maoyu.qqneko.plugin;

import com.maoyu.qqneko.core.Neko;

import org.json.JSONObject;
import org.mozilla.javascript.Context;
import org.mozilla.javascript.Function;
import org.mozilla.javascript.Scriptable;
import org.mozilla.javascript.ScriptableObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.nio.charset.StandardCharsets;

/**
 * 一个脚本 = 一个目录。main.js 是入口，plugin.json 是元信息，
 * 数据落在同目录的 data.json。每个脚本有独立的 Rhino 作用域。
 */
public final class ScriptHost {

    private static final String PRELUDE =
            "var log = function(m){ __api.log(m); };\n"
                    + "var toast = function(m){ __api.toast(m); };\n"
                    + "var send = function(peer, text, type){ return __api.sendMsg(peer, String(text), type ? type : 2); };\n"
                    + "var sleep = function(ms){ __api.sleep(ms); };\n";

    private final File dir;
    private final String id;
    private String name;
    private Scriptable scope;
    private boolean disposed;

    public ScriptHost(File dir) {
        this.dir = dir;
        this.id = dir.getName().trim();
        this.name = this.id;
    }

    public String id() {
        return id;
    }

    public File dir() {
        return dir;
    }

    public String name() {
        return name;
    }

    public File dataFile() {
        return new File(dir, "data.json");
    }

    public void init() throws Exception {
        File source = entryFile();
        if (source == null) {
            throw new IllegalStateException("main.js not found in " + dir.getAbsolutePath());
        }
        readMeta();

        Context cx = Context.enter();
        try {
            cx.setOptimizationLevel(-1);
            cx.setLanguageVersion(Context.VERSION_ES6);
            scope = cx.initStandardObjects();

            API api = new API(this);
            put(cx, scope, "__api", api);
            put(cx, scope, "api", api);
            put(cx, scope, "storage", new Storage(dir));
            put(cx, scope, "http", new Net());
            put(cx, scope, "timer", new TimerX(this));
            put(cx, scope, "root", new RootApi());
            put(cx, scope, "pluginId", id);
            put(cx, scope, "pluginName", name);
            put(cx, scope, "pluginPath", dir.getAbsolutePath());
            put(cx, scope, "nekoVersion", Neko.VERSION);
            put(cx, scope, "myUin", HostCalls.myUin());

            cx.evaluateString(scope, PRELUDE, "prelude", 1, null);
            cx.evaluateString(scope, read(source), source.getName(), 1, null);
        } finally {
            Context.exit();
        }

        invoke("onLoad");
    }

    private File entryFile() {
        for (String n : new String[]{"main.js", "index.js", "plugin.js"}) {
            File f = new File(dir, n);
            if (f.isFile()) {
                return f;
            }
        }
        return null;
    }

    private void readMeta() {
        File meta = new File(dir, "plugin.json");
        if (!meta.isFile()) {
            return;
        }
        try {
            JSONObject o = new JSONObject(read(meta));
            name = o.optString("name", id);
        } catch (Throwable t) {
            Neko.log("[" + id + "] plugin.json parse failed: " + t);
        }
    }

    private static void put(Context cx, Scriptable scope, String key, Object value) {
        ScriptableObject.putProperty(scope, key, Context.javaToJS(value, scope));
    }

    /** 调用脚本里的方法，不存在就静默跳过 */
    public Object invoke(String fn, Object... args) {
        if (disposed || scope == null || fn == null) {
            return null;
        }
        synchronized (this) {
            Context cx = Context.enter();
            try {
                cx.setOptimizationLevel(-1);
                cx.setLanguageVersion(Context.VERSION_ES6);
                Object candidate = scope.get(fn, scope);
                if (!(candidate instanceof Function)) {
                    return null;
                }
                Object[] actual = args == null ? new Object[0] : args;
                return ((Function) candidate).call(cx, scope, scope, actual);
            } catch (Throwable t) {
                Neko.log("[" + id + "] " + fn + " 出错: " + Context.toString(t));
                return null;
            } finally {
                Context.exit();
            }
        }
    }

    public void dispose() {
        invoke("onUnload");
        disposed = true;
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
