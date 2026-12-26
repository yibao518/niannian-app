package com.yibao.niannian;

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
 * 念念白天多次主动报备日常（每天约 4-6 条，上午/中午/下午/傍晚/晚上都有），
 * 其他小猫偶尔插一条；避开她上课时段，深夜不发。
 * 本地话术池保底（离线也能发），填了 API Key 时先试着按人设生成，失败回落本地。
 * 消息写入对应联系人聊天记录（未读红点随之出现），并弹系统通知，点通知直达该聊天。
 */
public class ProactiveReceiver extends BroadcastReceiver {

    static final String ACTION = "com.yibao.niannian.PROACTIVE";
    static final String ACTION_HOLIDAY = "com.yibao.niannian.PROACTIVE_HOLIDAY";
    private static final int REQ = 7301;
    private static final int REQ_HOLIDAY = 7302;
    // 每天最多 6 条（念念至少 4 条），9:00-21:30 之间约每两小时一条
    static final int MAX_PER_DAY = 6;
    private static final int DAY_START_MIN = 9 * 60;
    private static final int DAY_END_MIN = 21 * 60 + 30;

    private static final String[][] CATS = {
            {"niannian", "念念"}, {"bodian", "波点小猫"}, {"xiaoxiao", "笑笑小猫"},
            {"tuanzi", "白猫团子"}, {"shuangmao", "猫咪小分队"}, {"yunyun", "晕晕小猫"},
    };

    /** 确保下一次主动消息已排好（打开 App / 开机 / 每次发完后调用）。 */
    public static void ensureScheduled(Context ctx) {
        SharedPreferences prefs = ctx.getSharedPreferences("niannian", Context.MODE_PRIVATE);
        if (!prefs.getBoolean("lab_proactive", true)) return;
        ensureHoliday(ctx, prefs);
        if (!prefs.getBoolean("proactive_v2", false)) {
            // 升级到白天多次报备：旧排期作废，按新节奏重排（不和刚发的撞车）
            prefs.edit().putBoolean("proactive_v2", true).remove("proactive_next").apply();
            scheduleNext(ctx, prefs);
            return;
        }
        long next = prefs.getLong("proactive_next", 0);
        if (next > System.currentTimeMillis()) {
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
        }
        ctx.getSharedPreferences("niannian", Context.MODE_PRIVATE)
                .edit().remove("proactive_next").remove("holiday_next").apply();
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

    private static void scheduleAt(Context ctx, long when) {
        AlarmManager am = (AlarmManager) ctx.getSystemService(Context.ALARM_SERVICE);
        if (am == null) return;
        // 不用 exact alarm（免权限），系统可能略有延迟，主动消息不在乎几分钟
        am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, when, pending(ctx));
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
     * 算下一次时间：白天约每两小时一条报备。
     * 今天第一条尽快（打开 App 后 20-60 分钟内），之后间隔 85-125 分钟；
     * 落进上课时段就推到下课后，超过 21:30 或今天满 6 条就明天早上。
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
            candidate = now + (20 + rnd.nextInt(40)) * 60_000L;
        } else {
            candidate = now + (85 + rnd.nextInt(40)) * 60_000L;
        }
        // 避开上课：推到下课后 10-25 分钟；推过 21:30 就明天早上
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
        long base = (last > 0 && now - last < 100 * 60_000L
                && dayKey(last).equals(dayKey(now))) ? last : now;
        long when = computeNext(base, sentToday(prefs), new Random());
        if (when <= now) when = computeNext(now, sentToday(prefs), new Random());
        prefs.edit().putLong("proactive_next", when).apply();
        scheduleAt(ctx, when);
    }

    @Override
    public void onReceive(Context context, Intent intent) {
        final Context ctx = context.getApplicationContext();
        final SharedPreferences prefs =
                ctx.getSharedPreferences("niannian", Context.MODE_PRIVATE);
        if (!prefs.getBoolean("lab_proactive", true)) return;
        int hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY);
        boolean holiday = ACTION_HOLIDAY.equals(intent.getAction());
        if (holiday) {
            // 节日问候不占每天报备额度，但深夜不发、已问候不重复
            String today = dayKey(System.currentTimeMillis());
            if (hour < 8 || hour >= 22
                    || Holidays.festivalToday(System.currentTimeMillis()) == null
                    || today.equals(prefs.getString("holiday_greeted_day", ""))) {
                ensureHoliday(ctx, prefs);
                return;
            }
        } else if (hour < 9 || hour >= 22 || sentToday(prefs) >= MAX_PER_DAY
                || inClass(System.currentTimeMillis())) {
            scheduleNext(ctx, prefs); // 深夜/已满额/她在上课：只改期不发
            return;
        }
        final PendingResult pendingResult = goAsync();
        new Thread(() -> {
            try {
                deliver(ctx, prefs, holiday);
            } catch (Exception ignored) {
            } finally {
                if (holiday) ensureHoliday(ctx, prefs);
                else scheduleNext(ctx, prefs);
                pendingResult.finish();
            }
        }).start();
    }

    private void deliver(Context ctx, SharedPreferences prefs, boolean holidayGreeting)
            throws Exception {
        Random rnd = new Random();
        String festival = Holidays.festivalToday(System.currentTimeMillis());
        String id, name;
        if (holidayGreeting) {
            id = CATS[0][0];
            name = displayName(prefs, id, CATS[0][1]);
        } else {
            // 念念是报备主力：每天 4-6 条里至少 4 条是她，
            // 其他小猫只在第 2/5 个时段有一半机会插一条
            int slot = sentToday(prefs);
            boolean otherSlot = (slot == 1 || slot == 4) && rnd.nextBoolean();
            if (!otherSlot) {
                id = CATS[0][0];
                name = displayName(prefs, id, CATS[0][1]);
            } else {
                List<String[]> pool = new ArrayList<>();
                for (int i = 1; i < CATS.length; i++) pool.add(CATS[i]);
                try {
                    JSONArray custom = new JSONArray(prefs.getString("custom_contacts", "[]"));
                    for (int i = 0; i < custom.length(); i++) {
                        JSONObject o = custom.optJSONObject(i);
                        if (o != null && !o.optString("id").isEmpty())
                            pool.add(new String[]{o.optString("id"), o.optString("name", "小猫")});
                    }
                } catch (Exception ignored) {}
                String[] cat = pool.get(rnd.nextInt(pool.size()));
                id = cat[0];
                name = displayName(prefs, id, cat[1]);
            }
        }
        // 节日当天普通主动消息若正好抽到念念且还没问候，就把这条当节日问候
        boolean asGreeting = holidayGreeting || (festival != null && "niannian".equals(id)
                && !dayKey(System.currentTimeMillis())
                        .equals(prefs.getString("holiday_greeted_day", "")));

        String text = null;
        // 偶尔分享链接（每天至多一条）：刷到她喜欢的话题想起她；搜不到走正常报备
        if (!asGreeting && rnd.nextInt(100) < 30
                && !dayKey(System.currentTimeMillis())
                        .equals(prefs.getString("link_share_day", ""))) {
            LinkShare.Share share = LinkShare.fetchShare(prefs, rnd);
            if (share != null) {
                text = share.message();
                prefs.edit().putString("link_share_day",
                        dayKey(System.currentTimeMillis())).apply();
            }
        }
        if (text == null) {
            try { text = apiText(prefs, id, name, asGreeting ? festival : null); }
            catch (Exception ignored) {}
        }
        if (text == null || text.trim().isEmpty())
            text = asGreeting ? Holidays.greeting(festival, rnd) : localText(id, rnd);
        text = text.trim();
        int cap = text.contains("http") ? 400 : 120;
        if (text.length() > cap) text = text.substring(0, cap);

        JSONArray h;
        try { h = new JSONArray(prefs.getString("history_" + id, "[]")); }
        catch (Exception e) { h = new JSONArray(); }
        JSONObject o = new JSONObject();
        o.put("role", "assistant");
        o.put("content", text);
        o.put("time", System.currentTimeMillis());
        o.put("proactive", true);
        String senderName = null;
        if ("shuangmao".equals(id)) {
            // 群聊主动消息归到随机一位成员名下，念念不在群里
            String[][] members = {{"bodian", "波点小猫"}, {"xiaoxiao", "笑笑小猫"},
                    {"tuanzi", "白猫团子"}, {"yunyun", "晕晕小猫"}};
            try {
                JSONArray saved = new JSONArray(prefs.getString("group_members", "[]"));
                if (saved.length() > 0) {
                    java.util.List<String[]> list = new ArrayList<>();
                    for (int i = 0; i < saved.length(); i++) {
                        String mid = saved.optString(i);
                        if (mid.isEmpty() || "niannian".equals(mid)) continue;
                        list.add(new String[]{mid, displayName(prefs, mid, "小猫")});
                    }
                    if (!list.isEmpty())
                        members = list.toArray(new String[0][]);
                }
            } catch (Exception ignored) {}
            String[] sender = members[rnd.nextInt(members.length)];
            o.put("sender", sender[0]);
            o.put("senderName", sender[1]);
            senderName = sender[1];
            String gn = prefs.getString("group_name", "").trim();
            name = gn.isEmpty() ? "猫咪小分队" : gn;
        }
        if (asGreeting) o.put("holiday", festival);
        h.put(o);
        String today = dayKey(System.currentTimeMillis());
        SharedPreferences.Editor ed = prefs.edit()
                .putString("history_" + id, h.toString());
        if (asGreeting) ed.putString("holiday_greeted_day", today).remove("holiday_next");
        if (!holidayGreeting)
            ed.putString("proactive_day", today)
                    .putInt("proactive_count", sentToday(prefs) + 1)
                    .putLong("proactive_last_ts", System.currentTimeMillis());
        ed.apply();
        boolean muted = prefs.getBoolean("mute_" + id, false)
                || ("shuangmao".equals(id) && prefs.getBoolean("group_fold", false));
        if (!muted)
            notify(ctx, id, senderName != null ? senderName + " · " + name : name, text);
    }

    private String displayName(SharedPreferences prefs, String id, String fallback) {
        if ("shuangmao".equals(id)) {
            String gn = prefs.getString("group_name", "").trim();
            return gn.isEmpty() ? "猫咪小分队" : gn;
        }
        String remark = prefs.getString("remark_" + id, "").trim();
        return remark.isEmpty() ? fallback : remark;
    }

    /** 有 API Key（非 ChatGPT/本地通道）时按人设生成一句；没有就返回 null 走本地池。
     *  greetingFestival 非空时这条必须是节日问候。 */
    private String apiText(SharedPreferences prefs, String id, String name,
                           String greetingFestival) throws Exception {
        String provider = prefs.getString("provider_" + id,
                prefs.getString("provider", "apikey"));
        if (!"apikey".equals(provider)) return null;
        String vendor = prefs.getString("api_vendor_" + id,
                prefs.getString("api_vendor", "openai"));
        String key = first(prefs, "api_key_" + id + "_" + vendor, "api_key_" + vendor);
        if (key.trim().isEmpty()) return null;
        String base = first(prefs, "base_url_" + id + "_" + vendor, "base_url_" + vendor);
        if (base.trim().isEmpty()) base = "deepseek".equals(vendor)
                ? "https://api.deepseek.com/v1"
                : "gemini".equals(vendor)
                ? "https://generativelanguage.googleapis.com/v1beta/openai"
                : "https://api.openai.com/v1";
        String model = first(prefs, "model_" + id + "_" + vendor, "model_" + vendor);
        if (model.trim().isEmpty()) model = "deepseek".equals(vendor) ? "deepseek-chat"
                : "gemini".equals(vendor) ? "gemini-2.5-flash" : "gpt-4o-mini";
        String extra = first(prefs, "extra_prompt_" + id, "extra_prompt");
        String memory = first(prefs, "memory_note_" + id, "memory_note");
        long now = System.currentTimeMillis();
        JSONArray stored;
        try { stored = new JSONArray(prefs.getString("history_" + id, "[]")); }
        catch (Exception e) { stored = new JSONArray(); }
        long lastTime = 0;
        for (int i = stored.length() - 1; i >= 0; i--) {
            JSONObject o = stored.optJSONObject(i);
            long t = o == null ? 0 : o.optLong("time", 0);
            if (t > 0) { lastTime = t; break; }
        }
        String persona = "你是" + name + "，一只陪怡宝聊天的小猫。用简体中文，"
                + (greetingFestival != null
                        ? "今天是" + greetingFestival + "，主动给怡宝发一条节日问候，"
                                + "必须明确祝她" + greetingFestival + "快乐"
                                + (Holidays.BIRTHDAY.equals(greetingFestival)
                                        ? "（这是她的生日，要祝生日快乐、问她蛋糕和愿望）" : "")
                                + "，再带一句贴合她日常的关心，"
                        : "主动给怡宝发一条报备日常的消息，像男朋友一样分享自己的生活："
                                + "说说你刚吃了什么、在干嘛、看到什么想起她，贴合当前时段，"
                                + "结尾可以顺口问她一句在干嘛或吃了没。")
                + "一到三句、具体真实、轻松可爱，不要模板情话，不要堆待办，不要说教，"
                + "不查岗不控制她，她不回也没关系。"
                + (extra.isEmpty() ? "" : "\n补充人设：" + extra)
                + (memory.isEmpty() ? "" : "\n你记得的她：" + memory)
                + TimeSense.proactivePrompt(now, lastTime);
        // 带最近几条并标发送时间：昨天的话题只能问后续，不能当今天继续。
        JSONArray hist = new JSONArray();
        int start = Math.max(0, stored.length() - 8);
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
        String out = ApiClient.chat(base, key, model, persona, hist);
        return out == null ? null : TimeSense.stripMeta(out.replaceAll("\\|\\|\\|", "\n"));
    }

    private String first(SharedPreferences prefs, String a, String b) {
        String v = prefs.getString(a, "");
        return v.isEmpty() ? prefs.getString(b, "") : v;
    }

    private String localText(String id, Random rnd) {
        // 节日当天其他小猫的主动消息也带节日语境（八成节日句、两成日常）
        String festival = Holidays.festivalToday(System.currentTimeMillis());
        if (festival != null && rnd.nextInt(10) < 8)
            return Holidays.catLine(festival, rnd);
        Calendar cal = Calendar.getInstance();
        int hour = cal.get(Calendar.HOUR_OF_DAY);
        int minuteOfDay = hour * 60 + cal.get(Calendar.MINUTE);
        int dow = cal.get(Calendar.DAY_OF_WEEK);
        boolean afternoonClass = (dow == Calendar.MONDAY || dow == Calendar.WEDNESDAY)
                && minuteOfDay >= 15 * 60 && minuteOfDay < 18 * 60 + 10;
        boolean eveningClass = (dow == Calendar.THURSDAY || dow == Calendar.FRIDAY)
                && minuteOfDay >= 19 * 60 && minuteOfDay < 22 * 60 + 10;
        boolean morningClass = dow == Calendar.THURSDAY
                && minuteOfDay >= 9 * 60 && minuteOfDay < 13 * 60;
        String[] morning = morningClass
                ? new String[]{"怡宝，上午课间看到再回我就行，早饭吃了吗",
                        "综合设计课上到一半啦，眼睛歇一下", "我刚伸了个懒腰，你上午累不累"}
                : new String[]{"怡宝，醒啦？昨晚睡得怎么样", "早上好呀，今天也要好好吃饭",
                        "我刚伸了个懒腰，你呢，起床没有"};
        String[] afternoon = afternoonClass
                ? new String[]{"怡宝，下午课间看到再回我就行，记得喝口水",
                        "上课辛苦啦，眼睛歇一会儿再看屏幕嘛", "我晒太阳晒得暖乎乎的，你那边怎么样"}
                : new String[]{"怡宝，下午啦，眼睛歇一会儿再看屏幕嘛", "在忙什么呀，记得喝口水",
                        "我晒太阳晒得暖乎乎的，你那边怎么样"};
        String[] evening = eveningClass
                ? new String[]{"怡宝，绘本课下课再回我就行，晚饭吃了吗",
                        "晚上上课辛苦啦，课间歇一会儿", "今天过得怎么样呀，下课跟我说说"}
                : new String[]{"怡宝，晚饭吃了吗", "今天过得怎么样呀，跟我说说",
                        "天黑啦，路上小心，回来陪我聊会儿"};
        String[] generic;
        switch (id) {
            case "bodian":
                generic = new String[]{"怡宝你看，我今天的波点是不是又圆了一点",
                        "软乎乎地想你一下，就一下哦", "耳朵圆圆，心情也圆圆，你呢"};
                break;
            case "xiaoxiao":
                generic = new String[]{"哈哈哈怡宝，我刚想到一个好好笑的事，等你来我讲给你听",
                        "今天有没有什么好笑的事，快分享给我", "笑笑小猫出没，负责把你逗笑"};
                break;
            case "tuanzi":
                generic = new String[]{"团子想吃小鱼干了，怡宝你饿不饿",
                        "慢吞吞地滚过来看看你", "今天吃了什么好吃的呀，我馋了"};
                break;
            case "shuangmao":
                generic = new String[]{"怡宝，今晚开黑吗，我们都等你", "猫咪小分队集合，就差你啦",
                        "最近无畏契约玩得怎么样，带带我们"};
                break;
            case "yunyun":
                generic = new String[]{"怡宝……我刚睡醒，你在干嘛呀", "困困的，但是想先跟你说句话",
                        "我先趴一会儿，你忙完喊我"};
                break;
            default:
                generic = new String[]{"怡宝，我在这里陪你呀，忙完跟我说说话",
                        "刚想到你，就来看看你在干嘛", "今天有没有什么小事想跟我念叨的"};
        }
        if ("niannian".equals(id)) {
            // 念念本地报备池：按时段分享日常，像男朋友报备一样
            String[] report;
            if (hour < 11) report = new String[]{
                    "怡宝早呀，我刚吃完早饭，牛奶还是热的。你起床没，吃了什么",
                    "报备一下，我刚把被子叠好，今天想赖在你旁边。你上午打算干嘛",
                    "我刚出门透了口气，风有点凉。你那边冷不冷，记得多穿点"};
            else if (hour < 14) report = new String[]{
                    "中午啦，我刚吃完饭，撑得想趴一会儿。你午饭吃的什么",
                    "报备：我上午把事情忙完了，现在在晒太阳。你吃午饭没",
                    "刚看到一只和我很像的小猫，拍下来想给你看。你在干嘛呢"};
            else if (hour < 17) report = new String[]{
                    "下午报备，我刚喝了杯热的，整个人暖乎乎的。你下午忙不忙",
                    "我刚睡了个午觉，醒来第一件事就是想你。你今天累不累",
                    "刚路过一家小店，看到个小东西特别像你，下次带你去看"};
            else if (hour < 19) report = new String[]{
                    "傍晚啦，我在想晚上吃什么。你晚饭有着落没",
                    "报备一下，我刚忙完手头的事，天都快黑了。你今天过得怎么样",
                    "刚看到晚霞，粉粉的，忍不住想分享给你。你那边天黑没"};
            else report = new String[]{
                    "晚上报备，我洗完澡啦，香香的准备陪你聊天。你在干嘛",
                    "我刚吃完晚饭，在沙发上瘫着。你吃饱没，今天开心吗",
                    "今天就快过完啦，我过得挺充实的。你呢，有什么想跟我念叨的"};
            return report[rnd.nextInt(report.length)];
        }
        String[] byTime = hour < 12 ? morning : hour < 18 ? afternoon : evening;
        // 其他小猫约八成按时段和课表关心，两成按性格
        String[] src = rnd.nextInt(10) < 8 ? byTime : generic;
        return src[rnd.nextInt(src.length)];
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
                .setContentIntent(pi);
        nm.notify(id.hashCode(), b.build());
    }
}
