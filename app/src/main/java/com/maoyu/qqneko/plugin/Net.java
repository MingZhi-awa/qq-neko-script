package com.maoyu.qqneko.plugin;

import com.maoyu.qqneko.core.Neko;

import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.Iterator;

/**
 * 脚本能直接发 HTTP，用来接自己的接口。
 * 失败返回 "!ERR 原因"，不抛异常，免得脚本里到处 try。
 */
public class Net {

    private static final int TIMEOUT = 15000;

    public String get(String url) {
        return request("GET", url, null, null, null);
    }

    public String get(String url, String headersJson) {
        return request("GET", url, null, parse(headersJson), null);
    }

    public String post(String url, String body) {
        return request("POST", url, body, null, "application/json; charset=utf-8");
    }

    public String post(String url, String body, String headersJson) {
        return request("POST", url, body, parse(headersJson), "application/json; charset=utf-8");
    }

    private JSONObject parse(String json) {
        if (json == null || json.trim().isEmpty()) {
            return null;
        }
        try {
            return new JSONObject(json);
        } catch (Throwable t) {
            return null;
        }
    }

    private String request(String method, String url, String body, JSONObject headers, String contentType) {
        HttpURLConnection conn = null;
        try {
            conn = (HttpURLConnection) new URL(url).openConnection();
            conn.setRequestMethod(method);
            conn.setConnectTimeout(TIMEOUT);
            conn.setReadTimeout(TIMEOUT);
            conn.setInstanceFollowRedirects(true);
            if (contentType != null) {
                conn.setRequestProperty("Content-Type", contentType);
            }
            conn.setRequestProperty("User-Agent", "NekoScript/" + Neko.VERSION);
            if (headers != null) {
                for (Iterator<String> it = headers.keys(); it.hasNext(); ) {
                    String k = it.next();
                    conn.setRequestProperty(k, headers.optString(k));
                }
            }
            if (body != null) {
                conn.setDoOutput(true);
                byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
                conn.setFixedLengthStreamingMode(bytes.length);
                OutputStream out = conn.getOutputStream();
                try {
                    out.write(bytes);
                } finally {
                    out.close();
                }
            }
            int code = conn.getResponseCode();
            InputStream in = code >= 400 ? conn.getErrorStream() : conn.getInputStream();
            String text = in == null ? "" : readAll(in);
            return code >= 400 ? "!ERR " + code + " " + text : text;
        } catch (Throwable t) {
            return "!ERR " + t;
        } finally {
            if (conn != null) {
                conn.disconnect();
            }
        }
    }

    private static String readAll(InputStream in) throws Exception {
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
