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

    /** 主题 -> 网上搜图英文关键词（Commons/Openverse 公开图库）。 */
    static String imageQuery(String theme) {
        if (theme == null) return "cute cat";
        if (theme.startsWith("节日:")) {
            String f = theme.substring(3);
            if (f.contains("圣诞") || f.contains("平安夜")) return "christmas cat";
            if (f.contains("生日")) return "birthday cake candles";
            if (f.contains("春节") || f.contains("除夕") || f.contains("元旦") || f.contains("跨年"))
                return "new year fireworks celebration";
            if (f.contains("中秋") || f.contains("元宵")) return "full moon night";
            if (f.contains("端午")) return "dragon boat festival";
            if (f.contains("七夕") || f.contains("情人")) return "cat flowers love";
            if (f.contains("万圣")) return "halloween cat pumpkin";
            if (f.contains("儿童")) return "cute kitten playing";
            if (f.contains("国庆")) return "fireworks night sky";
            return "celebration party lights";
        }
        switch (theme) {
            case "耍帅": return "cool cat sunglasses";
            case "可爱": return "cute kitten";
            case "情绪": return "cat looking window rain";
            case "美食": return "delicious food table";
            case "夜晚": return "night stars moon";
            case "心情": return "cat sunshine relaxing";
            default: return "cute cat daily life";
        }
    }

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
    static String modelPrompt(String theme, long now) {
        String fest = Holidays.festivalToday(now);
        StringBuilder sb = new StringBuilder();
        sb.append("你现在要发一条朋友圈（不是聊天回复）。主题：").append(theme).append("。");
        if (fest != null) sb.append("今天是").append(fest).append("，自然带到节日气氛。");
        sb.append("只输出朋友圈正文，1-3句，口语化，像真人随手发的；")
          .append("可以提怡宝也可以只说自己；不要标题、不要引号、不要话题标签堆砌（至多一个），")
          .append("不要复述任何时间标记，不要说自己是AI或模型。");
        return sb.toString();
    }

    /** 本地文案池：按主题选，带一点每只猫的口吻差异由调用方前缀处理不了就靠池子多样性。 */
    static String localText(String contactId, String theme, Random rnd) {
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
        String text = pool[rnd.nextInt(pool.length)];
        // 个别猫的口头禅点缀
        if ("yunyun".equals(contactId) && rnd.nextBoolean()) text += "……好困";
        if ("xiaoxiao".equals(contactId) && rnd.nextBoolean()) text = "哈哈哈" + text;
        if ("tuanzi".equals(contactId) && rnd.nextBoolean()) text += "，想吃小鱼干了";
        return text;
    }
}
