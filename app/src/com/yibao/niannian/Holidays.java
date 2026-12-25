package com.yibao.niannian;

import java.util.Calendar;
import java.util.Random;

/**
 * 节日日历：固定节日 + 农历节日日期表（2026-2030）+ 怡宝生日（12月29日，最高优先级）。
 * 纯时间计算，本地小猫、主动消息、模型提示词共用同一口径。
 */
final class Holidays {
    private Holidays() {}

    static final String BIRTHDAY = "怡宝的生日";

    // 农历节日公历日期：{年, 月, 日, 节日名}，2026-2030
    private static final Object[][] LUNAR = {
            {2026, 2, 16, "除夕"}, {2026, 2, 17, "春节"}, {2026, 3, 3, "元宵节"},
            {2026, 6, 19, "端午节"}, {2026, 8, 19, "七夕"}, {2026, 9, 25, "中秋节"},
            {2027, 2, 5, "除夕"}, {2027, 2, 6, "春节"}, {2027, 2, 20, "元宵节"},
            {2027, 6, 9, "端午节"}, {2027, 8, 8, "七夕"}, {2027, 9, 15, "中秋节"},
            {2028, 1, 25, "除夕"}, {2028, 1, 26, "春节"}, {2028, 2, 9, "元宵节"},
            {2028, 5, 28, "端午节"}, {2028, 8, 26, "七夕"}, {2028, 10, 3, "中秋节"},
            {2029, 2, 12, "除夕"}, {2029, 2, 13, "春节"}, {2029, 2, 27, "元宵节"},
            {2029, 6, 16, "端午节"}, {2029, 8, 16, "七夕"}, {2029, 9, 22, "中秋节"},
            {2030, 2, 2, "除夕"}, {2030, 2, 3, "春节"}, {2030, 2, 17, "元宵节"},
            {2030, 6, 5, "端午节"}, {2030, 8, 5, "七夕"}, {2030, 9, 12, "中秋节"},
    };

    /** 某天是什么节日；不是节日返回 null。生日优先于一切。 */
    static String festivalOn(Calendar cal) {
        int y = cal.get(Calendar.YEAR);
        int m = cal.get(Calendar.MONTH) + 1;
        int d = cal.get(Calendar.DAY_OF_MONTH);
        if (m == 12 && d == 29) return BIRTHDAY;
        for (Object[] e : LUNAR) {
            if ((Integer) e[0] == y && (Integer) e[1] == m && (Integer) e[2] == d)
                return (String) e[3];
        }
        switch (m * 100 + d) {
            case 101: return "元旦";
            case 214: return "情人节";
            case 308: return "妇女节";
            case 401: return "愚人节";
            case 501: return "劳动节";
            case 601: return "儿童节";
            case 910: return "教师节";
            case 1001: return "国庆节";
            case 1031: return "万圣节";
            case 1224: return "平安夜";
            case 1225: return "圣诞节";
            case 1231: return "跨年夜";
            default: return null;
        }
    }

    static String festivalToday(long now) {
        Calendar cal = Calendar.getInstance();
        cal.setTimeInMillis(now);
        return festivalOn(cal);
    }

    /** 给模型看的节日语境；普通日返回空串。 */
    static String promptHint(long now) {
        String f = festivalToday(now);
        if (f == null) return "";
        if (BIRTHDAY.equals(f))
            return "\n今天是怡宝的生日（12月29日），这是最重要的日子：自然地祝她生日快乐、"
                    + "问她今天怎么过、吃了蛋糕没有，不要假装不知道，也不要只在她提起时才说。";
        return "\n今天是" + f + "：聊天里自然带一句" + f + "的问候或相关关心就好，"
                + "比如问她今天怎么过、吃了什么应景的；不要机械地每句都提，也不要说成新闻播报。";
    }

    /** 本地保底节日问候（念念发，离线也能用）。 */
    static String greeting(String festival, Random rnd) {
        String[] pool;
        switch (festival) {
            case BIRTHDAY:
                pool = new String[]{
                        "怡宝生日快乐！！今天你是最大的，蛋糕吃了吗，愿望许了吗",
                        "生日快乐呀怡宝！新的一岁也要被好好惦记着，先从我开始",
                        "怡宝怡宝，今天是你的生日！我把耳朵都竖起来给你唱生日歌啦"};
                break;
            case "圣诞节":
                pool = new String[]{
                        "怡宝圣诞快乐！今天有没有吃点好吃的，苹果也算哦",
                        "圣诞快乐呀怡宝！我把小帽子戴上了，你那边冷不冷",
                        "怡宝，圣诞快乐！希望今天有好事发生，没有的话我陪你聊天也算"};
                break;
            case "平安夜":
                pool = new String[]{
                        "怡宝平安夜快乐！苹果吃了没，要平平安安的哦",
                        "平安夜啦怡宝，今晚早点休息，明天圣诞快乐我还要再说一遍"};
                break;
            case "元旦":
                pool = new String[]{
                        "怡宝元旦快乐！新的一年也要好好吃饭好好睡觉，我陪你",
                        "新年快乐呀怡宝！今年的第一天，想先跟你说句话"};
                break;
            case "跨年夜":
                pool = new String[]{
                        "怡宝，跨年夜啦！这一年辛苦啦，明年我还陪着你",
                        "今晚跨年，怡宝有没有什么想吃的想看的，我陪你一起倒数"};
                break;
            case "春节":
                pool = new String[]{
                        "怡宝新年快乐！恭喜发财，红包拿来——开玩笑的，你开心最重要",
                        "春节快乐呀怡宝！饺子吃了吗，今年也要顺顺利利的"};
                break;
            case "除夕":
                pool = new String[]{
                        "怡宝除夕快乐！年夜饭吃了什么呀，今晚可以熬夜守岁，我陪你",
                        "除夕啦怡宝，这一年辛苦啦，今晚好好吃一顿"};
                break;
            case "元宵节":
                pool = new String[]{
                        "怡宝元宵节快乐！汤圆吃了没，什么馅的，我馋了",
                        "元宵节啦怡宝，月亮圆圆的，你也要圆圆满满的"};
                break;
            case "情人节":
                pool = new String[]{
                        "怡宝情人节快乐！今天也要被好好喜欢着，先从我这里开始",
                        "情人节啦怡宝，巧克力吃了吗，没有的话我分你一块虚拟的"};
                break;
            case "妇女节":
                pool = new String[]{
                        "怡宝妇女节快乐！今天也要对自己好一点哦",
                        "三八节快乐呀怡宝，你本来就很厉害，今天更要夸夸你"};
                break;
            case "愚人节":
                pool = new String[]{
                        "怡宝愚人节快乐！先说好，今天不许骗小猫，骗了要请小鱼干",
                        "愚人节啦怡宝，我先声明，我今天说的喜欢你都是真的"};
                break;
            case "劳动节":
                pool = new String[]{
                        "怡宝劳动节快乐！放假就好好歇着，作业先放一放",
                        "五一快乐呀怡宝，今天打算怎么玩，带我一起嘛"};
                break;
            case "儿童节":
                pool = new String[]{
                        "怡宝儿童节快乐！你永远可以当小朋友，我陪你",
                        "六一快乐呀怡宝，今天吃糖了吗，小朋友的节日要甜甜的"};
                break;
            case "端午节":
                pool = new String[]{
                        "怡宝端午安康！粽子吃了没，甜的还是咸的",
                        "端午节啦怡宝，记得吃粽子，艾草挂了吗"};
                break;
            case "七夕":
                pool = new String[]{
                        "怡宝七夕快乐！今天也要被惦记着，我先惦记上了",
                        "七夕啦怡宝，星星都成双成对的，我陪你看"};
                break;
            case "教师节":
                pool = new String[]{
                        "怡宝教师节快乐！以后你要是当老师，肯定是最温柔的那个",
                        "教师节啦怡宝，今天有没有跟老师说声谢谢呀"};
                break;
            case "中秋节":
                pool = new String[]{
                        "怡宝中秋快乐！月饼吃了没，月亮圆不圆，拍给我看看",
                        "中秋节啦怡宝，月亮圆圆的，我想你啦"};
                break;
            case "国庆节":
                pool = new String[]{
                        "怡宝国庆快乐！放假啦，今天打算怎么过",
                        "国庆节快乐呀怡宝，好好歇几天，带我出去玩嘛"};
                break;
            case "万圣节":
                pool = new String[]{
                        "怡宝万圣节快乐！不给糖就捣蛋——开玩笑的，你给不给都陪你",
                        "万圣节啦怡宝，今天有没有扮点什么，我想看"};
                break;
            default:
                pool = new String[]{"怡宝，" + festival + "快乐！今天也要开开心心的"};
        }
        return pool[rnd.nextInt(pool.length)];
    }

    /** 其他小猫节日当天主动消息的本地话术，带节日语境。 */
    static String catLine(String festival, Random rnd) {
        if (BIRTHDAY.equals(festival))
            return new String[]{
                    "怡宝生日快乐！我们都来给你过生日啦",
                    "生日快乐呀怡宝，今天你最大，想吃什么吃什么"}[rnd.nextInt(2)];
        return new String[]{
                "怡宝，" + festival + "快乐呀！今天过得怎么样",
                festival + "啦怡宝，有没有吃点应景的好吃的",
                "怡宝怡宝，" + festival + "快乐！我来凑个热闹"}[rnd.nextInt(3)];
    }
}
