package com.yibao.niannian;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONObject;

import java.net.HttpURLConnection;
import java.net.URL;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * 每渠道用量本地统计 + 能查的余额接口。
 * 官方不给查余额的渠道（ChatGPT Plus / OpenAI / Gemini / 百炼）只记本地：
 * 调用次数、token（接口返回 usage 才有）、今日量、最近错误、429 冷却、限流剩余头。
 * DeepSeek 有官方余额接口；中转站（one-api/new-api 类）试 dashboard/billing。
 * 不存任何 Key，只存统计数字。
 */
final class UsageTracker {
    private UsageTracker() {}

    private static SharedPreferences prefs;

    static synchronized void init(Context ctx) {
        if (prefs == null && ctx != null)
            prefs = ctx.getApplicationContext()
                    .getSharedPreferences("niannian", Context.MODE_PRIVATE);
    }

    // ---------- 渠道识别 ----------
    static String hostOf(String base) {
        try {
            String h = new URL(base == null ? "" : base.trim()).getHost();
            return h == null ? "" : h.toLowerCase(Locale.US);
        } catch (Exception e) { return ""; }
    }

    /** 按地址归渠道：官方三家固定 id，自填中转站按域名单独成渠道。 */
    static String channelForBase(String base) {
        String h = hostOf(base);
        if (h.contains("api.deepseek.com")) return "deepseek";
        if (h.contains("generativelanguage.googleapis.com")) return "gemini";
        if (h.equals("api.openai.com")) return "openai";
        if (h.contains("dashscope.aliyuncs.com")) return "bailian";
        return h.isEmpty() ? "custom" : "relay:" + h;
    }

    static String labelFor(String id) {
        if (id == null) return "未知渠道";
        switch (id) {
            case "chatgpt": return "ChatGPT Plus";
            case "openai": return "OpenAI API";
            case "gemini": return "Gemini API";
            case "deepseek": return "DeepSeek API";
            case "bailian": return "百炼语音（Qwen B 版）";
            case "edge-voice": return "在线语音（免费）";
            case "local": return "本地小猫";
            default:
                return id.startsWith("relay:") ? "中转站 " + id.substring(6) : id;
        }
    }

    // ---------- 记录 ----------
    static Map<String, String> headersOf(HttpURLConnection conn) {
        Map<String, String> m = new java.util.HashMap<>();
        if (conn == null) return m;
        String[] names = {"x-ratelimit-limit-requests", "x-ratelimit-remaining-requests",
                "x-ratelimit-limit-tokens", "x-ratelimit-remaining-tokens",
                "x-ratelimit-reset-requests", "x-ratelimit-reset-tokens", "retry-after"};
        for (String n : names) {
            String v = conn.getHeaderField(n);
            if (v != null) m.put(n, v);
        }
        return m;
    }

    static void record(String channel, String model, boolean ok,
                       long promptTokens, long completionTokens, long chars,
                       String error, Map<String, String> headers) {
        if (prefs == null || channel == null) return;
        synchronized (UsageTracker.class) {
            try {
                JSONObject o = snapshot(channel);
                long now = System.currentTimeMillis();
                String today = new SimpleDateFormat("yyyy-MM-dd", Locale.US)
                        .format(new Date(now));
                if (!today.equals(o.optString("day"))) {
                    o.put("day", today);
                    o.put("dayCalls", 0); o.put("dayOk", 0);
                    o.put("dayPrompt", 0); o.put("dayCompletion", 0); o.put("dayChars", 0);
                }
                o.put("calls", o.optLong("calls") + 1);
                o.put("dayCalls", o.optLong("dayCalls") + 1);
                if (ok) {
                    o.put("ok", o.optLong("ok") + 1);
                    o.put("dayOk", o.optLong("dayOk") + 1);
                    o.put("exhausted", false);
                    o.put("cooldownUntil", 0);
                    o.put("lastOkAt", now);
                } else {
                    o.put("fail", o.optLong("fail") + 1);
                    o.put("lastErrorAt", now);
                    String err = sanitize(error);
                    if (!err.isEmpty()) o.put("lastError", err);
                    String probe = err.toLowerCase(Locale.US);
                    boolean quota = probe.contains("usage_limit") || probe.contains("quota")
                            || probe.contains("insufficient") || probe.contains("额度")
                            || probe.contains("用量") || probe.contains("余额")
                            || probe.contains("402");
                    if (quota) o.put("exhausted", true);
                    long retrySec = parseLong(headers == null ? null
                            : headers.get("retry-after"), 0);
                    if (probe.contains("429") || probe.contains("rate limit")
                            || probe.contains("rate_limit"))
                        o.put("cooldownUntil", now + (retrySec > 0 ? retrySec : 60) * 1000);
                }
                if (promptTokens > 0) {
                    o.put("prompt", o.optLong("prompt") + promptTokens);
                    o.put("dayPrompt", o.optLong("dayPrompt") + promptTokens);
                }
                if (completionTokens > 0) {
                    o.put("completion", o.optLong("completion") + completionTokens);
                    o.put("dayCompletion", o.optLong("dayCompletion") + completionTokens);
                }
                if (chars > 0) {
                    o.put("chars", o.optLong("chars") + chars);
                    o.put("dayChars", o.optLong("dayChars") + chars);
                }
                if (model != null && !model.trim().isEmpty())
                    o.put("model", model.trim());
                o.put("lastAt", now);
                if (headers != null && !headers.isEmpty()) {
                    JSONObject h = new JSONObject();
                    for (Map.Entry<String, String> e : headers.entrySet())
                        h.put(e.getKey(), e.getValue());
                    o.put("rl", h);
                    o.put("rlAt", now);
                }
                SharedPreferences.Editor ed = prefs.edit()
                        .putString("usage_" + channel, o.toString());
                String ids = prefs.getString("usage_ids", "");
                if (!("," + ids + ",").contains("," + channel + ","))
                    ed.putString("usage_ids", ids.isEmpty() ? channel : ids + "," + channel);
                ed.apply();
            } catch (Exception ignored) {}
        }
    }

    private static String sanitize(String s) {
        if (s == null) return "";
        String out = s.replaceAll("sk-[A-Za-z0-9_\\-]{8,}", "sk-***")
                .replaceAll("Bearer\\s+\\S+", "Bearer ***").trim();
        return out.length() > 140 ? out.substring(0, 140) : out;
    }

    private static long parseLong(String s, long def) {
        try { return Long.parseLong(s.trim()); } catch (Exception e) { return def; }
    }

    static JSONObject snapshot(String channel) {
        if (prefs == null) return new JSONObject();
        try {
            String s = prefs.getString("usage_" + channel, "");
            return s.isEmpty() ? new JSONObject() : new JSONObject(s);
        } catch (Exception e) { return new JSONObject(); }
    }

    static List<String> recordedIds() {
        List<String> out = new ArrayList<>();
        if (prefs == null) return out;
        for (String id : prefs.getString("usage_ids", "").split(","))
            if (!id.trim().isEmpty()) out.add(id.trim());
        return out;
    }

    /** 只清一个渠道的用量记录（如断开中转站），其他渠道不动。 */
    static void clearChannel(String channel) {
        if (prefs == null || channel == null) return;
        synchronized (UsageTracker.class) {
            SharedPreferences.Editor ed = prefs.edit().remove("usage_" + channel);
            java.util.List<String> keep = new ArrayList<>();
            for (String id : recordedIds()) if (!id.equals(channel)) keep.add(id);
            if (keep.isEmpty()) ed.remove("usage_ids");
            else ed.putString("usage_ids", String.join(",", keep));
            ed.commit();
        }
    }

    static void clearAll() {
        if (prefs == null) return;
        SharedPreferences.Editor ed = prefs.edit();
        for (String id : recordedIds()) ed.remove("usage_" + id);
        ed.remove("usage_ids").apply();
    }

    // ---------- 能查的余额接口（后台线程调用） ----------
    /** 返回给人看的一行余额；查不到返回 null。key 只用于本次请求，不保存。 */
    static String queryBalance(String channel, String base, String key) {
        if (key == null || key.trim().isEmpty()) return null;
        try {
            if ("deepseek".equals(channel)) {
                JSONObject r = getJson("https://api.deepseek.com/user/balance", key);
                if (r == null) return null;
                org.json.JSONArray arr = r.optJSONArray("balance_infos");
                if (arr == null || arr.length() == 0) return null;
                StringBuilder sb = new StringBuilder();
                for (int i = 0; i < arr.length(); i++) {
                    JSONObject b = arr.optJSONObject(i);
                    if (b == null) continue;
                    if (sb.length() > 0) sb.append(" · ");
                    sb.append("CNY".equals(b.optString("currency")) ? "¥" : "$")
                            .append(b.optString("total_balance", "?"));
                    String granted = b.optString("granted_balance", "");
                    if (!granted.isEmpty() && !"0.00".equals(granted))
                        sb.append("（含赠送 ").append(granted).append("）");
                }
                if (!r.optBoolean("is_available", true)) sb.append(" · 余额不足");
                return sb.toString();
            }
            if (channel != null && channel.startsWith("relay:")) {
                // one-api / new-api 类中转站的 OpenAI 兼容计费接口
                String b = ApiClient.normalizeBase(base);
                if (b.endsWith("/chat/completions"))
                    b = b.substring(0, b.length() - "/chat/completions".length());
                JSONObject sub = getJson(b + "/dashboard/billing/subscription", key);
                if (sub == null) return null;
                double limit = sub.optDouble("hard_limit_usd", -1);
                if (limit < 0) limit = sub.optDouble("system_hard_limit_usd", -1);
                if (limit < 0) return null;
                String end = new SimpleDateFormat("yyyy-MM-dd", Locale.US)
                        .format(new Date(System.currentTimeMillis() + 86400000L));
                JSONObject use = getJson(b + "/dashboard/billing/usage"
                        + "?start_date=2020-01-01&end_date=" + end, key);
                double used = use == null ? -1 : use.optDouble("total_usage", -1) / 100.0;
                if (used < 0) return "额度 $" + fmt(limit) + "（已用查不到）";
                return "剩 $" + fmt(Math.max(0, limit - used))
                        + "（已用 $" + fmt(used) + " / 共 $" + fmt(limit) + "）";
            }
        } catch (Exception ignored) {}
        return null;
    }

    /** OpenAI 官方没有余额接口，只有响应头里的限流剩余；GET /models 不耗推理额度。 */
    static String queryRateLimit(String base, String key) {
        if (key == null || key.trim().isEmpty()) return null;
        try {
            String b = ApiClient.normalizeBase(base);
            if (b.endsWith("/chat/completions"))
                b = b.substring(0, b.length() - "/chat/completions".length());
            HttpURLConnection conn = (HttpURLConnection)
                    new URL(b + "/models").openConnection();
            conn.setConnectTimeout(12000); conn.setReadTimeout(12000);
            conn.setRequestProperty("Authorization", "Bearer " + key.trim());
            int code = conn.getResponseCode();
            Map<String, String> h = headersOf(conn);
            conn.disconnect();
            if (code < 200 || code >= 300 || h.isEmpty()) return null;
            String rr = h.get("x-ratelimit-remaining-requests");
            String lr = h.get("x-ratelimit-limit-requests");
            String rt = h.get("x-ratelimit-remaining-tokens");
            String lt = h.get("x-ratelimit-limit-tokens");
            StringBuilder sb = new StringBuilder("本分钟限流还剩");
            if (rr != null) sb.append(" 请求 ").append(rr)
                    .append(lr != null ? "/" + lr : "");
            if (rt != null) sb.append(" · token ").append(rt)
                    .append(lt != null ? "/" + lt : "");
            return sb.length() > 7 ? sb.toString() : null;
        } catch (Exception e) { return null; }
    }

    private static String fmt(double v) {
        return String.format(Locale.US, "%.2f", v);
    }

    private static JSONObject getJson(String url, String key) {
        try {
            HttpURLConnection conn = (HttpURLConnection) new URL(url).openConnection();
            conn.setConnectTimeout(12000); conn.setReadTimeout(20000);
            conn.setRequestProperty("Authorization", "Bearer " + key.trim());
            conn.setRequestProperty("Accept", "application/json");
            int code = conn.getResponseCode();
            java.io.InputStream is = code >= 200 && code < 300
                    ? conn.getInputStream() : conn.getErrorStream();
            StringBuilder sb = new StringBuilder();
            if (is != null) {
                try (java.io.BufferedReader br = new java.io.BufferedReader(
                        new java.io.InputStreamReader(is,
                                java.nio.charset.StandardCharsets.UTF_8))) {
                    String line;
                    while ((line = br.readLine()) != null) sb.append(line);
                }
            }
            conn.disconnect();
            if (code < 200 || code >= 300) return null;
            return new JSONObject(sb.toString());
        } catch (Exception e) { return null; }
    }
}
