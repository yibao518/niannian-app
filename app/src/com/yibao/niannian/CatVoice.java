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
        if (t.length() < 4 || t.length() > 48) return false;
        if (t.contains("http://") || t.contains("https://")) return false;
        if (t.startsWith("[表情包:") || t.startsWith("[图片") || t.startsWith("[视频]"))
            return false;
        int speakable = 0;
        for (int i = 0; i < t.length(); i++) {
            char ch = t.charAt(i);
            if (Character.isLetterOrDigit(ch) || (ch >= 0x4E00 && ch <= 0x9FFF))
                speakable++;
        }
        return speakable >= 4 && !voiceLine(t).isEmpty();
    }

    /** 台词是否残句：以「打个/一个/的/和/把」这类没说完的词收尾。 */
    static boolean incomplete(String text) {
        String t = text == null ? "" : text.trim()
                .replaceAll("[。！？!?…~～\\s]+$", "");
        if (t.isEmpty()) return true;
        String[] tails = {"打个","睡个","吃个","喝个","买个","看个","聊个","抱个",
                "一个","这个","那个","哪个","的","和","跟","把","被","因为","所以","但是","然后","如果","虽然","而且","或者","还是",
                "插上充","插上","记得插","充","电线没插"};
        for (String tail : tails) if (t.endsWith(tail)) return true;
        return false;
    }

    /** 能念的完整台词：补全常见残句、只在句界截断，不留半截话；补不全返回空。 */
    static String voiceLine(String text) {
        String t = colloquial(text);
        if (t.isEmpty()) return "";
        String[][] complete = {{"打个","打个盹"},{"睡个","睡个觉"},{"吃个","吃个东西"},
                {"喝个","喝个水"},{"聊个","聊个天"},{"抱个","抱个抱"},
                {"插上充","插上充电线"},{"插上充电","插上充电线"},{"记得插上充","记得插上充电线"}};
        String bare = t.replaceAll("[。！？!?]+$", "");
        for (String[] c : complete)
            if (bare.endsWith(c[0])) { bare = bare.substring(0, bare.length()-c[0].length()) + c[1]; break; }
        t = bare;
        if (incomplete(t)) return "";
        if (t.length() > 48) {
            int cut = -1;
            for (char end : new char[]{'。','！','？','!','?'})
                cut = Math.max(cut, t.lastIndexOf(end, 48));
            if (cut < 8) {
                int comma = Math.max(t.lastIndexOf('，', 48), t.lastIndexOf(',', 48));
                if (comma < 8) return ""; // 没有句界宁可不念，不截残句
                t = t.substring(0, comma);
                if (incomplete(t)) return "";
            } else t = t.substring(0, cut + 1);
        }
        if (!"。！？!?".contains(t.substring(t.length() - 1))) t = t + "。";
        return t;
    }

    /** 怡宝明确要语音：发语音/听声音/念给我/喊一声等，必须发语音条不许拒绝。 */
    static boolean wantsVoice(String text) {
        if (text == null) return false;
        String t = text.replaceAll("\\s+", "");
        if (t.contains("不要语音") || t.contains("别发语音") || t.contains("不用语音")
                || t.contains("别说话")) return false;
        String[] keys = {"语音", "发条声音", "听你声音", "听听声音", "你的声音",
                "说给我听", "念给我", "读给我", "念一下", "读一下",
                "喊一声", "叫一声", "喊我一声", "叫我一声", "说句话听听",
                "开口说话", "用声音说", "voice"};
        for (String k : keys) if (t.toLowerCase().contains(k)) return true;
        return false;
    }

    /** 回复里声称发不了语音的句子（明确要语音时摘掉，不能拒绝）。 */
    static boolean voiceRefusal(String text) {
        if (text == null) return false;
        String t = text.replaceAll("\\s+", "");
        return (t.contains("语音") || t.contains("声音"))
                && (t.contains("发不了") || t.contains("不能发") || t.contains("没法发")
                || t.contains("发不出来") || t.contains("还不能") || t.contains("没有语音")
                || t.contains("不会说话") || t.contains("只能打字"));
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

    /** 情感指令：按台词内容选，instruction 100 字符内（汉字按2计）。样本实测音高起伏明显变大。 */
    static String instructionFor(String text) {
        String t = text == null ? "" : text;
        if (containsAny(t, "想你","想我","抱抱","陪我","陪你","晚安","宝宝","乖","哄"))
            return "撒娇而温柔，声音轻语气软，带点粘人感和笑意，别幼儿化不要朗读";
        if (containsAny(t, "累","难过","哭","疼","不舒服","休息","别怕","没事"))
            return "温柔亲切带一点轻笑，像安慰亲近的人，自然聊天不要朗读";
        if (containsAny(t, "哈哈","嘻嘻","笑","好玩","搞笑","开心"))
            return "活泼俏皮带着笑意，像和朋友分享好玩的事，自然不夸张";
        if (containsAny(t, "认真","听我说","记住","一定","放心","交给我"))
            return "认真真诚语气平实，咬字清楚，像认真对亲近的人说话";
        return "像真人日常聊天，温柔带笑意，句尾轻轻落下，不要朗读腔";
    }
    static double qwenRate(String text) {
        String t = text == null ? "" : text;
        if (containsAny(t, "想你","想我","抱抱","晚安","宝宝","哄")) return 0.92;
        if (containsAny(t, "哈哈","嘻嘻","好玩","搞笑")) return 1.02;
        return 0.95;
    }
    static double qwenPitch(String text) {
        String t = text == null ? "" : text;
        if (containsAny(t, "想你","想我","抱抱","晚安","宝宝","哄")) return 1.03;
        return 1.0;
    }
    private static boolean containsAny(String t, String... keys) {
        for (String k : keys) if (t.contains(k)) return true;
        return false;
    }

    /** 估算语音时长（秒）：中文约每秒 4 字，按语速修正，至少 1 秒。 */
    static int durationSec(String text, String catId) {
        java.util.List<String> segs = splitForSpeech(text);
        double sec = 0;
        for (int i = 0; i < segs.size(); i++) {
            sec += segs.get(i).length() / (4.2 * rate(catId));
            if (i + 1 < segs.size()) sec += pauseMsAfter(segs.get(i), i) / 1000.0;
        }
        return Math.max(1, Math.min(30, (int) Math.ceil(sec)));
    }

    /** 句间停顿：不均匀才像聊天。问句/感叹稍短，句号留气口，语气词后停一下。 */
    static int pauseMsAfter(String seg, int index) {
        if (seg == null) return 600;
        String t = seg.trim();
        int base = 560;
        if (t.endsWith("？") || t.endsWith("?")) base = 500;
        else if (t.endsWith("！") || t.endsWith("!")) base = 460;
        else if (t.length() <= 4) base = 420;
        // 按句长微调，避免每句停顿一模一样的机械感
        return base + (t.length() % 3) * 70 + (index % 2) * 40;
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
     * 合成前台词预处理：只做减法和避错，不硬改说法。
     * 旧版把「现在」改「这会儿」、「好的」改「好嘞」反而添北京腔和 AI 味，已删。
     * 儿化易读错词统一换成不带儿化的说法；书面连接词、括号旁白删掉。
     */
    static String colloquial(String text) {
        String t = speakable(text);
        t = t.replaceAll("（[^）]*）", "").replaceAll("\\([^)]*\\)", "");
        String[][] swaps = {
                {"歇一会儿", "休息一会"}, {"歇会儿", "休息一会"},
                {"聊一会儿", "聊一会"}, {"陪你一会儿", "陪你一会"},
                {"待一会儿", "待一会"}, {"等一会儿", "等一会"},
                {"玩一会儿", "玩一会"}, {"看一会儿", "看一会"},
                {"睡一会儿", "睡一会"}, {"趴一会儿", "趴一会"},
                {"眯一会儿", "眯一会"}, {"熬一会儿", "熬一会"},
                {"忙一会儿", "忙一会"}, {"笑一会儿", "笑一会"},
                {"一会儿", "一会"}, {"待会儿", "等一会"}, {"这会儿", "现在"},
                {"一点儿", "一点"}, {"这儿", "这里"}, {"那儿", "那里"},
                {"哪儿", "哪里"}, {"好嘞", "好"}, {"咋样", "怎么样"},
                {"首先，", ""}, {"其次，", ""}, {"最后，", ""},
                {"总之，", ""}, {"综上所述，", ""}, {"由此可见，", ""},
                {"然而，", "不过，"}, {"因此，", "所以，"},
        };
        for (String[] sw : swaps) t = t.replace(sw[0], sw[1]);
        t = t.replace("……", "。").replace("...", "。")
                .replace("、", "，").replace("；", "。").replace(";", "。")
                .replaceAll("！{2,}", "！").replaceAll("？{2,}", "？")
                .replaceAll("。{2,}", "。").replaceAll("，{2,}", "，")
                .replaceAll("^[，。！？、\\s]+", "").trim();
        return t;
    }

    /**
     * 逐句切分：每段约 6-15 字，像真人一句一句说。
     * 逗号处满 8 字就断；长句没标点时在语气词后补气口；
     * 每段以句号/问号收尾单独合成，句间拼不均匀停顿。
     */
    static List<String> splitForSpeech(String text) {
        String t = colloquial(text);
        List<String> out = new ArrayList<>();
        if (t.isEmpty()) return out;
        StringBuilder cur = new StringBuilder();
        for (int i = 0; i < t.length(); i++) {
            char ch = t.charAt(i);
            cur.append(ch);
            boolean sentenceEnd = "。！？!?".indexOf(ch) >= 0;
            boolean commaCut = (ch == '，' || ch == ',') && cur.length() >= 9;
            boolean breathCut = cur.length() >= 16
                    && "呢吧啊嘛啦哦".indexOf(ch) >= 0
                    && i + 1 < t.length();
            if (sentenceEnd || commaCut || breathCut) {
                addSeg(out, cur.toString());
                cur.setLength(0);
            }
        }
        addSeg(out, cur.toString());
        // 太短的尾巴并回上一句，免得碎念；但语气词单句（嗯/诶）保留气口
        if (out.size() > 1) {
            String last = out.get(out.size() - 1);
            String bare = last.replaceAll("[。！？!?，,]", "");
            if (bare.length() < 3 && !"嗯".equals(bare) && !"诶".equals(bare)) {
                out.set(out.size() - 2,
                        out.get(out.size() - 2).replaceAll("[。！？!?]$", "，") + last);
                out.remove(out.size() - 1);
            }
        }
        while (out.size() > 4) {
            int shortest = 0;
            for (int i = 1; i < out.size(); i++)
                if (out.get(i).length() < out.get(shortest).length()) shortest = i;
            int mergeAt = shortest == out.size() - 1 ? shortest - 1 : shortest;
            out.set(mergeAt, out.get(mergeAt).replaceAll("[。！？!?]$", "，")
                    + out.get(mergeAt + 1));
            out.remove(mergeAt + 1);
        }
        return out;
    }

    private static void addSeg(List<String> out, String raw) {
        String seg = raw == null ? "" : raw.trim()
                .replaceAll("^[，。！？、\\s]+", "");
        if (seg.isEmpty()) return;
        if (seg.endsWith("，") || seg.endsWith(","))
            seg = seg.substring(0, seg.length() - 1) + "。";
        else if (!"。！？!?".contains(seg.substring(seg.length() - 1)))
            seg = seg + "。";
        out.add(seg);
    }
}
