package com.yibao.niannian;

import android.content.SharedPreferences;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * 小猫语音消息：系统 TTS 或在线公开音色合成，不克隆任何真人/角色声音。
 * 每只猫用不同的音调/语速区分；合成前先口语化改写、逐句切分，
 * 免得念出来一股朗读腔。
 */
final class CatVoice {
    private CatVoice() {}

    static final String PREF_ENABLED = "lab_voice_msg";
    static final String PREF_FREQ = "voice_freq"; // 百分比：15 少一点 / 30 刚刚好 / 50 多一点
    static final int FREQ_DEFAULT = 30;

    /** 内置预设音色：枚举不到中文音色时，用音调/语速组合区分，系统默认引擎合成。
     *  每行 {id, 名字, 音调, 语速}。 */
    static final String[][] PRESETS = {
            {"deep", "低沉男声方向", "0.82", "0.92"},
            {"calm", "沉稳温柔", "0.90", "0.90"},
            {"clear-boy", "清爽少年", "1.05", "1.02"},
            {"warm-girl", "温柔女声", "1.18", "0.96"},
            {"soft", "软乎乎", "1.28", "0.98"},
            {"bright", "活泼明亮", "1.35", "1.08"},
    };

    static boolean enabled(SharedPreferences prefs) {
        return prefs.getBoolean(PREF_ENABLED, true);
    }

    static int frequency(SharedPreferences prefs) {
        int f = prefs.getInt(PREF_FREQ, FREQ_DEFAULT);
        return f == 15 || f == 50 ? f : FREQ_DEFAULT;
    }

    static String frequencyLabel(int f) {
        return f == 15 ? "少一点" : f == 50 ? "多一点" : "刚刚好";
    }

    /** 这条文字适不适合念成语音：太长、带链接、表情包/图片标记都不念。 */
    static boolean suitable(String text) {
        if (text == null) return false;
        String t = text.trim();
        if (t.length() < 4 || t.length() > 70) return false;
        if (t.contains("http://") || t.contains("https://")) return false;
        if (t.startsWith("[表情包:") || t.startsWith("[图片") || t.startsWith("[视频]"))
            return false;
        int speakable = 0;
        for (int i = 0; i < t.length(); i++) {
            char ch = t.charAt(i);
            if (Character.isLetterOrDigit(ch) || (ch >= 0x4E00 && ch <= 0x9FFF))
                speakable++;
        }
        return speakable >= 4;
    }

    /** 偶尔发语音：开关开着、文字合适、按频率抽中。 */
    static boolean shouldVoice(SharedPreferences prefs, String text, Random rnd) {
        return enabled(prefs) && suitable(text)
                && rnd.nextInt(100) < frequency(prefs);
    }

    /** 主动报备偶尔语音：频率减半，免得天天弹窗都是语音。 */
    static boolean shouldVoiceProactive(SharedPreferences prefs, String text, Random rnd) {
        return enabled(prefs) && suitable(text)
                && rnd.nextInt(100) < Math.max(8, frequency(prefs) / 2);
    }

    /** 每只猫的音调（系统 TTS pitch，1.0 为原声）。 */
    static float pitch(String catId) {
        if (catId == null) return 1.0f;
        switch (catId) {
            case "niannian": return 1.02f; // 念念真人青年音（在线约 +2Hz，清亮靠前）
            case "bodian": return 1.15f;   // 波点软乎乎偏高
            case "xiaoxiao": return 1.25f; // 笑笑活泼最高
            case "tuanzi": return 1.05f;   // 团子圆乎乎
            case "yunyun": return 1.10f;   // 晕晕困困的
            default:
                // 自定义猫（含 boli）按 id 稳定派生，同一只猫每次一样
                return 0.95f + (Math.abs(catId.hashCode()) % 6) * 0.05f;
        }
    }

    /** 每只猫的语速（系统 TTS speechRate，1.0 为正常）。 */
    static float rate(String catId) {
        if (catId == null) return 1.0f;
        switch (catId) {
            case "niannian": return 1.03f; // 在线约 +3%，咬字利落尾音干净
            case "bodian": return 1.00f;
            case "xiaoxiao": return 1.08f;
            case "tuanzi": return 0.88f; // 慢吞吞
            case "yunyun": return 0.85f; // 困，最慢
            default:
                return 0.90f + (Math.abs(catId.hashCode()) % 4) * 0.05f;
        }
    }

    /** 估算语音时长（秒）：中文约每秒 4 字，按语速修正，至少 1 秒。 */
    static int durationSec(String text, String catId) {
        String t = speakable(text);
        double sec = t.length() / (4.0 * rate(catId));
        return Math.max(1, Math.min(30, (int) Math.ceil(sec)));
    }

    /** 念之前清洗：去掉链接、表情符号、标记和 markdown，只留能念的。 */
    static String speakable(String text) {
        if (text == null) return "";
        String t = text.replaceAll("https?://\\S+", "");
        t = t.replaceAll("\\[[^\\]]*\\]", "");
        t = t.replaceAll("[*_`#>~]", "");
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < t.length(); i++) {
            char ch = t.charAt(i);
            // 跳过 emoji 和符号区，保留中英文、数字和常用标点
            if (ch >= 0x2190 && ch <= 0x2BFF) continue;
            if (Character.isHighSurrogate(ch) || Character.isLowSurrogate(ch)) continue;
            sb.append(ch);
        }
        return sb.toString().trim();
    }

    /**
     * 口语化改写：删书面连接词、换口语词。朗读腔主因是文本书面+节奏均匀，
     * 改写只动说法不动意思，拿不准的词不碰。
     */
    static String colloquial(String text) {
        String t = speakable(text);
        String[][] swaps = {
                {"首先，", ""}, {"其次，", ""}, {"最后，", ""},
                {"总之，", ""}, {"综上所述，", ""}, {"由此可见，", ""},
                {"然而", "不过"}, {"因此", "所以"}, {"倘若", "要是"},
                {"如果", "要是"}, {"非常", "特别"}, {"十分", "特别"},
                {"觉得", "感觉"}, {"认为", "觉得"}, {"进行", ""},
                {"已经", "都"}, {"现在", "这会儿"}, {"没有", "没"}, {"不要", "别"},
                {"可以吗", "行不"}, {"好的", "好嘞"},
        };
        for (String[] s : swaps) t = t.replace(s[0], s[1]);
        t = t.replaceAll("，{2,}", "，").replaceAll("^，+", "");
        return t.trim();
    }

    /**
     * 逐句切分：先按句号/问号/感叹号断句，长句再按逗号切到约 8-15 字，
     * 逐句合成、句间拼静音，停顿像聊天。
     */
    static List<String> splitForSpeech(String text) {
        String t = colloquial(text);
        List<String> out = new ArrayList<>();
        if (t.isEmpty()) return out;
        StringBuilder cur = new StringBuilder();
        for (int i = 0; i < t.length(); i++) {
            char ch = t.charAt(i);
            cur.append(ch);
            boolean sentenceEnd = "。！？!?…；;".indexOf(ch) >= 0;
            boolean commaCut = (ch == '，' || ch == '、' || ch == ',')
                    && cur.length() >= 12;
            if (sentenceEnd || commaCut) {
                String seg = cur.toString().trim();
                if (!seg.isEmpty()) out.add(seg);
                cur.setLength(0);
            }
        }
        String tail = cur.toString().trim();
        if (!tail.isEmpty()) {
            // 太短的尾巴并回上一句，免得碎念
            if (tail.length() < 4 && !out.isEmpty())
                out.set(out.size() - 1, out.get(out.size() - 1) + tail);
            else out.add(tail);
        }
        // 句数封顶，太碎就合并相邻短句
        while (out.size() > 5) {
            int shortest = 0;
            for (int i = 1; i < out.size(); i++)
                if (out.get(i).length() < out.get(shortest).length()) shortest = i;
            int mergeAt = shortest == out.size() - 1 ? shortest - 1 : shortest;
            out.set(mergeAt, out.get(mergeAt) + out.get(mergeAt + 1));
            out.remove(mergeAt + 1);
        }
        return out;
    }
}
