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

/**
 * 模型调用层，与 UI 分离。
 * 支持 OpenAI 兼容接口（OpenAI / DeepSeek / Gemini 等），
 * Base URL、API Key、模型名由设置页传入，本类不保存任何密钥。
 */
public class ApiClient {

    public static String normalizeBase(String base) {
        String b = base == null ? "" : base.trim();
        while (b.endsWith("/")) b = b.substring(0, b.length() - 1);
        return b;
    }

    /** 测试连接：GET {base}/models，返回 HTTP 状态码。 */
    public static int testConnection(String base, String key) throws Exception {
        String url = normalizeBase(base);
        if (url.endsWith("/chat/completions"))
            url = url.substring(0, url.length() - "/chat/completions".length());
        HttpURLConnection conn = (HttpURLConnection) new URL(url + "/models").openConnection();
        conn.setConnectTimeout(15000);
        conn.setReadTimeout(15000);
        conn.setRequestProperty("Authorization", "Bearer " + key);
        int code = conn.getResponseCode();
        conn.disconnect();
        return code;
    }

    /** 拉取模型列表：GET {base}/models，解析 data[].id（兼容 models[].id/name）。 */
    public static java.util.List<String> listModels(String base, String key) throws Exception {
        String url = normalizeBase(base);
        if (url.endsWith("/chat/completions"))
            url = url.substring(0, url.length() - "/chat/completions".length());
        HttpURLConnection conn = (HttpURLConnection) new URL(url + "/models").openConnection();
        conn.setConnectTimeout(15000);
        conn.setReadTimeout(15000);
        conn.setRequestProperty("Authorization", "Bearer " + key);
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
        conn.disconnect();
        if (code < 200 || code >= 300)
            throw new Exception("HTTP " + code + " " + sb.toString().trim());
        JSONObject root = new JSONObject(sb.toString());
        JSONArray arr = root.optJSONArray("data");
        if (arr == null) arr = root.optJSONArray("models");
        java.util.List<String> ids = new java.util.ArrayList<>();
        if (arr != null) {
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.optJSONObject(i);
                if (o == null) continue;
                String id = o.optString("id", o.optString("name", "")).trim();
                if (id.startsWith("models/")) id = id.substring("models/".length());
                if (!id.isEmpty() && !ids.contains(id)) ids.add(id);
            }
        }
        java.util.Collections.sort(ids);
        return ids;
    }

    /** 发送一轮对话，返回模型回复文本。history 为 [{role, content}] 数组。 */
    public static String chat(String base, String key, String model,
                              String systemPrompt, JSONArray history) throws Exception {
        String b = normalizeBase(base);
        String url = b.endsWith("/chat/completions") ? b : b + "/chat/completions";
        if (model == null || model.trim().isEmpty()) model = "gpt-4o-mini";

        JSONArray messages = new JSONArray();
        messages.put(new JSONObject().put("role", "system").put("content", systemPrompt));
        int start = Math.max(0, history.length() - 20);
        for (int i = start; i < history.length(); i++) {
            JSONObject o = history.optJSONObject(i);
            if (o == null) continue;
            messages.put(new JSONObject()
                    .put("role", o.optString("role", "user"))
                    .put("content", o.optString("content", "")));
        }
        JSONObject body = new JSONObject();
        body.put("model", model.trim());
        body.put("messages", messages);
        body.put("temperature", 0.8);

        HttpURLConnection conn = (HttpURLConnection) new URL(url).openConnection();
        conn.setConnectTimeout(20000);
        conn.setReadTimeout(60000);
        conn.setRequestMethod("POST");
        conn.setDoOutput(true);
        conn.setRequestProperty("Content-Type", "application/json; charset=utf-8");
        conn.setRequestProperty("Authorization", "Bearer " + key);
        try (OutputStream os = conn.getOutputStream()) {
            os.write(body.toString().getBytes(StandardCharsets.UTF_8));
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
        conn.disconnect();
        if (code < 200 || code >= 300)
            throw new Exception("HTTP " + code + " " + sb.toString());
        JSONObject resp = new JSONObject(sb.toString());
        JSONArray choices = resp.optJSONArray("choices");
        if (choices == null || choices.length() == 0)
            throw new Exception("接口没返回内容");
        String content = choices.optJSONObject(0).optJSONObject("message")
                .optString("content", "").trim();
        if (content.isEmpty()) throw new Exception("接口返回了空内容");
        return content;
    }

    /** OpenAI 兼容画图：POST {base}/images/generations，返回 base64。 */
    public static String generateImage(String base, String key, String prompt) throws Exception {
        String b = normalizeBase(base);
        if (b.endsWith("/chat/completions"))
            b = b.substring(0, b.length() - "/chat/completions".length());
        JSONObject body = new JSONObject();
        body.put("model", "gpt-image-1");
        body.put("prompt", prompt);
        body.put("size", "1024x1024");
        HttpURLConnection conn = (HttpURLConnection) new URL(b + "/images/generations").openConnection();
        conn.setConnectTimeout(20000);
        conn.setReadTimeout(180000);
        conn.setRequestMethod("POST");
        conn.setDoOutput(true);
        conn.setRequestProperty("Content-Type", "application/json; charset=utf-8");
        conn.setRequestProperty("Authorization", "Bearer " + key);
        try (OutputStream os = conn.getOutputStream()) {
            os.write(body.toString().getBytes(StandardCharsets.UTF_8));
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
        conn.disconnect();
        if (code < 200 || code >= 300)
            throw new Exception("HTTP " + code + " " + sb.toString());
        JSONArray data = new JSONObject(sb.toString()).optJSONArray("data");
        if (data == null || data.length() == 0) throw new Exception("没画出来");
        String b64 = data.optJSONObject(0).optString("b64_json", "");
        if (b64.isEmpty()) throw new Exception("接口没返回图片数据");
        return b64;
    }
}
