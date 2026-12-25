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
        long diff = Math.max(0, now - ts);
        long min = diff / 60_000L;
        if (min < 1) return "刚刚";
        if (min < 60) return min + "分钟前";
        long hour = min / 60;
        Calendar a = Calendar.getInstance(); a.setTimeInMillis(ts);
        Calendar b = Calendar.getInstance(); b.setTimeInMillis(now);
        boolean sameDay = a.get(Calendar.YEAR) == b.get(Calendar.YEAR)
                && a.get(Calendar.DAY_OF_YEAR) == b.get(Calendar.DAY_OF_YEAR);
        if (sameDay) return hour + "小时前";
        b.add(Calendar.DAY_OF_YEAR, -1);
        boolean yesterday = a.get(Calendar.YEAR) == b.get(Calendar.YEAR)
                && a.get(Calendar.DAY_OF_YEAR) == b.get(Calendar.DAY_OF_YEAR);
        if (yesterday) return "昨天";
        return (a.get(Calendar.MONTH) + 1) + "月" + a.get(Calendar.DAY_OF_MONTH) + "日";
    }

    /** 给模型的发帖指令（人设由调用方拼在前面）。 */
    static String modelPrompt(String theme, long now) { return modelPrompt(theme, now, null); }

    static String modelPrompt(String theme, long now, ImagePlan plan) {
        String fest = Holidays.festivalToday(now);
        StringBuilder sb = new StringBuilder();
        sb.append("你现在要发一条朋友圈（不是聊天回复）。主题：").append(theme).append("。");
        if (fest != null) sb.append("今天是").append(fest).append("，自然带到节日气氛。");
        if (plan != null) sb.append("这条朋友圈配图是：").append(plan.subject)
            .append("。文案要和配图对应，围绕配图写，不要写和配图无关的东西")
            .append(plan.cat ? "。" : "，配图里没有猫，不要提猫出现在图里。");
        sb.append("只输出朋友圈正文，1-3句，口语化，像真人随手发的；")
          .append("可以提怡宝也可以只说自己；不要标题、不要引号、不要话题标签堆砌（至多一个），")
          .append("不要复述任何时间标记，不要说自己是AI或模型。");
        return sb.toString();
    }

    /** 本地文案池：按主题选，带一点每只猫的口吻差异由调用方前缀处理不了就靠池子多样性。 */
    static String localText(String contactId, String theme, Random rnd) {
        return localText(contactId, theme, rnd, null);
    }

    static String localText(String contactId, String theme, Random rnd, ImagePlan plan) {
        String[] pool;
        if (theme != null && theme.startsWith("节日:")) {
            String f = theme.substring(3);
            if (f.contains("生日")) pool = new String[]{
                    "今天是怡宝的生日！蛋糕我先替你看好了，愿望要许大一点哦",
                    "生日快乐怡宝！这一条朋友圈专门为你发，排面拉满",
                    "怡宝生日啦！新的一岁也要开开心心的，我陪你"};
            else if (f.contains("圣诞") || f.contains("平安夜")) pool = new String[]{
                    "圣诞快乐！帽子戴好了，苹果也准备好了，就差怡宝的祝福了",
                    "今天的我，是圣诞限定款小猫",
                    "圣诞夜的灯好好看，拍下来给怡宝看"};
            else pool = new String[]{
                    f + "快乐！今天也要好好吃饭好好开心",
                    "过节啦过节啦，" + f + "的气氛我先感受为敬",
                    f + "快乐呀怡宝，这条朋友圈送给你"};
        } else if ("耍帅".equals(theme)) pool = new String[]{
                "墨镜一戴，谁都不爱。今天的帅气营业到此为止",
                "别问，问就是天生丽质难自弃",
                "今日份耍帅，怡宝请查收",
                "侧脸杀。拍了二十张选出这一张，不许说不好看"};
        else if ("可爱".equals(theme)) pool = new String[]{
                "耳朵圆圆，肚子也圆圆，今天的我超标可爱",
                "卖萌不犯法吧？那我继续了",
                "爪爪开花，给怡宝比个心",
                "刚睡醒，毛都翘起来了，这样是不是更可爱"};
        else if ("情绪".equals(theme)) pool = new String[]{
                "有些话不用说出口，趴在窗边发发呆也挺好",
                "今天有点想怡宝，就一点点……好吧不止一点点",
                "情绪低落的时候，就看看天，天那么大，烦恼就小了",
                "没什么事，就是想安静一会儿。怡宝你也歇歇"};
        else if ("美食".equals(theme)) pool = new String[]{
                "小鱼干自由的一天，快乐就是这么简单",
                "今天的饭香到我想原地打滚，怡宝你吃了吗",
                "美食当前，减肥明天再说",
                "偷吃了一口，幸福感拉满，别告诉怡宝……算了她看得到"};
        else if ("夜晚".equals(theme)) pool = new String[]{
                "夜深了，星星都出来了，怡宝还不睡吗",
                "晚安世界，明天见。怡宝也要早点睡哦",
                "夜里的风凉凉的，适合想想明天吃什么",
                "月亮陪我发呆，怡宝陪我聊天，分工明确"};
        else if ("心情".equals(theme)) pool = new String[]{
                "今天心情不错，晒晒太阳，毛都暖乎乎的",
                "快乐的一天从伸懒腰开始",
                "心情晴朗，适合在草地上滚三圈",
                "今天的我，元气满满，怡宝也要哦"};
        else pool = new String[]{
                "平平无奇的一天，但有怡宝在就还不错",
                "日常巡逻完毕，一切正常",
                "今天也认真生活了，奖励自己一根小鱼干",
                "记录一下今天，没什么大事，就是想发"};
        if (plan != null && !plan.cat) {
            // 配图非猫时文案围绕配图主体，不写猫出镜
            String sub = plan.subject;
            String[] generic = {
                    "今天拍到" + sub + "，忍不住发出来给怡宝看",
                    sub + "也太好看了，随手一拍都是壁纸",
                    "路过看到" + sub + "，心情都变好了",
                    "把" + sub + "分享给怡宝，今天也要开心哦"};
            // 美食/夜晚/情绪/节日原池与配图不冲突时保留一半机会用原池
            if ("可爱".equals(theme) || "耍帅".equals(theme) || "心情".equals(theme)
                    || theme == null || "日常".equals(theme) || rnd.nextBoolean())
                pool = generic;
        }
        String text = pool[rnd.nextInt(pool.length)];
        // 个别猫的口头禅点缀
        if ("yunyun".equals(contactId) && rnd.nextBoolean()) text += "……好困";
        if ("xiaoxiao".equals(contactId) && rnd.nextBoolean()) text = "哈哈哈" + text;
        if ("tuanzi".equals(contactId) && rnd.nextBoolean()) text += "，想吃小鱼干了";
        return text;
    }

    /** 每帖随机评论的小猫数 0-2（确定性，同一帖不反复变）。 */
    static int commentCount(String postId, int candidates) {
        if (candidates <= 0) return 0;
        return Math.min(candidates, ((postId + "|comments").hashCode() & Integer.MAX_VALUE) % 3);
    }

    /** 给模型的评论指令：贴合帖子与评论猫人设（人设由调用方拼）。 */
    static String commentPrompt(String authorName, String commenterName, String theme,
                                String postText, String replyTo) {
        StringBuilder sb = new StringBuilder();
        if (replyTo != null) {
            sb.append("你是").append(commenterName).append("。");
            if (commenterName != null && commenterName.equals(authorName))
                sb.append("这是你自己发的朋友圈，原文：「").append(postText).append("」。");
            else
                sb.append("这条朋友圈的作者是").append(authorName)
                  .append("，原文：「").append(postText).append("」。");
            sb.append("怡宝在评论区回复了你：「").append(replyTo).append("」。");
            sb.append("以你自己的口吻回复怡宝一句，亲切自然。被回复的人是怡宝，可以称呼怡宝，不要把作者认成怡宝。");
        } else {
            sb.append("你是").append(commenterName).append("。这条朋友圈的作者是")
              .append(authorName).append("，不是怡宝发的，怡宝只是围观者。");
            if (theme != null && !theme.isEmpty()) sb.append("（主题：").append(theme).append("）");
            sb.append("原文：「").append(postText).append("」。你在评论区回作者")
              .append(authorName).append("一句。");
            sb.append("称呼对象只能是作者").append(authorName)
              .append("，绝对不要称呼怡宝，不要把作者认成怡宝。");
        }
        sb.append("只输出评论正文，一句话，不超过40字，口语化，像朋友随手评的；")
          .append("贴合帖子内容，不要复述帖子原文，不要标题引号，不要复述任何时间标记，不要说自己是AI或模型。");
        return sb.toString();
    }

    /** 本地评论池：按主题/关键词选，模型不可用时兜底。 */
    static String localComment(String contactId, String authorName, String theme, String postText, Random rnd) {
        String t = (theme == null ? "" : theme) + " " + (postText == null ? "" : postText);
        String[] pool;
        if (t.contains("生日")) pool = new String[]{"生日快乐！蛋糕分我一块嘛", "排面！怡宝今天最大", "许愿许愿，我帮你吹蜡烛"};
        else if (t.contains("圣诞") || t.contains("平安夜")) pool = new String[]{"圣诞快乐！帽子好可爱", "苹果呢苹果呢，我也要", "节日气氛拉满了"};
        else if (t.contains("节日") || t.contains("快乐")) pool = new String[]{"节日快乐呀", "过节的气氛我感受到了", "同乐同乐！"};
        else if (t.contains("耍帅") || t.contains("墨镜") || t.contains("帅")) pool = new String[]{"帅的帅的，今天营业成功", "这侧脸，绝了", "别耍帅了，过来吃饭"};
        else if (t.contains("可爱") || t.contains("萌") || t.contains("爪")) pool = new String[]{"可爱超标了啊喂", "爪爪开花我也想要", "萌到我了，赔钱"};
        else if (t.contains("美食") || t.contains("吃") || t.contains("鱼干") || t.contains("饭")) pool = new String[]{"看着就好吃，分我一口", "我饿了，你负责", "下次带我一起吃"};
        else if (t.contains("夜晚") || t.contains("晚安") || t.contains("星星") || t.contains("月亮")) pool = new String[]{"晚安，早点睡哦", "星星好亮，我也去看", "夜猫子实锤了"};
        else if (t.contains("情绪") || t.contains("想") || t.contains("发呆") || t.contains("累")) pool = new String[]{"抱抱，今天也辛苦了", "发呆带我一个", "我在呢，别一个人闷着"};
        else if (t.contains("心情") || t.contains("开心") || t.contains("快乐") || t.contains("太阳")) pool = new String[]{"开心就好，感染到我了", "这心情不错嘛", "晒太阳带我一个"};
        else pool = new String[]{"哈哈哈", "这条我喜欢", "路过，点个赞再走", "有意思有意思", "日常打卡，看到啦"};
        String text = pool[rnd.nextInt(pool.length)];
        // 防认错人：作者不是怡宝时，本地池里称呼怡宝的句子改称作者
        if (authorName != null && !"怡宝".equals(authorName))
            text = text.replace("怡宝", authorName);
        if ("xiaoxiao".equals(contactId) && rnd.nextBoolean() && !text.startsWith("哈哈")) text = "哈哈哈" + text;
        if ("yunyun".equals(contactId) && rnd.nextBoolean()) text += "……困";
        return text;
    }

    /** 作者回复怡宝评论的本地池。 */
    static String localAuthorReply(String contactId, Random rnd) {
        String[] pool = {"怡宝来啦，开心！", "嘿嘿，被你看到了", "你评论我我就满足了", "下次发之前先给你看", "爱你哦怡宝"};
        return pool[rnd.nextInt(pool.length)];
    }
}
