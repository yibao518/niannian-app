package com.yibao.niannian;

import java.util.Calendar;
import java.util.Random;

/**
 * 小猫朋友圈引擎（纯逻辑，可单测）：
 * 主题挑选（节日优先，其次心情/耍帅/可爱/情绪/日常）、本地文案池、
 * 网上搜图关键词、每只猫错峰的下次发帖间隔、时间标签。
 * 文案生成优先走模型（MainActivity 调 chatAny），失败/无路由时用这里的池子。
 */
final class CatMoments {
    private CatMoments() {}

    /** 微信九宫格列数：1 张大图、2/4 张田字（2 列）、其余 3 列。 */
    static int momentGridCols(int n) {
        if (n <= 1) return 1;
        if (n == 2 || n == 4) return 2;
        return 3;
    }

    /** 他们发朋友圈配图张数 varied：多为 1-3 张，偶尔 4/6，极少 9，不每条单图也不每条九图。 */
    static int momentImageCount(Random rnd) {
        int r = rnd.nextInt(100);
        if (r < 45) return 1;
        if (r < 68) return 2;
        if (r < 84) return 3;
        if (r < 92) return 4;
        if (r < 97) return 6;
        return 9;
    }

    static final String[] THEMES = {"心情", "耍帅", "可爱", "情绪", "日常", "美食", "夜晚"};

    /** 今天是节日就发节日帖（每只猫当天至多一条节日帖由调用方控制），否则随机主题。 */
    static String pickTheme(long now, Random rnd, boolean holidayAlreadyPosted) {
        String fest = Holidays.festivalToday(now);
        if (fest != null && !holidayAlreadyPosted) return "节日:" + fest;
        int hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY);
        // 深夜/清晨偏情绪与夜晚，白天更活泼
        if ((hour >= 22 || hour < 6) && rnd.nextInt(100) < 55)
            return rnd.nextBoolean() ? "夜晚" : "情绪";
        return THEMES[rnd.nextInt(THEMES.length)];
    }

    /** 按人设选题：朋友圈主要围绕自己爱好，主题权重各走各的（节日主题可撞）。 */
    static String pickThemeFor(String trait, long now, Random rnd, boolean holidayAlreadyPosted) {
        String fest = Holidays.festivalToday(now);
        if (fest != null && !holidayAlreadyPosted) return "节日:" + fest;
        String[] pool;
        switch (trait == null ? "" : trait) {
            case CatPersona.XIAOXIAO: pool = new String[]{"搞笑", "搞笑", "日常", "心情", "可爱"}; break;
            case CatPersona.TUANZI: pool = new String[]{"美食", "美食", "恋爱日常", "日常", "可爱"}; break;
            case CatPersona.YUNYUN: pool = new String[]{"夜晚", "夜晚", "音乐", "情绪", "日常"}; break;
            case CatPersona.BOLI: pool = new String[]{"治愈日常", "治愈日常", "日常", "美食", "心情"}; break;
            case CatPersona.BODIAN: pool = new String[]{"手工", "日常", "可爱", "心情", "美食"}; break;
            case CatPersona.NIANNIA: pool = new String[]{"日常", "心情", "情绪", "夜晚", "美食"}; break;
            case CatPersona.COOL: pool = new String[]{"街景", "夜晚", "日常", "情绪"}; break;
            case CatPersona.TSUNDERE: pool = new String[]{"游戏", "日常", "耍帅", "心情"}; break;
            case CatPersona.CLINGY: pool = new String[]{"可爱", "美食", "日常", "心情"}; break;
            default: pool = THEMES; break;
        }
        int hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY);
        if (CatPersona.YUNYUN.equals(trait) && (hour >= 22 || hour < 6))
            return rnd.nextBoolean() ? "夜晚" : "音乐";
        return pool[rnd.nextInt(pool.length)];
    }

    /** 按人设定配图角度：同节日也换画面（念念浪漫、小白吃食、笑笑搞怪、boli 治愈…）。 */
    static ImagePlan planImageFor(String trait, String theme, Random rnd) {
        if (theme != null && theme.startsWith("节日:")) {
            switch (trait == null ? "" : trait) {
                case CatPersona.TUANZI: return pick(rnd, new String[][]{
                        {"festival food table dinner", "节日餐桌和好吃的"},
                        {"sweet dumplings festival food", "应景的节日小吃"}});
                case CatPersona.XIAOXIAO: return pick(rnd, new String[][]{
                        {"funny festival decoration street", "搞怪的节日装饰"},
                        {"colorful festival balloons funny", "彩色节日气球"}});
                case CatPersona.BOLI: return pick(rnd, new String[][]{
                        {"cozy festival home decoration", "家里温馨的节日小角落"},
                        {"festival tea table cozy", "节日茶桌小确幸"}});
                case CatPersona.YUNYUN: return pick(rnd, new String[][]{
                        {"festival night lights sky", "节日夜空和灯火"},
                        {"lanterns night festival sky", "夜空下的花灯"}});
                case CatPersona.BODIAN: return pick(rnd, new String[][]{
                        {"handmade festival decoration craft", "手工做的节日小装饰"},
                        {"soft festival lights bokeh", "软软的节日光斑"}});
                case CatPersona.NIANNIA: return pick(rnd, new String[][]{
                        {"romantic festival lights evening", "浪漫的节日灯火"},
                        {"festival fireworks couple silhouette", "烟花下的剪影"}});
                default: break;
            }
        }
        switch (theme == null ? "" : theme) {
            case "搞笑": return pick(rnd, new String[][]{
                    {"funny street moment candid", "街头搞笑瞬间"},
                    {"funny animal moment", "搞笑动物瞬间"}});
            case "恋爱日常": return pick(rnd, new String[][]{
                    {"couple cafe date table", "约会咖啡馆桌面"},
                    {"two cups coffee heart latte", "两杯咖啡和拉花"}});
            case "音乐": return pick(rnd, new String[][]{
                    {"headphones night music city", "夜里戴耳机听歌"},
                    {"vinyl record player cozy", "黑胶唱片机"}});
            case "治愈日常": return pick(rnd, new String[][]{
                    {"journal scrapbook desk cozy", "手账和桌面小角落"},
                    {"morning sunlight plant window", "窗边晨光和绿植"}});
            case "手工": return pick(rnd, new String[][]{
                    {"knitting yarn handmade craft", "编织毛线和手工"},
                    {"handmade polka dot fabric", "波点布料手工"}});
            case "街景": return pick(rnd, new String[][]{
                    {"city street photography evening", "傍晚街景摄影"},
                    {"old street alley light shadow", "老街光影"}});
            case "游戏": return pick(rnd, new String[][]{
                    {"gaming setup desk neon", "游戏桌面"},
                    {"model figure collection shelf", "模型手办架"}});
            default: return planImage(theme, rnd);
        }
    }

    /** 一次配图计划：搜图关键词 + 中文主体描述（给文案对齐用）+ 是否猫图。 */
    static final class ImagePlan {
        final String query; final String subject; final boolean cat;
        ImagePlan(String q, String sub, boolean c) { query = q; subject = sub; cat = c; }
    }

    // 猫图只占约 25%，其余按主题搜非猫图（怡宝：不要全部都发猫咪）
    static final int CAT_IMAGE_PERCENT = 25;

    private static ImagePlan pick(Random rnd, String[][] pool) {
        String[] e = pool[rnd.nextInt(pool.length)];
        return new ImagePlan(e[0], e[1], e.length > 2);
    }

    /** 按主题定配图：先抽猫/非猫，再从对应池子里选主体，文案随后按主体写。 */
    static ImagePlan planImage(String theme, Random rnd) {
        boolean cat = rnd.nextInt(100) < CAT_IMAGE_PERCENT;
        if (theme != null && theme.startsWith("节日:")) {
            String f = theme.substring(3);
            if (f.contains("圣诞") || f.contains("平安夜"))
                return cat ? pick(rnd, new String[][]{{"christmas cat", "圣诞小猫", "cat"}})
                    : pick(rnd, new String[][]{
                        {"christmas tree lights night", "圣诞树和彩灯"},
                        {"christmas market street", "圣诞市集街景"},
                        {"christmas ornaments decoration", "圣诞装饰"},
                        {"christmas cookies gingerbread", "圣诞姜饼饼干"},
                        {"snowy christmas village", "雪夜小镇"}});
            if (f.contains("生日"))
                return pick(rnd, new String[][]{
                    {"birthday cake candles", "生日蛋糕和蜡烛"},
                    {"birthday balloons party", "生日气球派对"},
                    {"birthday gift box ribbon", "生日礼物盒"}});
            if (f.contains("春节") || f.contains("除夕") || f.contains("元旦") || f.contains("跨年"))
                return pick(rnd, new String[][]{
                    {"new year fireworks celebration", "跨年烟花"},
                    {"red lanterns festival night", "红灯笼夜景"},
                    {"chinese new year decorations", "新春装饰"}});
            if (f.contains("中秋") || f.contains("元宵"))
                return pick(rnd, new String[][]{
                    {"full moon night", "圆月夜空"},
                    {"lantern festival lights", "花灯夜景"},
                    {"mooncake tea table", "月饼和茶"}});
            if (f.contains("端午")) return pick(rnd, new String[][]{
                {"dragon boat festival", "龙舟"}, {"zongzi rice dumpling", "粽子"}});
            if (f.contains("七夕") || f.contains("情人"))
                return cat ? pick(rnd, new String[][]{{"cat flowers love", "抱着花的猫", "cat"}})
                    : pick(rnd, new String[][]{
                        {"roses bouquet flowers", "玫瑰花束"},
                        {"couple sunset silhouette", "夕阳下的剪影"},
                        {"heart shaped lights bokeh", "心形光斑"}});
            if (f.contains("万圣"))
                return cat ? pick(rnd, new String[][]{{"halloween cat pumpkin", "南瓜旁的猫", "cat"}})
                    : pick(rnd, new String[][]{
                        {"halloween pumpkin lantern", "万圣节南瓜灯"},
                        {"halloween decorations night", "万圣节装饰夜景"}});
            if (f.contains("儿童"))
                return cat ? pick(rnd, new String[][]{{"cute kitten playing", "玩耍的小猫", "cat"}})
                    : pick(rnd, new String[][]{
                        {"colorful balloons sky", "彩色气球"},
                        {"ice cream colorful", "彩色冰淇淋"},
                        {"paper plane sky", "纸飞机和蓝天"}});
            if (f.contains("国庆")) return pick(rnd, new String[][]{
                {"fireworks night sky", "夜空烟花"}, {"city skyline night lights", "城市夜景"}});
            return pick(rnd, new String[][]{
                {"celebration party lights", "派对彩灯"}, {"festival street lights", "节日街景"}});
        }
        switch (theme == null ? "" : theme) {
            case "耍帅":
                return cat ? pick(rnd, new String[][]{{"cool cat sunglasses", "戴墨镜耍帅的猫", "cat"}})
                    : pick(rnd, new String[][]{
                        {"sunglasses street style", "墨镜街头风"},
                        {"motorcycle night street", "夜晚的机车"},
                        {"city street neon night", "霓虹街道夜景"},
                        {"leather jacket fashion street", "街头时尚穿搭"},
                        {"sports car night city", "夜色里的跑车"}});
            case "可爱":
                return cat ? pick(rnd, new String[][]{{"cute kitten", "可爱小猫", "cat"}})
                    : pick(rnd, new String[][]{
                        {"cute plush toy", "毛绒玩偶"},
                        {"strawberry cake dessert", "草莓蛋糕"},
                        {"small flowers pastel", "粉嫩小花"},
                        {"cute stationery desk", "可爱文具桌面"},
                        {"bubble tea cute cafe", "奶茶和咖啡馆"}});
            case "情绪":
                return cat ? pick(rnd, new String[][]{{"cat looking window rain", "窗边看雨的猫", "cat"}})
                    : pick(rnd, new String[][]{
                        {"rain window city lights", "雨窗和城市灯光"},
                        {"sunset sea horizon", "海边落日"},
                        {"empty street evening", "傍晚的空街道"},
                        {"clouds sky evening", "傍晚的云"},
                        {"train window scenery", "火车窗外的风景"}});
            case "美食":
                return pick(rnd, new String[][]{
                    {"delicious food table", "一桌美食"},
                    {"ramen bowl steam", "热气腾腾的拉面"},
                    {"coffee latte art cafe", "咖啡拉花"},
                    {"dessert cake cafe", "咖啡馆甜点"},
                    {"hot pot dinner", "热闹的火锅"},
                    {"fresh fruit market", "水果摊"}});
            case "夜晚":
                return cat ? pick(rnd, new String[][]{{"cat moon night silhouette", "月夜里的猫", "cat"}})
                    : pick(rnd, new String[][]{
                        {"night stars moon", "星空和月亮"},
                        {"city night skyline", "城市夜景"},
                        {"street lights night road", "夜路灯光"},
                        {"milky way mountains", "山间银河"}});
            case "心情":
                return cat ? pick(rnd, new String[][]{{"cat sunshine relaxing", "晒太阳的猫", "cat"}})
                    : pick(rnd, new String[][]{
                        {"sunshine park green trees", "阳光下的公园"},
                        {"blue sky white clouds", "蓝天白云"},
                        {"flowers garden spring", "花园里的花"},
                        {"beach sea sunshine", "阳光海滩"},
                        {"morning coffee sunlight window", "窗边晨光咖啡"}});
            default:
                return cat ? pick(rnd, new String[][]{{"cute cat daily life", "日常小猫", "cat"}})
                    : pick(rnd, new String[][]{
                        {"city street daily life", "城市街道日常"},
                        {"cozy room window plant", "温馨房间一角"},
                        {"book coffee table cozy", "书和咖啡"},
                        {"autumn leaves street", "秋日落叶街道"},
                        {"mountain lake landscape", "山湖风景"}});
        }
    }

    /** 兼容旧调用：随机计划的关键词。 */
    static String imageQuery(String theme) { return planImage(theme, new Random()).query; }

    /** 约 65% 带图，其余纯文字，图文混排自然。节日帖必带图尝试。 */
    static boolean wantsImage(String theme, Random rnd) {
        if (theme != null && theme.startsWith("节日:")) return true;
        return rnd.nextInt(100) < 65;
    }

    /**
     * 下次发帖间隔：每只猫 7-16 小时随机（约每天 1-2 条），
     * 用联系人 id 哈希错峰，避免整点齐发刷屏。
     */
    static long nextIntervalMs(String contactId, Random rnd) {
        long base = (7 + rnd.nextInt(10)) * 3600_000L;          // 7-16 小时
        long jitter = Math.abs((contactId == null ? 0 : contactId.hashCode()) % 47) * 60_000L;
        return base + jitter + rnd.nextInt(1800) * 1000L;
    }

    /** 首次启用时各猫的首次到期偏移：0.5-6 小时错开，不一打开就刷屏。 */
    static long firstDelayMs(String contactId, Random rnd) {
        long hash = Math.abs((contactId == null ? 0 : contactId.hashCode()) % 330);
        return (30 + hash + rnd.nextInt(30)) * 60_000L;
    }

    static String timeLabel(long ts, long now) {
        if (ts <= 0L) return "时间未知";
        Calendar a = Calendar.getInstance(); a.setTimeInMillis(ts);
        Calendar b = Calendar.getInstance(); b.setTimeInMillis(now);
        // 未来时间不冒充“刚刚”；直接显示它落盘的日期，时间本身不改。
        if (ts > now + 5 * 60_000L) {
            String date = (a.get(Calendar.MONTH) + 1) + "月" + a.get(Calendar.DAY_OF_MONTH) + "日";
            return a.get(Calendar.YEAR) == b.get(Calendar.YEAR)
                    ? date : a.get(Calendar.YEAR) + "年" + date;
        }
        long diff = Math.max(0, now - ts);
        long min = diff / 60_000L;
        if (min < 1) return "刚刚";
        if (min < 60) return min + "分钟前";
        long hour = min / 60;
        boolean sameDay = a.get(Calendar.YEAR) == b.get(Calendar.YEAR)
                && a.get(Calendar.DAY_OF_YEAR) == b.get(Calendar.DAY_OF_YEAR);
        if (sameDay) return hour + "小时前";
        b.add(Calendar.DAY_OF_YEAR, -1);
        boolean yesterday = a.get(Calendar.YEAR) == b.get(Calendar.YEAR)
                && a.get(Calendar.DAY_OF_YEAR) == b.get(Calendar.DAY_OF_YEAR);
        if (yesterday) return "昨天";
        String date = (a.get(Calendar.MONTH) + 1) + "月" + a.get(Calendar.DAY_OF_MONTH) + "日";
        return a.get(Calendar.YEAR) == b.get(Calendar.YEAR)
                ? date : a.get(Calendar.YEAR) + "年" + date;
    }

    /** 给模型的发帖指令（人设由调用方拼在前面）。 */
    static String modelPrompt(String theme, long now) { return modelPrompt(theme, now, null); }

    static String modelPrompt(String theme, long now, ImagePlan plan) {
        return modelPrompt(theme, now, plan, null);
    }

    static String modelPrompt(String theme, long now, ImagePlan plan, String authorName) {
        return modelPrompt(theme, now, plan, authorName, false, false);
    }

    /**
     * niannian=作者是念念（男朋友，可以自然想起她）；recentCue=他上一条
     * 已提过她，这条只说自己。其他小猫默认不提怡宝、不对她喊话。
     */
    static String modelPrompt(String theme, long now, ImagePlan plan, String authorName,
                              boolean niannian, boolean recentCue) {
        return modelPrompt(theme, now, plan, authorName, niannian, recentCue, null, null);
    }

    /** tarotNote：念念抽牌牌意（爱好方向+基调）；angle：这人的人设爱好角度。 */
    static String modelPrompt(String theme, long now, ImagePlan plan, String authorName,
                              boolean niannian, boolean recentCue,
                              String tarotNote, String angle) {
        String fest = Holidays.festivalToday(now);
        StringBuilder sb = new StringBuilder();
        if (authorName != null && !authorName.isEmpty())
            sb.append("你是").append(authorName).append("，以你自己的性格口吻发这条朋友圈，")
              .append("不要冒充其他人、不用其他人的口头禅。");
        sb.append("你现在要发一条朋友圈（不是聊天回复）。主题：").append(theme).append("。");
        if (angle != null && !angle.isEmpty()) sb.append(angle)
            .append("围绕你的爱好或当下感受发都可以，核心是符合你的人设、自然；主题和别人撞了没关系，角度和措辞必须是你自己的。");
        if (tarotNote != null && !tarotNote.isEmpty()) sb.append(tarotNote);
        if (fest != null) sb.append("今天是").append(fest).append("，自然带到节日气氛。");
        if (plan != null) sb.append("这条朋友圈配图是：").append(plan.subject)
            .append("。文案要和配图对应，围绕配图写，不要写和配图无关的东西")
            .append(plan.cat ? "。" : "，配图里没有猫，不要提猫出现在图里。");
        sb.append("只输出朋友圈正文，1-3句，口语化，像真人随手发的；");
        if (!niannian) {
            sb.append("【自然发圈·硬规则】不要提怡宝的名字，不要对着她喊话，")
              .append("不要预设她会怎样（不许「怡宝要是…肯定又要…」「怡宝快…呀」），")
              .append("也不要用「你」对着读者说话。就自然分享你自己的日常、见闻和心情，")
              .append("像真朋友圈一样，读者是谁不重要；");
        } else if (recentCue) {
            sb.append("【自然发圈·硬规则】你上一条朋友圈已经提过怡宝了，这条不要再提她，")
              .append("只分享你自己的日常、见闻和心情；不要预设她正在做什么、什么状态；");
        } else {
            sb.append("【自然发圈·硬规则】你是怡宝的男朋友，可以自然想起她——")
              .append("比如看到好吃的想带她去、路过某处想起她说过的话——但要自然，")
              .append("不能硬 cue：不要每条都提她，不要喊话式「怡宝快…呀」「怡宝请查收」，")
              .append("不要预设她正在做什么、什么状态。提不提她都行，")
              .append("大多数时候只分享你自己的日常、见闻和心情就很好；");
        }
        sb.append("你是人，名字带小猫只是昵称，不许自称猫、不许提自己的耳朵尾巴爪子，")
          .append("过人的日常：上学上班、出门、吃饭、和朋友约玩。");
        sb.append("不要标题、不要引号、不要话题标签堆砌（至多一个），")
          .append("不要复述任何时间标记，不要说自己是AI或模型。");
        return sb.toString();
    }

    /** 本地文案池：按猫性格分池（CatPersona），主题只定大方向，口吻归每只猫自己。 */
    static String localText(String contactId, String theme, Random rnd) {
        return localText(contactId, theme, rnd, null);
    }

    static String localText(String contactId, String theme, Random rnd, ImagePlan plan) {
        return localText(contactId, null, null, null, theme, rnd, plan);
    }

    static String localText(String contactId, String name, String persona, String ownExtra,
                            String theme, Random rnd, ImagePlan plan) {
        return localText(contactId, name, persona, ownExtra, theme, rnd, plan, false);
    }

    static String localText(String contactId, String name, String persona, String ownExtra,
                            String theme, Random rnd, ImagePlan plan, boolean recentCue) {
        return localText(contactId, name, persona, ownExtra, theme, rnd, plan,
                recentCue, null, null, null);
    }

    static String localText(String contactId, String name, String persona, String ownExtra,
                            String theme, Random rnd, ImagePlan plan, boolean recentCue,
                            java.util.List<String> recentTexts,
                            java.util.List<String> recentSubjects, String tarotMood) {
        String festival = theme != null && theme.startsWith("节日:")
                ? theme.substring(3) : null;
        return CatPersona.momentLocal(contactId, name, persona, ownExtra, theme,
                plan == null ? null : plan.subject, plan != null && plan.cat,
                festival, rnd, recentCue, recentTexts, recentSubjects, tarotMood);
    }

    /** 每帖随机评论的小猫数 0-2（确定性，同一帖不反复变）。 */
    static int commentCount(String postId, int candidates) {
        if (candidates <= 0) return 0;
        return Math.min(candidates, ((postId + "|comments").hashCode() & Integer.MAX_VALUE) % 3);
    }

    /** 给模型的评论指令：贴合帖子与评论猫人设（人设由调用方拼），作者/评论者/怡宝分清。 */
    static String commentPrompt(String authorName, String commenterName, String theme,
                                String postText, String replyTo) {
        return commentPrompt(authorName, commenterName, theme, postText, replyTo, null);
    }

    /** tarotNote：念念回复抽牌牌意，化进回复语气，不报牌名。 */
    static String commentPrompt(String authorName, String commenterName, String theme,
                                String postText, String replyTo, String tarotNote) {
        StringBuilder sb = new StringBuilder();
        boolean authorIsYibao = "怡宝".equals(authorName);
        if (replyTo != null) {
            sb.append("你是").append(commenterName).append("，以你自己的性格口吻说话，")
              .append("不用其他人的口头禅。");
            if (commenterName != null && commenterName.equals(authorName))
                sb.append("这是你自己发的朋友圈，原文：「").append(postText).append("」。");
            else
                sb.append("这条朋友圈的作者是").append(authorName)
                  .append("，原文：「").append(postText).append("」。");
            sb.append("怡宝在评论区回复了你：「").append(replyTo).append("」。");
            sb.append("以你自己的口吻回复怡宝一句，亲切自然。被回复的人是怡宝，可以称呼怡宝，不要把作者认成怡宝。");
        } else if (authorIsYibao) {
            sb.append("你是").append(commenterName).append("，以你自己的性格口吻说话，")
              .append("不用其他人的口头禅。这条朋友圈是怡宝本人发的");
            if (theme != null && !theme.isEmpty()) sb.append("（主题：").append(theme).append("）");
            sb.append("，原文：「").append(postText).append("」。你在评论区回怡宝一句，")
              .append("称呼对象就是怡宝本人。");
        } else {
            sb.append("你是").append(commenterName).append("，以你自己的性格口吻说话，")
              .append("不用其他人的口头禅。这条朋友圈的作者是")
              .append(authorName).append("，不是怡宝发的，怡宝只是围观者。");
            if (theme != null && !theme.isEmpty()) sb.append("（主题：").append(theme).append("）");
            sb.append("原文：「").append(postText).append("」。你在评论区回作者")
              .append(authorName).append("一句。");
            sb.append("称呼对象只能是作者").append(authorName)
              .append("，绝对不要称呼怡宝，不要把作者认成怡宝，")
              .append("评论就自然接作者的话，不要围着怡宝转。");
        }
        if (tarotNote != null && !tarotNote.isEmpty()) sb.append(tarotNote);
        sb.append("你是人，名字带小猫只是昵称，不许自称猫、不许提自己的耳朵尾巴爪子。");
        sb.append("评论要自然，像朋友随手评的，不要硬 cue 任何人，")
          .append("不要喊话式「快…呀」，不要预设怡宝正在做什么、什么状态。");
        sb.append("只输出评论正文，一句话，不超过40字，口语化，像朋友随手评的；")
          .append("贴合帖子内容，不要复述帖子原文，不要标题引号，不要复述任何时间标记，不要说自己是AI或模型。");
        return sb.toString();
    }

    /** 本地评论池：按评论猫性格分池，模型不可用时兜底；防认错人在 CatPersona 里做。 */
    static String localComment(String contactId, String authorName, String theme, String postText, Random rnd) {
        return localComment(contactId, null, null, null, authorName, theme, postText, rnd);
    }

    static String localComment(String contactId, String name, String persona, String ownExtra,
                               String authorName, String theme, String postText, Random rnd) {
        return CatPersona.commentLocal(contactId, name, persona, ownExtra,
                authorName, theme, postText, rnd);
    }

    static String localCommentTarot(String contactId, String name, String persona, String ownExtra,
                                    String authorName, String theme, String postText,
                                    Random rnd, String tarotMood) {
        return CatPersona.commentLocalTarot(contactId, name, persona, ownExtra,
                authorName, theme, postText, rnd, tarotMood);
    }

    /** 作者回复怡宝评论的本地池（按作者性格）。 */
    static String localAuthorReply(String contactId, Random rnd) {
        return localAuthorReply(contactId, null, null, null, rnd);
    }

    static String localAuthorReply(String contactId, String name, String persona,
                                   String ownExtra, Random rnd) {
        return CatPersona.authorReplyLocal(contactId, name, persona, ownExtra, rnd);
    }

    static String localAuthorReplyTarot(String contactId, String name, String persona,
                                        String ownExtra, Random rnd, String tarotMood) {
        return CatPersona.authorReplyLocalTarot(contactId, name, persona, ownExtra,
                rnd, tarotMood);
    }
}
