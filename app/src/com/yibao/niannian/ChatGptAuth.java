package com.yibao.niannian;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.util.Base64;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.math.BigInteger;
import java.net.HttpURLConnection;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.security.KeyFactory;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.security.Signature;
import java.security.spec.RSAPublicKeySpec;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Sign in with ChatGPT（官方 open-source / personal local flow）。
 * OAuth 2.0 Authorization Code + PKCE，loopback 回调，动态注册 client，
 * 无 client secret。令牌只存本机 SharedPreferences，不导出、不上传。
 */
public class ChatGptAuth {
    private static final String AUTH = "https://auth.openai.com/api/accounts/authorize";
    private static final String TOKEN = "https://auth.openai.com/api/accounts/oauth/token";
    private static final String JWKS = "https://auth.openai.com/.well-known/jwks.json";
    private static final String ISSUER = "https://auth.openai.com";
    private static final String RESOURCE = "https://api.openai.com/v1";
    private static final String SCOPE =
            "openid profile email offline_access resource.invoke chatgpt.tokens.use.direct";

    public interface Callback {
        void onResult(boolean ok, String message);
    }

    private final Context ctx;
    private final SharedPreferences prefs;

    public ChatGptAuth(Context ctx, SharedPreferences prefs) {
        UsageTracker.init(ctx);
        this.ctx = ctx;
        this.prefs = prefs;
    }

    public boolean connected() {
        return prefs.getString("siwc_access_token", "").length() > 0
                && prefs.getString("siwc_scopes", "").contains("chatgpt.tokens.use.direct");
    }

    public String email() { return prefs.getString("siwc_email", ""); }
    public String model() { return prefs.getString("siwc_model", ""); }

    public void disconnect() {
        prefs.edit()
                .remove("siwc_access_token").remove("siwc_refresh_token")
                .remove("siwc_id_token").remove("siwc_scopes")
                .remove("siwc_email").remove("siwc_subject")
                .remove("siwc_expires_at").apply();
    }

    private String hostId() {
        String id = prefs.getString("siwc_host_id", "");
        if (id.isEmpty()) {
            id = "urn:uuid:" + UUID.randomUUID().toString();
            prefs.edit().putString("siwc_host_id", id).apply();
        }
        return id;
    }

    private static String randomB64(int bytes) {
        byte[] b = new byte[bytes];
        new SecureRandom().nextBytes(b);
        return Base64.encodeToString(b, Base64.URL_SAFE | Base64.NO_WRAP | Base64.NO_PADDING);
    }

    /** 打开系统浏览器登录；loopback 监听回调，完成后在后台线程换令牌。 */
    public void signIn(final Callback cb) {
        new Thread(() -> {
            ServerSocket server = null;
            try {
                server = new ServerSocket(0, 1, java.net.InetAddress.getByName("127.0.0.1"));
                int port = server.getLocalPort();
                String redirect = "http://127.0.0.1:" + port + "/auth/callback";
                String state = randomB64(24);
                String nonce = randomB64(24);
                String verifier = randomB64(48);
                String challenge = Base64.encodeToString(
                        MessageDigest.getInstance("SHA-256")
                                .digest(verifier.getBytes(StandardCharsets.US_ASCII)),
                        Base64.URL_SAFE | Base64.NO_WRAP | Base64.NO_PADDING);
                String savedClient = prefs.getString("siwc_client_id", "");
                StringBuilder url = new StringBuilder(AUTH).append("?");
                url.append("client_id=").append(enc(savedClient.isEmpty()
                        ? "dynamic_agent_client" : savedClient));
                if (savedClient.isEmpty())
                    url.append("&agent_name_hint=").append(enc("念念"));
                url.append("&ext_agent_host_id=").append(enc(hostId()));
                String idHint = prefs.getString("siwc_id_token", "");
                if (!savedClient.isEmpty() && !idHint.isEmpty())
                    url.append("&id_token_hint=").append(enc(idHint));
                url.append("&response_type=code");
                url.append("&redirect_uri=").append(enc(redirect));
                url.append("&scope=").append(enc(SCOPE));
                url.append("&resource=").append(enc(RESOURCE));
                url.append("&state=").append(enc(state));
                url.append("&nonce=").append(enc(nonce));
                url.append("&code_challenge_method=S256");
                url.append("&code_challenge=").append(enc(challenge));

                Intent intent = new Intent(Intent.ACTION_VIEW, Uri.parse(url.toString()));
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                ctx.startActivity(intent);

                server.setSoTimeout(10 * 60 * 1000);
                Socket socket = server.accept();
                BufferedReader br = new BufferedReader(new InputStreamReader(
                        socket.getInputStream(), StandardCharsets.UTF_8));
                String requestLine = br.readLine();
                String html = "<html><body style='font-family:sans-serif;text-align:center;"
                        + "padding-top:80px'><h2>登录完成</h2><p>回到念念 App 就好啦</p></body></html>";
                OutputStream os = socket.getOutputStream();
                os.write(("HTTP/1.1 200 OK\r\nContent-Type: text/html; charset=utf-8\r\n"
                        + "Content-Length: " + html.getBytes(StandardCharsets.UTF_8).length
                        + "\r\nConnection: close\r\n\r\n" + html)
                        .getBytes(StandardCharsets.UTF_8));
                os.flush();
                socket.close();

                if (requestLine == null) throw new Exception("没收到回调");
                String[] parts = requestLine.split(" ");
                Uri cbUri = Uri.parse("http://127.0.0.1" + parts[1]);
                if (!state.equals(cbUri.getQueryParameter("state")))
                    throw new Exception("state 不匹配，已取消");
                String error = cbUri.getQueryParameter("error");
                if (error != null) throw new Exception("授权被拒绝：" + error);
                String code = cbUri.getQueryParameter("code");
                String clientId = cbUri.getQueryParameter("client_id");
                if (clientId == null || clientId.isEmpty()) clientId = savedClient;
                if (code == null || clientId.isEmpty())
                    throw new Exception("回调里缺 code 或 client_id");
                // 先保存签发的 client_id，换令牌失败也能复用
                prefs.edit().putString("siwc_client_id", clientId).apply();

                String form = "grant_type=authorization_code"
                        + "&client_id=" + enc(clientId)
                        + "&code=" + enc(code)
                        + "&code_verifier=" + enc(verifier)
                        + "&redirect_uri=" + enc(redirect)
                        + "&resource=" + enc(RESOURCE);
                JSONObject tok = postForm(TOKEN, form);
                saveTokens(tok, clientId, nonce);
                cb.onResult(true, "ChatGPT 已连接");
            } catch (Exception e) {
                cb.onResult(false, e.getMessage() == null ? "登录失败" : e.getMessage());
            } finally {
                try { if (server != null) server.close(); } catch (Exception ignored) {}
            }
        }).start();
    }

    private void saveTokens(JSONObject tok, String clientId, String nonce) throws Exception {
        String idToken = tok.optString("id_token", "");
        if (idToken.isEmpty()) throw new Exception("没返回 id_token");
        JSONObject claims = verifyIdToken(idToken, clientId, nonce);
        String scopes = tok.optString("scope", "");
        if (!scopes.contains("chatgpt.tokens.use.direct"))
            throw new Exception("没有授予 ChatGPT 套餐使用权限");
        long expires = System.currentTimeMillis() / 1000 + tok.optLong("expires_in", 3600);
        prefs.edit()
                .putString("siwc_access_token", tok.optString("access_token", ""))
                .putString("siwc_refresh_token", tok.optString("refresh_token", ""))
                .putString("siwc_id_token", idToken)
                .putString("siwc_scopes", scopes)
                .putString("siwc_email", claims.optString("email", ""))
                .putString("siwc_subject", claims.optString("sub", ""))
                .putLong("siwc_expires_at", expires)
                .apply();
    }

    /** 校验 ID token：JWKS 签名、iss、aud、exp、nonce。 */
    private JSONObject verifyIdToken(String jwt, String clientId, String nonce) throws Exception {
        String[] seg = jwt.split("\\.");
        if (seg.length != 3) throw new Exception("id_token 格式不对");
        JSONObject header = new JSONObject(new String(
                Base64.decode(seg[0], Base64.URL_SAFE), StandardCharsets.UTF_8));
        JSONObject claims = new JSONObject(new String(
                Base64.decode(seg[1], Base64.URL_SAFE), StandardCharsets.UTF_8));
        if (!ISSUER.equals(claims.optString("iss"))) throw new Exception("iss 不匹配");
        String aud = claims.optString("aud", "");
        if (!clientId.equals(aud)) {
            JSONArray audArr = claims.optJSONArray("aud");
            boolean ok = false;
            if (audArr != null) for (int i = 0; i < audArr.length(); i++)
                if (clientId.equals(audArr.optString(i))) ok = true;
            if (!ok) throw new Exception("aud 不匹配");
        }
        if (claims.optLong("exp", 0) < System.currentTimeMillis() / 1000)
            throw new Exception("id_token 已过期");
        if (nonce != null && !nonce.equals(claims.optString("nonce", "")))
            throw new Exception("nonce 不匹配");
        if (!"RS256".equals(header.optString("alg"))) throw new Exception("alg 不支持");
        String kid = header.optString("kid", "");
        JSONObject jwks = new JSONObject(httpGet(JWKS, null));
        JSONArray keys = jwks.getJSONArray("keys");
        for (int i = 0; i < keys.length(); i++) {
            JSONObject k = keys.getJSONObject(i);
            if (!kid.equals(k.optString("kid"))) continue;
            BigInteger n = new BigInteger(1, Base64.decode(k.getString("n"), Base64.URL_SAFE));
            BigInteger e = new BigInteger(1, Base64.decode(k.getString("e"), Base64.URL_SAFE));
            java.security.PublicKey pub = KeyFactory.getInstance("RSA")
                    .generatePublic(new RSAPublicKeySpec(n, e));
            Signature sig = Signature.getInstance("SHA256withRSA");
            sig.initVerify(pub);
            sig.update((seg[0] + "." + seg[1]).getBytes(StandardCharsets.US_ASCII));
            if (!sig.verify(Base64.decode(seg[2], Base64.URL_SAFE)))
                throw new Exception("id_token 签名校验失败");
            return claims;
        }
        throw new Exception("JWKS 里找不到签名密钥");
    }

    private String accessToken() throws Exception {
        long exp = prefs.getLong("siwc_expires_at", 0);
        if (System.currentTimeMillis() / 1000 < exp - 60)
            return prefs.getString("siwc_access_token", "");
        String refresh = prefs.getString("siwc_refresh_token", "");
        if (refresh.isEmpty()) throw new Exception("ChatGPT 登录已过期，请重新登录");
        String form = "grant_type=refresh_token"
                + "&client_id=" + enc(prefs.getString("siwc_client_id", ""))
                + "&refresh_token=" + enc(refresh)
                + "&resource=" + enc(RESOURCE);
        JSONObject tok = postForm(TOKEN, form);
        String scopes = tok.optString("scope", prefs.getString("siwc_scopes", ""));
        long expires = System.currentTimeMillis() / 1000 + tok.optLong("expires_in", 3600);
        SharedPreferences.Editor ed = prefs.edit()
                .putString("siwc_access_token", tok.optString("access_token", ""))
                .putString("siwc_scopes", scopes)
                .putLong("siwc_expires_at", expires);
        if (!tok.optString("refresh_token", "").isEmpty())
            ed.putString("siwc_refresh_token", tok.optString("refresh_token", ""));
        if (!tok.optString("id_token", "").isEmpty())
            ed.putString("siwc_id_token", tok.optString("id_token", ""));
        ed.apply();
        return tok.optString("access_token", "");
    }

    /** 账号可用模型 slug 列表（visibility=list）。 */
    public List<String[]> listModels() throws Exception {
        JSONObject resp = new JSONObject(httpGet(RESOURCE + "/models", accessToken()));
        List<String[]> out = new ArrayList<>();
        JSONArray models = resp.optJSONArray("models");
        if (models != null) {
            for (int i = 0; i < models.length(); i++) {
                JSONObject m = models.optJSONObject(i);
                if (m == null) continue;
                if (!"list".equals(m.optString("visibility", "list"))) continue;
                out.add(new String[]{m.optString("slug", ""),
                        m.optString("display_name", m.optString("slug", ""))});
            }
        }
        return out;
    }

    /** Responses API 流式请求，store=false，收集 delta，须收到 response.completed。 */
    public String chat(String model, String instructions, JSONArray history) throws Exception {
        if (model == null || model.trim().isEmpty()) {
            List<String[]> models = listModels();
            if (models.isEmpty()) throw new Exception("账号没有可用模型");
            model = models.get(0)[0];
            prefs.edit().putString("siwc_model", model).apply();
        }
        JSONArray input = new JSONArray();
        int start = Math.max(0, history.length() - 60);
        for (int i = start; i < history.length(); i++) {
            JSONObject o = history.optJSONObject(i);
            if (o == null) continue;
            Object content = o.opt("content");
            if (content instanceof JSONArray) {
                JSONArray parts = new JSONArray();
                JSONArray arr = (JSONArray) content;
                for (int j = 0; j < arr.length(); j++) {
                    JSONObject part = arr.optJSONObject(j);
                    if (part == null) continue;
                    if ("image_url".equals(part.optString("type"))) {
                        JSONObject iu = part.optJSONObject("image_url");
                        parts.put(new JSONObject().put("type", "input_image")
                                .put("image_url", iu == null ? "" : iu.optString("url", "")));
                    } else {
                        parts.put(new JSONObject().put("type", "input_text")
                                .put("text", part.optString("text", "")));
                    }
                }
                input.put(new JSONObject()
                        .put("role", o.optString("role", "user"))
                        .put("content", parts));
            } else {
                input.put(new JSONObject()
                        .put("role", o.optString("role", "user"))
                        .put("content", o.optString("content", "")));
            }
        }
        JSONObject body = new JSONObject();
        body.put("model", model.trim());
        body.put("instructions", instructions);
        body.put("input", input);
        body.put("store", false);
        body.put("stream", true);

        HttpURLConnection conn = (HttpURLConnection) new URL(RESOURCE + "/responses").openConnection();
        conn.setConnectTimeout(20000);
        conn.setReadTimeout(120000);
        conn.setRequestMethod("POST");
        conn.setDoOutput(true);
        conn.setRequestProperty("Content-Type", "application/json; charset=utf-8");
        conn.setRequestProperty("Authorization", "Bearer " + accessToken());
        try (OutputStream os = conn.getOutputStream()) {
            os.write(body.toString().getBytes(StandardCharsets.UTF_8));
        }
        int code = conn.getResponseCode();
        java.util.Map<String, String> rlHeaders = UsageTracker.headersOf(conn);
        InputStream is = code >= 200 && code < 300 ? conn.getInputStream() : conn.getErrorStream();
        StringBuilder text = new StringBuilder();
        boolean completed = false;
        String failure = null;
        StringBuilder rawErr = new StringBuilder();
        long[] usageTokens = new long[2];
        if (is != null) {
            try (BufferedReader br = new BufferedReader(
                    new InputStreamReader(is, StandardCharsets.UTF_8))) {
                String line;
                while ((line = br.readLine()) != null) {
                    if (!line.startsWith("data:")) {
                        if (rawErr.length() < 2000) rawErr.append(line);
                        continue;
                    }
                    String data = line.substring(5).trim();
                    if (data.isEmpty() || "[DONE]".equals(data)) continue;
                    JSONObject ev;
                    try { ev = new JSONObject(data); } catch (Exception e) { continue; }
                    String type = ev.optString("type", "");
                    if ("response.output_text.delta".equals(type))
                        text.append(ev.optString("delta", ""));
                    else if ("response.completed".equals(type)) {
                        completed = true;
                        JSONObject respObj = ev.optJSONObject("response");
                        JSONObject u = respObj == null ? null : respObj.optJSONObject("usage");
                        if (u != null) {
                            usageTokens[0] = u.optLong("input_tokens", 0);
                            usageTokens[1] = u.optLong("output_tokens", 0);
                        }
                    }
                    else if ("response.failed".equals(type) || "error".equals(type)) {
                        JSONObject err = ev.optJSONObject("response") != null
                                ? ev.optJSONObject("response").optJSONObject("error")
                                : ev.optJSONObject("error");
                        failure = err != null ? err.optString("code", "response_failed")
                                : "response_failed";
                    }
                }
            }
        }
        conn.disconnect();
        if (code < 200 || code >= 300) {
            UsageTracker.record("chatgpt", model, false, 0, 0, 0,
                    "HTTP " + code, rlHeaders);
            String raw = rawErr.toString();
            if (raw.contains("usage_limit") || raw.contains("insufficient_quota"))
                throw new Exception("ChatGPT 套餐额度用完了，等重置或换 API Key");
            if (code == 429 || raw.contains("rate_limit"))
                throw new Exception("HTTP 429 额度或限流，等一会再试");
            throw new Exception("HTTP " + code);
        }
        if (failure != null) {
            UsageTracker.record("chatgpt", model, false, 0, 0, 0, failure, rlHeaders);
            if (failure.contains("usage_limit") || failure.contains("insufficient_quota")
                    || failure.contains("rate_limit"))
                throw new Exception("ChatGPT 套餐额度用完了，等重置或换 API Key");
            throw new Exception("请求失败：" + failure);
        }
        if (!completed) {
            UsageTracker.record("chatgpt", model, false, 0, 0, 0, "回复中断", rlHeaders);
            throw new Exception("回复中断了，再试一次");
        }
        String out = text.toString().trim();
        if (out.isEmpty()) throw new Exception("接口返回了空内容");
        UsageTracker.record("chatgpt", model, true,
                usageTokens[0], usageTokens[1], 0, null, rlHeaders);
        return out;
    }

    /** 用 ChatGPT 套餐额度画图（Responses API image_generation 工具），返回 base64。 */
    public String generateImage(String prompt) throws Exception {
        JSONObject body = new JSONObject();
        body.put("model", model().isEmpty() ? "gpt-5" : model());
        body.put("input", new JSONArray().put(new JSONObject()
                .put("role", "user").put("content", prompt)));
        body.put("tools", new JSONArray().put(new JSONObject().put("type", "image_generation")));
        body.put("tool_choice", new JSONObject().put("type", "image_generation"));
        body.put("store", false);
        body.put("stream", true);
        HttpURLConnection conn = (HttpURLConnection) new URL(RESOURCE + "/responses").openConnection();
        conn.setConnectTimeout(20000);
        conn.setReadTimeout(180000);
        conn.setRequestMethod("POST");
        conn.setDoOutput(true);
        conn.setRequestProperty("Content-Type", "application/json; charset=utf-8");
        conn.setRequestProperty("Authorization", "Bearer " + accessToken());
        try (OutputStream os = conn.getOutputStream()) {
            os.write(body.toString().getBytes(StandardCharsets.UTF_8));
        }
        int code = conn.getResponseCode();
        InputStream is = code >= 200 && code < 300 ? conn.getInputStream() : conn.getErrorStream();
        String result = null;
        StringBuilder err = new StringBuilder();
        if (is != null) {
            try (BufferedReader br = new BufferedReader(
                    new InputStreamReader(is, StandardCharsets.UTF_8))) {
                String line;
                while ((line = br.readLine()) != null) {
                    if (!line.startsWith("data:")) { err.append(line); continue; }
                    String data = line.substring(5).trim();
                    if (data.isEmpty() || "[DONE]".equals(data)) continue;
                    try {
                        JSONObject ev = new JSONObject(data);
                        JSONObject item = ev.optJSONObject("item");
                        if (item != null && "image_generation_call".equals(item.optString("type"))
                                && !item.optString("result", "").isEmpty())
                            result = item.optString("result");
                        JSONObject resp = ev.optJSONObject("response");
                        if (resp != null) {
                            JSONArray out = resp.optJSONArray("output");
                            if (out != null) for (int i = 0; i < out.length(); i++) {
                                JSONObject o = out.optJSONObject(i);
                                if (o != null && "image_generation_call".equals(o.optString("type"))
                                        && !o.optString("result", "").isEmpty())
                                    result = o.optString("result");
                            }
                        }
                    } catch (Exception ignored) {}
                }
            }
        }
        conn.disconnect();
        if (code < 200 || code >= 300) throw new Exception("HTTP " + code + " " + err);
        if (result == null) throw new Exception("没画出来，再试一次");
        return result;
    }

    private static String enc(String s) throws Exception {
        return URLEncoder.encode(s, "UTF-8");
    }

    private JSONObject postForm(String url, String form) throws Exception {
        HttpURLConnection conn = (HttpURLConnection) new URL(url).openConnection();
        conn.setConnectTimeout(20000);
        conn.setReadTimeout(30000);
        conn.setRequestMethod("POST");
        conn.setDoOutput(true);
        conn.setRequestProperty("Content-Type", "application/x-www-form-urlencoded");
        try (OutputStream os = conn.getOutputStream()) {
            os.write(form.getBytes(StandardCharsets.UTF_8));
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
        return new JSONObject(sb.toString());
    }

    private String httpGet(String url, String bearer) throws Exception {
        HttpURLConnection conn = (HttpURLConnection) new URL(url).openConnection();
        conn.setConnectTimeout(20000);
        conn.setReadTimeout(30000);
        if (bearer != null) conn.setRequestProperty("Authorization", "Bearer " + bearer);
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
        return sb.toString();
    }
}
