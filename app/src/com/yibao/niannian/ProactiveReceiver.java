package com.yibao.niannian;

import android.app.ActivityManager;
import android.app.AlarmManager;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.Random;

/**
 * 小猫主动消息（App 内独立小猫，不是 Muse 中继）。
 * 念念最黏，白天多次主动找她聊天报备（每天约 12 条），其他小猫也轮流来找她玩
 * （每天约 4 条，boli 按闺蜜风格），合计约 16 条；避开她上课时段；深夜她打开 App 时陪聊，没打开不吵睡。
 * 本地话术池保底（离线也能发），填了 API Key 时先试着按人设生成，失败回落本地。
 * 消息写入对应联系人聊天记录（未读红点随之出现），并弹系统通知，点通知直达该聊天。
 */
public class ProactiveReceiver extends BroadcastReceiver {

    static final String ACTION = "com.yibao.niannian.PROACTIVE";
    static final String ACTION_HOLIDAY = "com.yibao.niannian.PROACTIVE_HOLIDAY";
    static final String ACTION_NIGHT = "com.yibao.niannian.PROACTIVE_NIGHT";
    static final String ACTION_TAROT = "com.yibao.niannian.PROACTIVE_TAROT";
    private static final int REQ = 7301;
    private static final int REQ_HOLIDAY = 7302;
    private static final int REQ_NIGHT = 7303;
    private static final int REQ_TAROT = 7304;
    // 深夜陪聊：22:30-9:00 她打开 App 才陪，没打开不弹窗吵睡；一晚最多 8 条
    private static final int MAX_NIGHT = 8;
    // 每天最多 16 条（念念约 12 条最黏，其他小猫轮流约 4 条），9:00-22:30，间隔 35-55 分钟
    static final int MAX_PER_DAY = 16;
    private static final int DAY_START_MIN = 9 * 60;
    private static final int DAY_END_MIN = 22 * 60 + 30;

    private static final String[][] CATS = {
            {"niannian", "念念"}, {"bodian", "波点小猫"}, {"xiaoxiao", "笑笑小猫"},
            {"tuanzi", "白猫团子"}, {"shuangmao", "猫咪小分队"}, {"yunyun", "晕晕小猫"},
    };

    /** 她打开/回到 App 时调用：记下活跃时间，深夜就约 1 分钟内念念来陪聊。 */
    public static void onAppOpened(Context ctx) {
        SharedPreferences prefs = ctx.getSharedPreferences("niannian", Context.MODE_PRIVATE);
        long now = System.currentTimeMillis();
        prefs.edit().putLong("night_last_open_ts", now).apply();
        ensureScheduled(ctx);
        try { ProactiveService.start(ctx, null); } catch (Exception ignored) {}
        if (!prefs.getBoolean("lab_proactive", true) || !isNight(now)) return;
        if (nightSent(prefs) >= MAX_NIGHT) return;
        long planned = prefs.getLong("night_next", 0);
        if (planned > now && planned - now <= 3 * 60_000L) return; // 已排好别反复推迟
        long last = prefs.getLong("night_last_ts", 0);
        // 刚陪过 20 分钟内不连发；否则约 60 秒念念就来
        long when = (now - last < 20 * 60_000L)
                ? last + (35 + new Random().nextInt(21)) * 60_000L
                : now + 60_000L;
        prefs.edit().putLong("night_next", when).apply();
        scheduleNightAt(ctx, when);
    }

    static boolean isNight(long t) {
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(t);
        int min = c.get(Calendar.HOUR_OF_DAY) * 60 + c.get(Calendar.MINUTE);
        return min >= DAY_END_MIN || min < DAY_START_MIN;
    }

    /** 一夜的计数键：凌晨算前一晚。 */
    private static String nightKey(long t) {
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(t);
        if (c.get(Calendar.HOUR_OF_DAY) < 9) c.add(Calendar.DAY_OF_YEAR, -1);
        return c.get(Calendar.YEAR) + "-" + (c.get(Calendar.MONTH) + 1)
                + "-" + c.get(Calendar.DAY_OF_MONTH);
    }

    private static int nightSent(SharedPreferences prefs) {
        return nightKey(System.currentTimeMillis())
                .equals(prefs.getString("night_day", ""))
                ? prefs.getInt("night_count", 0) : 0;
    }

    private static boolean appForeground(Context ctx) {
        try {
            ActivityManager am = (ActivityManager)
                    ctx.getSystemService(Context.ACTIVITY_SERVICE);
            if (am == null || am.getRunningAppProcesses() == null) return false;
            for (ActivityManager.RunningAppProcessInfo pi : am.getRunningAppProcesses())
                if (ctx.getPackageName().equals(pi.processName)
                        && pi.importance
                        == ActivityManager.RunningAppProcessInfo.IMPORTANCE_FOREGROUND)
                    return true;
        } catch (Exception ignored) {}
        return false;
    }

    /** 确保下一次主动消息已排好（打开 App / 开机 / 每次发完后调用）。 */
    public static void ensureScheduled(Context ctx) {
        UsageTracker.init(ctx);
        SharedPreferences prefs = ctx.getSharedPreferences("niannian", Context.MODE_PRIVATE);
        if (!prefs.getBoolean("lab_proactive", true)) return;
        ensureHoliday(ctx, prefs);
        restoreTarotPlan(ctx, prefs);
        long now = System.currentTimeMillis();
        if (!prefs.getBoolean("proactive_v7", false)) {
            // v7.49 升级后第一次打开：白天不在上课就约 1 分钟内念念来找她，
            // 让她马上感受到更黏；刚发过 20 分钟内才不连发。
            SharedPreferences.Editor ed = prefs.edit()
                    .putBoolean("proactive_v3", true)
                    .putBoolean("proactive_v4", true)
                    .putBoolean("proactive_v5", true)
                    .putBoolean("proactive_v6", true)
                    .putBoolean("proactive_v7", true)
                    .remove("proactive_next");
            if (sentToday(prefs) >= MAX_PER_DAY)
                ed.putString("proactive_day", dayKey(now))
                        .putInt("proactive_count", MAX_PER_DAY - 1);
            ed.apply();
            long last = prefs.getLong("proactive_last_ts", 0);
            if (isDaytime(now) && !inClass(now) && now - last > 20 * 60_000L) {
                long when = now + 75_000L;
                prefs.edit().putLong("proactive_next", when).apply();
                scheduleAt(ctx, when);
            } else {
                scheduleNext(ctx, prefs);
            }
            return;
        }
        long next = prefs.getLong("proactive_next", 0);
        long last = prefs.getLong("proactive_last_ts", 0);
        // 排期被系统/旧版推得太远时拉回来：白天、没上课、离上一条超 45 分钟，
        // 打开 App 约 2 分钟就来；拉回后 next 在 2 分钟内，onResume 反复调用不会再推迟。
        if (isDaytime(now) && !inClass(now) && sentToday(prefs) < MAX_PER_DAY
                && now - last > 45 * 60_000L
                && (next <= now || next - now > 60 * 60_000L)) {
            long when = now + 120_000L;
            prefs.edit().putLong("proactive_next", when).apply();
            scheduleAt(ctx, when);
            return;
        }
        if (next > now) {
            scheduleAt(ctx, next);
            return;
        }
        scheduleNext(ctx, prefs);
    }

    /**
     * 节日问候排期：节日当天念念必发一条。
     * 今天是节日且还没问候：早上9点前排到9点多，9-21点打开 App 后尽快补发（约1分钟后），
     * 21点后不深夜打扰、也不补了。今天已问候则看明天是不是节日，提前排明天早上。
     */
    private static void ensureHoliday(Context ctx, SharedPreferences prefs) {
        long now = System.currentTimeMillis();
        Calendar cal = Calendar.getInstance();
        cal.setTimeInMillis(now);
        String today = dayKey(now);
        boolean greeted = today.equals(prefs.getString("holiday_greeted_day", ""));
        if (!greeted && Holidays.festivalOn(cal) != null) {
            int hour = cal.get(Calendar.HOUR_OF_DAY);
            if (hour < 9) {
                scheduleHolidayAt(ctx, morningOf(cal, 0));
            } else if (hour < 21) {
                long planned = prefs.getLong("holiday_next", 0);
                // 已排的补发还没到就别反复推迟（onResume 会多次调用）
                if (planned <= now || planned > now + 10 * 60000L) {
                    planned = now + 60 * 1000L;
                    prefs.edit().putLong("holiday_next", planned).apply();
                }
                scheduleHolidayAt(ctx, planned);
            }
            return;
        }
        // 今天不是节日或已问候：明天是节日就提前排明天早上9点多
        Calendar tomorrow = (Calendar) cal.clone();
        tomorrow.add(Calendar.DAY_OF_YEAR, 1);
        if (Holidays.festivalOn(tomorrow) != null)
            scheduleHolidayAt(ctx, morningOf(cal, 1));
    }

    /** 某天早上 9:05-9:50 之间一个稳定时刻（同一天每次算都一样，不乱跳）。 */
    private static long morningOf(Calendar base, int addDays) {
        Calendar t = (Calendar) base.clone();
        t.add(Calendar.DAY_OF_YEAR, addDays);
        int seed = t.get(Calendar.YEAR) * 10000 + (t.get(Calendar.MONTH) + 1) * 100
                + t.get(Calendar.DAY_OF_MONTH);
        int minute = 5 + (seed * 37) % 46;
        t.set(Calendar.HOUR_OF_DAY, 9);
        t.set(Calendar.MINUTE, minute);
        t.set(Calendar.SECOND, 0);
        t.set(Calendar.MILLISECOND, 0);
        return t.getTimeInMillis();
    }

    public static void cancel(Context ctx) {
        AlarmManager am = (AlarmManager) ctx.getSystemService(Context.ALARM_SERVICE);
        if (am != null) {
            am.cancel(pending(ctx));
            am.cancel(pendingHoliday(ctx));
            am.cancel(pendingNight(ctx));
            am.cancel(pendingTarot(ctx));
        }
        ctx.getSharedPreferences("niannian", Context.MODE_PRIVATE)
                .edit().remove("proactive_next").remove("holiday_next").remove("night_next").apply();
    }

    private static PendingIntent pending(Context ctx) {
        Intent i = new Intent(ctx, ProactiveReceiver.class).setAction(ACTION);
        return PendingIntent.getBroadcast(ctx, REQ, i,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    private static PendingIntent pendingHoliday(Context ctx) {
        Intent i = new Intent(ctx, ProactiveReceiver.class).setAction(ACTION_HOLIDAY);
        return PendingIntent.getBroadcast(ctx, REQ_HOLIDAY, i,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    private static PendingIntent pendingNight(Context ctx) {
        Intent i = new Intent(ctx, ProactiveReceiver.class).setAction(ACTION_NIGHT);
        return PendingIntent.getBroadcast(ctx, REQ_NIGHT, i,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }


    private static PendingIntent pendingTarot(Context ctx) {
        Intent i = new Intent(ctx, ProactiveReceiver.class).setAction(ACTION_TAROT);
        return PendingIntent.getBroadcast(ctx, REQ_TAROT, i,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    private static void scheduleTarotAt(Context ctx, long when) {
        AlarmManager am = (AlarmManager) ctx.getSystemService(Context.ALARM_SERVICE);
        if (am == null) return;
        // 闹钟级排期：setAlarmClock 不被 Doze/省电攒批，App 被杀也能到点拉起；
        // 普通精确闹钟在小米等机型上常被电池策略吞掉，要等打开 App 才补发。
        try {
            Intent show = new Intent(ctx, MainActivity.class);
            PendingIntent showPi = PendingIntent.getActivity(ctx, REQ_TAROT, show,
                    PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
            am.setAlarmClock(new AlarmManager.AlarmClockInfo(when, showPi),
                    pendingTarot(ctx));
            return;
        } catch (Exception ignored) {}
        try {
            am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, when, pendingTarot(ctx));
        } catch (SecurityException e) {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, when, pendingTarot(ctx));
        }
    }

    /** 前台服务每分钟自检：闹钟被系统吞掉时，到点计划在这里兜底触发。 */
    public static void watchdogTick(Context ctx) {
        SharedPreferences prefs = ctx.getSharedPreferences("niannian", Context.MODE_PRIVATE);
        if (!prefs.getBoolean("lab_proactive", true)) return;
        long now = System.currentTimeMillis();
        long tarotWhen = prefs.getLong("tarot_plan_when", 0);
        if (tarotWhen > 0 && tarotWhen <= now
                && prefs.getLong("tarot_last_fired_for", 0) != tarotWhen) {
            prefs.edit().putLong("tarot_last_fired_for", tarotWhen).apply();
            new Thread(() -> handleAction(ctx, ACTION_TAROT)).start();
            return;
        }
        long next = prefs.getLong("proactive_next", 0);
        if (next > 0 && next <= now && isDaytime(now)
                && prefs.getLong("proactive_last_fired_for", 0) != next) {
            prefs.edit().putLong("proactive_last_fired_for", next).apply();
            new Thread(() -> handleAction(ctx, ACTION)).start();
        }
    }

    // ===== 塔罗计划：对话完抽一张牌定下次主动时间（牌面只存本机日志，绝不发给她看） =====
    private static final String[] TAROT_MAJOR = {"愚者","魔术师","女祭司","女皇","皇帝","教皇",
            "恋人","战车","力量","隐者","命运之轮","正义","倒吊人","死神","节制","恶魔",
            "高塔","星星","月亮","太阳","审判","世界"};
    private static final String[] TAROT_SUITS = {"权杖","圣杯","宝剑","星币"};
    private static final String[] TAROT_RANKS = {"一","二","三","四","五","六","七","八","九","十",
            "侍从","骑士","王后","国王"};

    /** 牌面→间隔分钟：大牌按序号散布 25-120，小牌按花色基调+点数；逆位拉长。范围 20-180。 */
    static int tarotMinutes(int cardIndex, boolean reversed, boolean nightActive) {
        int mins;
        if (cardIndex < 22) {
            mins = 25 + (cardIndex * 37) % 96;
        } else {
            int minor = cardIndex - 22;
            int suit = minor / 14, rank = minor % 14 + 1;
            int[] suitBase = {20, 35, 45, 60}; // 权杖快、圣杯柔、宝剑慢想、星币稳
            mins = suitBase[suit] + rank * 4;
        }
        if (reversed) mins = mins * 5 / 4 + 10;
        if (nightActive) mins = Math.max(20, Math.min(90, mins * 3 / 5));
        return Math.max(20, Math.min(180, mins));
    }

    /** 牌面基调→内容方向（只影响语气话题，绝不把牌名说给她听）。 */
    static String tarotMood(int cardIndex, boolean reversed) {
        String mood;
        if (cardIndex < 22) {
            String[] major = {
                "轻松新鲜，带点小惊喜逗她开心", "主动一点，变个小花样找她聊",
                "安静惦记，轻轻问她心里在想什么", "照顾型关心，吃喝休息都问到",
                "靠谱稳重，帮她把眼前的事理一理", "温和叮嘱，像记挂她的人一样念一句",
                "暧昧想念，直白说想她、讨一句回应", "有活力，约她玩或聊个热闹话题",
                "鼓励打气，具体夸她一件小事", "安静陪伴，不吵她、陪着就好",
                "分享刚发生的小变化，顺势聊起来", "认真问刚才那件事的后续",
                "体谅她，换个角度安慰不催促", "放下旧烦恼，开启一个新话题",
                "温柔有节奏，慢慢聊不急", "小小吃醋撒娇求关注，但不控制她",
                "突然想起她，关心她现在好不好", "治愈温柔，聊聊愿望和好看的东西",
                "深夜心事，轻轻问她睡不睡得着、在想什么", "开心明亮，分享好笑或好吃的",
                "问她最近那件事后来怎么样，陪她往前看", "圆满专属感，让她觉得被好好惦记"};
            mood = major[cardIndex];
        } else {
            int suit = (cardIndex - 22) / 14;
            String[] suits = {"有活力，约她玩、聊她喜欢的游戏或热闹事",
                    "情感细腻，想念和关心说得柔软具体",
                    "聊聊想法，帮她把心里的结轻轻解开",
                    "生活细节，吃喝、作业、休息这些实际照顾"};
            mood = suits[suit];
        }
        return reversed ? mood + "；但节奏放慢更轻，先安抚不催促，留白多一点" : mood;
    }

    /** 抽牌时记下最近对话快照，到点生成时接着聊，不脱节。 */
    private static String tarotSnapshot(SharedPreferences prefs, String catId) {
        StringBuilder sb = new StringBuilder();
        try {
            JSONArray h = new JSONArray(prefs.getString("history_" + catId, "[]"));
            int start = Math.max(0, h.length() - 4);
            for (int i = start; i < h.length(); i++) {
                JSONObject o = h.optJSONObject(i);
                if (o == null) continue;
                String c = o.optString("content", "").replace("\n", " ");
                if (c.startsWith("[图片")) c = "（她发了图片）";
                else if (c.startsWith("[视频]")) c = "（她发了视频）";
                else if (c.startsWith("[表情包:")) c = "（她发了表情包）";
                if (c.length() > 60) c = c.substring(0, 60) + "…";
                sb.append("user".equals(o.optString("role")) ? "怡宝：" : "你：")
                        .append(c).append("；");
            }
        } catch (Exception ignored) {}
        return sb.toString();
    }

    /** 近三天未完成待办（轻提一句用，不堆清单）。 */
    private static String upcomingTasks(SharedPreferences prefs) {
        StringBuilder sb = new StringBuilder();
        try {
            JSONArray arr = new JSONArray(prefs.getString("td_tasks", "[]"));
            java.text.SimpleDateFormat f =
                    new java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US);
            long today = f.parse(f.format(new java.util.Date())).getTime();
            int n = 0;
            for (int i = 0; i < arr.length() && n < 3; i++) {
                JSONObject t = arr.optJSONObject(i);
                if (t == null || t.optBoolean("done") || t.optBoolean("deleted"))
                    continue;
                String date = t.optString("date", "");
                long d;
                try { d = f.parse(date).getTime(); } catch (Exception e) { continue; }
                long diff = (d - today) / 86400000L;
                if (diff < 0 || diff > 3) continue;
                sb.append(diff == 0 ? "今天" : diff == 1 ? "明天" : diff + "天后")
                        .append("「").append(t.optString("title")).append("」；");
                n++;
            }
        } catch (Exception ignored) {}
        return sb.toString();
    }

    /** 塔罗计划到点的内容方向：牌面基调+抽牌时上下文+现在情境+对她的了解。 */
    private static String tarotPrompt(SharedPreferences prefs, String catId) {
        long now = System.currentTimeMillis();
        Calendar cal = Calendar.getInstance();
        cal.setTimeInMillis(now);
        String mood = prefs.getString("tarot_plan_mood", "");
        String snap = prefs.getString("tarot_plan_snapshot", "");
        String tasks = upcomingTasks(prefs);
        return "\n【这条是计划好来找她的】内容方向：" + mood + "。"
                + "这是内在基调，绝不提塔罗、牌名、抽牌、占卜这些词，"
                + "就像你自然想起她来找她聊天。"
                + (snap.isEmpty() ? "" : "\n你们刚才聊的是：" + snap
                        + "自然接上这个话题或问一句后续，不要装作没聊过，也不要复述原话。")
                + "\n现在情境：" + TimeSense.formatDateTime(now) + "；"
                + TimeSense.scheduleHint(cal) + TimeSense.careHint(cal)
                + (tasks.isEmpty() ? "" : "\n她近三天的事：" + tasks
                        + "最多轻轻提一句关心进度，不要堆待办不要催。")
                + "\n你了解她：数字媒体艺术学生，专业作业多，常赶作业和背单词备考雅思；"
                + "睡得偏晚，有早课约8:20起、没早课约9:30起；喜欢罗小黑、无畏契约、"
                + "一人之下、F1、音乐剧（Hamilton、EPIC），喜欢灰蓝 ins 韩系、"
                + "静谧慢节奏的生活；缺陪伴，喜欢具体真实的关心，不喜欢模板情话。"
                + "结合这些和当前时段选一个最贴合的点聊，一到三句，具体细节，"
                + "结尾留个好回的小问题。";
    }

    static String tarotCardName(int cardIndex) {
        if (cardIndex < 22) return TAROT_MAJOR[cardIndex];
        int minor = cardIndex - 22;
        return TAROT_SUITS[minor / 14] + TAROT_RANKS[minor % 14];
    }

    /** 对话结束（她发消息、小猫回复完）调用：抽牌、算时间、持久化、精确闹钟。 */
    public static void planAfterConversation(Context ctx, String catId) {
        if (catId == null || "shuangmao".equals(catId)) return;
        SharedPreferences prefs = ctx.getSharedPreferences("niannian", Context.MODE_PRIVATE);
        if (!prefs.getBoolean("lab_proactive", true)) return;
        drawAndPlan(ctx, prefs, catId, "对话后抽牌");
    }

    private static void drawAndPlan(Context ctx, SharedPreferences prefs,
                                    String catId, String reason) {
        long now = System.currentTimeMillis();
        long seed = now ^ (catId == null ? 0 : catId.hashCode());
        Random rnd = new Random(seed); // 可复现：种子落盘，日志能回答为什么这个时候
        int card = rnd.nextInt(78);
        boolean reversed = rnd.nextBoolean();
        boolean nightActive = isNight(now);
        int mins = tarotMinutes(card, reversed, nightActive);
        long when = adjustForClassAndNight(now + mins * 60_000L, card, now);
        String cardName = tarotCardName(card) + (reversed ? "逆位" : "正位");
        prefs.edit()
                .putLong("tarot_plan_when", when)
                .putString("tarot_plan_cat", catId)
                .putString("tarot_plan_card", cardName)
                .putInt("tarot_plan_minutes", mins)
                .putLong("tarot_plan_drawn_at", now)
                .putLong("tarot_plan_seed", seed)
                .putInt("tarot_plan_postpones", 0)
                .putString("tarot_plan_mood", tarotMood(card, reversed))
                .putString("tarot_plan_snapshot", tarotSnapshot(prefs, catId))
                .apply();
        appendTarotLog(prefs, now, reason + " " + catId + " " + cardName
                + " 间隔" + mins + "分钟 计划" + fmtTime(when));
        scheduleTarotAt(ctx, when);
    }

    /** 只避上课（推到下课后）；落到深夜也照发并弹通知，她没打开 App 也要收到提示。 */
    private static long adjustForClassAndNight(long candidate, int card, long now) {
        if (isNight(now)) return candidate; // 深夜时段照牌走，到点直接发+通知
        for (int guard = 0; guard < 4; guard++) {
            Calendar c = Calendar.getInstance();
            c.setTimeInMillis(candidate);
            int min = c.get(Calendar.HOUR_OF_DAY) * 60 + c.get(Calendar.MINUTE);
            int[] iv = classInterval(c.get(Calendar.DAY_OF_WEEK));
            boolean moved = false;
            for (int i = 0; i + 1 < iv.length; i += 2) {
                if (min >= iv[i] && min < iv[i + 1]) {
                    candidate = atMinute(candidate, iv[i + 1] + 10 + card % 16)
                            .getTimeInMillis();
                    moved = true;
                    break;
                }
            }
            if (!moved) break;
        }
        return candidate <= now ? now + 20 * 60_000L : candidate;
    }

    private static String fmtTime(long t) {
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(t);
        return (c.get(Calendar.MONTH) + 1) + "月" + c.get(Calendar.DAY_OF_MONTH) + "日 "
                + String.format(java.util.Locale.US, "%02d:%02d",
                        c.get(Calendar.HOUR_OF_DAY), c.get(Calendar.MINUTE));
    }

    private static void appendTarotLog(SharedPreferences prefs, long now, String line) {
        try {
            JSONArray log = new JSONArray(prefs.getString("tarot_plan_log", "[]"));
            log.put(fmtTime(now) + " " + line);
            while (log.length() > 20) log.remove(0);
            prefs.edit().putString("tarot_plan_log", log.toString()).apply();
        } catch (Exception ignored) {}
    }

    /** 开机/打开 App 时恢复塔罗计划闹钟；已过期就尽快补发，没打开 App 也发+通知。 */
    private static void restoreTarotPlan(Context ctx, SharedPreferences prefs) {
        long when = prefs.getLong("tarot_plan_when", 0);
        if (when <= 0) return;
        long now = System.currentTimeMillis();
        scheduleTarotAt(ctx, when > now ? when : now + 60_000L);
    }

    /** 实验室显示用：只给时间/间隔，不剧透牌面。 */
    public static String tarotPlanSummary(SharedPreferences prefs) {
        long when = prefs.getLong("tarot_plan_when", 0);
        if (when <= 0) return "还没有计划：和念念聊一轮，她会自己抽牌定下次找你的时间。";
        String cat = prefs.getString("tarot_plan_cat", "niannian");
        int mins = prefs.getInt("tarot_plan_minutes", 0);
        return "下次主动：" + fmtTime(when) + "（" + cat + "，抽牌定的间隔约"
                + mins + "分钟，牌面不剧透）";
    }

    private static boolean isDaytime(long t) {
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(t);
        int min = c.get(Calendar.HOUR_OF_DAY) * 60 + c.get(Calendar.MINUTE);
        return min >= DAY_START_MIN && min < DAY_END_MIN;
    }

    private static void scheduleAt(Context ctx, long when) {
        AlarmManager am = (AlarmManager) ctx.getSystemService(Context.ALARM_SERVICE);
        if (am == null) return;
        // 精确闹钟：旧版非精确闹钟会被系统攒批推迟，她等半天没消息。
        // USE_EXACT_ALARM 已声明；万一被系统拒就回落非精确，不崩。
        try {
            am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, when, pending(ctx));
        } catch (SecurityException e) {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, when, pending(ctx));
        }
    }

    private static void scheduleNightAt(Context ctx, long when) {
        AlarmManager am = (AlarmManager) ctx.getSystemService(Context.ALARM_SERVICE);
        if (am == null) return;
        try {
            am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, when, pendingNight(ctx));
        } catch (SecurityException e) {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, when, pendingNight(ctx));
        }
    }

    private static void scheduleHolidayAt(Context ctx, long when) {
        AlarmManager am = (AlarmManager) ctx.getSystemService(Context.ALARM_SERVICE);
        if (am == null) return;
        am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, when, pendingHoliday(ctx));
    }

    /** 今天已发次数（按本地日期记）。 */
    private static int sentToday(SharedPreferences prefs) {
        String today = dayKey(System.currentTimeMillis());
        return today.equals(prefs.getString("proactive_day", ""))
                ? prefs.getInt("proactive_count", 0) : 0;
    }

    private static String dayKey(long t) {
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(t);
        return c.get(Calendar.YEAR) + "-" + (c.get(Calendar.MONTH) + 1)
                + "-" + c.get(Calendar.DAY_OF_MONTH);
    }

    /** 她上课时段（她的时钟，分钟）：周一下午/周三下午校企、周四上午+晚上、周五晚上。 */
    static int[] classInterval(int dow) {
        // 返回当天全部上课区间拼成的数组 [起1,止1,起2,止2...]，没课返回空
        switch (dow) {
            case Calendar.MONDAY:
            case Calendar.WEDNESDAY:
                return new int[]{15 * 60, 18 * 60 + 10};
            case Calendar.THURSDAY:
                return new int[]{9 * 60, 13 * 60, 19 * 60, 22 * 60 + 10};
            case Calendar.FRIDAY:
                return new int[]{19 * 60, 22 * 60 + 10};
            default:
                return new int[0];
        }
    }

    static boolean inClass(long t) {
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(t);
        int min = c.get(Calendar.HOUR_OF_DAY) * 60 + c.get(Calendar.MINUTE);
        int[] iv = classInterval(c.get(Calendar.DAY_OF_WEEK));
        for (int i = 0; i + 1 < iv.length; i += 2)
            if (min >= iv[i] && min < iv[i + 1]) return true;
        return false;
    }

    /**
     * 算下一次时间：白天约每小时一条黏人报备。
     * 今天第一条尽快（打开 App 后 5-15 分钟内），之后间隔 35-55 分钟；
     * 落进上课时段就推到下课后，超过 22:30 或今天满 16 条就明天早上。
     */
    static long computeNext(long now, int sentToday, Random rnd) {
        Calendar cal = Calendar.getInstance();
        cal.setTimeInMillis(now);
        int minNow = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE);
        long candidate;
        if (sentToday >= MAX_PER_DAY || minNow >= DAY_END_MIN) {
            candidate = tomorrowMorning(now, rnd);
        } else if (minNow < DAY_START_MIN) {
            Calendar t = atMinute(now, DAY_START_MIN + rnd.nextInt(50));
            candidate = t.getTimeInMillis();
        } else if (sentToday == 0) {
            candidate = now + (5 + rnd.nextInt(11)) * 60_000L;
        } else {
            candidate = now + (35 + rnd.nextInt(21)) * 60_000L;
        }
        // 避开上课：推到下课后 10-25 分钟；推过 22:30 就明天早上
        for (int guard = 0; guard < 4; guard++) {
            Calendar c = Calendar.getInstance();
            c.setTimeInMillis(candidate);
            int min = c.get(Calendar.HOUR_OF_DAY) * 60 + c.get(Calendar.MINUTE);
            if (min >= DAY_END_MIN) return tomorrowMorning(now, rnd);
            int[] iv = classInterval(c.get(Calendar.DAY_OF_WEEK));
            boolean moved = false;
            for (int i = 0; i + 1 < iv.length; i += 2) {
                if (min >= iv[i] && min < iv[i + 1]) {
                    candidate = atMinute(candidate, iv[i + 1] + 10 + rnd.nextInt(15))
                            .getTimeInMillis();
                    moved = true;
                    break;
                }
            }
            if (!moved) break;
        }
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(candidate);
        int min = c.get(Calendar.HOUR_OF_DAY) * 60 + c.get(Calendar.MINUTE);
        if (min >= DAY_END_MIN || candidate <= now) return tomorrowMorning(now, rnd);
        return candidate;
    }

    private static Calendar atMinute(long base, int minuteOfDay) {
        Calendar t = Calendar.getInstance();
        t.setTimeInMillis(base);
        t.set(Calendar.HOUR_OF_DAY, minuteOfDay / 60);
        t.set(Calendar.MINUTE, minuteOfDay % 60);
        t.set(Calendar.SECOND, 0);
        t.set(Calendar.MILLISECOND, 0);
        return t;
    }

    private static long tomorrowMorning(long now, Random rnd) {
        Calendar t = atMinute(now, DAY_START_MIN + rnd.nextInt(50));
        t.add(Calendar.DAY_OF_YEAR, 1);
        return t.getTimeInMillis();
    }

    private static void scheduleNext(Context ctx, SharedPreferences prefs) {
        long now = System.currentTimeMillis();
        long last = prefs.getLong("proactive_last_ts", 0);
        // 刚发过不久就从那条之后算间隔，避免升级重排时连发
        long base = (last > 0 && now - last < 35 * 60_000L
                && dayKey(last).equals(dayKey(now))) ? last : now;
        long when = computeNext(base, sentToday(prefs), new Random());
        if (when <= now) when = computeNext(now, sentToday(prefs), new Random());
        prefs.edit().putLong("proactive_next", when).apply();
        scheduleAt(ctx, when);
    }

    @Override
    public void onReceive(Context context, Intent intent) {
        final Context ctx = context.getApplicationContext();
        final String action = intent.getAction();
        // 先拉前台服务保活再发（生成+语音可能超 goAsync 的约10秒，进程被杀消息就丢了，
        // 只能等她打开 App 才补发）；服务拉不起来才在接收器里兜底发。
        try {
            ProactiveService.start(ctx, action);
            return;
        } catch (Exception ignored) {}
        final PendingResult pr = goAsync();
        new Thread(() -> {
            try { handleAction(ctx, action); }
            catch (Exception ignored) {}
            finally { pr.finish(); }
        }).start();
    }

    /** 真正处理到点动作（前台服务线程或接收器兜底线程调用，同步执行）。 */
    public static void handleAction(Context context, String action) {
        final Context ctx = context.getApplicationContext();
        ProactiveReceiver self = new ProactiveReceiver();
        final SharedPreferences prefs =
                ctx.getSharedPreferences("niannian", Context.MODE_PRIVATE);
        if (!prefs.getBoolean("lab_proactive", true)) return;
        int hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY);
        boolean holiday = ACTION_HOLIDAY.equals(action);
        boolean night = ACTION_NIGHT.equals(action);
        if (ACTION_TAROT.equals(action)) {
            long now = System.currentTimeMillis();
            String catId = prefs.getString("tarot_plan_cat", "niannian");
            boolean nightNow = isNight(now);
            // 塔罗到点直接发：没打开 App 也发，并弹系统通知提示她（不顺延、不因满额取消）
            if (!nightNow && inClass(now)) { // 只保留白天避上课，推到下课后
                long when = adjustForClassAndNight(now + 20 * 60_000L, 0, now);
                prefs.edit().putLong("tarot_plan_when", when).apply();
                appendTarotLog(prefs, now, "上课中，推到" + fmtTime(when));
                scheduleTarotAt(ctx, when);
                return;
            }
            prefs.edit().putLong("tarot_last_fired_for",
                    prefs.getLong("tarot_plan_when", 0)).apply();
            try {
                self.deliver(ctx, prefs, false, nightNow, catId, true);
                appendTarotLog(prefs, System.currentTimeMillis(),
                        "已按计划发出 " + catId);
            } catch (Exception ignored) {
            } finally {
                drawAndPlan(ctx, prefs, catId, "发出后抽牌");
            }
            return;
        }
        if (night) {
            long now = System.currentTimeMillis();
            // 她没在用 App（不在前台且 25 分钟内没打开过）就不弹窗吵睡，等她下次打开再陪
            boolean active = appForeground(ctx)
                    || now - prefs.getLong("night_last_open_ts", 0) < 25 * 60_000L;
            long tarotWhen = prefs.getLong("tarot_plan_when", 0);
            if (tarotWhen > now && tarotWhen - now < 60 * 60_000L) {
                prefs.edit().remove("night_next").apply(); return; // 让塔罗计划先发，不叠发
            }
            if (!isNight(now) || !active || nightSent(prefs) >= MAX_NIGHT) {
                prefs.edit().remove("night_next").apply();
                return;
            }
            try { self.deliver(ctx, prefs, false, true); }
            catch (Exception ignored) {
            } finally {
                    // 之后间隔 35-55 分钟再来；到时她不在用就自动停，不轰炸
                    long when = System.currentTimeMillis()
                            + (35 + new Random().nextInt(21)) * 60_000L;
                    if (isNight(when) && nightSent(prefs) < MAX_NIGHT) {
                        prefs.edit().putLong("night_next", when).apply();
                        scheduleNightAt(ctx, when);
                    } else {
                        prefs.edit().remove("night_next").apply();
                    }
            }
            return;
        }
        if (holiday) {
            // 节日问候不占每天报备额度，但深夜不发、已问候不重复
            String today = dayKey(System.currentTimeMillis());
            if (hour < 8 || hour >= 22
                    || Holidays.festivalToday(System.currentTimeMillis()) == null
                    || today.equals(prefs.getString("holiday_greeted_day", ""))) {
                ensureHoliday(ctx, prefs);
                return;
            }
        } else if (hour < 9 || hour >= 23 || sentToday(prefs) >= MAX_PER_DAY
                || inClass(System.currentTimeMillis())
                || (prefs.getLong("tarot_plan_when", 0) > System.currentTimeMillis()
                        && prefs.getLong("tarot_plan_when", 0)
                                - System.currentTimeMillis() < 60 * 60_000L)) {
            scheduleNext(ctx, prefs); // 深夜/已满额/她在上课：只改期不发
            return;
        }
        try {
            self.deliver(ctx, prefs, holiday);
        } catch (Exception ignored) {
        } finally {
            if (holiday) ensureHoliday(ctx, prefs);
            else scheduleNext(ctx, prefs);
        }
    }

    private void deliver(Context ctx, SharedPreferences prefs, boolean holidayGreeting) throws Exception {
        deliver(ctx, prefs, holidayGreeting, false);
    }

    private void deliver(Context ctx, SharedPreferences prefs, boolean holidayGreeting,
                         boolean night) throws Exception {
        deliver(ctx, prefs, holidayGreeting, night, null);
    }

    private void deliver(Context ctx, SharedPreferences prefs, boolean holidayGreeting,
                         boolean night, String forcedId) throws Exception {
        deliver(ctx, prefs, holidayGreeting, night, forcedId, false);
    }

    private void deliver(Context ctx, SharedPreferences prefs, boolean holidayGreeting,
                         boolean night, String forcedId, boolean forceNotify)
            throws Exception {
        Random rnd = new Random();
        String festival = Holidays.festivalToday(System.currentTimeMillis());
        String id, name;
        boolean groupChat = false;
        if (forcedId != null) {
            id = forcedId;
            name = displayName(prefs, id, baseName(prefs, id, "小猫"));
        } else if (holidayGreeting) {
            id = CATS[0][0];
            name = displayName(prefs, id, CATS[0][1]);
        } else {
            // 念念最黏（约 12 条）；每 4 条里有 1 条轮到其他小猫来找她玩
            // （波点/笑笑/团子/晕晕/boli 等自定义猫轮流，群聊不占主动名额）
            int slot = night ? nightSent(prefs) : sentToday(prefs);
            // 深夜主力念念+晕晕（晕晕晚上不睡），其他小猫偶尔来：8 条里念念4晕晕3其他1
            boolean nightYunyun = night && (slot % 8 == 1 || slot % 8 == 3 || slot % 8 == 5);
            boolean otherSlot = night ? (slot % 8 == 7) : (slot % 4 == 3);
            groupChat = forcedId == null && !holidayGreeting && slot % 8 == 7; // 群聊主动闲聊互聊
            if (nightYunyun) {
                id = "yunyun";
                name = displayName(prefs, id, "晕晕小猫");
            } else if (!otherSlot) {
                id = CATS[0][0];
                name = displayName(prefs, id, CATS[0][1]);
            } else {
                List<String[]> pool = new ArrayList<>();
                for (int i = 1; i < CATS.length; i++)
                    // 晕晕白天睡懒觉少来、深夜已是主力，轮流池里不再占名额
                    if (!"shuangmao".equals(CATS[i][0])
                            && !"yunyun".equals(CATS[i][0])) pool.add(CATS[i]);
                try {
                    JSONArray custom = new JSONArray(prefs.getString("custom_contacts", "[]"));
                    for (int i = 0; i < custom.length(); i++) {
                        JSONObject o = custom.optJSONObject(i);
                        if (o != null && !o.optString("id").isEmpty())
                            pool.add(new String[]{o.optString("id"), o.optString("name", "小猫")});
                    }
                } catch (Exception ignored) {}
                // 按天+时段轮流，保证每只小猫都轮得到来找她
                int rot = Calendar.getInstance().get(Calendar.DAY_OF_YEAR) + slot / 4;
                String[] cat = pool.get(Math.floorMod(rot, pool.size()));
                id = cat[0];
                name = displayName(prefs, id, cat[1]);
            }
        }
        if (groupChat) {
            deliverGroupIdle(ctx, prefs, night, rnd);
            SharedPreferences.Editor ed = prefs.edit();
            if (night) ed.putString("night_day", nightKey(System.currentTimeMillis()))
                    .putInt("night_count", nightSent(prefs) + 1)
                    .putLong("night_last_ts", System.currentTimeMillis());
            else ed.putString("proactive_day", dayKey(System.currentTimeMillis()))
                    .putInt("proactive_count", sentToday(prefs) + 1)
                    .putLong("proactive_last_ts", System.currentTimeMillis());
            ed.apply();
            return;
        }
        // 节日当天普通主动消息若正好抽到念念且还没问候，就把这条当节日问候
        boolean asGreeting = holidayGreeting || (festival != null && "niannian".equals(id)
                && !dayKey(System.currentTimeMillis())
                        .equals(prefs.getString("holiday_greeted_day", "")));

        // 群聊先定发言猫（念念不在群里），文案按发言猫自己的人设生成，不生成完再随机署名
        String genId = id, genName = name, senderName = null;
        if ("shuangmao".equals(id)) {
            String[][] members = {{"bodian", "波点小猫"}, {"xiaoxiao", "笑笑小猫"},
                    {"tuanzi", "白猫团子"}, {"yunyun", "晕晕小猫"}};
            try {
                JSONArray saved = new JSONArray(prefs.getString("group_members", "[]"));
                if (saved.length() > 0) {
                    List<String[]> list = new ArrayList<>();
                    for (int i = 0; i < saved.length(); i++) {
                        String mid = saved.optString(i);
                        if (mid.isEmpty() || "niannian".equals(mid)) continue;
                        list.add(new String[]{mid, displayName(prefs, mid, "小猫")});
                    }
                    if (!list.isEmpty()) members = list.toArray(new String[0][]);
                }
            } catch (Exception ignored) {}
            String[] sender = members[rnd.nextInt(members.length)];
            genId = sender[0];
            genName = sender[1];
            senderName = sender[1];
            String gn = prefs.getString("group_name", "").trim();
            name = gn.isEmpty() ? "猫咪小分队" : gn;
        }
        String text = null;
        // 分享链接（每天至多两条真实公开链接，抓不到不编）：笑笑以搞笑视频为主，
        // 她来找怡宝时大多先试搞笑链接；其他小猫偶尔分享她喜欢的话题
        int linkCount = dayKey(System.currentTimeMillis())
                .equals(prefs.getString("link_share_day", ""))
                ? prefs.getInt("link_share_count", 1) : 0;
        boolean xiaoxiao = "xiaoxiao".equals(genId);
        if (!asGreeting && !forceNotify && linkCount < 2
                && rnd.nextInt(100) < (xiaoxiao ? 85 : 20)) {
            LinkShare.Share fetched = LinkShare.fetchShare(prefs, rnd, xiaoxiao);
            if (fetched != null) {
                // 分享文案按发言猫的性格说
                text = fetched.forCat(genId, baseName(prefs, genId, genName),
                        personaOf(prefs, genId), ownExtra(prefs, genId), rnd).message();
                prefs.edit().putString("link_share_day",
                                dayKey(System.currentTimeMillis()))
                        .putInt("link_share_count", linkCount + 1).apply();
            }
        }
        if (text == null) text = apiTextWithFallback(ctx, prefs, genId, genName,
                asGreeting ? festival : null, id,
                forceNotify ? tarotPrompt(prefs, genId) : null);
        if (text == null || text.trim().isEmpty())
            text = asGreeting ? Holidays.greeting(festival, rnd)
                    : forceNotify ? tarotLocalText(prefs, genId, genName, id, rnd)
                    : localText(prefs, genId, genName, id, rnd);
        text = text.trim();
        int cap = text.contains("http") ? 400 : 120;
        if (text.length() > cap) { // 只在句界截断，不留残句
            int cut = -1;
            for (char end : new char[]{'。','！','？','!','?'})
                cut = Math.max(cut, text.lastIndexOf(end, cap));
            text = cut > 8 ? text.substring(0, cut + 1) : text.substring(0, cap);
        }

        JSONArray h;
        try { h = new JSONArray(prefs.getString("history_" + id, "[]")); }
        catch (Exception e) { h = new JSONArray(); }
        JSONObject o = new JSONObject();
        o.put("role", "assistant");
        o.put("content", text);
        o.put("time", System.currentTimeMillis());
        o.put("proactive", true);
        // 主动报备偶尔语音（分享链接的不念）
        boolean voice = !text.contains("http")
                && CatVoice.shouldVoiceProactive(prefs, text, rnd);
        String voiceLine = text;
        if (voice) { // 台词补全 + 预合成校验，失败只发文字；转文字保留完整原文不截断
            voiceLine = CatVoice.voiceLine(text);
            if (voiceLine.isEmpty() || !prefetchVoice(ctx, prefs, voiceLine, genId)) voice = false;
        }
        if (voice) {
            o.put("voice", true);
            o.put("voiceDur", CatVoice.durationSec(voiceLine, genId));
        }
        if ("shuangmao".equals(id)) {
            o.put("sender", genId);
            o.put("senderName", senderName);
        }
        if (asGreeting) o.put("holiday", festival);
        h.put(o);
        String today = dayKey(System.currentTimeMillis());
        SharedPreferences.Editor ed = prefs.edit()
                .putString("history_" + id, h.toString());
        if (asGreeting) ed.putString("holiday_greeted_day", today).remove("holiday_next");
        if (night)
            ed.putString("night_day", nightKey(System.currentTimeMillis()))
                    .putInt("night_count", nightSent(prefs) + 1)
                    .putLong("night_last_ts", System.currentTimeMillis());
        else if (!holidayGreeting)
            ed.putString("proactive_day", today)
                    .putInt("proactive_count", sentToday(prefs) + 1)
                    .putLong("proactive_last_ts", System.currentTimeMillis());
        ed.apply();
        boolean muted = prefs.getBoolean("mute_" + id, false)
                || ("shuangmao".equals(id) && prefs.getBoolean("group_fold", false));
        if (forceNotify || !muted) // 塔罗计划到点必须有提示，免打扰也不拦
            notify(ctx, id, senderName != null ? senderName + " · " + name : name,
                    voice ? "[语音] " + text : text);
    }

    /** 群聊主动闲聊：2-3 只小猫互相聊天接话，念念不在群里，每只按自己口癖。 */
    private void deliverGroupIdle(Context ctx, SharedPreferences prefs,
                                  boolean night, Random rnd) throws Exception {
        List<String[]> members = new ArrayList<>();
        String[][] defaults = {{"bodian", "波点小猫"}, {"xiaoxiao", "笑笑小猫"},
                {"tuanzi", "白猫团子"}, {"yunyun", "晕晕小猫"}};
        try {
            JSONArray saved = new JSONArray(prefs.getString("group_members", "[]"));
            if (saved.length() > 0) {
                for (int i = 0; i < saved.length(); i++) {
                    String mid = saved.optString(i);
                    if (mid.isEmpty() || "niannian".equals(mid)
                            || "shuangmao".equals(mid)) continue;
                    members.add(new String[]{mid, displayName(prefs, mid,
                            baseName(prefs, mid, "小猫"))});
                }
            }
        } catch (Exception ignored) {}
        if (members.isEmpty()) {
            for (String[] d : defaults) members.add(d);
            try {
                JSONArray custom = new JSONArray(prefs.getString("custom_contacts", "[]"));
                for (int i = 0; i < custom.length(); i++) {
                    JSONObject o = custom.optJSONObject(i);
                    if (o != null && CatPersona.isBoli(o.optString("id"),
                            o.optString("name")))
                        members.add(new String[]{o.optString("id"),
                                o.optString("name", "boli")});
                }
            } catch (Exception ignored) {}
        }
        if (members.size() < 2) return;
        java.util.Collections.shuffle(members, rnd);
        // 深夜晕晕先开场（夜猫子），白天晕晕少开场
        if (night) {
            for (int i = 0; i < members.size(); i++)
                if ("yunyun".equals(members.get(i)[0])) {
                    members.add(0, members.remove(i)); break;
                }
        }
        int count = Math.min(members.size(), 2 + rnd.nextInt(2)); // 2-3 只
        JSONArray h;
        try { h = new JSONArray(prefs.getString("history_shuangmao", "[]")); }
        catch (Exception e) { h = new JSONArray(); }
        String prevName = null, prevText = null, lastText = null, lastName = null;
        String topic = null; // 本轮话题由开场句定死，后续猫按话题链接上一句
        long now = System.currentTimeMillis();
        java.util.List<String> roundSaid = new java.util.ArrayList<>();
        for (int i = 0; i < count; i++) {
            String[] m = members.get(i);
            String text = CatPersona.groupChatLine(m[0],
                    baseName(prefs, m[0], m[1]), personaOf(prefs, m[0]),
                    ownExtra(prefs, m[0]), i == 0, prevName, prevText, topic, rnd);
            if (i == 0) topic = CatPersona.groupTopic(text);
            else if (CatPersona.groupOffTopic(text, topic, prevName))
                text = CatPersona.groupChatLine(m[0],
                        baseName(prefs, m[0], m[1]), personaOf(prefs, m[0]),
                        ownExtra(prefs, m[0]), false, prevName, prevText, topic, rnd);
            // 防重复上下文：本轮已说台词不许撞，撞了重抽（最多8次），仍撞就跳过这只
            for (int tries = 0; tries < 8 && (CatPersona.tooSimilar(text, roundSaid)
                    || CatPersona.isPureEcho(text)); tries++)
                text = CatPersona.groupChatLine(m[0],
                        baseName(prefs, m[0], m[1]), personaOf(prefs, m[0]),
                        ownExtra(prefs, m[0]), i == 0, prevName, prevText, topic, rnd);
            if (CatPersona.tooSimilar(text, roundSaid) || CatPersona.isPureEcho(text))
                continue;
            roundSaid.add(text);
            JSONObject o = new JSONObject();
            o.put("role", "assistant"); o.put("content", text);
            o.put("sender", m[0]); o.put("senderName", m[1]);
            o.put("time", now + i * 1000L); o.put("proactive", true);
            h.put(o);
            prevName = m[1]; prevText = text; lastText = text; lastName = m[1];
        }
        prefs.edit().putString("history_shuangmao", h.toString()).apply();
        boolean muted = prefs.getBoolean("mute_shuangmao", false)
                || prefs.getBoolean("group_fold", false);
        if (!muted && lastText != null)
            notify(ctx, "shuangmao", lastName + " · 猫咪小分队", lastText);
    }

    /** 主动语音预合成：Qwen/在线多通道重试并校验，成功才发语音气泡。 */
    private boolean prefetchVoice(Context ctx, SharedPreferences prefs,
                                  String line, String catId) {
        try {
            java.io.File dir = new java.io.File(ctx.getCacheDir(), "voice_cache");
            if (!dir.exists()) dir.mkdirs();
            float pitch = CatVoice.pitch(catId), rate = CatVoice.rate(catId);
            if ("niannian".equals(catId)
                    && !prefs.getString("voice_qwen_key", "").trim().isEmpty()) {
                java.io.File cache = cacheFile(dir, line, "qwen-b-emo", 0, 0);
                if (validCache(cache, line)) return true;
                cache.delete();
                for (int i = 0; i < 2; i++) {
                    try {
                        byte[] a = OnlineVoice.synthesizeQwen(line,
                                prefs.getString("voice_qwen_key", "").trim());
                        if (writeCache(cache, a, line)) return true;
                    } catch (Exception ignored) {}
                }
            }
            String voiceId = OnlineVoice.defaultFor(catId);
            int pitchHz = Math.round((pitch - 1f) * 100);
            int ratePct = Math.round((rate - 1f) * 100);
            java.io.File cache = cacheFile(dir, line, voiceId, pitchHz, ratePct);
            if (validCache(cache, line)) return true;
            cache.delete();
            for (int i = 0; i < 2; i++) {
                try {
                    byte[] a = OnlineVoice.synthesize(line, voiceId, pitchHz, ratePct);
                    if (writeCache(cache, a, line)) return true;
                } catch (Exception ignored) {}
            }
            try {
                byte[] a = OnlineVoice.synthesizeBaidu(line, rate);
                return writeCache(cache, a, line);
            } catch (Exception ignored) { return false; }
        } catch (Exception e) { return false; }
    }

    private java.io.File cacheFile(java.io.File dir, String line, String voiceId,
                                   int pitchHz, int ratePct) throws Exception {
        byte[] digest = java.security.MessageDigest.getInstance("SHA-256")
                .digest(OnlineVoice.cacheKey(line, voiceId, pitchHz, ratePct)
                        .getBytes("UTF-8"));
        StringBuilder sb = new StringBuilder();
        for (byte b : digest) sb.append(String.format(java.util.Locale.US, "%02x", b));
        return new java.io.File(dir, sb.toString() + ".mp3");
    }

    private boolean validCache(java.io.File cache, String line) {
        try {
            return cache.exists() && cache.length() >= 4000
                    && OnlineVoice.validAudio(
                            java.nio.file.Files.readAllBytes(cache.toPath()), line);
        } catch (Exception e) { return false; }
    }

    private boolean writeCache(java.io.File cache, byte[] audio, String line) {
        if (!OnlineVoice.validAudio(audio, line)) return false;
        try {
            java.io.File tmp = new java.io.File(cache.getParent(),
                    cache.getName() + ".tmp");
            try (java.io.FileOutputStream os = new java.io.FileOutputStream(tmp)) {
                os.write(audio);
            }
            if (!validCache(tmp, line)) { tmp.delete(); return false; }
            cache.delete();
            if (!tmp.renameTo(cache)) {
                try (java.io.FileOutputStream os =
                             new java.io.FileOutputStream(cache)) { os.write(audio); }
                tmp.delete();
            }
            return validCache(cache, line);
        } catch (Exception e) { return false; }
    }

    private String displayName(SharedPreferences prefs, String id, String fallback) {
        if ("shuangmao".equals(id)) {
            String gn = prefs.getString("group_name", "").trim();
            return gn.isEmpty() ? "猫咪小分队" : gn;
        }
        String remark = prefs.getString("remark_" + id, "").trim();
        return remark.isEmpty() ? fallback : remark;
    }

    /** 原名（备注名另算）：内置猫用内置名，自定义猫查 custom_contacts。 */
    private String baseName(SharedPreferences prefs, String id, String fallback) {
        String b = CatPersona.builtinName(id);
        if (b != null) return b;
        try {
            JSONArray custom = new JSONArray(prefs.getString("custom_contacts", "[]"));
            for (int i = 0; i < custom.length(); i++) {
                JSONObject o = custom.optJSONObject(i);
                if (o != null && id.equals(o.optString("id"))
                        && !o.optString("name").isEmpty())
                    return o.optString("name");
            }
        } catch (Exception ignored) {}
        return fallback;
    }

    /** 这只猫的人设原文：内置猫用内置人设，自定义猫（含 boli）用她填的 persona。 */
    private String personaOf(SharedPreferences prefs, String id) {
        String b = CatPersona.builtinPersona(id);
        if (b != null) return b;
        try {
            JSONArray custom = new JSONArray(prefs.getString("custom_contacts", "[]"));
            for (int i = 0; i < custom.length(); i++) {
                JSONObject o = custom.optJSONObject(i);
                if (o != null && id.equals(o.optString("id")))
                    return o.optString("persona", "");
            }
        } catch (Exception ignored) {}
        return "";
    }

    private String ownExtra(SharedPreferences prefs, String id) {
        return prefs.contains("extra_prompt_" + id)
                ? prefs.getString("extra_prompt_" + id, "") : "";
    }

    /** 补充人设/长期记忆：自有优先（含自有为空），没设过才跟随全部默认，与主界面口径一致。 */
    private String prefOrGlobal(SharedPreferences prefs, String field, String id) {
        return prefs.contains(field + "_" + id)
                ? prefs.getString(field + "_" + id, "")
                : prefs.getString(field, "");
    }

    /**
     * 模型用量耗尽/接口卡住时不许拖住主动消息：最多等 12 秒，
     * 超时、报错、返回用量类错误文案一律回落本地话术池（不依赖模型用量）。
     * 撞到 429/用量不足就冷却 6 小时，期间直接本地发，不再白等。
     */
    private String apiTextWithFallback(final Context ctx,
                                       final SharedPreferences prefs, final String id,
                                       final String name, final String festival,
                                       final String historyId,
                                       final String extraPrompt) {
        if (System.currentTimeMillis()
                < prefs.getLong("proactive_api_cooldown_until", 0)) return null;
        final String[] out = new String[1];
        final Exception[] err = new Exception[1];
        Thread t = new Thread(() -> {
            try { out[0] = apiText(ctx, prefs, id, name, festival, historyId, extraPrompt); }
            catch (Exception e) { err[0] = e; }
        });
        t.setDaemon(true);
        t.start();
        try { t.join(12_000L); } catch (InterruptedException ignored) {}
        String text = out[0];
        String probe = ((err[0] == null ? "" : String.valueOf(err[0].getMessage()))
                + " " + (text == null ? "" : text)).toLowerCase();
        boolean quota = probe.contains("429") || probe.contains("quota")
                || probe.contains("insufficient") || probe.contains("rate limit")
                || probe.contains("用量") || probe.contains("额度")
                || probe.contains("余额不足");
        if (quota) {
            prefs.edit().putLong("proactive_api_cooldown_until",
                    System.currentTimeMillis() + 6 * 3600_000L).apply();
            return null;
        }
        if (t.isAlive() || err[0] != null || text == null || text.trim().isEmpty())
            return null;
        return text;
    }

    /** 有 API Key（非 ChatGPT/本地通道）时按人设生成一句；没有就返回 null 走本地池。
     *  greetingFestival 非空时这条必须是节日问候。 */
    private String apiText(Context ctx, SharedPreferences prefs, String id, String name,
                           String greetingFestival, String historyId,
                           String extraPrompt) throws Exception {
        String provider = prefs.getString("provider_" + id,
                prefs.getString("provider", "apikey"));
        boolean chatgpt = "chatgpt".equals(provider);
        if (!chatgpt && !"apikey".equals(provider)) return null;
        String vendor = prefs.getString("api_vendor_" + id,
                prefs.getString("api_vendor", "openai"));
        String key = first(prefs, "api_key_" + id + "_" + vendor, "api_key_" + vendor);
        if (!chatgpt && key.trim().isEmpty()) return null;
        String base = first(prefs, "base_url_" + id + "_" + vendor, "base_url_" + vendor);
        if (base.trim().isEmpty()) base = "deepseek".equals(vendor)
                ? "https://api.deepseek.com/v1"
                : "gemini".equals(vendor)
                ? "https://generativelanguage.googleapis.com/v1beta/openai"
                : "https://api.openai.com/v1";
        String model = first(prefs, "model_" + id + "_" + vendor, "model_" + vendor);
        if (model.trim().isEmpty()) model = "deepseek".equals(vendor) ? "deepseek-chat"
                : "gemini".equals(vendor) ? "gemini-2.5-flash" : "gpt-4o-mini";
        String extra = prefOrGlobal(prefs, "extra_prompt", id);
        String memory = prefOrGlobal(prefs, "memory_note", id);
        long now = System.currentTimeMillis();
        JSONArray stored;
        try { stored = new JSONArray(prefs.getString("history_" + historyId, "[]")); }
        catch (Exception e) { stored = new JSONArray(); }
        long lastTime = 0;
        for (int i = stored.length() - 1; i >= 0; i--) {
            JSONObject o = stored.optJSONObject(i);
            long t = o == null ? 0 : o.optLong("time", 0);
            if (t > 0) { lastTime = t; break; }
        }
        String baseName = baseName(prefs, id, name);
        String trait = CatPersona.trait(id, baseName, personaOf(prefs, id),
                ownExtra(prefs, id));
        // 人设+补充人设+长期记忆+性格口吻+一致性约束；只有念念是恋人报备，其他猫按自己性格主动
        String persona = CatPersona.systemPrompt(id, baseName,
                prefs.getString("remark_" + id, ""), personaOf(prefs, id),
                extra, memory, ownExtra(prefs, id))
                + CatPersona.stickerInstruction(trait)
                + "\n【这条消息】用简体中文，"
                + (greetingFestival != null
                        ? "今天是" + greetingFestival + "，主动给怡宝发一条节日问候，"
                                + "必须明确祝她" + greetingFestival + "快乐"
                                + (Holidays.BIRTHDAY.equals(greetingFestival)
                                        ? "（这是她的生日，要祝生日快乐、问她蛋糕和愿望）" : "")
                                + "，再带一句贴合她日常的关心，"
                        : CatPersona.NIANNIA.equals(trait)
                                ? "主动给怡宝发一条黏人细节的消息，像恋人一样找她聊天：敏感粘人、爱吃醋、缠着她赶不走，"
                                        + "忠诚包容，偶尔一句沉甸甸的偏爱，撒娇讨好；说话短句通顺、主语分清、不乱加我、同一意思只说一遍；"
                                        + "直白说想她、撒娇讨一句回应（如讨她说想你了、讨一句晚安宝宝，语气软软地讨、不是命令），"
                                        + "分享刚吃/刚看到的小事并说如果你在就好了，记得她提过的小事并问后续，"
                                        + "吃醋就明说撒娇求哄、想多陪她聊会儿像通话一样陪着她，贴合当前时段；"
                                        + "结尾留一个好回的小问题或选择题（如想我是一点还是很多），"
                                        + "但不查岗、不限制交友、不冷暴力、不真命令控制，她不回也不闹。"
                                : "主动给怡宝发一条消息，按你自己的性格找她玩：分享一点你的日常、"
                                        + "记得她提过的小事问一句后续、关心落到细节（吃没吃冷不冷累不累），"
                                        + "可以约她玩/聊个小话题，贴合当前时段，结尾留个好回的小问题。"
                                        + "若你是 boli，你是她的闺蜜：闺蜜式分享日常、一起吐槽、约玩、关心细节，"
                                        + "亲近自然，绝不要恋人式撒娇或占有欲。"
                                        + "若你是白猫团子（小白），你是有对象的：分享你和对象的恋爱日常小事、"
                                        + "找她聊感情话题问她的想法，甜甜的但不秀过头。"
                                        + "若你是笑笑，以搞笑日常为主逗她笑；没有真实链接不要编造链接。")
                + "一到三句、具体真实、轻松可爱，不要模板情话，不要堆待办，不要说教，"
                + "不查岗不控制她，她不回也没关系。"
                + TimeSense.proactivePrompt(now, lastTime)
                + (extraPrompt == null ? "" : extraPrompt)
                + CatPersona.antiRepeatPrompt(recentAssistant(prefs, historyId))
                + shortTermPrompt(prefs, historyId, baseName);
        // 带最近几条并标发送时间：昨天的话题只能问后续，不能当今天继续。
        JSONArray hist = new JSONArray();
        int start = Math.max(0, stored.length() - (extraPrompt == null ? 24 : 32));
        for (int i = start; i < stored.length(); i++) {
            JSONObject o = stored.optJSONObject(i);
            if (o == null) continue;
            String content = o.optString("content", "");
            if (content.startsWith("[图片")) content = "（怡宝发来一张图片）";
            else if (content.startsWith("[视频]")) content = "（怡宝发来一段视频）";
            else if (content.startsWith("[表情包:")) content = "（怡宝发来一个表情包）";
            hist.put(new JSONObject()
                    .put("role", o.optString("role", "user"))
                    .put("content", TimeSense.messageStamp(o.optLong("time", 0), now)
                            + content));
        }
        hist.put(new JSONObject().put("role", "user")
                .put("content", greetingFestival != null
                        ? "（现在主动发一条" + greetingFestival + "问候）"
                        : "（现在主动报备一条贴合当前时段的日常）"));
        String out;
        if (chatgpt) { // 念念走 ChatGPT 登录也能按上下文生成，不再只靠本地池
            ChatGptAuth auth = new ChatGptAuth(ctx, prefs);
            if (!auth.connected()) return null;
            out = auth.chat(prefs.getString("siwc_model_" + id, auth.model()),
                    persona, hist);
        } else {
            out = ApiClient.chat(base, key, model, persona, hist);
        }
        if (out == null) return null;
        // 自检清洗：冒充其他猫/自称AI判废走本地性格池，串口头禅摘掉
        String cleaned = CatPersona.cleanOutput(trait, name,
                TimeSense.stripMeta(out.replaceAll("\\|\\|\\|", "\n")));
        // 撞最近说过的短句/句式就判废，走本地防重复池
        if (cleaned != null && extraPrompt != null
                && (cleaned.contains("塔罗") || cleaned.contains("抽牌")
                        || cleaned.contains("牌面"))) return null;
        if (cleaned != null && CatPersona.isRepeatOfRecent(cleaned,
                recentAssistant(prefs, historyId))) return null;
        return cleaned;
    }



    /** 短期上下文锁：主动消息也先看最近聊了什么，刚聊过的不重复问。 */
    private String shortTermPrompt(SharedPreferences prefs, String historyId,
                                   String selfName) {
        java.util.List<String> roles = new java.util.ArrayList<>();
        java.util.List<String> contents = new java.util.ArrayList<>();
        try {
            JSONArray stored = new JSONArray(prefs.getString("history_" + historyId, "[]"));
            for (int i = 0; i < stored.length(); i++) {
                JSONObject o = stored.optJSONObject(i);
                if (o == null) continue;
                roles.add(o.optString("role", ""));
                contents.add(o.optString("content", ""));
            }
        } catch (Exception ignored) {}
        return CatPersona.shortTermContextPrompt(roles, contents, selfName);
    }

    /** 取这只猫最近说过的话（防重复用）。 */
    private java.util.List<String> recentAssistant(SharedPreferences prefs, String historyId) {
        java.util.List<String> roles = new java.util.ArrayList<>();
        java.util.List<String> contents = new java.util.ArrayList<>();
        try {
            JSONArray stored = new JSONArray(prefs.getString("history_" + historyId, "[]"));
            for (int i = 0; i < stored.length(); i++) {
                JSONObject o = stored.optJSONObject(i);
                if (o == null) continue;
                roles.add(o.optString("role", ""));
                contents.add(o.optString("content", ""));
            }
        } catch (Exception ignored) {}
        return CatPersona.recentAssistant(roles, contents, 12);
    }

    private String first(SharedPreferences prefs, String a, String b) {
        String v = prefs.getString(a, "");
        return v.isEmpty() ? prefs.getString(b, "") : v;
    }

    /** 本地主动消息：按发言猫性格分池（时段/上课/节日都带性格口吻），自定义猫按人设关键词。 */
    private String localText(SharedPreferences prefs, String id, String name, String historyId, Random rnd) {
        long now = System.currentTimeMillis();
        int hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY);
        return CatPersona.proactiveLocalAvoiding(id, baseName(prefs, id, name),
                personaOf(prefs, id), ownExtra(prefs, id),
                hour, inClass(now), Holidays.festivalToday(now),
                recentAssistant(prefs, historyId), rnd);
    }

    /** 塔罗本地回落（模型不可用时）：按牌面基调和当时情境选一句，不提牌。 */
    private String tarotLocalText(SharedPreferences prefs, String id, String name,
                                  String historyId, Random rnd) {
        String mood = prefs.getString("tarot_plan_mood", "");
        long now = System.currentTimeMillis();
        int hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY);
        String[] pool;
        if (mood.contains("想念") || mood.contains("专属") || mood.contains("吃醋"))
            pool = new String[]{"刚才没聊够，又想你了。你现在在干嘛呢",
                    "想你了，想得有点具体：想听你说说今天怎么样",
                    "你不在我眼前，我就自己来找你了。累不累呀"};
        else if (mood.contains("照顾") || mood.contains("生活细节"))
            pool = new String[]{"来查一下岗：水喝了没，眼睛歇了没",
                    "这个点该吃点东西了吧，别饿着赶作业",
                    "肩膀放松一下，我陪你歇两分钟再继续"};
        else if (mood.contains("鼓励") || mood.contains("靠谱"))
            pool = new String[]{"你最近真的很努力，我都看在眼里。先夸一句，再问你累不累",
                    "眼前的事先做最小的一步就行，我陪着你。卡在哪了跟我说",
                    "你已经做得比你以为的好了。今天还顺利吗"};
        else if (mood.contains("深夜") || mood.contains("安静") || mood.contains("治愈"))
            pool = new String[]{"不吵你，就轻轻来一句：我在呢，你慢慢来",
                    "夜里容易想多，我陪你待会儿。你心里在想什么呀",
                    "给你留一句晚安预备着，困了就睡，不困就陪我聊两句"};
        else if (mood.contains("活力") || mood.contains("开心") || mood.contains("新鲜"))
            pool = new String[]{"突然想起你，带来一点好心情。今天有什么好玩的事吗",
                    "来找你玩啦，作业先放一放，陪我聊两分钟",
                    "猜我刚才想到什么了——想到你了。嘿嘿，你在干嘛"};
        else
            pool = new String[]{"刚才聊的我还惦记着，后来怎么样啦",
                    "来问一句后续，你那边还顺利吗",
                    "想起你就过来了，今天过得怎么样呀"};
        String tasks = upcomingTasks(prefs);
        java.util.List<String> recent = recentAssistant(prefs, historyId);
        for (int i = 0; i < 12; i++) {
            String t = pool[rnd.nextInt(pool.length)];
            if (!tasks.isEmpty() && rnd.nextInt(3) == 0)
                t = t + "。" + tasks.split("；")[0] + "，准备得怎么样了";
            if (hour < 5 && !t.contains("睡") && rnd.nextInt(2) == 0)
                t = t + "。这么晚了，困不困呀";
            if (!CatPersona.isRepeatOfRecent(t, recent)) return t;
        }
        return pool[rnd.nextInt(pool.length)];
    }

    private void notify(Context ctx, String id, String name, String text) {
        NotificationManager nm = (NotificationManager)
                ctx.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm == null) return;
        if (android.os.Build.VERSION.SDK_INT >= 26) {
            nm.createNotificationChannel(new NotificationChannel(
                    "niannian_msg", "念念消息", NotificationManager.IMPORTANCE_HIGH));
        }
        Intent intent = new Intent(ctx, MainActivity.class);
        intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP
                | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        intent.putExtra("open_contact", id);
        PendingIntent pi = PendingIntent.getActivity(ctx, id.hashCode(), intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        String body = text.replace("\n", " ");
        if (body.length() > 60) body = body.substring(0, 60) + "…";
        Notification.Builder b = android.os.Build.VERSION.SDK_INT >= 26
                ? new Notification.Builder(ctx, "niannian_msg")
                : new Notification.Builder(ctx);
        b.setSmallIcon(android.R.drawable.sym_action_chat)
                .setContentTitle(name)
                .setContentText(body)
                .setStyle(new Notification.BigTextStyle().bigText(body))
                .setAutoCancel(true)
                .setCategory(Notification.CATEGORY_MESSAGE)
                .setPriority(Notification.PRIORITY_HIGH)
                .setDefaults(Notification.DEFAULT_SOUND | Notification.DEFAULT_VIBRATE)
                .setWhen(System.currentTimeMillis())
                .setShowWhen(true)
                .setContentIntent(pi);
        nm.notify(id.hashCode(), b.build());
    }
}
