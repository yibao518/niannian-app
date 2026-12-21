package com.yibao.niannian;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.UUID;

/**
 * Muse 中继客户端：把消息放进后端队列，等 Muse 本人定时取走回复。
 * 后端地址与设备令牌由设置页填入，只存在手机本地，本类不保存任何密钥。
 * 接口与 niannian-relay/server.py、worker.js 一致。
 */
public class RelayClient {

    public static String normalize(String base) {
        String b = base == null ? "" : base.trim();
        while (b.endsWith("/")) b = b.substring(0, b.length() - 1);
        return b;
    }

    private static String request(String method, String url, String token, JSONObject body)
            throws Exception {
        HttpURLConnection conn = (HttpURLConnection) new URL(url).openConnection();
        conn.setConnectTimeout(15000);
        conn.setReadTimeout(20000);
        conn.setRequestMethod(method);
        conn.setRequestProperty("Authorization", "Bearer " + token);
        if (body != null) {
            conn.setDoOutput(true);
            conn.setRequestProperty("Content-Type", "application/json; charset=utf-8");
            try (OutputStream os = conn.getOutputStream()) {
                os.write(body.toString().getBytes(StandardCharsets.UTF_8));
            }
        }
        int code = conn.getResponseCode();
        InputStream is = code >= 200 && code < 300 ? conn.getInputStream() : conn.getErrorStream();
        StringBuilder sb = new StringBuilder();
        if (is != null) {
            try (BufferedReader br = new BufferedReader(
                    new InputStreamReader(is, StandardCharsets.UTF_8))) {
                String line;
                while ((line = br.readLine()) != null) sb.append(line);
            }
        }
        if (code < 200 || code >= 300)
            throw new Exception("HTTP " + code + " " + sb);
        return sb.toString();
    }

    /** 发一条消息进队列，返回后端消息 id。 */
    public static long send(String base, String token, String text) throws Exception {
        JSONObject body = new JSONObject();
        body.put("text", text);
        body.put("client_id", UUID.randomUUID().toString());
        JSONObject r = new JSONObject(request("POST", normalize(base) + "/v1/messages", token, body));
        return r.optLong("id", -1);
    }

    /** 拉取 cursor 之后的新回复，返回 {replies:[...], cursor:n}。 */
    public static JSONObject fetchReplies(String base, String token, long cursor) throws Exception {
        String s = request("GET", normalize(base) + "/v1/replies?after=" + cursor, token, null);
        return new JSONObject(s);
    }

    /** 测试后端是否连通且令牌有效。 */
    public static boolean ping(String base, String token) {
        try {
            fetchReplies(base, token, Long.MAX_VALUE - 1);
            return true;
        } catch (Exception e) {
            return false;
        }
    }
}
