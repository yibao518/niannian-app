package com.yibao.niannian;

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Locale;
import java.util.TimeZone;

/**
 * 念念的时间感知：所有时间都按手机本地时间，也就是怡宝自己的时钟。
 * 这里只做纯时间计算和提示词拼装，方便 API/Plus、本地小猫、主动消息共用同一套口径。
 */
final class TimeSense {
    private TimeSense() {}

    private static final String[] WEEKDAYS = {
            "星期日", "星期一", "星期二", "星期三", "星期四", "星期五", "星期六"};

    static String weekdayName(Calendar cal) {
        return WEEKDAYS[cal.get(Calendar.DAY_OF_WEEK) - 1];
    }

    /** 时段划分：凌晨和深夜都保留，方便模型说对当下状态。 */
    static String periodName(Calendar cal) {
        int minute = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE);
        if (minute < 5 * 60) return "凌晨（深夜）";
        if (minute < 9 * 60) return "早上";
        if (minute < 11 * 60 + 30) return "上午";
        if (minute < 14 * 60) return "中午";
        if (minute < 18 * 60) return "下午";
        if (minute < 19 * 60 + 30) return "傍晚";
        if (minute < 23 * 60) return "晚上";
        return "深夜";
    }

    private static long dayNumber(Calendar cal) {
        Calendar utc = Calendar.getInstance(TimeZone.getTimeZone("UTC"));
        utc.clear();
        utc.set(cal.get(Calendar.YEAR), cal.get(Calendar.MONTH),
                cal.get(Calendar.DAY_OF_MONTH));
        return utc.getTimeInMillis() / 86400000L;
    }

    /** to 所在日历日减 from 所在日历日；昨天到今天是 1，跨月跨年也正确。 */
    static int calendarDayDiff(long from, long to) {
        Calendar a = Calendar.getInstance();
        Calendar b = Calendar.getInstance();
        a.setTimeInMillis(from);
        b.setTimeInMillis(to);
        return (int) (dayNumber(b) - dayNumber(a));
    }

    static String relativeDayLabel(long time, long now) {
        if (time <= 0) return "时间不详";
        int diff = calendarDayDiff(time, now);
        if (diff == 0) return "今天";
        if (diff == 1) return "昨天";
        if (diff == 2) return "前天";
        if (diff > 2) return diff + "天前";
        if (diff == -1) return "明天";
        return (-diff) + "天后";
    }

    static String formatDateTime(long time) {
        Calendar cal = Calendar.getInstance();
        cal.setTimeInMillis(time);
        return new SimpleDateFormat("yyyy年M月d日", Locale.CHINA).format(cal.getTime())
                + " " + weekdayName(cal) + " " + periodName(cal)
                + new SimpleDateFormat("HH:mm", Locale.CHINA).format(cal.getTime());
    }

    /** 给模型看的历史消息时间标记；这是元数据，不是要小猫复述的话。 */
    static String messageStamp(long time, long now) {
        if (time <= 0) return "【发送时间不详】";
        return "【发送时间：" + formatDateTime(time)
                + "，相对现在是" + relativeDayLabel(time, now) + "】";
    }

    /**
     * 清洗模型漏进回复的时间元数据。只删带明确标记词的括号段，
     * 普通括号正文（如【重要】、（笑））不受影响。
     */
    static String stripMeta(String text) {
        if (text == null) return null;
        String keys = "(?:发送时间|时间标记|时间感知|相对现在是)";
        String out = text;
        // 【…发送时间…】 / [发送时间…] / （发送时间…） / (发送时间…)
        out = out.replaceAll("【[^】]*" + keys + "[^】]*】", "");
        out = out.replaceAll("\\[[^\\]]*" + keys + "[^\\]]*\\]", "");
        out = out.replaceAll("（[^）]*" + keys + "[^）]*）", "");
        out = out.replaceAll("\\([^)]*" + keys + "[^)]*\\)", "");
        // 无括号变体：发送时间：2026年…，相对现在是今天（到句末或换行）
        out = out.replaceAll("发送时间[:：][^\\n。]*相对现在是[^\\n。，,]*[。，,]?", "");
        // 清理删后残留的行首空白与多余空行
        out = out.replaceAll("(?m)^[ \\t]+", "");
        out = out.replaceAll("\\n{3,}", "\\n\\n");
        return out.trim();
    }

    static String gapDescription(long previous, long now) {
        if (previous <= 0) return "这是你们第一次聊天，或上一条消息没有时间记录";
        long diff = Math.max(0, now - previous);
        long minutes = diff / 60000L;
        String amount;
        if (minutes < 1) amount = "不到1分钟";
        else if (minutes < 60) amount = "约" + minutes + "分钟";
        else if (minutes < 24 * 60) {
            long hours = minutes / 60;
            long rest = minutes % 60;
            amount = "约" + hours + "小时" + (rest == 0 ? "" : rest + "分钟");
        } else {
            long days = minutes / (24 * 60);
            long hours = (minutes % (24 * 60)) / 60;
            amount = "约" + days + "天" + (hours == 0 ? "" : hours + "小时");
        }
        int dayDiff = calendarDayDiff(previous, now);
        String relation;
        if (dayDiff == 0) relation = "上一条也是今天发的";
        else if (dayDiff == 1) relation = "上一条是昨天发的，昨天已经过去了";
        else if (dayDiff > 1) relation = "上一条是" + dayDiff + "天前发的，那一天已经过去了";
        else relation = "上一条时间在未来，可能是设备时间被改过，不要据此乱猜";
        return "距离上一条消息" + amount + "；" + relation;
    }

    private static boolean between(Calendar cal, int startMinute, int endMinute) {
        int minute = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE);
        return minute >= startMinute && minute < endMinute;
    }

    /** 怡宝当前课表（她的时钟）。只作轻量背景，不要求每句提。 */
    static String scheduleHint(Calendar cal) {
        int dow = cal.get(Calendar.DAY_OF_WEEK);
        switch (dow) {
            case Calendar.MONDAY:
                return "今天课表：下午15:00-18:10综合设计1"
                        + (between(cal, 15 * 60, 18 * 60 + 10)
                        ? "；按课表她现在可能正在上课，回复短一点，别拉着她长聊" : "")
                        + "。";
            case Calendar.WEDNESDAY:
                return "今天课表：下午15:00-18:10校企联合实践"
                        + (between(cal, 15 * 60, 18 * 60 + 10)
                        ? "；按课表她现在可能正在上课，回复短一点，别拉着她长聊" : "")
                        + "。";
            case Calendar.THURSDAY:
                return "今天课表：上午9:00-13:00综合设计1，晚上19:00-22:10绘本创作"
                        + ((between(cal, 9 * 60, 13 * 60)
                        || between(cal, 19 * 60, 22 * 60 + 10))
                        ? "；按课表她现在可能正在上课，回复短一点，别拉着她长聊" : "")
                        + "。";
            case Calendar.FRIDAY:
                return "今天课表：晚上19:00-22:10绘本创作"
                        + (between(cal, 19 * 60, 22 * 60 + 10)
                        ? "；按课表她现在可能正在上课，回复短一点，别拉着她长聊" : "")
                        + "。";
            case Calendar.TUESDAY:
                return "今天课表：没有固定课程。";
            default:
                return "今天是周末，没有固定课程。";
        }
    }

    static String careHint(Calendar cal) {
        int minute = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE);
        int dow = cal.get(Calendar.DAY_OF_WEEK);
        boolean eveningClass = (dow == Calendar.THURSDAY || dow == Calendar.FRIDAY)
                && between(cal, 19 * 60, 22 * 60 + 10);
        if (minute < 5 * 60)
            return "现在是凌晨深夜：她还没睡的话先轻轻关心困不困、提醒休息一次就够，不要唠叨催睡，也不要安排新任务。";
        if (minute < 9 * 60)
            return "现在是早上：自然问睡得怎么样、起床没有、吃早饭没；她有早课时别拖她长聊。";
        if (minute < 11 * 60 + 30)
            return "现在是上午：她可能在上课或自习，关心一句、回复别太长，不要默认她有空一直聊。";
        if (minute < 14 * 60)
            return "现在是中午：自然关心午饭吃了没、上午累不累，可以提醒她歇一会儿。";
        if (minute < 18 * 60)
            return "现在是下午：她可能有课或在做作业，关心进度和眼睛休息，课间短聊就好。";
        if (minute < 19 * 60 + 30)
            return "现在是傍晚：自然关心晚饭吃了没、今天过得怎么样。";
        if (minute < 23 * 60) {
            if (eveningClass)
                return "现在是晚上且按课表她在上绘本创作：回复短一点，等她下课再聊；不要这时催背单词。";
            if (minute >= 20 * 60 && minute < 22 * 60 + 30)
                return "现在是晚上：她通常这时背单词或赶作业，可以轻轻问一句背了没、作业还剩多少，不要堆待办。";
            return "现在是晚上：关心晚饭、今天过得怎么样和今晚还忙不忙。";
        }
        return "现在是深夜：轻轻关心她困不困、准备休息没有，只提醒一次，不要唠叨。";
    }

    /**
     * 每次聊天回复都注入。previousTime 是最新一条用户消息之前、该联系人的上一条消息时间；
     * 没有上一条时传 0。
     */
    static String contextPrompt(long now, long previousTime) {
        Calendar cal = Calendar.getInstance();
        cal.setTimeInMillis(now);
        StringBuilder sb = new StringBuilder();
        sb.append("\n【时间感知，必须遵守】");
        sb.append("\n现在是怡宝手机本地时间：").append(formatDateTime(now))
                .append("。手机时间就是怡宝自己的时钟，不要再换算北京时间，也不要把学校时间混进来。");
        sb.append("\n").append(gapDescription(previousTime, now)).append("。");
        sb.append("\n历史消息前的【发送时间：…】是系统给你的时间标记，不是怡宝或你说过的话。它只供你理解时间，绝不复述、绝不写进回复、绝不出现在你输出的任何位置，包括开头。你的回复里不许出现“发送时间”“相对现在是”这类标记文字。");
        sb.append("\n大约八成回复要自然带出正确的时间感：时段问候、吃饭上课休息的关心、昨天/今天的时态、隔了很久的续聊感，选最贴合当下的一处就够。不要机械地每句报时、报日期或报课表；连续几分钟内一直聊时不要反复问早饭晚饭；她在认真问具体问题、难过或赶急事时先回应事情本身，时间只作背景。");
        sb.append("\n跨天或隔了很久再聊时，第一句要先意识到时间已经变了：昨天说好困、累、饿、在上课、要交作业，都是昨天的状态，不能当成现在还这样。可以自然问后续，比如“昨天困成那样，昨晚睡好了吗”“昨天那件事后来怎么样啦”，再聊今天。");
        sb.append("\n").append(scheduleHint(cal));
        sb.append("\n").append(careHint(cal));
        sb.append(Holidays.promptHint(now));
        sb.append("\n怡宝的习惯：有早课约8:20起、没早课约9:30起，早上关心睡眠和早饭；中午、傍晚关心吃饭；晚上常背单词或赶作业；她睡得偏晚，深夜关心一次就好。课表和习惯只在相关时自然提，不要查岗，不要堆待办。");
        return sb.toString();
    }

    /** 主动消息额外规则，和普通回复共用同一时间口径。 */
    static String proactivePrompt(long now, long lastMessageTime) {
        return contextPrompt(now, lastMessageTime)
                + "\n这是你主动发消息，不是回复她刚说的话。只发一两句贴合当前时段和她习惯的关心；"
                + "如果上一条是昨天或更早，只能把旧话题当过去的事问后续，不能装作还停在昨天。";
    }
}
