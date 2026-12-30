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
        if (b.endsWith("/chat/completions"))
            b = b.substring(0, b.length() - "/chat/completions".length());
        // Gemini OpenAI 兼容地址必须带 /openai：只填 .../v1beta 时
        // GET /models 能通，但聊天会打到原生接口报 404 模型找不到。
        if (b.contains("generativelanguage.googleapis.com")) {
            if (b.endsWith("/v1beta") || b.endsWith("/v1")) b = b + "/openai";
            else if (b.endsWith("/v1beta/models"))
                b = b.substring(0, b.length() - "/models".length()) + "/openai";
        }
        return b;
    }

    public static String normalizeModel(String model) {
        String m = model == null ? "" : model.trim();
        if (m.startsWith("models/")) m = m.substring("models/".length());
        return m;
    }

    /** 把接口错误翻成人话，绝不把原始 JSON 甩给怡宝。 */
    static String friendlyError(int code, String body, String model) {
        if (code == 404)
            return "模型「" + model + "」找不到（HTTP 404），可能这个模型已下线或名字不对，"
                    + "去「我 → API 设置」点「选模型」换一个能用的再试";
        if (code == 401 || code == 403)
            return "Key 不对或没权限（HTTP " + code + "），检查一下 API Key";
        if (code == 429)
            return "额度可能用完了或请求太频繁（HTTP 429），等一会或检查余额";
        String msg = "";
        try {
            JSONObject root = new JSONObject(body == null ? "" : body);
            Object err = root.opt("error");
            if (err instanceof JSONObject) msg = ((JSONObject) err).optString("message", "");
            else if (err != null) msg = String.valueOf(err);
            if (msg.isEmpty()) msg = root.optString("message", "");
        } catch (Exception ignored) {}
        msg = msg.replaceAll("[{}\\[\\]\\\\\"]", " ").replaceAll("\\s+", " ").trim();
        if (msg.length() > 80) msg = msg.substring(0, 80) + "…";
        return "接口回了 HTTP " + code + (msg.isEmpty() ? "" : "：" + msg);
    }

    /** 测试连接：用当前所选模型发最小聊天请求，通了才算通。返回模型回复。 */
    public static String testConnection(String base, String key, String model) throws Exception {
        JSONArray hist = new JSONArray();
        hist.put(new JSONObject().put("role", "user").put("content", "只回复两个字：通啦"));
        return chat(base, key, model, "你正在做连接测试，只回复：通啦", hist);
    }

    /** 拉取模型列表：GET {base}/models，解析 data[].id（兼容 models[].id/name）。 */
    public static java.util.List<String> listModels(String base, String key) throws Exception {
        String url = normalizeBase(base);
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
            throw new Exception(friendlyError(code, sb.toString(), ""));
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

    /** 最近一次成功聊天实际用的模型（兜底换模型时与所选不同），供测试页显示/回填。 */
    public static volatile String lastUsedModel = "";
    // 自定义中转站模型不存在的映射缓存：base|所选模型 -> 实际可用模型，避免每轮先撞一次错
    private static final java.util.Map<String, String> FALLBACK_CACHE =
            new java.util.concurrent.ConcurrentHashMap<>();

    /** 断开某个中转站时清掉它的模型映射缓存（host 传域名片段即可）。 */
    public static void clearFallbackCache(String hostPart) {
        String h = hostPart == null ? "" : hostPart.toLowerCase();
        for (String k : new java.util.ArrayList<>(FALLBACK_CACHE.keySet()))
            if (h.isEmpty() || k.toLowerCase().contains(h)) FALLBACK_CACHE.remove(k);
        lastUsedModel = "";
    }

    /**
     * 发送一轮对话；模型不存在时自动从模型列表挑可用模型兜底重试一次。
     * 注意中转站（如 wochar）对不存在的模型回的是 HTTP 429 不是 404，
     * 所以 404/400/429 都查 /models：所选模型不在列表里才换，在列表里说明
     * 是真额度/限流，原样抛出不乱换。
     */
    public static String chat(String base, String key, String model,
                              String systemPrompt, JSONArray history) throws Exception {
        String m = normalizeModel(model);
        if (m.isEmpty()) m = normalizeBase(base).contains("generativelanguage")
                ? "gemini-2.5-flash" : "gpt-4o-mini";
        String cacheKey = normalizeBase(base) + "|" + m;
        String cached = FALLBACK_CACHE.get(cacheKey);
        if (cached != null && !cached.equals(m)) {
            try {
                return chatOnce(base, key, cached, systemPrompt, history);
            } catch (Exception e) {
                FALLBACK_CACHE.remove(cacheKey);
                throw e;
            }
        }
        try {
            return chatOnce(base, key, m, systemPrompt, history);
        } catch (Exception e) {
            String em = e.getMessage() == null ? "" : e.getMessage();
            if (!em.contains("HTTP 404") && !em.contains("HTTP 400")
                    && !em.contains("HTTP 429")) throw e;
            java.util.List<String> ids;
            try {
                ids = listModels(base, key);
            } catch (Exception ignored) {
                throw e;
            }
            if (ids.isEmpty() || ids.contains(m)) throw e;
            String alt = pickFallbackModel(ids, m);
            if (alt == null || alt.equals(m)) throw e;
            String reply = chatOnce(base, key, alt, systemPrompt, history);
            FALLBACK_CACHE.put(cacheKey, alt);
            return reply;
        }
    }

    private static String pickFallbackModel(java.util.List<String> ids, String failed) {
        String f = failed.toLowerCase();
        // 先按所选模型的家族挑：选 DeepSeek 就在中转站里找 deepseek 开头的，
        // 如 wochar 的 deepseek-v4.1-flash-1214；选 GPT 找 gpt，Gemini 找 gemini。
        String family = f.contains("deepseek") ? "deepseek"
                : f.contains("gemini") ? "gemini"
                : f.contains("gpt") || f.contains("o4") ? "gpt" : "";
        if (!family.isEmpty()) {
            String first = null;
            for (String id : ids) {
                String low = id.toLowerCase();
                if (id.equals(failed) || !low.contains(family)) continue;
                if (low.contains("embedding") || low.contains("image")
                        || low.contains("tts") || low.contains("audio")) continue;
                if (low.contains("flash") || low.contains("chat")
                        || low.contains("mini") || low.contains("sol")) return id;
                if (first == null) first = id;
            }
            if (first != null) return first;
        }
        String[] prefer = {"gemini-2.5-flash", "gemini-2.5-flash-lite",
                "gemini-2.0-flash", "gemini-2.5-pro", "gpt-4o-mini", "deepseek-chat"};
        for (String p : prefer) if (ids.contains(p) && !p.equals(failed)) return p;
        for (String id : ids) {
            String low = id.toLowerCase();
            if (id.equals(failed)) continue;
            if (low.contains("embedding") || low.contains("image")
                    || low.contains("tts") || low.contains("audio")
                    || low.contains("veo") || low.contains("imagen")) continue;
            if (low.contains("flash") || low.contains("chat") || low.contains("mini"))
                return id;
        }
        // 列表里只剩聊天模型（如 wochar 只有两个）时，任选一个能聊的
        for (String id : ids) if (!id.equals(failed)) return id;
        return null;
    }

    private static String chatOnce(String base, String key, String model,
                              String systemPrompt, JSONArray history) throws Exception {
        String b = normalizeBase(base);
        String url = b + "/chat/completions";
        model = normalizeModel(model);

        JSONArray messages = new JSONArray();
        messages.put(new JSONObject().put("role", "system").put("content", systemPrompt));
        // 上下文封顶：最近 30 条 + 文本总长预算，避免每次把超长历史全塞进去
        // （输入 token 爆炸、超时、撞限流）。图片 content 是 JSONArray，
        // 必须原样传——以前 optString 把它转成含 base64 的 JSON 文本塞进
        // prompt，一张图就是几万 token。
        int start = Math.max(0, history.length() - 30);
        java.util.List<JSONObject> picked = new java.util.ArrayList<>();
        int charBudget = 12000;
        for (int i = history.length() - 1; i >= start; i--) {
            JSONObject o = history.optJSONObject(i);
            if (o == null) continue;
            Object content = o.opt("content");
            int len = content instanceof String ? ((String) content).length() : 200;
            if (!picked.isEmpty() && len > charBudget) continue;
            charBudget -= len;
            JSONObject msg = new JSONObject()
                    .put("role", o.optString("role", "user"));
            if (content instanceof JSONArray || content instanceof JSONObject)
                msg.put("content", content);
            else
                msg.put("content", o.optString("content", ""));
            picked.add(0, msg);
        }
        for (JSONObject msg : picked) messages.put(msg);
        JSONObject body = new JSONObject();
        body.put("model", model);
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
        java.util.Map<String, String> rlHeaders = UsageTracker.headersOf(conn);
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
        String channel = UsageTracker.channelForBase(b);
        if (code < 200 || code >= 300) {
            UsageTracker.record(channel, model, false, 0, 0, 0,
                    friendlyError(code, sb.toString(), model), rlHeaders);
            throw new Exception(friendlyError(code, sb.toString(), model));
        }
        JSONObject resp = new JSONObject(sb.toString());
        JSONObject usage = resp.optJSONObject("usage");
        UsageTracker.record(channel, model, true,
                usage == null ? 0 : usage.optLong("prompt_tokens",
                        usage.optLong("input_tokens", 0)),
                usage == null ? 0 : usage.optLong("completion_tokens",
                        usage.optLong("output_tokens", 0)),
                0, null, rlHeaders);
        JSONArray choices = resp.optJSONArray("choices");
        if (choices == null || choices.length() == 0)
            throw new Exception("接口没返回内容");
        String content = choices.optJSONObject(0).optJSONObject("message")
                .optString("content", "").trim();
        if (content.isEmpty()) throw new Exception("接口返回了空内容");
        lastUsedModel = model;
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
        java.util.Map<String, String> rlHeaders = UsageTracker.headersOf(conn);
        conn.disconnect();
        if (code < 200 || code >= 300) {
            UsageTracker.record(UsageTracker.channelForBase(b), "gpt-image-1",
                    false, 0, 0, 0, friendlyError(code, sb.toString(), "gpt-image-1"), rlHeaders);
            throw new Exception(friendlyError(code, sb.toString(), "gpt-image-1"));
        }
        UsageTracker.record(UsageTracker.channelForBase(b), "gpt-image-1",
                true, 0, 0, prompt == null ? 0 : prompt.length(), null, rlHeaders);
        JSONArray data = new JSONObject(sb.toString()).optJSONArray("data");
        if (data == null || data.length() == 0) throw new Exception("没画出来");
        String b64 = data.optJSONObject(0).optString("b64_json", "");
        if (b64.isEmpty()) throw new Exception("接口没返回图片数据");
        return b64;
    }
}
