package com.yibao.niannian;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.Socket;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.TimeZone;
import java.util.UUID;

import javax.net.ssl.SSLSocket;
import javax.net.ssl.SSLSocketFactory;

/**
 * 在线语音合成兜底：手机系统 TTS 没中文数据/引擎不可用时用。
 * 主方案 Edge 在线音色（云希/云扬等公开合成音色，不克隆真人/角色声音），
 * 失败再退百度翻译语音（只有女声，但国内直连稳）。
 * 纯 Java 无安卓依赖，方便桌面单测协议和令牌算法。
 */
final class OnlineVoice {
    private OnlineVoice() {}

    /** 在线音色：{id, 显示名}。都实测能合成中文。 */
    static final String[][] VOICES = {
            {"zh-CN-YunxiNeural", "云希 · 男声，清爽阳光"},
            {"zh-CN-YunjianNeural", "云健 · 男声，低沉稳重"},
            {"zh-CN-YunyangNeural", "云扬 · 男声，沉稳播音"},
            {"zh-CN-YunxiaNeural", "云夏 · 男声，少年感"},
            {"zh-CN-XiaoxiaoNeural", "晓晓 · 女声，温柔"},
            {"zh-CN-XiaoyiNeural", "晓伊 · 女声，活泼"},
            {"zh-CN-XiaoxuanNeural", "晓萱 · 女声，沉稳"},
    };

    static final String QWEN_B_VOICE = "cosyvoice-v3.5-plus-vd-niannianb-3d262a99544645fba2195106348f6b65";
    static final String QWEN_MODEL = "cosyvoice-v3.5-plus";

    /** Qwen B 版合成：整段一次合成保留情绪弧线，带 instruction 情感指令。
     *  逐句孤立合成会像毫无感情的朗读（怡宝 v7.51 反馈），短句靠标点断句。 */
    static byte[] synthesizeQwen(String text, String apiKey) throws Exception {
        String t = CatVoice.colloquial(text);
        if (t.trim().isEmpty()) throw new Exception("没有可念的文字");
        try {
            return synthesizeQwenOnce(t, apiKey, CatVoice.instructionFor(t),
                    CatVoice.qwenRate(t), CatVoice.qwenPitch(t));
        } catch (Exception e) {
            // instruction 不被接受时退回无指令，不让语音发不出去
            return synthesizeQwenOnce(t, apiKey, null, 1.0, 1.0);
        }
    }

    private static byte[] synthesizeQwenOnce(String t, String apiKey,
            String instruction, double rate, double pitch) throws Exception {
        StringBuilder body = new StringBuilder();
        body.append("{\"model\":\"").append(QWEN_MODEL)
            .append("\",\"input\":{\"text\":\"").append(jsonEscape(t))
            .append("\",\"voice\":\"").append(QWEN_B_VOICE)
            .append("\",\"format\":\"mp3\",\"sample_rate\":24000")
            .append(",\"rate\":").append(rate)
            .append(",\"pitch\":").append(pitch);
        if (instruction != null)
            body.append(",\"instruction\":\"").append(jsonEscape(instruction)).append("\"");
        body.append("}}");
        HttpURLConnection conn = (HttpURLConnection) new URL(
                "https://dashscope.aliyuncs.com/api/v1/services/audio/tts/SpeechSynthesizer")
                .openConnection();
        conn.setRequestMethod("POST");
        conn.setConnectTimeout(10000); conn.setReadTimeout(30000);
        conn.setRequestProperty("Authorization", "Bearer " + apiKey.trim());
        conn.setRequestProperty("Content-Type", "application/json");
        conn.setDoOutput(true);
        try (OutputStream os = conn.getOutputStream()) {
            os.write(body.toString().getBytes(StandardCharsets.UTF_8));
        }
        int code = conn.getResponseCode();
        InputStream in = code == 200 ? conn.getInputStream() : conn.getErrorStream();
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        if (in != null) { byte[] b=new byte[8192]; int n; while((n=in.read(b))>0) out.write(b,0,n); }
        String resp = new String(out.toByteArray(), StandardCharsets.UTF_8);
        if (code != 200) {
            UsageTracker.record("bailian", QWEN_MODEL, false, 0, 0, t.length(),
                    "Qwen语音返回 " + code + " " + resp, UsageTracker.headersOf(conn));
            throw new Exception("Qwen语音返回 " + code);
        }
        java.util.regex.Matcher m = java.util.regex.Pattern
                .compile("\"url\"\\s*:\\s*\"(https?:[^\"]+)\"").matcher(resp);
        if (!m.find()) throw new Exception("Qwen语音没返回音频地址");
        String audioUrl = m.group(1).replace("\\u0026","&").replace("\\/","/");
        HttpURLConnection ac = (HttpURLConnection) new URL(audioUrl).openConnection();
        ac.setConnectTimeout(10000); ac.setReadTimeout(30000);
        ByteArrayOutputStream audio = new ByteArrayOutputStream();
        try (InputStream ain = ac.getInputStream()) {
            byte[] b=new byte[8192]; int n; while((n=ain.read(b))>0) audio.write(b,0,n);
        }
        if (!validAudio(audio.toByteArray(), t)) throw new Exception("Qwen语音音频无效");
        UsageTracker.record("bailian", QWEN_MODEL, true, 0, 0, t.length(), null, null);
        return audio.toByteArray();
    }

    private static void writeSilence(ByteArrayOutputStream out, int pauseMs) {
        int frames = Math.max(4, pauseMs / 24);
        for (int i = 0; i < frames; i++) out.write(SILENCE_FRAME, 0, SILENCE_FRAME.length);
    }

    private static String jsonEscape(String t) {
        return t.replace("\\","\\\\").replace("\"","\\\"")
                .replace("\n"," ").replace("\r"," ");
    }

    static boolean isOnlineVoice(String voiceId) {
        if (voiceId == null) return false;
        for (String[] v : VOICES) if (v[0].equals(voiceId)) return true;
        return false;
    }

    /** 每只猫默认在线音色：念念云希，备选云扬沉稳版在列表里她可换。 */
    static String defaultFor(String catId) {
        if (catId == null) return "zh-CN-YunxiNeural";
        switch (catId) {
            case "niannian": return "zh-CN-YunxiNeural";
            case "xiaoxiao": return "zh-CN-XiaoyiNeural";
            case "bodian": return "zh-CN-XiaoxiaoNeural";
            case "tuanzi": return "zh-CN-YunxiaNeural";
            case "yunyun": return "zh-CN-XiaoxuanNeural";
            default: return "zh-CN-YunyangNeural"; // boli 等自定义猫
        }
    }

    // ---------- 合成入口 ----------

    /**
     * 合成整段文字为 mp3。逐句合成、句间拼约 0.2 秒静音，节奏像聊天不像朗读。
     * pitchHz 音调偏移（念念默认 -10），ratePct 语速百分比（念念默认 -6）。
     */
    static byte[] synthesize(String text, String voiceId, int pitchHz, int ratePct)
            throws Exception {
        List<String> segs = CatVoice.splitForSpeech(text);
        if (segs.isEmpty()) throw new Exception("没有可念的文字");
        if (segs.size() == 1)
            return synthesizeSegment(segs.get(0), voiceId, pitchHz, ratePct);
        final byte[][] parts = new byte[segs.size()][];
        final Exception[] errors = new Exception[segs.size()];
        Thread[] threads = new Thread[segs.size()];
        for (int i = 0; i < segs.size(); i++) {
            final int idx = i;
            threads[i] = new Thread(() -> {
                try {
                    parts[idx] = synthesizeSegment(segs.get(idx), voiceId, pitchHz, ratePct);
                } catch (Exception e) {
                    errors[idx] = e;
                }
            });
            threads[i].start();
        }
        for (Thread t : threads) t.join(30000);
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        for (int i = 0; i < parts.length; i++) {
            if (parts[i] == null || parts[i].length == 0)
                throw errors[i] != null ? errors[i] : new Exception("在线合成超时");
            if (i > 0) writeSilence(out, CatVoice.pauseMsAfter(segs.get(i - 1), i - 1));
            out.write(parts[i]);
        }
        byte[] joined = out.toByteArray();
        if (!validAudio(joined, text)) throw new Exception("在线语音音频无效");
        return joined;
    }

    /** 百度翻译语音兜底：女声，spd 由语速换算。国内直连稳。 */
    static byte[] synthesizeBaidu(String text, float rate) throws Exception {
        String t = CatVoice.voiceLine(text);
        if (t.isEmpty()) throw new Exception("没有可念的完整台词");
        int spd = Math.max(3, Math.min(8, Math.round(5 + (rate - 1f) * 10)));
        String url = "https://fanyi.baidu.com/gettts?lan=zh&text="
                + URLEncoder.encode(t, "UTF-8") + "&spd=" + spd + "&source=web";
        HttpURLConnection conn = (HttpURLConnection) new URL(url).openConnection();
        conn.setConnectTimeout(10000);
        conn.setReadTimeout(15000);
        conn.setRequestProperty("User-Agent",
                "Mozilla/5.0 (Linux; Android 13) AppleWebKit/537.36 "
                        + "Chrome/120 Mobile Safari/537.36");
        try {
            int code = conn.getResponseCode();
            if (code != 200) throw new Exception("百度语音接口返回 " + code);
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            try (InputStream in = conn.getInputStream()) {
                byte[] buf = new byte[8192];
                int n;
                while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
            }
            byte[] audio = out.toByteArray();
            if (!validAudio(audio, t))
                throw new Exception("百度语音没返回有效音频");
            return audio;
        } finally {
            conn.disconnect();
        }
    }

    static boolean looksLikeMp3(byte[] b) {
        if (b == null || b.length < 3) return false;
        if (b[0] == 'I' && b[1] == 'D' && b[2] == '3') return true;
        return (b[0] & 0xFF) == 0xFF && (b[1] & 0xE0) == 0xE0;
    }

    /** 音频校验：是 mp3、够大、帧时长够、不是整段静音帧。坏音频不进缓存。 */
    static boolean validAudio(byte[] b, String text) {
        if (b == null || b.length < 4000 || !looksLikeMp3(b)) return false;
        int chars = text == null ? 0 : CatVoice.colloquial(text).length();
        if (b.length < chars * 220) return false;
        long ms = estimateMp3Ms(b);
        if (ms > 0 && ms < Math.max(700, chars * 110L)) return false;
        int filler = 0;
        for (byte v : b) if (v == 0x55 || v == 0) filler++;
        return filler < b.length * 0.85;
    }

    /** 按 mp3 帧头估时长（毫秒）；解析不到返回 0。 */
    static long estimateMp3Ms(byte[] b) {
        int[] brV1 = {0,32,40,48,56,64,80,96,112,128,160,192,224,256,320,0};
        int[] brV2 = {0,8,16,24,32,40,48,56,64,80,96,112,128,144,160,0};
        int[] srV1 = {44100,48000,32000,0};
        int i = 0;
        if (b.length > 10 && b[0]=='I' && b[1]=='D' && b[2]=='3')
            i = 10 + ((b[6]&0x7F)<<21 | (b[7]&0x7F)<<14 | (b[8]&0x7F)<<7 | (b[9]&0x7F));
        long ms = 0; int frames = 0;
        while (i + 4 <= b.length) {
            int h = ((b[i]&0xFF)<<24)|((b[i+1]&0xFF)<<16)|((b[i+2]&0xFF)<<8)|(b[i+3]&0xFF);
            if ((h >>> 21) != 0x7FF) { i++; continue; }
            int ver = (h >> 19) & 3, layer = (h >> 17) & 3;
            int brIdx = (h >> 12) & 15, srIdx = (h >> 10) & 3, pad = (h >> 9) & 1;
            if (ver == 1 || layer != 1 || brIdx == 0 || brIdx == 15 || srIdx == 3) { i++; continue; }
            int br = (ver == 3 ? brV1[brIdx] : brV2[brIdx]) * 1000;
            int sr = srV1[srIdx] >> (ver == 3 ? 0 : ver == 2 ? 1 : 2);
            int frameLen = (ver == 3 ? 144 : 72) * br / sr + pad;
            if (frameLen < 24) { i++; continue; }
            ms += (ver == 3 ? 1152 : 576) * 1000L / sr;
            frames++; i += frameLen;
        }
        return frames >= 3 ? ms : 0;
    }

    /** 语音缓存键（v3：旧坏缓存自动失效）。 */
    static String cacheKey(String text, String voiceId, int pitchHz, int ratePct) {
        return "v3|" + voiceId + "|" + pitchHz + "|" + ratePct + "|"
                + CatVoice.voiceLine(text);
    }

    // 24kHz 48kbps 单声道静音 mp3 帧（约 24ms），句间拼 8 帧
    private static final byte[] SILENCE_FRAME = java.util.Base64.getDecoder().decode(
            "//NkxHwAAANIAAAAAFVVVVVVVVVMQU1FMy4xMDBVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVV");

    // ---------- Edge 在线合成（websocket 直连） ----------

    // 测试可覆盖指向本地假服务器
    static String host = "speech.platform.bing.com";
    static int port = 443;
    static boolean useTls = true;

    private static final String TRUSTED_TOKEN = "6A5AA1D4EAFF4E9FB37E23D68491D6F4";
    private static volatile long clockSkewSec = 0;

    private static byte[] synthesizeSegment(String text, String voiceId,
                                            int pitchHz, int ratePct) throws Exception {
        try {
            return synthesizeSegmentOnce(text, voiceId, pitchHz, ratePct);
        } catch (HttpStatusException e) {
            // 403 多半是手机时钟偏差导致令牌过期：按服务器时间校正后重试一次
            if (e.status == 403 && e.serverDate != null) {
                long serverSec = e.serverDate.getTime() / 1000;
                long diff = serverSec - System.currentTimeMillis() / 1000;
                if (Math.abs(diff) > 60) {
                    clockSkewSec = diff;
                    return synthesizeSegmentOnce(text, voiceId, pitchHz, ratePct);
                }
            }
            throw e;
        }
    }

    private static final class HttpStatusException extends Exception {
        final int status;
        final Date serverDate;
        HttpStatusException(int status, Date serverDate) {
            super("在线语音接口返回 " + status);
            this.status = status;
            this.serverDate = serverDate;
        }
    }

    private static byte[] synthesizeSegmentOnce(String text, String voiceId,
                                                int pitchHz, int ratePct) throws Exception {
        String path = "/consumer/speech/synthesize/readaloud/edge/v1?TrustedClientToken="
                + TRUSTED_TOKEN
                + "&Sec-MS-GEC=" + generateSecMsGec(
                        System.currentTimeMillis() / 1000 + clockSkewSec)
                + "&Sec-MS-GEC-Version=2-143.0.3650.75"
                + "&ConnectionId=" + UUID.randomUUID().toString().replace("-", "");
        Socket socket;
        if (useTls) {
            SSLSocket ssl = (SSLSocket) SSLSocketFactory.getDefault()
                    .createSocket(host, port);
            ssl.setSoTimeout(20000);
            ssl.startHandshake();
            socket = ssl;
        } else {
            socket = new Socket(host, port);
            socket.setSoTimeout(20000);
        }
        try {
            InputStream in = socket.getInputStream();
            OutputStream out = socket.getOutputStream();
            byte[] keyBytes = new byte[16];
            new SecureRandom().nextBytes(keyBytes);
            String key = java.util.Base64.getEncoder().encodeToString(keyBytes);
            String req = "GET " + path + " HTTP/1.1\r\n"
                    + "Host: " + host + "\r\n"
                    + "Upgrade: websocket\r\n"
                    + "Connection: Upgrade\r\n"
                    + "Sec-WebSocket-Key: " + key + "\r\n"
                    + "Sec-WebSocket-Version: 13\r\n"
                    + "Pragma: no-cache\r\n"
                    + "Cache-Control: no-cache\r\n"
                    + "User-Agent: Mozilla/5.0 (Windows NT 10.0; Win64; x64) "
                    + "AppleWebKit/537.36 (KHTML, like Gecko) Chrome/143.0.0.0 "
                    + "Safari/537.36 Edg/143.0.0.0\r\n"
                    + "Origin: chrome-extension://jdiccldimpdaibmpdkjnbmckianbfold\r\n"
                    + "Accept-Encoding: gzip, deflate, br\r\n"
                    + "Accept-Language: en-US,en;q=0.9\r\n"
                    + "Cookie: muid=" + randomHex(16) + ";\r\n"
                    + "\r\n";
            out.write(req.getBytes(StandardCharsets.US_ASCII));
            out.flush();
            String headers = readHttpHeaders(in);
            String statusLine = headers.split("\r\n")[0];
            if (!statusLine.contains("101")) {
                int status = 0;
                String[] parts = statusLine.split(" ");
                if (parts.length > 1) {
                    try { status = Integer.parseInt(parts[1]); } catch (Exception ignored) {}
                }
                throw new HttpStatusException(status, parseDateHeader(headers));
            }
            String ts = timestamp();
            sendTextFrame(out, "X-Timestamp:" + ts + "\r\n"
                    + "Content-Type:application/json; charset=utf-8\r\n"
                    + "Path:speech.config\r\n\r\n"
                    + "{\"context\":{\"synthesis\":{\"audio\":{"
                    + "\"metadataoptions\":{\"sentenceBoundaryEnabled\":\"false\","
                    + "\"wordBoundaryEnabled\":\"false\"},"
                    + "\"outputFormat\":\"audio-24khz-48kbitrate-mono-mp3\"}}}}");
            String ssml = "<speak version='1.0' "
                    + "xmlns='http://www.w3.org/2001/10/synthesis' xml:lang='zh-CN'>"
                    + "<voice name='" + voiceId + "'>"
                    + "<prosody pitch='" + signed(pitchHz) + "Hz' rate='"
                    + signed(ratePct) + "%' volume='+0%'>"
                    + escapeXml(text)
                    + "</prosody></voice></speak>";
            sendTextFrame(out, "X-RequestId:"
                    + UUID.randomUUID().toString().replace("-", "") + "\r\n"
                    + "Content-Type:application/ssml+xml\r\n"
                    + "X-Timestamp:" + ts + "Z\r\n"
                    + "Path:ssml\r\n\r\n" + ssml);

            ByteArrayOutputStream audio = new ByteArrayOutputStream();
            int fragOpcode = -1;
            ByteArrayOutputStream frag = new ByteArrayOutputStream();
            while (true) {
                int b0 = in.read();
                if (b0 < 0) break;
                int b1 = in.read();
                if (b1 < 0) break;
                boolean fin = (b0 & 0x80) != 0;
                int opcode = b0 & 0x0F;
                long len = b1 & 0x7F;
                if (len == 126) len = (readByte(in) << 8) | readByte(in);
                else if (len == 127) {
                    len = 0;
                    for (int i = 0; i < 8; i++) len = (len << 8) | readByte(in);
                }
                byte[] mask = null;
                if ((b1 & 0x80) != 0) {
                    mask = new byte[4];
                    readFully(in, mask);
                }
                if (len > 8 * 1024 * 1024) throw new Exception("在线语音返回异常");
                byte[] payload = new byte[(int) len];
                readFully(in, payload);
                if (mask != null)
                    for (int i = 0; i < payload.length; i++)
                        payload[i] ^= mask[i % 4];
                if (opcode == 9) { // ping -> pong
                    sendFrame(out, 0x8A, payload);
                    continue;
                }
                if (opcode == 8) break; // close
                if (opcode != 0) {
                    fragOpcode = opcode;
                    frag.reset();
                }
                frag.write(payload);
                if (!fin) continue;
                byte[] msg = frag.toByteArray();
                if (fragOpcode == 1) {
                    String t = new String(msg, StandardCharsets.UTF_8);
                    if (t.contains("turn.end")) break;
                } else if (fragOpcode == 2 && msg.length > 2) {
                    int headerLen = ((msg[0] & 0xFF) << 8) | (msg[1] & 0xFF);
                    if (2 + headerLen < msg.length)
                        audio.write(msg, 2 + headerLen, msg.length - 2 - headerLen);
                }
            }
            byte[] result = audio.toByteArray();
            if (!validAudio(result, text))
                throw new Exception("在线语音音频无效");
            return result;
        } finally {
            try { socket.close(); } catch (Exception ignored) {}
        }
    }

    private static String signed(int v) {
        return (v >= 0 ? "+" : "") + v;
    }

    static String escapeXml(String text) {
        return text.replace("&", "&amp;").replace("<", "&lt;")
                .replace(">", "&gt;").replace("'", "&apos;")
                .replace("\"", "&quot;");
    }

    private static String timestamp() {
        SimpleDateFormat f = new SimpleDateFormat(
                "EEE MMM dd yyyy HH:mm:ss 'GMT+0000 (Coordinated Universal Time)'",
                Locale.US);
        f.setTimeZone(TimeZone.getTimeZone("UTC"));
        return f.format(new Date());
    }

    private static String randomHex(int bytes) {
        byte[] b = new byte[bytes];
        new SecureRandom().nextBytes(b);
        StringBuilder sb = new StringBuilder();
        for (byte v : b) sb.append(String.format(Locale.US, "%02X", v));
        return sb.toString();
    }

    private static String readHttpHeaders(InputStream in) throws Exception {
        ByteArrayOutputStream buf = new ByteArrayOutputStream();
        int matched = 0;
        byte[] end = {'\r', '\n', '\r', '\n'};
        while (buf.size() < 16384) {
            int c = in.read();
            if (c < 0) break;
            buf.write(c);
            matched = (c == end[matched]) ? matched + 1 : (c == '\r' ? 1 : 0);
            if (matched == 4) break;
        }
        return new String(buf.toByteArray(), StandardCharsets.US_ASCII);
    }

    private static Date parseDateHeader(String headers) {
        for (String line : headers.split("\r\n")) {
            if (line.toLowerCase(Locale.US).startsWith("date:")) {
                try {
                    SimpleDateFormat f = new SimpleDateFormat(
                            "EEE, dd MMM yyyy HH:mm:ss zzz", Locale.US);
                    return f.parse(line.substring(5).trim());
                } catch (Exception ignored) {}
            }
        }
        return null;
    }

    private static int readByte(InputStream in) throws Exception {
        int c = in.read();
        if (c < 0) throw new Exception("在线语音连接中断");
        return c;
    }

    private static void readFully(InputStream in, byte[] buf) throws Exception {
        int off = 0;
        while (off < buf.length) {
            int n = in.read(buf, off, buf.length - off);
            if (n < 0) throw new Exception("在线语音连接中断");
            off += n;
        }
    }

    private static void sendTextFrame(OutputStream out, String msg) throws Exception {
        sendFrame(out, 0x81, msg.getBytes(StandardCharsets.UTF_8));
    }

    private static void sendFrame(OutputStream out, int firstByte, byte[] data)
            throws Exception {
        ByteArrayOutputStream frame = new ByteArrayOutputStream();
        frame.write(firstByte);
        if (data.length < 126) {
            frame.write(0x80 | data.length);
        } else if (data.length < 65536) {
            frame.write(0x80 | 126);
            frame.write((data.length >> 8) & 0xFF);
            frame.write(data.length & 0xFF);
        } else {
            frame.write(0x80 | 127);
            for (int i = 7; i >= 0; i--) frame.write((data.length >> (8 * i)) & 0xFF);
        }
        byte[] mask = new byte[4];
        new SecureRandom().nextBytes(mask);
        frame.write(mask);
        for (int i = 0; i < data.length; i++) frame.write(data[i] ^ mask[i % 4]);
        out.write(frame.toByteArray());
        out.flush();
    }

    // ---------- Sec-MS-GEC v2 令牌（与 Edge 朗读接口一致的算法） ----------

    static String generateSecMsGec(long unixSec) {
        long ticks = unixSec + 11644473600L;
        ticks -= ticks % 300;
        ticks *= 10000000L;
        byte[] data = (ticks + TRUSTED_TOKEN).getBytes(StandardCharsets.US_ASCII);
        byte[] digest = sha256Digest(data);
        long[] cs64 = cs64Digest(data, digest);
        return String.format(Locale.US, "%08X%08X-%s",
                cs64[0] & 0xFFFFFFFFL, cs64[1] & 0xFFFFFFFFL, hexUpper(digest));
    }

    private static String hexUpper(byte[] b) {
        StringBuilder sb = new StringBuilder();
        for (byte v : b) sb.append(String.format(Locale.US, "%02X", v));
        return sb.toString();
    }

    private static final long MASK = 0xFFFFFFFFL;
    private static final long[] SHA256_INITIAL = {
            0x6A09E667L, 0xBB67AE85L, 0x3C6EF372L, 0xA54FF53AL,
            0x510E527FL, 0x9B05688CL, 0x1F83D9ABL, 0x5BE0CD19L};
    private static final long[] SHA256_STATE = {
            0xFD9FBEA2L, 0x91243CE7L, 0xBE499094L, 0xCD2E1E0AL,
            0x6C006F49L, 0x04BD35ABL, 0xFEB0A7E4L, 0x03EFFBD2L};
    private static final long[] SHA256_SCHEDULE = {
            0xEB24BF9EL, 0x1558691FL, 0xA0C09EE2L, 0x0CFA32BAL,
            0xA622EE8CL, 0xD1DD9491L, 0xC0DD25A0L, 0xF9E70AB6L,
            0xF0C31573L, 0x7058CE4EL, 0x7188E606L, 0x00E5AB33L,
            0xD258B060L, 0x72766564L};
    private static final long[] ROUND_CONSTANTS = {
            0x428A2F98L, 0x71374491L, 0xB5C0FBCFL, 0xE9B5DBA5L,
            0x3956C25BL, 0x59F111F1L, 0x923F82A4L, 0xAB1C5ED5L,
            0xD807AA98L, 0x12835B01L, 0x243185BEL, 0x550C7DC3L,
            0x72BE5D74L, 0x80DEB1FEL, 0x9BDC06A7L, 0xC19BF174L,
            0xE49B69C1L, 0xEFBE4786L, 0x0FC19DC6L, 0x240CA1CCL,
            0x2DE92C6FL, 0x4A7484AAL, 0x5CB0A9DCL, 0x76F988DAL,
            0x983E5152L, 0xA831C66DL, 0xB00327C8L, 0xBF597FC7L,
            0xC6E00BF3L, 0xD5A79147L, 0x06CA6351L, 0x14292967L,
            0x27B70A85L, 0x2E1B2138L, 0x4D2C6DFCL, 0x53380D13L,
            0x650A7354L, 0x766A0ABBL, 0x81C2C92EL, 0x92722C85L,
            0xA2BFE8A1L, 0xA81A664BL, 0xC24B8B70L, 0xC76C51A3L,
            0xD192E819L, 0xD6990624L, 0xF40E3585L, 0x106AA070L,
            0x19A4C116L, 0x1E376C08L, 0x2748774CL, 0x34B0BCB5L,
            0x391C0CB3L, 0x4ED8AA4AL, 0x5B9CCA4FL, 0x682E6FF3L,
            0x748F82EEL, 0x78A5636FL, 0x84C87814L, 0x8CC70208L,
            0x90BEFFFAL, 0xA4506CEBL, 0xBEF9A3F7L, 0xC67178F2L};
    private static final long SHA256_ADJUSTMENT = 0xC9DC06A7L;
    private static final long SIGMA0_ADJUSTMENT = 0x059C0B80L;
    private static final long SIGMA1_ADJUSTMENT = 0x000B92C0L;

    private static long rotr(long v, int n) {
        return ((v >>> n) | (v << (32 - n))) & MASK;
    }

    private static long sigma0(long v) {
        return (rotr(v, 7) ^ rotr(v, 18) ^ (v >>> 3)) & MASK;
    }

    private static long sigma1(long v) {
        return (rotr(v, 17) ^ rotr(v, 19) ^ (v >>> 10)) & MASK;
    }

    private static long[] sha256Rounds(long[] state, long[] words, int firstRound) {
        long a = state[0], b = state[1], c = state[2], d = state[3];
        long e = state[4], f = state[5], g = state[6], h = state[7];
        for (int i = firstRound; i < 64; i++) {
            long k = (firstRound == 14 && i == 14) ? SHA256_ADJUSTMENT
                    : ROUND_CONSTANTS[i];
            long bigS1 = rotr(e, 6) ^ rotr(e, 11) ^ rotr(e, 25);
            long ch = (e & f) ^ ((~e & MASK) & g);
            long t1 = (h + bigS1 + ch + k + words[i]) & MASK;
            long bigS0 = rotr(a, 2) ^ rotr(a, 13) ^ rotr(a, 22);
            long maj = (a & b) ^ (a & c) ^ (b & c);
            long t2 = (bigS0 + maj) & MASK;
            h = g; g = f; f = e;
            e = (d + t1) & MASK;
            d = c; c = b; b = a;
            a = (t1 + t2) & MASK;
        }
        return new long[]{a, b, c, d, e, f, g, h};
    }

    private static void expandSchedule(long[] words, int firstWord) {
        for (int i = firstWord; i < 64; i++) {
            long s1 = sigma1(words[i - 2]);
            long s0 = sigma0(words[i - 15]);
            words[i] = (s1 + words[i - 7] + s0 + words[i - 16]) & MASK;
        }
    }

    private static long[] sha256Init(byte[] data) {
        long[] words = new long[64];
        words[14] = ((data[0] & 0xFFL) << 16) | ((data[1] & 0xFFL) << 8)
                | (data[2] & 0xFFL);
        words[15] = ((data[3] & 0xFFL) << 24) | ((data[4] & 0xFFL) << 16)
                | ((data[5] & 0xFFL) << 8) | (data[6] & 0xFFL);
        for (int i = 16; i < 30; i++) {
            long value = SHA256_SCHEDULE[i - 16];
            if (i - 2 >= 14)
                value += (i == 16)
                        ? (sigma1(words[i - 2]) ^ SIGMA1_ADJUSTMENT)
                        : sigma1(words[i - 2]);
            if (i - 7 >= 14) value += words[i - 7];
            if (i - 15 >= 14)
                value += (i == 29)
                        ? (sigma0(words[i - 15]) ^ SIGMA0_ADJUSTMENT)
                        : sigma0(words[i - 15]);
            words[i] = value & MASK;
        }
        words[30] = (sigma1(words[28]) + words[23] + sigma0(words[15])
                + words[14] + SHA256_ADJUSTMENT - ROUND_CONSTANTS[14]) & MASK;
        expandSchedule(words, 31);
        long[] working = sha256Rounds(SHA256_STATE, words, 14);
        long[] out = new long[8];
        for (int i = 0; i < 8; i++)
            out[i] = (SHA256_INITIAL[i] + working[i]) & MASK;
        return out;
    }

    private static byte[] sha256Digest(byte[] data) {
        int length = 57 + data.length;
        ByteArrayOutputStream padded = new ByteArrayOutputStream();
        padded.write(data, 7, data.length - 7);
        padded.write(0x80);
        int zeros = (55 - length) % 64;
        if (zeros < 0) zeros += 64;
        for (int i = 0; i < zeros; i++) padded.write(0);
        long bitLen = (long) length * 8;
        for (int i = 7; i >= 0; i--) padded.write((int) (bitLen >>> (8 * i)) & 0xFF);
        byte[] msg = padded.toByteArray();
        long[] state = sha256Init(data);
        for (int off = 0; off < msg.length; off += 64) {
            long[] words = new long[64];
            for (int i = 0; i < 16; i++) {
                int p = off + i * 4;
                words[i] = ((msg[p] & 0xFFL) << 24) | ((msg[p + 1] & 0xFFL) << 16)
                        | ((msg[p + 2] & 0xFFL) << 8) | (msg[p + 3] & 0xFFL);
            }
            expandSchedule(words, 16);
            long[] working = sha256Rounds(state, words, 0);
            for (int i = 0; i < 8; i++)
                state[i] = (state[i] + working[i]) & MASK;
        }
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        for (long v : state)
            for (int i = 3; i >= 0; i--) out.write((int) (v >>> (8 * i)) & 0xFF);
        return out.toByteArray();
    }

    private static final long[][] CS64_COEFFICIENTS = {
            {0xE82E91B1L, 0xB32700D0L}, {0x44DE24C6L, 0x88DFF51DL},
            {0x3BEB65BCL, 0x29514038L}, {0xC89C5933L, 0xB328CBDFL},
            {0x8D1EC211L, 0xD405B4D5L}, {0x314EF5D5L, 0x26E55F3CL},
            {0xE92491B1L, 0x607801C6L}, {0xF0A5B9D5L, 0x82B2C1FBL},
            {0x06064CF3L, 0xFA51A3DAL}, {0xDA79FA60L, 0x207CC464L},
            {0xBED20560L, 0x3C3C74F3L}, {0x89F9C9F8L, 0xD2D14B61L},
            {0x35FA38C6L, 0xBB04A2C1L}, {0xCB49E3C6L, 0xC5626167L}};
    private static final long CS64_FACTOR = 0x82893933L;

    private static long rol16(long v) {
        v &= MASK;
        return ((v << 16) | (v >>> 16)) & MASK;
    }

    private static long[] cs64Digest(byte[] data, byte[] digest) {
        long keyA = (digest[0] & 0xFFL) | ((digest[1] & 0xFFL) << 8)
                | ((digest[2] & 0xFFL) << 16) | ((digest[3] & 0xFFL) << 24);
        long keyB = (digest[4] & 0xFFL) | ((digest[5] & 0xFFL) << 8)
                | ((digest[6] & 0xFFL) << 16) | ((digest[7] & 0xFFL) << 24);
        keyA |= 1;
        keyB |= 1;
        long[] factors = {(keyA * CS64_FACTOR) & MASK, (keyB * CS64_FACTOR) & MASK};
        List<Long> terms = new ArrayList<>();
        List<Long> offsets = new ArrayList<>();
        for (int i = 0; i < CS64_COEFFICIENTS.length; i++) {
            terms.add((CS64_COEFFICIENTS[i][0] * factors[i % 2]) & MASK);
            offsets.add(CS64_COEFFICIENTS[i][1]);
        }
        // words_le4_even(b"\x00" + data)
        byte[] withZero = new byte[data.length + 1];
        System.arraycopy(data, 0, withZero, 1, data.length);
        int wordCount = (withZero.length + 3) / 4;
        if (wordCount % 2 == 1) wordCount++;
        for (int i = 0; i < wordCount; i++) {
            long word = 0;
            for (int j = 0; j < 4; j++) {
                int p = i * 4 + j;
                if (p < withZero.length) word |= (withZero[p] & 0xFFL) << (8 * j);
            }
            long term = (word * (i % 2 == 0 ? keyA : keyB)) & MASK;
            long offset = (rol16(word) * (i % 2 == 0 ? 0xEF0569FBL : 0xC31713DBL))
                    & MASK;
            if (i == 0) {
                term = (term + 0xF2F90B1AL * factors[0]) & MASK;
                offset = (offset + 0x0B1A0000L) & MASK;
            }
            terms.add(term);
            offsets.add(offset);
        }
        long swapAcc = 0, swapLast = 0, state = 0, acc = 0;
        for (int i = 0; i < terms.size(); i += 2) {
            long x = terms.get(i), y = terms.get(i + 1);
            long t = rol16((offsets.get(i) + x) & MASK);
            long q = (t * 0x76F50F34L) & MASK;
            swapAcc = (swapAcc + (rol16(q) * 0xC3EFEA97L + q)) & MASK;
            t = rol16((offsets.get(i + 1) + y) & MASK);
            q = (t * 0x1881CE3CL) & MASK;
            swapLast = (rol16(q) * 0x35BD1EC9L + q) & MASK;
            swapAcc = (swapAcc + swapLast) & MASK;

            state = (state * keyA + x) & MASK;
            state = (rol16(state) * 0xCF98B111L) & MASK;
            state = (rol16(state) * 0x87085B9FL) & MASK;
            state = (rol16(state) * 0x12CEB96DL) & MASK;
            state = (rol16(state) * 0x257E1D83L) & MASK;
            acc = (acc + state) & MASK;
            t = (state * keyB + y) & MASK;
            t = (rol16(t) * 0xA27416F5L) & MASK;
            t = (rol16(t) * 0xD38396FFL) & MASK;
            state = (rol16(rol16(t) * 0x7C932B89L & MASK) * 0xBFA49F69L) & MASK;
            acc = (acc + state) & MASK;
        }
        // struct.pack("<II", swap_last ^ state, swap_acc ^ acc).hex()
        // 小端打包后转 hex，等于把每个 32 位字按字节反序显示
        return new long[]{byteSwap(swapLast ^ state), byteSwap(swapAcc ^ acc)};
    }

    private static long byteSwap(long v) {
        v &= MASK;
        return ((v & 0xFF) << 24) | ((v & 0xFF00) << 8)
                | ((v >>> 8) & 0xFF00) | (v >>> 24);
    }
}
