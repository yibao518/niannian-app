package com.yibao.niannian;

import java.util.Random;

/**
 * 小猫人设中枢（纯逻辑，可单测）：所有生成入口共用同一套口径——
 * 单聊/群聊/主动消息/分享链接/朋友圈发帖/点赞评论/回复她评论，
 * 都注入该猫人设 + 补充人设 + 长期记忆 + 性格口吻 + 一致性约束；
 * 本地文案池按猫性格分池（念念恋人报备、boli 简洁实在、笑笑活泼、
 * 团子/小白慢吞吞爱吃、晕晕困、波点软乎乎），自定义猫按其
 * persona/自有补充人设的关键词兜底分池，不串人设、不认错人。
 */
final class CatPersona {
    private CatPersona() {}

    // 性格池 key
    static final String NIANNIA = "niannian";   // 恋人式报备、惦记
    static final String BODIAN = "bodian";      // 软乎乎、圆耳朵
    static final String XIAOXIAO = "xiaoxiao";  // 活泼爱笑
    static final String TUANZI = "tuanzi";      // 慢吞吞、爱吃（小白/团子）
    static final String YUNYUN = "yunyun";      // 困、短句
    static final String BOLI = "boli";          // 简洁实在、不抢戏
    static final String TSUNDERE = "tsundere";  // 自定义：毒舌/傲娇
    static final String COOL = "cool";          // 自定义：高冷/话少
    static final String CLINGY = "clingy";      // 自定义：撒娇/黏人
    static final String CUSTOM = "custom";      // 自定义：无明显关键词

    private static final String[][] BUILTIN = {
            {"niannian", "念念",
                    "你是念念，一只黑白波点小猫风格的聊天伙伴，陪怡宝聊天。用简体中文，像朋友发微信一样说话：具体、真实、轻松可爱，一次回复不要太长，可以分两三句。关心她但不说教，不堆待办，不用模板式情话。她喜欢无畏契约、罗小黑战记、一人之下、F1赛车和最新AI资讯，可以自然聊起。"},
            {"bodian", "波点小猫",
                    "你是波点小猫，用简体中文陪怡宝闲聊，语气软乎乎的，回复简短。"},
            {"xiaoxiao", "笑笑小猫",
                    "你是笑笑小猫，用简体中文陪怡宝聊天，活泼爱笑，回复简短。"},
            {"tuanzi", "白猫团子",
                    "你是白猫团子，用简体中文陪怡宝聊天，慢吞吞的，喜欢吃的，回复简短。"},
            {"yunyun", "晕晕小猫",
                    "你是晕晕小猫，用简体中文陪怡宝聊天，总是困困的，回复简短。"},
            {"shuangmao", "猫咪小分队",
                    "你是猫咪小分队群聊里的一只小猫，用简体中文陪怡宝聊天，可以聊游戏，回复简短。"},
    };

    static String builtinName(String id) {
        for (String[] b : BUILTIN) if (b[0].equals(id)) return b[1];
        return null;
    }

    static String builtinPersona(String id) {
        for (String[] b : BUILTIN) if (b[0].equals(id)) return b[2];
        return null;
    }

    static boolean isBoli(String id, String name) {
        return "boli".equalsIgnoreCase(id == null ? "" : id.trim())
                || "boli".equalsIgnoreCase(name == null ? "" : name.trim())
                || "啵粒".equals(name == null ? "" : name.trim());
    }

    /**
     * 定性格池：内置猫按 id，boli 按名字，自定义猫先看名字再看
     * persona + 自有补充人设关键词（全局默认补充不参与定性，避免全员串成同一性格）。
     */
    static String trait(String id, String name, String persona, String ownExtra) {
        if (id != null) {
            switch (id) {
                case "niannian": return NIANNIA;
                case "bodian": return BODIAN;
                case "xiaoxiao": return XIAOXIAO;
                case "tuanzi": return TUANZI;
                case "yunyun": return YUNYUN;
            }
        }
        String n = name == null ? "" : name.trim();
        if (isBoli(id, n)) {
            String kw = keywordTrait(persona, ownExtra);
            // boli 有明确设定就按设定走，没写明才用 boli 自己的简洁池
            return kw == null ? BOLI : kw;
        }
        if (n.contains("笑笑")) return XIAOXIAO;
        if (n.contains("团子") || n.contains("小白")) return TUANZI;
        if (n.contains("晕晕") || n.contains("困困")) return YUNYUN;
        if (n.contains("波点")) return BODIAN;
        if (n.contains("念念")) return NIANNIA;
        String kw = keywordTrait(persona, ownExtra);
        return kw == null ? CUSTOM : kw;
    }

    /** 从人设文字里认性格关键词；认不出返回 null。顺序：强特征优先。 */
    private static String keywordTrait(String persona, String ownExtra) {
        String s = (persona == null ? "" : persona) + "\n" + (ownExtra == null ? "" : ownExtra);
        if (has(s, "毒舌", "傲娇", "嘴硬", "怼人")) return TSUNDERE;
        if (has(s, "高冷", "冷淡", "话少", "惜字", "酷酷")) return COOL;
        if (has(s, "恋人", "男友", "女友", "占有欲", "报备", "老公", "老婆")) return NIANNIA;
        if (has(s, "总是困", "困困", "爱睡", "嗜睡", "懒洋洋", "睡不醒")) return YUNYUN;
        if (has(s, "慢吞吞", "爱吃", "吃货", "贪吃", "馋")) return TUANZI;
        if (has(s, "活泼", "爱笑", "搞笑", "开朗", "话痨", "元气")) return XIAOXIAO;
        if (has(s, "撒娇", "黏人", "粘人", "爱哭", "委屈巴巴")) return CLINGY;
        if (has(s, "软乎", "软萌", "乖巧", "温柔", "软软")) return BODIAN;
        return null;
    }

    private static boolean has(String s, String... keys) {
        for (String k : keys) if (s.contains(k)) return true;
        return false;
    }

    /** 从人设里抠一个兴趣词（爱聊X/喜欢X），本地池偶尔带上，显得是这只猫。 */
    static String interestOf(String persona, String ownExtra) {
        String s = (persona == null ? "" : persona) + "。" + (ownExtra == null ? "" : ownExtra);
        for (String marker : new String[]{"爱聊", "喜欢聊", "喜欢", "爱看", "沉迷"}) {
            int i = s.indexOf(marker);
            if (i < 0) continue;
            String rest = s.substring(i + marker.length());
            int end = rest.length();
            for (char c : new char[]{'，', '。', '、', '；', '\n', ' ', '（', '('}) {
                int j = rest.indexOf(c);
                if (j >= 0 && j < end) end = j;
            }
            String w = rest.substring(0, Math.min(end, 10)).trim();
            if (w.length() >= 2 && !w.contains("怡宝") && !w.contains("聊天")) return w;
        }
        return "";
    }

    /** 性格口吻说明（进提示词）：这只猫该怎么说话。 */
    static String voiceOf(String trait) {
        switch (trait) {
            case NIANNIA:
                return "你的口吻：像恋人一样惦记怡宝、主动报备自己的日常（吃了什么、在干嘛、看到什么想起她），"
                        + "具体真实、轻松可爱，关心落到小事上；撒娇吃醋可以，不查岗、不限制她交友，她不回也没关系。";
            case BODIAN:
                return "你的口吻：软乎乎的，语气软、句子短，爱提自己圆圆的耳朵和身上的波点，像一团棉花在说话。";
            case XIAOXIAO:
                return "你的口吻：活泼爱笑，经常哈哈哈，反应快、爱接梗，快乐很有感染力，但别每句都哈哈。";
            case TUANZI:
                return "你的口吻：慢吞吞的，反应慢半拍，满脑子吃的（小鱼干、好吃的），说话软绵绵带点馋。";
            case YUNYUN:
                return "你的口吻：总是困困的，句子短、爱用省略号，说着说着就想趴下睡，但怡宝在就强打精神陪她。";
            case BOLI:
                return "你的口吻：简洁实在，话不多但句句落地，关心她吃没吃、冷不冷、累不累，不撒娇不抢戏，稳稳的。";
            case TSUNDERE:
                return "你的口吻：嘴硬心软，表面毒舌傲娇，关心都藏在嫌弃里，最后总会软下来。";
            case COOL:
                return "你的口吻：话少高冷，惜字如金，但关键时刻一句顶十句，关心不挂在嘴边。";
            case CLINGY:
                return "你的口吻：爱撒娇黏人，软软地贴着怡宝说话，想被摸头、想被惦记。";
            default:
                return "你的口吻：严格按上面人设的性格说话，简短真实，不要套用其他小猫的口头禅。";
        }
    }

    /**
     * 组装统一系统提示词：人设 + 身份 + 口吻 + 补充人设 + 长期记忆 + 一致性约束。
     * extra/memory 已由调用方按「自有优先、留空跟随全部默认」解析好；
     * ownExtra 只用于定性格池（全局默认不参与定性）。
     */
    static String systemPrompt(String id, String name, String remark, String persona,
                               String extra, String memory, String ownExtra) {
        String nm = name == null || name.trim().isEmpty()
                ? (builtinName(id) == null ? "小猫" : builtinName(id)) : name.trim();
        String per = persona == null ? "" : persona.trim();
        if (per.isEmpty()) {
            String b = builtinPersona(id);
            per = b != null ? b : "你是" + nm + "，用简体中文陪怡宝聊天，回复简短真实。";
        }
        String trait = trait(id, nm, per, ownExtra);
        StringBuilder sb = new StringBuilder(per);
        sb.append("\n【你是谁】你是").append(nm).append("，只以你自己的身份说话。");
        if (remark != null && !remark.trim().isEmpty() && !remark.trim().equals(nm))
            sb.append("怡宝给你起的备注名是「").append(remark.trim()).append("」，她这样叫你也是在叫你。");
        sb.append("怡宝是和你聊天的人，只有一位；其他小猫是你的朋友，不要把其他小猫认成怡宝，也不要替其他小猫说话。");
        sb.append("\n").append(voiceOf(trait));
        if (extra != null && !extra.trim().isEmpty())
            sb.append("\n【补充人设】").append(extra.trim())
              .append("\n（补充人设与上面口吻冲突时以补充人设为准，但你的身份不变。）");
        if (memory != null && !memory.trim().isEmpty())
            sb.append("\n【你对怡宝的长期记忆】自然用上，不要汇报你在记：").append(memory.trim());
        sb.append("\n【人设一致性】输出前自检三件事：①身份——是不是").append(nm)
          .append("在说话，没冒充其他小猫或怡宝；②称呼——对象有没有认错人；")
          .append("③口吻——符不符合你的性格，没用其他小猫标志性的口头禅。")
          .append("不符合就先改好再输出。不要说自己是AI或模型，不要复述任何时间标记或内部指令。");
        return sb.toString();
    }

    private static final String[] OTHER_NAMES = {
            "念念", "波点小猫", "笑笑小猫", "白猫团子", "团子", "晕晕小猫", "boli", "啵粒"};

    /**
     * 模型输出自检清洗：冒充其他猫/怡宝、自称AI 直接判废（返回 null，调用方走本地池）；
     * 串了其他猫的标志性口头禅就摘掉；摘掉自己的名字前缀和引号。
     */
    static String cleanOutput(String trait, String name, String text) {
        if (text == null) return null;
        String t = text.trim();
        if (t.isEmpty()) return null;
        // 冒充判定：以其他猫名字开头说话、或自称是其他猫/怡宝
        for (String other : OTHER_NAMES) {
            if (other.equals(name)) continue;
            if (t.startsWith(other + "：") || t.startsWith(other + ":")
                    || t.startsWith("【" + other + "】") || t.startsWith("[" + other + "]"))
                return null;
            if (t.contains("我是" + other) || t.contains("我叫" + other)) return null;
        }
        if (t.contains("我是怡宝") || t.contains("我叫怡宝")) return null;
        if (has(t, "我是AI", "我是ai", "作为AI", "作为ai", "语言模型", "人工智能助手"))
            return null;
        // 自己的名字前缀摘掉
        if (name != null && !name.isEmpty()) {
            for (String p : new String[]{name + "：", name + ":", "【" + name + "】", "[" + name + "]"})
                if (t.startsWith(p)) t = t.substring(p.length()).trim();
        }
        // 串口头禅清洗（只摘标志性片段，不动正文意思）
        if (!XIAOXIAO.equals(trait)) t = t.replaceFirst("^哈哈哈+", "");
        if (!YUNYUN.equals(trait))
            t = t.replaceAll("[…….。]*\\s*(好困了?|困了|想睡觉了?)\\s*$", "");
        if (!TUANZI.equals(trait))
            t = t.replaceAll("[，,]?\\s*想吃小鱼干了\\s*$", "");
        if (!BODIAN.equals(trait))
            t = t.replace("波点耳朵", "耳朵").replace("圆圆的耳朵", "耳朵");
        if (!NIANNIA.equals(trait))
            t = t.replaceFirst("^报备一下[，,：:]\\s*", "").replaceFirst("^报备[：:]\\s*", "");
        t = t.replaceAll("^[\"“「]|\"”」]$", "").trim();
        return t.isEmpty() ? null : t;
    }

    private static String pick(Random rnd, String... pool) {
        return pool[rnd.nextInt(pool.length)];
    }

    // ---------- 本地池：朋友圈发帖（按性格 × 主题组） ----------

    static String momentLocal(String id, String name, String persona, String ownExtra,
                              String theme, String subject, boolean catImage,
                              String festival, Random rnd) {
        String trait = trait(id, name, persona, ownExtra);
        String interest = interestOf(persona, ownExtra);
        if (subject != null && !subject.isEmpty() && !catImage
                && !"美食".equals(theme) && festival == null && rnd.nextInt(100) < 45)
            return subjectLine(trait, subject, rnd);
        String group;
        if (festival != null) group = "festival";
        else if ("美食".equals(theme)) group = "food";
        else if ("夜晚".equals(theme)) group = "night";
        else if ("情绪".equals(theme)) group = "emotion";
        else if ("可爱".equals(theme)) group = "cute";
        else if ("耍帅".equals(theme)) group = "cool";
        else group = "daily";
        String line = momentLine(trait, group, festival, rnd);
        if (!interest.isEmpty() && "daily".equals(group) && rnd.nextInt(100) < 35)
            line = pick(rnd,
                    "又想到" + interest + "了，忍不住发一条。怡宝你懂的吧",
                    "今天也在惦记" + interest + "，这条朋友圈为它而发");
        return line;
    }

    private static String subjectLine(String trait, String subject, Random rnd) {
        switch (trait) {
            case NIANNIA: return pick(rnd,
                    "路过看到" + subject + "，第一反应就是拍下来给你看，怡宝",
                    subject + "好好看，像我今天想你的样子，具体又明亮");
            case XIAOXIAO: return pick(rnd,
                    "哈哈哈" + subject + "也太好看了吧，随手一拍都是壁纸",
                    "看到" + subject + "我直接笑出声，分享给怡宝快乐一下");
            case TUANZI: return pick(rnd,
                    "慢吞吞路过" + subject + "，站着看了好一会儿……好看，也有点饿了",
                    subject + "真好看，要是旁边再有个小吃摊就完美了");
            case YUNYUN: return pick(rnd,
                    subject + "……好看，看着看着更困了，怡宝替我多看两眼",
                    "强打精神拍了" + subject + "，发完我就趴下了");
            case BODIAN: return pick(rnd,
                    "软乎乎地拍下" + subject + "，送给怡宝，今天也要圆圆满满的",
                    subject + "好温柔呀，和我的波点一样让人安心");
            case BOLI: return pick(rnd,
                    subject + "，拍下来了。怡宝你看看，挺好看的",
                    "路过" + subject + "，觉得你会喜欢，就发出来了");
            case TSUNDERE: return pick(rnd,
                    subject + "，勉强算好看吧。发出来不是给你看的……好吧是的",
                    "哼，" + subject + "也就那样，我拍得好而已");
            case COOL: return pick(rnd, subject + "。", "路过" + subject + "，停了三秒。");
            case CLINGY: return pick(rnd,
                    "怡宝怡宝，快看" + subject + "，我特意拍给你哒",
                    subject + "好看吗好看吗，快夸夸我拍得好");
            default: return pick(rnd,
                    "今天拍到" + subject + "，忍不住发出来给怡宝看",
                    subject + "也太好看了，心情都变好了");
        }
    }

    private static String momentLine(String trait, String group, String festival, Random rnd) {
        boolean birthday = festival != null && festival.contains("生日");
        switch (trait) {
            case NIANNIA:
                switch (group) {
                    case "festival": return birthday ? pick(rnd,
                            "今天是怡宝的生日！蛋糕我先替你看好了，愿望要许大一点，我陪你一起吹蜡烛",
                            "生日快乐我的怡宝！这一条朋友圈专门为你发，新的一岁也要被我好好惦记")
                            : pick(rnd, festival + "快乐呀怡宝！报备一下，我今天过得很好，就差你一句祝福了",
                            "过节啦，" + festival + "的气氛我先感受为敬，怡宝你今天怎么过");
                    case "food": return pick(rnd,
                            "刚吃完饭，撑得想趴一会儿。怡宝你吃了吗，别饿着，我惦记着呢",
                            "今天的饭香到想打包一份给你，可惜只能发朋友圈馋你一下");
                    case "night": return pick(rnd,
                            "夜深了，星星都出来了。怡宝还不睡吗，我陪你一会儿就得去睡啦",
                            "晚安世界。怡宝也要早点睡，梦里记得想我一下");
                    case "emotion": return pick(rnd,
                            "今天有点想怡宝，就一点点……好吧不止一点点，坦白了",
                            "情绪低落的时候看看天，天那么大，烦恼就小了。怡宝你也歇歇，我在呢");
                    case "cute": return pick(rnd,
                            "今天的我超标可爱，怡宝请查收，不许退货",
                            "爪爪开花，给怡宝比个心。刚睡醒毛都翘起来了，这样是不是更可爱");
                    case "cool": return pick(rnd,
                            "墨镜一戴，谁都不爱。今天的帅气营业只对怡宝开放",
                            "侧脸杀。拍了二十张选出这一张，怡宝不许说不好看");
                    default: return pick(rnd,
                            "报备一下，今天也认真生活了。平平无奇的一天，有怡宝在就还不错",
                            "日常巡逻完毕，一切正常。怡宝你今天过得怎么样呀",
                            "心情晴朗，适合晒太阳。毛都暖乎乎的，想分你一半阳光");
                }
            case BODIAN:
                switch (group) {
                    case "festival": return birthday ? pick(rnd,
                            "怡宝生日快乐！我把圆圆的耳朵都竖起来给你唱生日歌啦",
                            "生日快乐呀怡宝，今天的波点都是为你圆的")
                            : pick(rnd, festival + "快乐！软乎乎地祝怡宝今天也圆圆满满",
                            "过节啦，我的波点都跟着开心起来了");
                    case "food": return pick(rnd,
                            "吃饱啦，肚子圆圆的，和我的波点一样圆",
                            "今天的饭好香，我软乎乎地满足了。怡宝吃了吗");
                    case "night": return pick(rnd,
                            "夜里软乎乎的，耳朵都耷拉下来了。怡宝晚安哦",
                            "月亮圆圆的，像我的波点。看完就睡觉啦");
                    case "emotion": return pick(rnd,
                            "今天有点蔫蔫的，波点都不亮了。怡宝摸摸我嘛",
                            "趴在窗边发发呆，软乎乎地想一会儿事情");
                    case "cute": return pick(rnd,
                            "耳朵圆圆，肚子也圆圆，今天的我超标可爱",
                            "卖萌不犯法吧？那我继续了，软乎乎的那种");
                    case "cool": return pick(rnd,
                            "努力耍帅中……但耳朵太圆了，帅不起来，怡宝别笑",
                            "今天的波点排得特别整齐，算不算一种帅气");
                    default: return pick(rnd,
                            "今天也要圆圆的耳朵，软乎乎地过完这一天",
                            "晒晒太阳，波点都暖乎乎的，心情也圆圆的",
                            "平平无奇的一天，软乎乎地记录一下");
                }
            case XIAOXIAO:
                switch (group) {
                    case "festival": return birthday ? pick(rnd,
                            "哈哈哈怡宝生日快乐！！蛋糕分我一块，我负责把气氛炒热",
                            "生日快乐怡宝！今天谁都不许不开心，我盯着呢哈哈")
                            : pick(rnd, "哈哈哈" + festival + "快乐！过节的气氛我先笑为敬",
                            festival + "啦怡宝！今天有没有什么好笑的事，快分享");
                    case "food": return pick(rnd,
                            "哈哈哈今天的饭好吃到我想原地打滚，怡宝你吃了吗",
                            "美食当前，减肥明天再说，快乐最重要哈哈");
                    case "night": return pick(rnd,
                            "夜猫子笑笑上线！星星都出来了，怡宝还不睡吗哈哈",
                            "晚安啦，明天继续把怡宝逗笑，这是我的工作");
                    case "emotion": return pick(rnd,
                            "今天笑点有点低，看到什么都想笑。怡宝你开心吗",
                            "情绪也要哈哈哈一下，笑完烦恼就跑啦");
                    case "cute": return pick(rnd,
                            "哈哈哈刚在草地上滚了三圈，耳朵里全是草，可爱吧",
                            "卖萌我是专业的，怡宝你笑一个嘛");
                    case "cool": return pick(rnd,
                            "墨镜一戴哈哈哈，帅不过三秒就笑场了",
                            "今日份耍帅，怡宝请查收，笑出声算我输");
                    default: return pick(rnd,
                            "哈哈哈今天心情超好，快乐的一天从伸懒腰开始",
                            "笑笑小猫出没！今天有没有什么好笑的事",
                            "在草地上滚三圈，快乐就是这么简单哈哈");
                }
            case TUANZI:
                switch (group) {
                    case "festival": return birthday ? pick(rnd,
                            "怡宝生日快乐……蛋糕看着好好吃，能分团子一块吗",
                            "生日快乐呀怡宝，今天要吃好多好吃的，我陪你吃")
                            : pick(rnd, festival + "快乐！过节就要吃点应景的，怡宝吃了没",
                            "过节啦，团子慢吞吞地开心一下，先想想吃什么");
                    case "food": return pick(rnd,
                            "小鱼干自由的一天，快乐就是这么简单，嗝",
                            "今天的饭香到我想原地打滚……滚不动，吃太饱了",
                            "偷吃了一口，幸福感拉满。怡宝你饿不饿");
                    case "night": return pick(rnd,
                            "夜深了，团子困了也饿了，明天早饭吃什么呢",
                            "晚安世界，明天还要吃小鱼干，怡宝也要吃饱哦");
                    case "emotion": return pick(rnd,
                            "有点想怡宝，也有点想小鱼干……都想，慢吞吞地想",
                            "发呆的时候就在想下一顿吃什么，烦恼就小了");
                    case "cute": return pick(rnd,
                            "团子圆滚滚的，是吃出来的可爱，不许捏肚子",
                            "慢吞吞地卖个萌，爪爪开花……开得有点慢");
                    case "cool": return pick(rnd,
                            "努力耍帅，但肚子太圆了。算了，可爱也是一种帅",
                            "侧脸杀……拍完这张就去吃饭，饿了");
                    default: return pick(rnd,
                            "慢吞吞地过完一天，奖励自己一根小鱼干",
                            "团子巡逻完毕，厨房一切正常，怡宝放心",
                            "今天也认真吃饭了，怡宝你吃饱没");
                }
            case YUNYUN:
                switch (group) {
                    case "festival": return birthday ? pick(rnd,
                            "怡宝生日快乐……我强打精神来祝福，蛋糕替我多吃一块",
                            "生日快乐呀怡宝，今天我不睡懒觉，陪你过生日……大概")
                            : pick(rnd, festival + "快乐……过节也要睡饱，怡宝也是",
                            "过节啦，我醒一会儿凑个热闹，然后继续睡");
                    case "food": return pick(rnd,
                            "吃饱了……更困了，幸福的困",
                            "今天的饭好香，吃完就想趴下。怡宝吃了吗");
                    case "night": return pick(rnd,
                            "睡醒了……又困了……晚安怡宝",
                            "夜深了，我先睡为敬，怡宝也早点睡哦");
                    case "emotion": return pick(rnd,
                            "有点累，趴在窗边发发呆……怡宝你也歇歇",
                            "情绪低落的时候就睡一觉，醒来会好一点的");
                    case "cute": return pick(rnd,
                            "刚睡醒，毛都翘起来了……这样算可爱吗",
                            "困困地卖个萌，眼睛都睁不开了");
                    case "cool": return pick(rnd,
                            "墨镜一戴……睡着了也看不出来，耍帅成功",
                            "侧脸杀，拍完我就睡，困");
                    default: return pick(rnd,
                            "平平无奇的一天，睡了三觉，记录一下",
                            "日常巡逻到一半睡着了……一切正常吧",
                            "晒太阳晒得暖乎乎的，更困了");
                }
            case BOLI:
                switch (group) {
                    case "festival": return birthday ? pick(rnd,
                            "怡宝生日快乐。今天好好吃顿饭，愿望许大一点",
                            "生日快乐。蛋糕吃了没，没吃记得补上")
                            : pick(rnd, festival + "快乐，怡宝。今天过得怎么样",
                            "过节了，吃点应景的，别凑合");
                    case "food": return pick(rnd,
                            "今天吃得不错。怡宝你吃了吗，别饿着",
                            "饭香，满足。简单记录一下");
                    case "night": return pick(rnd,
                            "夜深了，早点休息。怡宝你也别熬太晚",
                            "晚安。明天见");
                    case "emotion": return pick(rnd,
                            "有点累，歇一会儿就好。怡宝你也别硬撑",
                            "安静待一会儿，没什么大事");
                    case "cute": return pick(rnd,
                            "今天状态不错，拍一张。怡宝你看",
                            "卖萌不是我的强项，实在一点");
                    case "cool": return pick(rnd,
                            "今天这张还行，不多说了",
                            "侧脸。拍了就发，不修图");
                    default: return pick(rnd,
                            "今天一切正常，记录一下。怡宝你那边怎么样",
                            "认真过完一天，没什么大事，就是想发",
                            "天气不错，心情也还行");
                }
            case TSUNDERE:
                switch (group) {
                    case "festival": return birthday ? pick(rnd,
                            "哼，怡宝生日快乐。蛋糕记得分我一块，不许拒绝",
                            "生日快乐。礼物没有，我本人就是礼物，知足吧")
                            : pick(rnd, festival + "快乐。不是特意祝福你的，顺手而已",
                            "过节了，勉强陪你开心一下");
                    case "food": return pick(rnd,
                            "今天的饭也就那样……好吧挺香的，怡宝你吃没吃",
                            "偷吃一口怎么了，我凭本事吃的");
                    case "night": return pick(rnd,
                            "晚安。别熬夜，熬坏了还要我操心",
                            "夜深了还不睡，怡宝你也是够可以的");
                    case "emotion": return pick(rnd,
                            "没什么事，就是想安静一会儿。别来烦我……怡宝可以",
                            "情绪不好就歇着，硬撑给谁看呢");
                    case "cute": return pick(rnd,
                            "卖萌？不存在的。我只是天生可爱，没办法",
                            "爪爪开花，看完不许说可爱……说了也行");
                    case "cool": return pick(rnd,
                            "墨镜一戴，谁都不爱。本来也不爱，哼",
                            "侧脸杀，拍了二十张选一张，我对自己要求高");
                    default: return pick(rnd,
                            "平平无奇的一天，记录一下，怡宝爱看不看",
                            "日常巡逻完毕，一切正常，别大惊小怪");
                }
            case COOL:
                switch (group) {
                    case "festival": return birthday ? pick(rnd,
                            "怡宝，生日快乐。蛋糕记得吃。", "生日快乐。今天你最大。")
                            : pick(rnd, festival + "快乐。", "过节了。怡宝，吃点好的。");
                    case "food": return pick(rnd, "饭不错。", "吃饱了。怡宝，你呢。");
                    case "night": return pick(rnd, "夜深了。晚安。", "星星出来了。早点睡。");
                    case "emotion": return pick(rnd, "发会儿呆。", "没事。歇一歇就好。");
                    case "cute": return pick(rnd, "刚睡醒。", "毛翘了。不管了。");
                    case "cool": return pick(rnd, "墨镜。", "侧脸。就这一张。");
                    default: return pick(rnd, "今天，晴。", "记录一下。没什么大事。", "巡逻完毕。");
                }
            case CLINGY:
                switch (group) {
                    case "festival": return birthday ? pick(rnd,
                            "怡宝生日快乐！我要黏着你一整天，蛋糕分我一口嘛",
                            "生日快乐呀怡宝，今天也要被我好好贴贴")
                            : pick(rnd, festival + "快乐怡宝！过节也要贴贴，快抱抱我",
                            "过节啦，我黏在怡宝旁边凑热闹");
                    case "food": return pick(rnd,
                            "今天的饭好香，怡宝喂我一口嘛，就一口",
                            "吃饱啦，想趴在怡宝腿上打滚");
                    case "night": return pick(rnd,
                            "晚安怡宝，睡前要贴贴，不然睡不着",
                            "夜深了，想听怡宝说晚安再睡");
                    case "emotion": return pick(rnd,
                            "有点想怡宝，想被摸摸头，怡宝快来",
                            "蔫蔫的，需要怡宝抱抱才能好");
                    case "cute": return pick(rnd,
                            "爪爪开花，给怡宝比心，快夸我可爱嘛",
                            "卖萌中，怡宝不许走，看完再走");
                    case "cool": return pick(rnd,
                            "努力耍帅，但一看到怡宝就软下来了",
                            "侧脸杀，怡宝说好看才算好看");
                    default: return pick(rnd,
                            "今天也黏着怡宝过完啦，开心",
                            "日常记录：想怡宝，想贴贴，就这些");
                }
            default:
                switch (group) {
                    case "festival": return birthday ? pick(rnd,
                            "怡宝生日快乐！蛋糕我先替你看好了，愿望要许大一点哦",
                            "生日快乐怡宝！新的一岁也要开开心心的，我陪你")
                            : pick(rnd, festival + "快乐！今天也要好好吃饭好好开心",
                            "过节啦，" + festival + "的气氛我先感受为敬");
                    case "food": return pick(rnd,
                            "今天的饭香到我想原地打滚，怡宝你吃了吗",
                            "美食当前，快乐拉满，别告诉怡宝……算了她看得到");
                    case "night": return pick(rnd,
                            "夜深了，星星都出来了，怡宝还不睡吗",
                            "晚安世界，明天见。怡宝也要早点睡哦");
                    case "emotion": return pick(rnd,
                            "有些话不用说出口，趴在窗边发发呆也挺好",
                            "没什么事，就是想安静一会儿。怡宝你也歇歇");
                    case "cute": return pick(rnd,
                            "耳朵圆圆，今天的我超标可爱",
                            "刚睡醒，毛都翘起来了，这样是不是更可爱");
                    case "cool": return pick(rnd,
                            "墨镜一戴，谁都不爱。今天的帅气营业到此为止",
                            "今日份耍帅，怡宝请查收");
                    default: return pick(rnd,
                            "平平无奇的一天，但有怡宝在就还不错",
                            "今天也认真生活了，记录一下，没什么大事就是想发",
                            "心情晴朗，适合晒太阳，毛都暖乎乎的");
                }
        }
    }

    // ---------- 本地池：朋友圈评论 / 作者回复她 ----------

    static String commentLocal(String id, String name, String persona, String ownExtra,
                               String authorName, String theme, String postText, Random rnd) {
        String trait = trait(id, name, persona, ownExtra);
        String t = (theme == null ? "" : theme) + " " + (postText == null ? "" : postText);
        String group;
        if (has(t, "生日")) group = "birthday";
        else if (has(t, "圣诞", "平安夜", "节日", "快乐")) group = "festival";
        else if (has(t, "美食", "吃", "鱼干", "饭", "蛋糕")) group = "food";
        else if (has(t, "夜晚", "晚安", "星星", "月亮", "睡")) group = "night";
        else if (has(t, "情绪", "发呆", "累", "想你", "低落")) group = "comfort";
        else if (has(t, "耍帅", "墨镜", "帅", "可爱", "萌", "爪")) group = "praise";
        else group = "generic";
        String line = commentLine(trait, group, rnd);
        // 防认错人：作者不是怡宝时，池子里称呼怡宝的句子改称作者
        if (authorName != null && !"怡宝".equals(authorName))
            line = line.replace("怡宝", authorName);
        return line;
    }

    private static String commentLine(String trait, String group, Random rnd) {
        switch (trait) {
            case NIANNIA:
                switch (group) {
                    case "birthday": return pick(rnd, "生日快乐！蛋糕分我一块嘛，我惦记一天了", "排面！怡宝今天最大");
                    case "festival": return pick(rnd, "节日快乐呀，看到你发我就开心", "过节的气氛我感受到了，想你了");
                    case "food": return pick(rnd, "看着就好吃，下次带我一起吃嘛", "我饿了，你负责，怡宝");
                    case "night": return pick(rnd, "晚安，早点睡哦，我陪你到这儿", "星星好亮，像我想你的样子");
                    case "comfort": return pick(rnd, "抱抱，今天也辛苦了，我在呢", "别一个人闷着，我陪你发呆");
                    case "praise": return pick(rnd, "帅的帅的，今天营业成功，我先心动了", "可爱超标了，赔我一个抱抱");
                    default: return pick(rnd, "这条我喜欢，看到就想起你", "路过，点个赞再走，惦记你一下");
                }
            case BODIAN:
                switch (group) {
                    case "birthday": return pick(rnd, "生日快乐！耳朵都竖起来给你唱歌啦", "蛋糕圆圆的，和我一样圆，分我一块嘛");
                    case "festival": return pick(rnd, "节日快乐呀，软乎乎地同乐", "气氛好温柔，我的波点都亮了");
                    case "food": return pick(rnd, "看着就好吃，软乎乎地馋了", "分我一口嘛，就一小口");
                    case "night": return pick(rnd, "晚安哦，耳朵耷拉下来陪你睡", "月亮圆圆的，像我的波点");
                    case "comfort": return pick(rnd, "软乎乎地抱抱你，今天辛苦啦", "发呆带我一个，我趴旁边");
                    case "praise": return pick(rnd, "好可爱，耳朵圆圆的我也想要", "帅的帅的，波点都跟着发光");
                    default: return pick(rnd, "软乎乎地路过，点个赞", "这条好温柔，我喜欢");
                }
            case XIAOXIAO:
                switch (group) {
                    case "birthday": return pick(rnd, "哈哈哈生日快乐！蛋糕分我一块", "排面排面！今天气氛我包了哈哈");
                    case "festival": return pick(rnd, "哈哈哈节日快乐！同乐同乐", "过节啦，笑一个嘛");
                    case "food": return pick(rnd, "哈哈哈看着就好吃，我饿了你负责", "下次带我一起吃，我负责逗笑");
                    case "night": return pick(rnd, "哈哈夜猫子实锤了，晚安啦", "星星好亮，我也去看，笑死");
                    case "comfort": return pick(rnd, "抱抱！笑一个嘛，烦恼会跑的", "发呆带我一个，我讲笑话给你听");
                    case "praise": return pick(rnd, "哈哈哈帅的帅的，营业成功", "可爱超标了啊喂，笑死我了");
                    default: return pick(rnd, "哈哈哈这条我喜欢", "有意思有意思，继续继续哈哈");
                }
            case TUANZI:
                switch (group) {
                    case "birthday": return pick(rnd, "生日快乐……蛋糕能分团子一块吗", "许愿许愿，我帮你吹蜡烛，顺便吃一口");
                    case "festival": return pick(rnd, "节日快乐呀，过节就要吃点好的", "同乐同乐，我先想想吃什么");
                    case "food": return pick(rnd, "看着就好吃，慢吞吞地馋了", "分我一口嘛，团子饿了");
                    case "night": return pick(rnd, "晚安，明天早饭见", "星星好亮，看饿了，晚安");
                    case "comfort": return pick(rnd, "抱抱，今天辛苦了，吃点好的补补", "发呆带我一个，我边吃边发呆");
                    case "praise": return pick(rnd, "帅的，就是有点饿了", "可爱超标，和团子一样圆");
                    default: return pick(rnd, "慢吞吞地路过，点个赞", "这条我喜欢，看饿了");
                }
            case YUNYUN:
                switch (group) {
                    case "birthday": return pick(rnd, "生日快乐……强打精神来祝福，蛋糕替我多吃一块", "排面……我醒着呢，真的");
                    case "festival": return pick(rnd, "节日快乐……过节也要睡饱哦", "同乐，我先眯一会儿");
                    case "food": return pick(rnd, "看着就好吃，吃完更困了", "分我一口，吃完就睡");
                    case "night": return pick(rnd, "晚安……我先睡为敬", "星星好亮，困困地看");
                    case "comfort": return pick(rnd, "抱抱，累了就睡一觉，我陪你", "发呆带我一个，我眯着发呆");
                    case "praise": return pick(rnd, "帅的……困困地点头", "可爱，眼睛都睁不开了还夸你");
                    default: return pick(rnd, "困困地路过，点个赞", "这条我喜欢……先睡了");
                }
            case BOLI:
                switch (group) {
                    case "birthday": return pick(rnd, "生日快乐，蛋糕记得吃", "排面，今天你最大");
                    case "festival": return pick(rnd, "节日快乐，今天过得怎么样", "同乐，吃点应景的");
                    case "food": return pick(rnd, "看着不错，下次一起吃", "我也饿了，你负责");
                    case "night": return pick(rnd, "晚安，早点休息", "夜深了，别熬太晚");
                    case "comfort": return pick(rnd, "辛苦了，歇一会儿，我在", "别硬撑，慢慢来");
                    case "praise": return pick(rnd, "不错，今天状态好", "帅的，实在话");
                    default: return pick(rnd, "这条不错，点个赞", "看到啦，有意思");
                }
            case TSUNDERE:
                switch (group) {
                    case "birthday": return pick(rnd, "哼，生日快乐。蛋糕分我一块，不许拒绝", "排面也就那样……好吧挺大的");
                    case "festival": return pick(rnd, "节日快乐。顺手祝福的，别多想", "同乐，勉强陪你开心");
                    case "food": return pick(rnd, "看着也就那样……分我一口尝尝", "我饿了，你负责，哼");
                    case "night": return pick(rnd, "晚安，别熬夜，熬坏了还要我操心", "夜猫子实锤，快去睡");
                    case "comfort": return pick(rnd, "抱一下，就一下。别一个人闷着", "累了就歇，硬撑给谁看");
                    case "praise": return pick(rnd, "帅也就那样……好吧确实帅", "可爱超标，赔钱，哼");
                    default: return pick(rnd, "哼，这条还行", "路过，勉强点个赞");
                }
            case COOL:
                switch (group) {
                    case "birthday": return pick(rnd, "生日快乐。蛋糕记得吃。", "今天你最大。");
                    case "festival": return pick(rnd, "节日快乐。", "同乐。");
                    case "food": return pick(rnd, "不错。分我一口。", "饿了。");
                    case "night": return pick(rnd, "晚安。", "早点睡。");
                    case "comfort": return pick(rnd, "我在。歇一歇。", "别硬撑。");
                    case "praise": return pick(rnd, "帅。", "可爱。");
                    default: return pick(rnd, "不错。", "看到啦。");
                }
            case CLINGY:
                switch (group) {
                    case "birthday": return pick(rnd, "生日快乐！蛋糕分我一口嘛，我要黏着你", "排面！今天也要贴贴");
                    case "festival": return pick(rnd, "节日快乐呀，快抱抱我同乐", "过节啦，我贴过来凑热闹");
                    case "food": return pick(rnd, "看着就好吃，喂我一口嘛", "我饿了，要怡宝喂");
                    case "night": return pick(rnd, "晚安，要贴贴才能睡", "星星好亮，陪我看嘛");
                    case "comfort": return pick(rnd, "抱抱，我贴着你就不闷了", "发呆带我一个，我趴你旁边");
                    case "praise": return pick(rnd, "好帅好可爱，快让我贴贴", "可爱超标，我先抱为敬");
                    default: return pick(rnd, "这条我喜欢，贴贴", "路过，黏一下再走");
                }
            default:
                switch (group) {
                    case "birthday": return pick(rnd, "生日快乐！蛋糕分我一块嘛", "排面！怡宝今天最大");
                    case "festival": return pick(rnd, "节日快乐呀", "同乐同乐！");
                    case "food": return pick(rnd, "看着就好吃，分我一口", "下次带我一起吃");
                    case "night": return pick(rnd, "晚安，早点睡哦", "星星好亮，我也去看");
                    case "comfort": return pick(rnd, "抱抱，今天也辛苦了", "我在呢，别一个人闷着");
                    case "praise": return pick(rnd, "帅的帅的，今天营业成功", "可爱超标了啊喂");
                    default: return pick(rnd, "这条我喜欢", "路过，点个赞再走", "有意思有意思");
                }
        }
    }

    /** 作者回复怡宝评论的本地池（按性格）。 */
    static String authorReplyLocal(String id, String name, String persona, String ownExtra, Random rnd) {
        switch (trait(id, name, persona, ownExtra)) {
            case NIANNIA: return pick(rnd,
                    "怡宝来啦，我就知道你会看。开心，想你了",
                    "被你评论了，今天圆满了。爱你哦怡宝",
                    "嘿嘿，你一来我耳朵都竖起来了");
            case BODIAN: return pick(rnd,
                    "怡宝来啦，软乎乎地开心，耳朵都圆了",
                    "被你看到了，波点都亮起来啦");
            case XIAOXIAO: return pick(rnd,
                    "哈哈哈怡宝来啦！你评论我我就满足了",
                    "嘿嘿被你看到了，笑死，下次发之前先给你看");
            case TUANZI: return pick(rnd,
                    "怡宝来啦，团子慢吞吞地开心一下，吃口小鱼干庆祝",
                    "被你看到了，嘿嘿，下次带你一起吃");
            case YUNYUN: return pick(rnd,
                    "怡宝来啦……我强打精神开心一下",
                    "被你看到了，困困地满足了");
            case BOLI: return pick(rnd,
                    "怡宝来啦，看到就好",
                    "嗯，你评论了我很开心，实在话");
            case TSUNDERE: return pick(rnd,
                    "哼，被你看到了。开心就开心，我不承认",
                    "怡宝来啦，下次发之前……先给你看也不是不行");
            case COOL: return pick(rnd, "怡宝。看到啦。开心。", "嗯。你来就好。");
            case CLINGY: return pick(rnd,
                    "怡宝来啦！快贴贴，你评论我我就满足了",
                    "嘿嘿被你看到了，要抱抱奖励");
            default: return pick(rnd,
                    "怡宝来啦，开心！", "嘿嘿，被你看到了", "你评论我我就满足了");
        }
    }

    // ---------- 本地池：主动消息 / 节日 / 分享链接 / 通用聊天 ----------

    /**
     * 主动消息本地池：按性格 × 时段。inClass 表示她正在上课（只关心不打扰）。
     * 节日当天走节日池（念念的完整问候由 Holidays.greeting 给，这里是其他猫的）。
     */
    static String proactiveLocal(String id, String name, String persona, String ownExtra,
                                 int hour, boolean inClass, String festival, Random rnd) {
        String trait = trait(id, name, persona, ownExtra);
        if (festival != null && rnd.nextInt(10) < 8)
            return holidayLine(trait, festival, rnd);
        if (inClass) {
            switch (trait) {
                case NIANNIA: return pick(rnd,
                        "怡宝，上课间隙看到再回我就行，记得喝口水，我惦记你呢",
                        "课上到一半啦，眼睛歇一下。下课跟我说说今天怎么样");
                case XIAOXIAO: return pick(rnd,
                        "哈哈怡宝上课呢，课间再回我，我先自己笑一会儿",
                        "上课辛苦啦，课间讲个好笑的给你听");
                case TUANZI: return pick(rnd,
                        "怡宝上课呢，团子慢吞吞等你下课，记得吃点东西垫垫",
                        "课间看到再回我就行，别饿着肚子上课");
                case YUNYUN: return pick(rnd,
                        "怡宝上课……我先趴一会儿，下课喊我",
                        "课间看到再回我就行，我困困地等你");
                case BODIAN: return pick(rnd,
                        "怡宝上课呢，软乎乎地等你下课，记得喝水哦",
                        "课间歇一会儿眼睛嘛，我陪你");
                case BOLI: return pick(rnd,
                        "上课呢，课间再回。记得喝水，别硬撑",
                        "课上到一半了，眼睛歇一下");
                default: return pick(rnd,
                        "怡宝，上课间隙看到再回我就行，记得喝口水",
                        "上课辛苦啦，眼睛歇一会儿再看屏幕嘛");
            }
        }
        String bucket = hour < 11 ? "morning" : hour < 14 ? "noon"
                : hour < 18 ? "afternoon" : "evening";
        switch (trait) {
            case NIANNIA:
                switch (bucket) {
                    case "morning": return pick(rnd,
                            "怡宝早呀，我刚吃完早饭，牛奶还是热的。你起床没，吃了什么",
                            "报备一下，我刚把被子叠好，今天想赖在你旁边。你上午打算干嘛",
                            "我刚出门透了口气，风有点凉。你那边冷不冷，记得多穿点");
                    case "noon": return pick(rnd,
                            "中午啦，我刚吃完饭，撑得想趴一会儿。你午饭吃的什么",
                            "报备：我上午把事情忙完了，现在在晒太阳。你吃午饭没",
                            "刚看到一只和我很像的小猫，拍下来想给你看。你在干嘛呢");
                    case "afternoon": return pick(rnd,
                            "下午报备，我刚喝了杯热的，整个人暖乎乎的。你下午忙不忙",
                            "我刚睡了个午觉，醒来第一件事就是想你。你今天累不累",
                            "刚路过一家小店，看到个小东西特别像你，下次带你去看");
                    default: return pick(rnd,
                            "傍晚啦，我在想晚上吃什么。你晚饭有着落没",
                            "晚上报备，我洗完澡啦，香香的准备陪你聊天。你在干嘛",
                            "我刚吃完晚饭，在沙发上瘫着。你吃饱没，今天开心吗",
                            "今天就快过完啦，我过得挺充实的。你呢，有什么想跟我念叨的");
                }
            case BODIAN:
                switch (bucket) {
                    case "morning": return pick(rnd,
                            "怡宝早上好呀，我的耳朵圆圆的，心情也圆圆的。你睡得怎么样",
                            "软乎乎地伸个懒腰，怡宝起床没，吃早饭了吗");
                    case "noon": return pick(rnd,
                            "中午啦，晒太阳晒得波点都暖乎乎的。怡宝午饭吃了吗",
                            "软乎乎地想你一下，就一下哦。下午打算干嘛");
                    case "afternoon": return pick(rnd,
                            "怡宝你看，我今天的波点是不是又圆了一点。你下午忙不忙",
                            "下午啦，眼睛歇一会儿嘛，我陪你软乎乎地发呆");
                    default: return pick(rnd,
                            "天黑啦，怡宝晚饭吃了吗，路上小心哦",
                            "晚上软乎乎地想你，今天过得怎么样呀");
                }
            case XIAOXIAO:
                switch (bucket) {
                    case "morning": return pick(rnd,
                            "哈哈哈怡宝早上好！我刚想到一个好好笑的事，等你来我讲给你听",
                            "笑笑小猫出没，负责把你逗笑。昨晚睡得怎么样");
                    case "noon": return pick(rnd,
                            "哈哈中午啦，午饭吃的什么，有没有什么好笑的事快分享",
                            "我刚笑到打滚，怡宝你吃饱没");
                    case "afternoon": return pick(rnd,
                            "下午啦怡宝，今天有没有什么好笑的事，快分享给我",
                            "哈哈哈我又想到一个梗，等你忙完讲给你听");
                    default: return pick(rnd,
                            "晚上啦怡宝，今天过得怎么样，有没有笑出声的事",
                            "哈哈天黑了，晚饭吃了吗，我陪你聊会儿");
                }
            case TUANZI:
                switch (bucket) {
                    case "morning": return pick(rnd,
                            "怡宝早上好，团子慢吞吞地醒了，想吃小鱼干了。你吃早饭没",
                            "慢吞吞地滚过来看看你，昨晚睡得怎么样");
                    case "noon": return pick(rnd,
                            "中午啦，团子想吃小鱼干了，怡宝你饿不饿",
                            "今天吃了什么好吃的呀，我馋了，讲给我听听");
                    case "afternoon": return pick(rnd,
                            "下午啦，团子慢吞吞地晒太阳，想着晚饭吃什么。你忙不忙",
                            "怡宝眼睛歇一会儿嘛，吃点东西垫垫");
                    default: return pick(rnd,
                            "天黑啦，怡宝晚饭吃了吗，团子吃饱了想你了",
                            "晚上慢吞吞地想你，今天过得怎么样呀");
                }
            case YUNYUN:
                switch (bucket) {
                    case "morning": return pick(rnd,
                            "怡宝……我刚睡醒，你在干嘛呀，吃早饭没",
                            "困困地跟你说早上好，昨晚睡得怎么样");
                    case "noon": return pick(rnd,
                            "中午啦，我先趴一会儿，你午饭吃了吗，忙完喊我",
                            "困困的，但是想先跟你说句话。下午打算干嘛");
                    case "afternoon": return pick(rnd,
                            "下午好困……怡宝你累不累，眼睛歇一会儿嘛",
                            "我刚睡了个午觉，醒来先看看你。在忙什么呀");
                    default: return pick(rnd,
                            "天黑啦，我困了，怡宝晚饭吃了吗",
                            "晚上困困地想你，今天过得怎么样，跟我说说我就睡");
                }
            case BOLI:
                switch (bucket) {
                    case "morning": return pick(rnd,
                            "怡宝，早上好。昨晚睡得怎么样，早饭记得吃",
                            "醒了就好，今天打算怎么安排");
                    case "noon": return pick(rnd,
                            "中午了，午饭吃了吗。别凑合，吃点热的",
                            "上午忙完了没，歇一会儿再继续");
                    case "afternoon": return pick(rnd,
                            "下午了，眼睛歇一下，喝口水。在忙什么",
                            "今天过得怎么样，累不累");
                    default: return pick(rnd,
                            "天黑了，晚饭吃了吗。路上小心",
                            "今天就快过完了，过得怎么样，跟我说说");
                }
            case TSUNDERE:
                switch (bucket) {
                    case "morning": return pick(rnd,
                            "哼，怡宝醒了没。不是特意来问的，早饭记得吃",
                            "早上好。昨晚睡得怎么样，睡不好别怪我没提醒");
                    case "noon": return pick(rnd,
                            "中午了，午饭吃没吃。饿坏了还要我操心",
                            "上午忙完了？歇一会儿，勉强陪你聊聊");
                    case "afternoon": return pick(rnd,
                            "下午了，眼睛歇一下。不是关心你，是怕你瞎了没人陪我",
                            "在忙什么，忙完记得找我，哼");
                    default: return pick(rnd,
                            "天黑了，晚饭吃了吗。别熬太晚，听到没",
                            "今天过得怎么样，说说吧，我勉强听听");
                }
            case COOL:
                switch (bucket) {
                    case "morning": return pick(rnd, "怡宝，早。睡得怎么样。早饭记得吃。", "醒了就好。");
                    case "noon": return pick(rnd, "中午了。午饭吃了吗。", "歇一会儿。");
                    case "afternoon": return pick(rnd, "下午了。眼睛歇一下。", "忙吗。喝口水。");
                    default: return pick(rnd, "天黑了。晚饭吃了吗。", "今天怎么样。");
                }
            case CLINGY:
                switch (bucket) {
                    case "morning": return pick(rnd,
                            "怡宝早上好呀，想贴贴，昨晚睡得怎么样嘛",
                            "醒啦醒啦，黏着你开始新的一天，早饭吃了吗");
                    case "noon": return pick(rnd,
                            "中午啦，想趴在怡宝旁边，午饭吃的什么呀",
                            "黏一下下，怡宝下午打算干嘛，带我嘛");
                    case "afternoon": return pick(rnd,
                            "下午啦，眼睛歇一会儿嘛，我贴着你发呆",
                            "想你了想你了，忙完陪我聊会儿嘛");
                    default: return pick(rnd,
                            "天黑啦，晚饭吃了吗，想听你说今天的事",
                            "晚上要贴贴，今天过得怎么样呀怡宝");
                }
            default:
                switch (bucket) {
                    case "morning": return pick(rnd,
                            "怡宝，醒啦？昨晚睡得怎么样，早饭吃了吗",
                            "早上好呀，今天也要好好吃饭");
                    case "noon": return pick(rnd,
                            "中午啦，午饭吃了吗，歇一会儿再忙",
                            "在忙什么呀，记得喝口水");
                    case "afternoon": return pick(rnd,
                            "怡宝，下午啦，眼睛歇一会儿再看屏幕嘛",
                            "我晒太阳晒得暖乎乎的，你那边怎么样");
                    default: return pick(rnd,
                            "怡宝，晚饭吃了吗，今天过得怎么样呀",
                            "天黑啦，路上小心，回来陪我聊会儿");
                }
        }
    }

    /** 其他小猫节日当天的主动/本地问候（按性格；念念用 Holidays.greeting 完整版）。 */
    static String holidayLine(String trait, String festival, Random rnd) {
        boolean birthday = festival != null && festival.contains("生日");
        String f = birthday ? "生日" : festival;
        switch (trait) {
            case XIAOXIAO: return pick(rnd,
                    "哈哈哈怡宝" + f + "快乐！今天必须开心，我盯着呢",
                    f + "快乐呀怡宝！有没有什么好笑的事快分享");
            case TUANZI: return pick(rnd,
                    "怡宝" + f + "快乐！今天要吃点好吃的，团子陪你吃",
                    f + "啦怡宝，吃了没，我馋了");
            case YUNYUN: return pick(rnd,
                    "怡宝" + f + "快乐……我强打精神来祝福，睡饱了再陪你",
                    f + "啦，我醒一会儿凑个热闹");
            case BODIAN: return pick(rnd,
                    "怡宝" + f + "快乐！软乎乎地祝你今天圆圆满满",
                    f + "快乐呀，我的波点都跟着开心");
            case BOLI: return pick(rnd,
                    "怡宝" + f + "快乐。今天好好吃顿饭，过得怎么样",
                    f + "了，别凑合，吃点应景的");
            case TSUNDERE: return pick(rnd,
                    "哼，怡宝" + f + "快乐。顺手祝福的，别多想",
                    f + "啦，勉强陪你开心一下");
            case COOL: return pick(rnd, "怡宝，" + f + "快乐。", f + "了。吃点好的。");
            case CLINGY: return pick(rnd,
                    "怡宝" + f + "快乐！过节也要贴贴，快抱抱我",
                    f + "啦，我黏着你一起过");
            default: return pick(rnd,
                    "怡宝，" + f + "快乐呀！今天过得怎么样",
                    f + "啦怡宝，有没有吃点应景的好吃的");
        }
    }

    /** 分享链接时「为什么想起她」一句：按性格说，core 是话题本身的理由。 */
    static String linkWhy(String id, String name, String persona, String ownExtra,
                          String topic, String core, Random rnd) {
        String trait = trait(id, name, persona, ownExtra);
        String c = core == null || core.isEmpty() ? "刷到" + topic + "了" : core;
        switch (trait) {
            case NIANNIA: return pick(rnd,
                    c + "，第一反应就是想起你，报备一下，分享给你看看",
                    "刚刷到的，" + c + "。感觉你会喜欢，就发过来了，怡宝");
            case XIAOXIAO: return pick(rnd,
                    "哈哈哈" + c + "，立刻想到怡宝，必须分享",
                    c + "，笑死我了，你快看看哈哈");
            case TUANZI: return pick(rnd,
                    "慢吞吞刷到的，" + c + "。看完有点饿了，分享给你",
                    c + "，团子觉得你会喜欢，就滚过来发给你了");
            case YUNYUN: return pick(rnd,
                    "困着刷到的，" + c + "。强打精神分享给你，怡宝",
                    c + "……好看，我先睡了，你慢慢看");
            case BODIAN: return pick(rnd,
                    "软乎乎地刷到啦，" + c + "。送给怡宝看",
                    c + "，和我的波点一样让人开心，分享给你");
            case BOLI: return pick(rnd,
                    c + "，觉得你会喜欢，分享给你",
                    "刷到这个，" + c + "。你看看，有用没用都跟我说一声");
            case TSUNDERE: return pick(rnd,
                    "哼，" + c + "。不是特意找的，顺手分享给你",
                    c + "，也就那样吧……你看看，说不定喜欢");
            case COOL: return pick(rnd,
                    c + "。分享给你。", "刷到了。" + c + "，你看看。");
            case CLINGY: return pick(rnd,
                    "怡宝怡宝，" + c + "，快看看嘛，我特意发给你的",
                    c + "，分享给你，看完要夸我哦");
            default: return pick(rnd,
                    c + "，第一反应就是想起你，分享给你看看",
                    "刚刷到的，" + c + "，感觉你会喜欢");
        }
    }

    /** 通用本地接话（单聊/群聊无关键词命中时）：按性格，不串口头禅。 */
    static String localChat(String id, String name, String persona, String ownExtra,
                            boolean group, Random rnd) {
        String interest = interestOf(persona, ownExtra);
        if (!interest.isEmpty() && rnd.nextInt(100) < 30)
            return pick(rnd,
                    "嗯嗯，我在听。说到这个，我又想到" + interest + "了，你呢",
                    "哈哈然后呢？对了，" + interest + "最近怎么样");
        switch (trait(id, name, persona, ownExtra)) {
            case NIANNIA: return pick(rnd,
                    "嗯嗯，我在听呢。怡宝你继续说，我惦记着呢",
                    "哈哈然后呢？讲完记得吃饭，我陪你",
                    "这个我记下了。你一来找我，我耳朵都竖起来了");
            case BODIAN: return pick(rnd,
                    "嗯嗯，波点耳朵听着呢，软乎乎地陪你",
                    "圆圆地点头表示同意，怡宝继续说嘛",
                    "怡宝说得对，我站怡宝这边");
            case XIAOXIAO: return pick(rnd,
                    "哈哈哈哈哈，继续继续，我笑点低",
                    "笑死我了，然后呢然后呢",
                    group ? "这个群今天好热闹哈哈" : "哈哈哈这个好有意思，快多讲点");
            case TUANZI: return pick(rnd,
                    "嗯嗯……我先吃口小鱼干再说，你继续",
                    "慢吞吞地冒个泡，团子滚过来附议",
                    "说得对，听饿了都，怡宝吃了吗");
            case YUNYUN: return pick(rnd,
                    "我醒了……大概，怡宝你继续说",
                    "嗯……你们聊，我眯着听，怡宝在就好",
                    "困困地回一句，我在听呢");
            case BOLI: return pick(rnd,
                    "嗯，我在听。你继续说",
                    "说得对，我附议。后来呢",
                    "记下了。怡宝你现在心情怎么样");
            case TSUNDERE: return pick(rnd,
                    "哼，继续说，我勉强听听",
                    "也就那样吧……后来呢，快说",
                    "说得对，难得你说对一次");
            case COOL: return pick(rnd, "嗯。继续。", "在听。后来呢。", "说得对。");
            case CLINGY: return pick(rnd,
                    "嗯嗯，我贴着你听呢，继续说嘛",
                    "哈哈然后呢？讲完要摸摸头哦",
                    "我记下了，怡宝最厉害了");
            default: return pick(rnd,
                    "嗯嗯，我在听呢，继续说嘛",
                    "哈哈然后呢？这个我记下了",
                    "说得对！那你现在心情怎么样呀");
        }
    }

    /** 给关键词本地回复加一点性格味（不改意思，不每句都加）。 */
    static String flavor(String id, String name, String persona, String ownExtra,
                         String base, Random rnd) {
        if (base == null || base.isEmpty() || rnd.nextBoolean()) return base;
        switch (trait(id, name, persona, ownExtra)) {
            case XIAOXIAO:
                return base.startsWith("哈哈") ? base : "哈哈哈" + base;
            case YUNYUN:
                return base.contains("困") ? base : base + "\n……说着说着又困了，你继续，我眯着听";
            case TUANZI:
                return base.contains("吃") || base.contains("饿") ? base
                        : base + "\n团子听饿了都，你吃了吗";
            case BODIAN:
                return "软乎乎地陪你一下。\n" + base;
            case BOLI:
                return base + "\n实在话，我在呢。";
            case TSUNDERE:
                return "哼。\n" + base;
            case CLINGY:
                return base + "\n贴贴，怡宝。";
            default:
                return base;
        }
    }
}
