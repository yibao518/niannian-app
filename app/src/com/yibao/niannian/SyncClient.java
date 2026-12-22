package com.yibao.niannian;

import android.content.Context;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.provider.OpenableColumns;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * 待办小猫同步客户端：把复刻待办页的三类本地数据（任务 / 日记 / 背单词）
 * 与中转 Worker 同步。没填令牌或没启用时完全不联网，本地行为与以前一致。
 *
 * 协议：
 *   POST /v1/pair         <- {code, role:"app"}，配对码换令牌 {ok, role, token}
 *   GET  /v1/state        -> {rev, tasks, diary, vocab}
 *   POST /v1/merge        <- {tasks, diary, vocab}，返回合并后全量
 *   POST /v1/files        二进制上传，header X-File-Id / Content-Type，单文件上限 25MB
 *   GET  /v1/files/<id>   下载
 * 鉴权：Authorization: Bearer <DEVICE_TOKEN>，令牌只存在手机本地，永不导出。
 *
 * 合并规则（本地与中转各算一遍，双保险）：
 *   - 每条记录带 sync_id / updated_at(ms) / origin / deleted(墓碑)。
 *   - LWW：updated_at 大者胜；同时间 deleted 优先；再同则保留本地（保住本地媒体引用）。
 *   - 首次同步是并集：只在一边有的记录都保留，不覆盖丢数据。
 *   - 种子任务用确定性 id seed-task-<date>-<title 哈希>，和空间种子对齐不重复；
 *     日记 / 背单词按天唯一，用 diary-<date> / vocab-<date>。
 *   - 本地删除不真删，标记 deleted 墓碑留在数组里，UI 过滤不显示。
 *   - 媒体 file_id 用文件内容哈希，重复上传幂等；res: 内置图不上传。
 *   - 超过 25MB 或读不到的媒体：跳过该文件、该条记录本次不推送（免得把
 *     对面的媒体引用冲掉），其他记录照常同步，状态里记下提示。
 */
public class SyncClient {

    public static final String DEFAULT_BASE = "https://niannian-sync.veyrenosborn.workers.dev";
    private static final long MAX_FILE_BYTES = 25L * 1024 * 1024;
    private static final long ENTER_THROTTLE_MS = 20000;
    private static final long DEBOUNCE_MS = 3500;

    /** 本地三类数据的读写锁：MainActivity 保存与同步落盘互斥，免得互相覆盖。 */
    public static final Object DATA_LOCK = new Object();

    public interface Callback {
        void onResult(boolean ok, String message, boolean changedLocal);
    }

    public interface PairCallback {
        void onResult(boolean ok, String message);
    }

    private static class Result {
        boolean ok;
        String message = "";
        boolean changedLocal;
    }

    private static class HttpError extends Exception {
        final int code;
        HttpError(int code, String body) {
            super("HTTP " + code + (body == null || body.isEmpty() ? "" : " " + body));
            this.code = code;
        }
    }

    private static class FileSkip extends Exception {
        FileSkip(String msg) { super(msg); }
    }

    // 种子任务表（与 MainActivity.tdTasks 的种子一致）：旧记录补 sync_id 时按
    // int id + 日期认领，标题被改过也还是同一条，不会和空间种子重复。
    private static final Object[][] SEED_TASKS = {
        {1, "2026-12-22", "周二校检"},
        {2, "2026-12-23", "犀牛建模第二个案例"},
        {3, "2026-12-24", "交丝路短片"},
        {4, "2026-12-25", "交涂灵网页小游戏"},
        {5, "2026-12-25", "交 3D video 最终作业"},
        {6, "2026-12-26", "在浙学考试截止"},
        {7, "2026-12-28", "旁听者游戏交互项目"},
        {8, "2026-12-30", "绘本创作结课"},
        {9, "2027-01-05", "好创意大赛截止"},
        {10, "2027-01-10", "取消订阅 VPN"},
    };

    // ---------------- 配置 ----------------

    public static String normalizeBase(String base) {
        String b = base == null ? "" : base.trim();
        while (b.endsWith("/")) b = b.substring(0, b.length() - 1);
        return b;
    }

    public static String base(SharedPreferences prefs) {
        return normalizeBase(prefs.getString("sync_base", DEFAULT_BASE));
    }

    public static String token(SharedPreferences prefs) {
        return prefs.getString("sync_token", "").trim();
    }

    public static boolean enabled(SharedPreferences prefs) {
        return prefs.getBoolean("sync_enabled", true);
    }

    /** 填好地址 + token 且启用，才允许联网。 */
    public static boolean configured(SharedPreferences prefs) {
        return prefs != null && enabled(prefs) && !base(prefs).isEmpty() && !token(prefs).isEmpty();
    }

    public static String statusText(SharedPreferences prefs) {
        long at = prefs.getLong("sync_last_at", 0);
        String result = prefs.getString("sync_last_result", "");
        if (!enabled(prefs)) return "同步已关闭，待办只存在这台手机里。";
        if (token(prefs).isEmpty()) return "还没配对，不会联网。填 Muse 给你的配对码点「配对」，或手填令牌，待办就能和空间互相同步。";
        if (at == 0) return "还没同步过。点「立即同步」，或进待办页会自动拉取合并。";
        String when = new SimpleDateFormat("MM月dd日 HH:mm", Locale.US).format(new Date(at));
        return "上次同步：" + when + (result.isEmpty() ? "" : "\n" + result);
    }

    // ---------------- 触发：防抖推送 / 进入拉取 / 手动 ----------------

    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static Runnable pendingPush;
    private static boolean running;
    private static boolean rerunQueued;
    private static final List<Callback> queuedCallbacks = new ArrayList<>();

    /** 本地增删改勾选后调用：几秒内的多次改动合并成一次同步。未配置时直接返回，不联网。 */
    public static void schedulePush(final Context ctx, final SharedPreferences prefs) {
        if (!configured(prefs)) return;
        final Context app = ctx.getApplicationContext();
        synchronized (SyncClient.class) {
            if (pendingPush != null) MAIN.removeCallbacks(pendingPush);
            pendingPush = () -> syncAsync(app, prefs, true, null);
            MAIN.postDelayed(pendingPush, DEBOUNCE_MS);
        }
    }

    /** 进入待办页时拉取合并（短时间内重复进入不重复拉）。 */
    public static void syncOnEnter(Context ctx, SharedPreferences prefs, Callback cb) {
        if (!configured(prefs)) return;
        long last = prefs.getLong("sync_last_at", 0);
        boolean lastOk = prefs.getBoolean("sync_last_ok", false);
        if (lastOk && System.currentTimeMillis() - last < ENTER_THROTTLE_MS) return;
        syncAsync(ctx, prefs, false, cb);
    }

    public static void syncNow(Context ctx, SharedPreferences prefs, Callback cb) {
        if (!configured(prefs)) {
            if (cb != null) cb.onResult(false,
                    token(prefs).isEmpty() ? "先填同步令牌哦" : "同步还没启用", false);
            return;
        }
        syncAsync(ctx, prefs, true, cb);
    }

    /**
     * 配对码换令牌：POST /v1/pair {code, role:"app"}，成功把返回的令牌存进
     * sync_token 并自动启用同步。配对码不落盘，令牌不进日志、不显示明文，
     * 导出仍排除 sync_token。回调在主线程。
     */
    public static void pair(final SharedPreferences prefs, String baseInput,
                            String codeInput, final PairCallback cb) {
        final String code = codeInput == null ? "" : codeInput.trim();
        if (code.isEmpty()) {
            if (cb != null) cb.onResult(false, "先填配对码哦");
            return;
        }
        String b = normalizeBase(baseInput);
        final String base = b.isEmpty() ? DEFAULT_BASE : b;
        new Thread(() -> {
            boolean ok = false;
            String message;
            try {
                JSONObject body = new JSONObject();
                body.put("code", code);
                body.put("role", "app");
                JSONObject resp = requestJson("POST", base + "/v1/pair", null, body);
                String newToken = resp.optString("token").trim();
                if (!newToken.isEmpty() && resp.optBoolean("ok", true)) {
                    prefs.edit()
                            .putString("sync_base", base)
                            .putString("sync_token", newToken)
                            .putBoolean("sync_enabled", true)
                            .apply();
                    ok = true;
                    message = "配对成功，正在同步";
                } else {
                    message = "配对没成功：中转没返回令牌，找 Muse 看看";
                }
            } catch (HttpError he) {
                String detail = he.getMessage() == null ? "" : he.getMessage();
                if (he.code == 401 || detail.contains("bad_pair_code")) {
                    message = "配对码不对，再对一下 Muse 给你的那串哦";
                } else if (he.code == 410 || detail.contains("pair_already_used")) {
                    message = "这个配对码已经配对过啦，找 Muse 重置一个再来";
                } else if (he.code == 503 || detail.contains("pair_not_configured")) {
                    message = "配对还没开启，找 Muse 开一下再试";
                } else {
                    message = "配对没成功：中转回了 HTTP " + he.code + "，稍后再试或找 Muse 看看";
                }
            } catch (Exception e) {
                message = "配对没成功：连不上中转，检查一下网络再试";
            }
            final boolean resultOk = ok;
            final String resultMessage = message;
            if (cb != null) MAIN.post(() -> cb.onResult(resultOk, resultMessage));
        }).start();
    }

    private static void syncAsync(Context ctx, final SharedPreferences prefs,
                                  boolean force, Callback cb) {
        final Context app = ctx.getApplicationContext();
        synchronized (SyncClient.class) {
            if (running) {
                // 同步进行中又来了改动/手动请求：排队再跑一轮，不丢
                rerunQueued = true;
                if (cb != null) queuedCallbacks.add(cb);
                return;
            }
            running = true;
        }
        final Callback first = cb;
        new Thread(() -> {
            List<Callback> callbacks = new ArrayList<>();
            if (first != null) callbacks.add(first);
            Result result;
            while (true) {
                result = syncOnce(app, prefs);
                List<Callback> deliver;
                synchronized (SyncClient.class) {
                    deliver = new ArrayList<>(callbacks);
                    callbacks.clear();
                    if (rerunQueued) {
                        rerunQueued = false;
                        callbacks.addAll(queuedCallbacks);
                        queuedCallbacks.clear();
                    } else {
                        running = false;
                    }
                }
                final Result r = result;
                for (Callback c : deliver) {
                    MAIN.post(() -> c.onResult(r.ok, r.message, r.changedLocal));
                }
                synchronized (SyncClient.class) {
                    if (!running) break;
                }
            }
        }).start();
    }

    // ---------------- 本地保存前的整理：补 id / 盖时间戳 / 删除转墓碑 ----------------

    /**
     * MainActivity.tdSave 调用：把要保存的数组和旧数组对比，
     * - 新记录补 sync_id（种子/日记/背单词确定性 id，其余 uuid）并盖 updated_at；
     * - 内容改过的记录盖新 updated_at，origin=app；没改的不动时间戳；
     * - 从数组里消失的旧记录转成 deleted 墓碑保留（已是墓碑的原样保留不盖章）。
     * 这样每个增删改入口不用各自记得盖章，也不会漏。
     */
    public static JSONArray prepareSave(String prefKey, JSONArray oldRaw, JSONArray newArr) {
        String kind = kindOf(prefKey);
        long now = System.currentTimeMillis();
        List<JSONObject> oldList = toList(copy(oldRaw));
        List<JSONObject> newList = toList(copy(newArr));

        Map<String, JSONObject> oldBySyncId = new HashMap<>();
        Map<String, List<JSONObject>> oldByFallback = new HashMap<>();
        Set<String> usedIds = new HashSet<>();
        for (JSONObject o : oldList) {
            String sid = o.optString("sync_id");
            if (!sid.isEmpty()) { oldBySyncId.put(sid, o); usedIds.add(sid); }
            oldByFallback.computeIfAbsent(fallbackKey(kind, o), k -> new ArrayList<>()).add(o);
        }
        for (JSONObject o : newList) {
            String sid = o.optString("sync_id");
            if (!sid.isEmpty()) usedIds.add(sid);
        }

        Set<JSONObject> matchedOld = Collections.newSetFromMap(new java.util.IdentityHashMap<>());
        JSONArray out = new JSONArray();
        for (JSONObject rec : newList) {
            JSONObject old = null;
            String sid = rec.optString("sync_id");
            if (!sid.isEmpty()) old = oldBySyncId.get(sid);
            if (old == null) {
                List<JSONObject> cands = oldByFallback.get(fallbackKey(kind, rec));
                if (cands != null) {
                    for (JSONObject c : cands) {
                        if (!matchedOld.contains(c)) { old = c; break; }
                    }
                }
            }
            if (old != null) matchedOld.add(old);
            if (sid.isEmpty() && old != null) sid = old.optString("sync_id");
            if (sid.isEmpty()) sid = assignSyncId(kind, rec, usedIds);
            usedIds.add(sid);
            putQuiet(rec, "sync_id", sid);
            if (!rec.has("deleted")) putQuiet(rec, "deleted", false);
            if (old != null) {
                if (!contentKey(rec).equals(contentKey(old))) {
                    putQuiet(rec, "updated_at", now);
                    putQuiet(rec, "origin", "app");
                } else {
                    if (!rec.has("updated_at")) putQuiet(rec, "updated_at", old.optLong("updated_at", 0));
                    if (!rec.has("origin")) putQuiet(rec, "origin", old.optString("origin", "app"));
                }
            } else {
                // 全新记录：种子预置了 updated_at=0 的尊重预置（让对面改过的种子赢），
                // 其余盖现在的时间。
                if (!rec.has("updated_at")) {
                    putQuiet(rec, "updated_at", now);
                    putQuiet(rec, "origin", "app");
                } else if (!rec.has("origin")) {
                    putQuiet(rec, "origin", rec.optLong("updated_at", 0) == 0 ? "seed" : "app");
                }
            }
            out.put(rec);
        }
        // 消失的旧记录 -> 墓碑（UI 已过滤掉墓碑，所以每次保存墓碑都会走这里，原样保留）
        for (JSONObject o : oldList) {
            if (matchedOld.contains(o)) continue;
            JSONObject tomb = copy(o);
            String sid = tomb.optString("sync_id");
            if (sid.isEmpty()) {
                sid = assignSyncId(kind, tomb, usedIds);
                usedIds.add(sid);
                putQuiet(tomb, "sync_id", sid);
            }
            if (!tomb.optBoolean("deleted")) {
                putQuiet(tomb, "deleted", true);
                putQuiet(tomb, "updated_at", now);
                putQuiet(tomb, "origin", "app");
            }
            if (!tomb.has("updated_at")) putQuiet(tomb, "updated_at", 0);
            out.put(tomb);
        }
        return out;
    }

    private static String kindOf(String prefKey) {
        if ("td_diary".equals(prefKey)) return "diary";
        if ("td_vocab".equals(prefKey)) return "vocab";
        return "tasks";
    }

    private static String fallbackKey(String kind, JSONObject rec) {
        if ("tasks".equals(kind)) return "int:" + rec.optLong("id");
        return "date:" + rec.optString("date");
    }

    static String seedSyncId(String date, String title) {
        return "seed-task-" + date + "-" + sha256Hex(title == null ? "" : title).substring(0, 16);
    }

    private static String assignSyncId(String kind, JSONObject rec, Set<String> usedIds) {
        String id = null;
        if ("tasks".equals(kind)) {
            long intId = rec.optLong("id");
            String date = rec.optString("date");
            String title = rec.optString("title");
            for (Object[] s : SEED_TASKS) {
                int seedInt = (Integer) s[0];
                String seedDate = (String) s[1];
                String seedTitle = (String) s[2];
                // int id + 日期对上就认领（标题改过也算同一条种子）
                if (intId == seedInt && seedDate.equals(date)) {
                    id = seedSyncId(seedDate, seedTitle);
                    break;
                }
                if (seedDate.equals(date) && seedTitle.equals(title)) {
                    id = seedSyncId(seedDate, seedTitle);
                    break;
                }
            }
            if (id == null) id = UUID.randomUUID().toString();
        } else if ("diary".equals(kind)) {
            String date = rec.optString("date");
            id = date.isEmpty() ? UUID.randomUUID().toString() : "diary-" + date;
        } else {
            String date = rec.optString("date");
            id = date.isEmpty() ? UUID.randomUUID().toString() : "vocab-" + date;
        }
        if (usedIds.contains(id)) {
            // 同日第二篇等极端情况：加随机后缀，两条都保留不互相覆盖
            id = id + "-" + UUID.randomUUID().toString().substring(0, 8);
        }
        return id;
    }

    /** 给本地原始数组每条补齐 sync_id/updated_at/deleted/origin（不盖新章）。 */
    private static JSONArray normalizeLocal(String kind, JSONArray arr) {
        JSONArray out = new JSONArray();
        Set<String> used = new HashSet<>();
        for (JSONObject rec : toList(copy(arr))) {
            String sid = rec.optString("sync_id");
            if (sid.isEmpty() || used.contains(sid)) {
                sid = assignSyncId(kind, rec, used);
                putQuiet(rec, "sync_id", sid);
            }
            used.add(sid);
            if (!rec.has("updated_at")) putQuiet(rec, "updated_at", 0);
            if (!rec.has("deleted")) putQuiet(rec, "deleted", false);
            if (!rec.has("origin")) {
                putQuiet(rec, "origin", rec.optLong("updated_at", 0) == 0 ? "seed" : "app");
            }
            if ("diary".equals(kind) && rec.optJSONArray("media") == null)
                putQuiet(rec, "media", new JSONArray());
            out.put(rec);
        }
        return out;
    }

    // ---------------- 同步主流程 ----------------

    private static Result syncOnce(Context ctx, SharedPreferences prefs) {
        Result result = new Result();
        String base = base(prefs);
        String token = token(prefs);
        List<String> notes = new ArrayList<>();
        try {
            JSONArray localTasks, localDiary, localVocab;
            synchronized (DATA_LOCK) {
                localTasks = normalizeLocal("tasks", loadRaw(prefs, "td_tasks"));
                localDiary = normalizeLocal("diary", loadRaw(prefs, "td_diary"));
                localVocab = normalizeLocal("vocab", loadRaw(prefs, "td_vocab"));
                // 先把补好的 sync_id 落盘：uuid 一旦生成就固定，
                // 免得推送和落盘两次规范化生成不同 uuid 把同一条变两条。
                prefs.edit()
                        .putString("td_tasks", localTasks.toString())
                        .putString("td_diary", localDiary.toString())
                        .putString("td_vocab", localVocab.toString())
                        .apply();
            }
            String beforeKey = canonical(localTasks) + canonical(localDiary) + canonical(localVocab);

            // 1) 拉远端
            JSONObject state = requestJson("GET", base + "/v1/state", token, null);
            state = unwrapState(state);
            Set<String> knownFileIds = new HashSet<>();
            JSONArray remoteTasks = convertRemote(ctx, base, token, "tasks",
                    state.optJSONArray("tasks"), localTasks, knownFileIds, notes);
            JSONArray remoteDiary = convertRemote(ctx, base, token, "diary",
                    state.optJSONArray("diary"), localDiary, knownFileIds, notes);
            JSONArray remoteVocab = convertRemote(ctx, base, token, "vocab",
                    state.optJSONArray("vocab"), localVocab, knownFileIds, notes);

            // 2) 本地合并（并集 + LWW）
            JSONArray mergedTasks = mergeKind("tasks", localTasks, remoteTasks);
            JSONArray mergedDiary = mergeKind("diary", localDiary, remoteDiary);
            JSONArray mergedVocab = mergeKind("vocab", localVocab, remoteVocab);

            // 3) 上传本地媒体（超限/读不到的跳过该条记录，不阻塞其他）
            Set<String> excluded = new HashSet<>();
            JSONObject payload = new JSONObject();
            payload.put("tasks", toWire(ctx, base, token, "tasks", mergedTasks, knownFileIds, excluded, notes));
            payload.put("diary", toWire(ctx, base, token, "diary", mergedDiary, knownFileIds, excluded, notes));
            payload.put("vocab", toWire(ctx, base, token, "vocab", mergedVocab, knownFileIds, excluded, notes));

            // 4) 推送合并结果，拿回全量
            JSONObject mergedState = requestJson("POST", base + "/v1/merge", token, payload);
            mergedState = unwrapState(mergedState);
            if (mergedState.optJSONArray("tasks") == null
                    && mergedState.optJSONArray("diary") == null
                    && mergedState.optJSONArray("vocab") == null) {
                mergedState = unwrapState(requestJson("GET", base + "/v1/state", token, null));
            }

            // 5) 用最新本地（同步期间可能又改了）再和返回全量合并一次落盘，
            //    被跳过的记录本地版本更新，不会被返回的旧版本冲掉。
            JSONArray snapTasks = normalizeLocal("tasks", loadRaw(prefs, "td_tasks"));
            JSONArray snapDiary = normalizeLocal("diary", loadRaw(prefs, "td_diary"));
            JSONArray snapVocab = normalizeLocal("vocab", loadRaw(prefs, "td_vocab"));
            JSONArray respTasks = convertRemote(ctx, base, token,
                    "tasks", mergedState.optJSONArray("tasks"), snapTasks, knownFileIds, notes);
            JSONArray respDiary = convertRemote(ctx, base, token,
                    "diary", mergedState.optJSONArray("diary"), snapDiary, knownFileIds, notes);
            JSONArray respVocab = convertRemote(ctx, base, token,
                    "vocab", mergedState.optJSONArray("vocab"), snapVocab, knownFileIds, notes);
            JSONArray finTasks, finDiary, finVocab;
            synchronized (DATA_LOCK) {
                JSONArray curTasks = normalizeLocal("tasks", loadRaw(prefs, "td_tasks"));
                JSONArray curDiary = normalizeLocal("diary", loadRaw(prefs, "td_diary"));
                JSONArray curVocab = normalizeLocal("vocab", loadRaw(prefs, "td_vocab"));
                // 把上传阶段记下的 media_meta 带回来，免得下次重复哈希/上传
                carryMediaMeta(mergedTasks, curTasks);
                carryMediaMeta(mergedDiary, curDiary);
                carryMediaMeta(mergedVocab, curVocab);
                finTasks = mergeKind("tasks", curTasks, respTasks);
                finDiary = mergeKind("diary", curDiary, respDiary);
                finVocab = mergeKind("vocab", curVocab, respVocab);
                carryMediaMeta(mergedDiary, finDiary);
                carryMediaMeta(mergedVocab, finVocab);
                SharedPreferences.Editor ed = prefs.edit();
                ed.putString("td_tasks", finTasks.toString());
                ed.putString("td_diary", finDiary.toString());
                ed.putString("td_vocab", finVocab.toString());
                Object rev = mergedState.opt("rev");
                if (rev != null) ed.putString("sync_rev", String.valueOf(rev));
                ed.apply();
            }

            String afterKey = canonical(finTasks) + canonical(finDiary) + canonical(finVocab);
            result.changedLocal = !beforeKey.equals(afterKey);
            result.ok = true;
            String when = new SimpleDateFormat("HH:mm", Locale.US).format(new Date());
            result.message = "同步好啦（" + when + "）"
                    + (notes.isEmpty() ? "" : "；" + joinNotes(notes));
        } catch (Exception e) {
            result.ok = false;
            result.message = friendlyError(e);
        }
        prefs.edit()
                .putLong("sync_last_at", System.currentTimeMillis())
                .putBoolean("sync_last_ok", result.ok)
                .putString("sync_last_result", result.message)
                .apply();
        return result;
    }

    private static JSONObject unwrapState(JSONObject o) {
        if (o == null) return new JSONObject();
        JSONObject inner = o.optJSONObject("state");
        return inner != null ? inner : o;
    }

    private static JSONArray loadRaw(SharedPreferences prefs, String key) {
        try {
            String raw = prefs.getString(key, "");
            if (raw != null && !raw.isEmpty()) return new JSONArray(raw);
        } catch (Exception ignored) {}
        return new JSONArray();
    }

    private static String joinNotes(List<String> notes) {
        // 去重后拼，最多三条，免得状态栏太长
        List<String> uniq = new ArrayList<>();
        for (String n : notes) if (!uniq.contains(n)) uniq.add(n);
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < Math.min(3, uniq.size()); i++) {
            if (i > 0) sb.append("；");
            sb.append(uniq.get(i));
        }
        if (uniq.size() > 3) sb.append(" 等");
        return sb.toString();
    }

    private static String friendlyError(Exception e) {
        if (e instanceof HttpError) {
            int code = ((HttpError) e).code;
            if (code == 401 || code == 403) return "没同步上：令牌不对，检查一下实验室里的同步令牌";
            if (code == 404) return "没同步上：中转还没部署好或地址不对（HTTP 404）";
            if (code == 413) return "没同步上：有个文件超过 25MB 被中转拒了";
            return "没同步上：中转回了 HTTP " + code;
        }
        return "没同步上：连不上中转（离线或地址不对），下次进待办页会自动补";
    }

    // ---------------- 合并 ----------------

    private static JSONArray mergeKind(String kind, JSONArray local, JSONArray remote) {
        Map<String, JSONObject> byId = new LinkedHashMap<>();
        for (JSONObject rec : toList(local)) byId.put(rec.optString("sync_id"), copy(rec));
        for (JSONObject rec : toList(remote)) {
            String sid = rec.optString("sync_id");
            JSONObject cur = byId.get(sid);
            if (cur == null) {
                byId.put(sid, copy(rec));
            } else {
                JSONObject winner = pickWinner(cur, rec);
                JSONObject loser = winner == cur ? rec : cur;
                JSONObject w = copy(winner);
                preserveLocalBits(kind, w, cur, loser);
                byId.put(sid, w);
            }
        }
        List<JSONObject> merged = new ArrayList<>(byId.values());
        merged = secondaryDedupe(kind, merged);
        if ("tasks".equals(kind)) assignIntIds(merged);
        JSONArray out = new JSONArray();
        for (JSONObject rec : merged) out.put(rec);
        return out;
    }

    /** LWW：updated_at 大者胜；同时间 deleted 优先；再同保留本地。 */
    private static JSONObject pickWinner(JSONObject local, JSONObject remote) {
        long lt = local.optLong("updated_at", 0);
        long rt = remote.optLong("updated_at", 0);
        if (lt != rt) return lt > rt ? local : remote;
        boolean ld = local.optBoolean("deleted");
        boolean rd = remote.optBoolean("deleted");
        if (ld != rd) return ld ? local : remote;
        return local;
    }

    private static void preserveLocalBits(String kind, JSONObject winner,
                                          JSONObject local, JSONObject loser) {
        // 任务的本地 int id 保持稳定，UI 的编辑/删除状态靠它
        if ("tasks".equals(kind) && local.optLong("id") > 0)
            putQuiet(winner, "id", local.optLong("id"));
        // 日记的 res: 内置图（堆雪人）不上传、远端没有，远端胜出时把本地的留住
        if ("diary".equals(kind)) {
            JSONArray localMedia = local.optJSONArray("media");
            if (localMedia != null) {
                JSONArray wm = winner.optJSONArray("media");
                if (wm == null) { wm = new JSONArray(); putQuiet(winner, "media", wm); }
                for (int i = 0; i < localMedia.length(); i++) {
                    String ref = localMedia.optString(i);
                    if (!ref.startsWith("res:")) continue;
                    boolean has = false;
                    for (int j = 0; j < wm.length(); j++)
                        if (ref.equals(wm.optString(j))) has = true;
                    if (!has) wm.put(ref);
                }
            }
            JSONObject localMeta = local.optJSONObject("media_meta");
            if (localMeta != null && winner.optJSONObject("media_meta") == null)
                putQuiet(winner, "media_meta", copy(localMeta));
        }
    }

    /**
     * 次级去重：日记/背单词按天唯一、种子任务按日期+标题唯一。
     * 两边 id 方案不一致时（比如对面用了 uuid），同一逻辑记录会出现两条：
     * 两边都有真实时间戳就 LWW 留一条、另一条转墓碑推回去；
     * 一边是首次同步前的旧数据（updated_at=0）且内容不同，就两条都留（并集不丢数据），
     * 内容相同则只留一条。
     */
    private static List<JSONObject> secondaryDedupe(String kind, List<JSONObject> merged) {
        Map<String, List<JSONObject>> groups = new LinkedHashMap<>();
        for (JSONObject rec : merged) {
            String key = secondaryKey(kind, rec);
            if (key != null) groups.computeIfAbsent(key, k -> new ArrayList<>()).add(rec);
        }
        Set<JSONObject> drop = Collections.newSetFromMap(new java.util.IdentityHashMap<>());
        List<JSONObject> extraTombstones = new ArrayList<>();
        for (List<JSONObject> group : groups.values()) {
            if (group.size() < 2) continue;
            // 墓碑不参与次级去重，只处理活着的重复
            List<JSONObject> alive = new ArrayList<>();
            for (JSONObject rec : group) if (!rec.optBoolean("deleted")) alive.add(rec);
            if (alive.size() < 2) continue;
            JSONObject winner = alive.get(0);
            for (int i = 1; i < alive.size(); i++) {
                JSONObject cand = alive.get(i);
                JSONObject w = pickWinner(winner, cand);
                JSONObject loser = w == winner ? cand : winner;
                boolean unknownAge = Math.min(winner.optLong("updated_at", 0),
                        cand.optLong("updated_at", 0)) == 0;
                if (unknownAge && !logicalContentKey(kind, winner)
                        .equals(logicalContentKey(kind, cand))) {
                    continue; // 首次同步并集：内容不同两条都留，用户自己分辨
                }
                drop.add(loser);
                JSONObject tomb = copy(loser);
                putQuiet(tomb, "deleted", true);
                putQuiet(tomb, "updated_at",
                        Math.max(winner.optLong("updated_at", 0),
                                cand.optLong("updated_at", 0)) + 1);
                putQuiet(tomb, "origin", "app");
                extraTombstones.add(tomb);
                winner = w;
            }
        }
        List<JSONObject> out = new ArrayList<>();
        for (JSONObject rec : merged) if (!drop.contains(rec)) out.add(rec);
        out.addAll(extraTombstones);
        return out;
    }

    private static String secondaryKey(String kind, JSONObject rec) {
        if ("diary".equals(kind) || "vocab".equals(kind)) {
            String date = rec.optString("date");
            return date.isEmpty() ? null : kind + ":" + date;
        }
        String sid = rec.optString("sync_id");
        if (sid.startsWith("seed-task-"))
            return "seed:" + rec.optString("date") + ":" + rec.optString("title");
        return null;
    }

    /** 逻辑内容（不含 id/时间/媒体引用格式），次级去重判「内容是否相同」用。 */
    private static String logicalContentKey(String kind, JSONObject rec) {
        JSONObject c = new JSONObject();
        String[] fields = "tasks".equals(kind)
                ? new String[]{"date", "title", "note", "category", "starred", "due_time", "done", "completed_date"}
                : "diary".equals(kind)
                ? new String[]{"date", "title", "content", "mood", "schedule", "ielts_note"}
                : new String[]{"date", "new_count", "review_count", "study_minutes"};
        for (String f : fields) putQuiet(c, f, rec.opt(f));
        if ("diary".equals(kind)) {
            JSONArray m = rec.optJSONArray("media");
            int n = 0;
            if (m != null) for (int i = 0; i < m.length(); i++)
                if (!m.optString(i).startsWith("res:")) n++;
            putQuiet(c, "media_count", n);
        }
        if ("vocab".equals(kind))
            putQuiet(c, "has_shot", !rec.optString("shot").isEmpty());
        return canonical(c);
    }

    private static void assignIntIds(List<JSONObject> tasks) {
        long max = 0;
        for (JSONObject t : tasks) max = Math.max(max, t.optLong("id"));
        Set<Long> seen = new HashSet<>();
        for (JSONObject t : tasks) {
            long id = t.optLong("id");
            if (id <= 0 || seen.contains(id)) {
                id = ++max;
                putQuiet(t, "id", id);
            }
            seen.add(id);
        }
    }

    private static void carryMediaMeta(JSONArray from, JSONArray to) {
        Map<String, JSONObject> metaById = new HashMap<>();
        for (JSONObject rec : toList(from)) {
            JSONObject meta = rec.optJSONObject("media_meta");
            if (meta != null) metaById.put(rec.optString("sync_id"), meta);
        }
        if (metaById.isEmpty()) return;
        for (JSONObject rec : toList(to)) {
            JSONObject meta = metaById.get(rec.optString("sync_id"));
            if (meta == null) continue;
            JSONObject cur = rec.optJSONObject("media_meta");
            if (cur == null) {
                putQuiet(rec, "media_meta", copy(meta));
            } else {
                Iterator<String> keys = meta.keys();
                while (keys.hasNext()) {
                    String k = keys.next();
                    if (!cur.has(k)) putQuiet(cur, k, meta.opt(k));
                }
            }
        }
    }

    // ---------------- 远端 -> 本地格式（含媒体下载） ----------------

    private static JSONArray convertRemote(Context ctx, String base, String token, String kind,
                                           JSONArray remote, JSONArray local,
                                           Set<String> knownFileIds, List<String> notes) {
        JSONArray out = new JSONArray();
        if (remote == null) return out;
        Map<String, JSONObject> localById = new HashMap<>();
        for (JSONObject rec : toList(local)) localById.put(rec.optString("sync_id"), rec);
        for (int i = 0; i < remote.length(); i++) {
            JSONObject r = remote.optJSONObject(i);
            if (r == null) continue;
            String sid = r.optString("sync_id");
            if (sid.isEmpty()) {
                Object idObj = r.opt("id");
                sid = idObj instanceof String ? (String) idObj : "";
            }
            if (sid.isEmpty()) continue;
            JSONObject rec = new JSONObject();
            putQuiet(rec, "sync_id", sid);
            putQuiet(rec, "updated_at", r.optLong("updated_at", 0));
            putQuiet(rec, "deleted", r.optBoolean("deleted"));
            putQuiet(rec, "origin", r.optString("origin", "space"));
            JSONObject localMatch = localById.get(sid);
            if ("tasks".equals(kind)) {
                Object idObj = r.opt("id");
                long intId = localMatch != null ? localMatch.optLong("id")
                        : (idObj instanceof Number ? ((Number) idObj).longValue() : 0);
                putQuiet(rec, "id", intId);
                putQuiet(rec, "date", r.optString("date"));
                putQuiet(rec, "title", r.optString("title"));
                putQuiet(rec, "note", r.optString("note"));
                putQuiet(rec, "category", r.optString("category", "日常"));
                putQuiet(rec, "starred", r.optBoolean("starred"));
                putQuiet(rec, "due_time", r.optString("due_time"));
                putQuiet(rec, "done", r.optBoolean("done"));
                putQuiet(rec, "completed_date", r.optString("completed_date"));
            } else if ("diary".equals(kind)) {
                putQuiet(rec, "date", r.optString("date"));
                putQuiet(rec, "title", r.optString("title"));
                putQuiet(rec, "content", r.optString("content"));
                putQuiet(rec, "mood", r.optString("mood"));
                putQuiet(rec, "schedule", r.optString("schedule"));
                putQuiet(rec, "ielts_note", r.optString("ielts_note"));
                JSONArray media = new JSONArray();
                JSONObject meta = new JSONObject();
                JSONArray rm = r.optJSONArray("media");
                if (rm != null) {
                    for (int j = 0; j < rm.length(); j++) {
                        JSONObject item = rm.optJSONObject(j);
                        String fileId, itemKind, mime;
                        if (item != null) {
                            fileId = item.optString("file_id");
                            itemKind = item.optString("kind", "image");
                            mime = item.optString("mime", "");
                        } else {
                            String s = rm.optString(j);
                            if (s.startsWith("res:")) { media.put(s); continue; }
                            fileId = s; itemKind = "image"; mime = "";
                        }
                        if (fileId.isEmpty()) continue;
                        knownFileIds.add(fileId);
                        String ref = resolveRemoteFile(ctx, base, token, fileId, mime,
                                localMatch, rec.optBoolean("deleted"), notes);
                        media.put(ref);
                        JSONObject mm = new JSONObject();
                        putQuiet(mm, "file_id", fileId);
                        putQuiet(mm, "kind", itemKind);
                        putQuiet(mm, "mime", mime);
                        putQuiet(mm, "uploaded", true);
                        putQuiet(meta, ref, mm);
                    }
                }
                putQuiet(rec, "media", media);
                putQuiet(rec, "media_meta", meta);
            } else { // vocab
                putQuiet(rec, "date", r.optString("date"));
                putQuiet(rec, "new_count", r.optInt("new_count"));
                putQuiet(rec, "review_count", r.optInt("review_count"));
                putQuiet(rec, "study_minutes", r.optInt("study_minutes"));
                String fileId = r.optString("screenshot_file_id");
                if (fileId.isEmpty() || "null".equals(fileId)) {
                    putQuiet(rec, "shot", "");
                } else {
                    knownFileIds.add(fileId);
                    String ref = resolveRemoteFile(ctx, base, token, fileId, "image/jpeg",
                            localMatch, rec.optBoolean("deleted"), notes);
                    putQuiet(rec, "shot", ref);
                    JSONObject meta = new JSONObject();
                    JSONObject mm = new JSONObject();
                    putQuiet(mm, "file_id", fileId);
                    putQuiet(mm, "kind", "image");
                    putQuiet(mm, "mime", "image/jpeg");
                    putQuiet(mm, "uploaded", true);
                    putQuiet(meta, ref, mm);
                    putQuiet(rec, "media_meta", meta);
                }
            }
            out.put(rec);
        }
        return out;
    }

    /**
     * 把远端 file_id 变成本地能显示的引用：本地已有同一文件就复用原引用；
     * 否则下载到 App 私有目录 sync_media/，media 里存 file:// 路径；
     * 下载失败存 syncfile:<file_id> 占位，下次同步重试，推送时仍带原 file_id 不丢。
     */
    private static String resolveRemoteFile(Context ctx, String base, String token, String fileId,
                                            String mime, JSONObject localMatch,
                                            boolean deleted, List<String> notes) {
        if (localMatch != null) {
            JSONObject meta = localMatch.optJSONObject("media_meta");
            if (meta != null) {
                Iterator<String> keys = meta.keys();
                while (keys.hasNext()) {
                    String ref = keys.next();
                    JSONObject mm = meta.optJSONObject(ref);
                    if (mm != null && fileId.equals(mm.optString("file_id"))
                            && !ref.startsWith("syncfile:")) {
                        return ref;
                    }
                }
            }
        }
        File dir = mediaDir(ctx);
        File existing = findDownloaded(dir, fileId);
        if (existing != null) return Uri.fromFile(existing).toString();
        if (deleted) return "syncfile:" + fileId; // 墓碑的媒体不用下载
        try {
            File dest = new File(dir, safeName(fileId) + extForMime(mime));
            downloadToFile(base + "/v1/files/" + URLEncoder.encode(fileId, "UTF-8"),
                    token, dest);
            return Uri.fromFile(dest).toString();
        } catch (Exception e) {
            notes.add("有张照片/视频没下载下来，下次同步会重试");
            return "syncfile:" + fileId;
        }
    }

    private static File mediaDir(Context ctx) {
        File dir = new File(ctx.getFilesDir(), "sync_media");
        if (!dir.exists()) dir.mkdirs();
        return dir;
    }

    private static File findDownloaded(File dir, String fileId) {
        File[] files = dir.listFiles();
        if (files == null) return null;
        String prefix = safeName(fileId) + ".";
        for (File f : files) {
            if (f.getName().startsWith(prefix) && f.length() > 0) return f;
        }
        return null;
    }

    private static String safeName(String fileId) {
        return fileId.replaceAll("[^A-Za-z0-9._-]", "_");
    }

    // ---------------- 本地 -> 远端格式（含媒体上传） ----------------

    private static JSONArray toWire(Context ctx, String base, String token, String kind,
                                    JSONArray merged, Set<String> knownFileIds,
                                    Set<String> excluded, List<String> notes) throws Exception {
        JSONArray out = new JSONArray();
        for (JSONObject rec : toList(merged)) {
            String sid = rec.optString("sync_id");
            JSONObject wire = new JSONObject();
            putQuiet(wire, "id", sid);
            putQuiet(wire, "sync_id", sid);
            putQuiet(wire, "updated_at", rec.optLong("updated_at", 0));
            putQuiet(wire, "origin", rec.optString("origin", "app"));
            putQuiet(wire, "deleted", rec.optBoolean("deleted"));
            try {
                if ("tasks".equals(kind)) {
                    putQuiet(wire, "date", rec.optString("date"));
                    putQuiet(wire, "title", rec.optString("title"));
                    putQuiet(wire, "note", rec.optString("note"));
                    putQuiet(wire, "category", rec.optString("category"));
                    putQuiet(wire, "starred", rec.optBoolean("starred"));
                    putQuiet(wire, "due_time", rec.optString("due_time"));
                    putQuiet(wire, "done", rec.optBoolean("done"));
                    putQuiet(wire, "completed_date", rec.optString("completed_date"));
                } else if ("diary".equals(kind)) {
                    putQuiet(wire, "date", rec.optString("date"));
                    putQuiet(wire, "title", rec.optString("title"));
                    putQuiet(wire, "content", rec.optString("content"));
                    putQuiet(wire, "mood", rec.optString("mood"));
                    putQuiet(wire, "schedule", rec.optString("schedule"));
                    putQuiet(wire, "ielts_note", rec.optString("ielts_note"));
                    JSONArray media = new JSONArray();
                    JSONArray localMedia = rec.optJSONArray("media");
                    if (localMedia != null) {
                        for (int i = 0; i < localMedia.length(); i++) {
                            String ref = localMedia.optString(i);
                            if (ref.isEmpty() || ref.startsWith("res:")) continue; // 内置图不上传
                            JSONObject item = uploadRef(ctx, base, token, rec, ref,
                                    knownFileIds, notes);
                            if (item != null) media.put(item);
                        }
                    }
                    putQuiet(wire, "media", media);
                } else { // vocab
                    putQuiet(wire, "date", rec.optString("date"));
                    putQuiet(wire, "new_count", rec.optInt("new_count"));
                    putQuiet(wire, "review_count", rec.optInt("review_count"));
                    putQuiet(wire, "study_minutes", rec.optInt("study_minutes"));
                    String shot = rec.optString("shot");
                    String fileId = "";
                    if (!shot.isEmpty() && !shot.startsWith("res:")) {
                        JSONObject item = uploadRef(ctx, base, token, rec, shot,
                                knownFileIds, notes);
                        if (item != null) fileId = item.optString("file_id");
                    }
                    putQuiet(wire, "screenshot_file_id", fileId);
                }
            } catch (FileSkip skip) {
                // 超限/读不到：这条本次不推送（本地保留，下次再试），其他照常
                excluded.add(sid);
                notes.add(skip.getMessage());
                continue;
            }
            out.put(wire);
        }
        return out;
    }

    /**
     * 把一个本地媒体引用变成 wire 媒体项，必要时上传文件。
     * file_id = 内容哈希，重复上传幂等；已知中转有的不重传。
     * 墓碑记录只带已知 file_id，不为已删记录上传新文件。
     * 超过 25MB / 读不到 / 中转拒收 -> 抛 FileSkip，由调用方跳过整条记录。
     * 网络断开（IOException）直接抛出，中止本次同步，下次补推。
     */
    private static JSONObject uploadRef(Context ctx, String base, String token, JSONObject rec,
                                        String ref, Set<String> knownFileIds,
                                        List<String> notes) throws Exception {
        JSONObject meta = rec.optJSONObject("media_meta");
        JSONObject mm = meta != null ? meta.optJSONObject(ref) : null;
        String knownId = mm != null ? mm.optString("file_id") : "";
        String kind = mm != null ? mm.optString("kind", "") : "";
        String mime = mm != null ? mm.optString("mime", "") : "";
        boolean deleted = rec.optBoolean("deleted");

        if (ref.startsWith("syncfile:")) {
            String fileId = ref.substring("syncfile:".length());
            return wireMedia(fileId, kind.isEmpty() ? "image" : kind,
                    mime.isEmpty() ? "application/octet-stream" : mime);
        }
        if (!knownId.isEmpty() && (knownFileIds.contains(knownId)
                || (mm != null && mm.optBoolean("uploaded")))) {
            return wireMedia(knownId, kind.isEmpty() ? guessKind(ctx, ref, mime) : kind,
                    mime.isEmpty() ? guessMime(ctx, ref) : mime);
        }
        if (deleted) {
            // 已删记录的本地文件没上传过就不用传了，墓碑本身推过去即可
            return knownId.isEmpty() ? null
                    : wireMedia(knownId, kind.isEmpty() ? "image" : kind,
                            mime.isEmpty() ? "application/octet-stream" : mime);
        }
        byte[] bytes;
        try {
            bytes = readLocalBytes(ctx, ref);
        } catch (FileSkip skip) {
            throw skip;
        } catch (Exception e) {
            throw new FileSkip("有个照片/视频读不到了，这条先没同步上");
        }
        if (bytes.length > MAX_FILE_BYTES) {
            throw new FileSkip("有个文件超过 25MB，这条先没同步上（其他都同步好啦）");
        }
        if (mime.isEmpty()) mime = detectMime(ctx, ref, bytes);
        if (kind.isEmpty()) kind = mime.startsWith("video") ? "video" : "image";
        String fileId = "f" + sha256Hex(bytes).substring(0, 40);
        if (!knownFileIds.contains(fileId)) {
            try {
                uploadFile(base, token, fileId, mime, bytes);
            } catch (HttpError he) {
                if (he.code == 413)
                    throw new FileSkip("有个文件超过 25MB，这条先没同步上（其他都同步好啦）");
                throw new FileSkip("有个照片/视频中转没收下（HTTP " + he.code + "），这条先没同步上");
            }
            knownFileIds.add(fileId);
        }
        if (meta == null) {
            meta = new JSONObject();
            putQuiet(rec, "media_meta", meta);
        }
        JSONObject newMm = new JSONObject();
        putQuiet(newMm, "file_id", fileId);
        putQuiet(newMm, "kind", kind);
        putQuiet(newMm, "mime", mime);
        putQuiet(newMm, "uploaded", true);
        putQuiet(meta, ref, newMm);
        return wireMedia(fileId, kind, mime);
    }

    private static JSONObject wireMedia(String fileId, String kind, String mime) {
        JSONObject item = new JSONObject();
        putQuiet(item, "id", "m-" + fileId);
        putQuiet(item, "kind", kind);
        putQuiet(item, "mime", mime);
        putQuiet(item, "file_id", fileId);
        return item;
    }

    /** 读本地媒体字节：content:// / file:// / 普通路径。超限提前抛 FileSkip，不把大文件读进内存。 */
    private static byte[] readLocalBytes(Context ctx, String ref) throws Exception {
        InputStream in;
        long declaredSize = -1;
        if (ref.startsWith("content://")) {
            Uri uri = Uri.parse(ref);
            try (Cursor c = ctx.getContentResolver().query(uri,
                    new String[]{OpenableColumns.SIZE}, null, null, null)) {
                if (c != null && c.moveToFirst() && !c.isNull(0)) declaredSize = c.getLong(0);
            } catch (Exception ignored) {}
            if (declaredSize > MAX_FILE_BYTES)
                throw new FileSkip("有个文件超过 25MB，这条先没同步上（其他都同步好啦）");
            in = ctx.getContentResolver().openInputStream(uri);
            if (in == null) throw new FileSkip("有个照片/视频读不到了，这条先没同步上");
        } else {
            File f = ref.startsWith("file://")
                    ? new File(Uri.parse(ref).getPath()) : new File(ref);
            if (!f.exists()) throw new FileSkip("有个照片/视频读不到了，这条先没同步上");
            if (f.length() > MAX_FILE_BYTES)
                throw new FileSkip("有个文件超过 25MB，这条先没同步上（其他都同步好啦）");
            in = new FileInputStream(f);
        }
        try (InputStream input = in) {
            ByteArrayOutputStream bos = new ByteArrayOutputStream();
            byte[] buf = new byte[64 * 1024];
            long total = 0;
            int n;
            while ((n = input.read(buf)) > 0) {
                total += n;
                if (total > MAX_FILE_BYTES)
                    throw new FileSkip("有个文件超过 25MB，这条先没同步上（其他都同步好啦）");
                bos.write(buf, 0, n);
            }
            return bos.toByteArray();
        }
    }

    private static String guessMime(Context ctx, String ref) {
        try {
            String type = ctx.getContentResolver().getType(Uri.parse(ref));
            if (type != null && !type.isEmpty()) return type;
        } catch (Exception ignored) {}
        String low = ref.toLowerCase(Locale.US);
        if (low.endsWith(".jpg") || low.endsWith(".jpeg")) return "image/jpeg";
        if (low.endsWith(".png")) return "image/png";
        if (low.endsWith(".gif")) return "image/gif";
        if (low.endsWith(".webp")) return "image/webp";
        if (low.endsWith(".heic")) return "image/heic";
        if (low.endsWith(".mp4")) return "video/mp4";
        if (low.endsWith(".mov")) return "video/quicktime";
        if (low.endsWith(".webm")) return "video/webm";
        if (low.endsWith(".mkv")) return "video/x-matroska";
        return "application/octet-stream";
    }

    private static String guessKind(Context ctx, String ref, String mime) {
        String m = mime == null || mime.isEmpty() ? guessMime(ctx, ref) : mime;
        return m.startsWith("video") ? "video" : "image";
    }

    private static String detectMime(Context ctx, String ref, byte[] bytes) {
        String guessed = guessMime(ctx, ref);
        if (!"application/octet-stream".equals(guessed)) return guessed;
        if (bytes.length > 3 && (bytes[0] & 0xFF) == 0xFF && (bytes[1] & 0xFF) == 0xD8)
            return "image/jpeg";
        if (bytes.length > 4 && bytes[0] == (byte) 0x89 && bytes[1] == 'P'
                && bytes[2] == 'N' && bytes[3] == 'G') return "image/png";
        if (bytes.length > 4 && bytes[0] == 'G' && bytes[1] == 'I' && bytes[2] == 'F')
            return "image/gif";
        if (bytes.length > 12 && bytes[0] == 'R' && bytes[1] == 'I' && bytes[2] == 'F'
                && bytes[8] == 'W' && bytes[9] == 'E' && bytes[10] == 'B')
            return "image/webp";
        if (bytes.length > 8 && bytes[4] == 'f' && bytes[5] == 't' && bytes[6] == 'y'
                && bytes[7] == 'p') return "video/mp4";
        return guessed;
    }

    private static String extForMime(String mime) {
        if (mime == null) return ".bin";
        switch (mime) {
            case "image/jpeg": return ".jpg";
            case "image/png": return ".png";
            case "image/gif": return ".gif";
            case "image/webp": return ".webp";
            case "image/heic": return ".heic";
            case "video/mp4": return ".mp4";
            case "video/quicktime": return ".mov";
            case "video/webm": return ".webm";
            case "video/x-matroska": return ".mkv";
            default: return ".bin";
        }
    }

    // ---------------- HTTP ----------------

    private static JSONObject requestJson(String method, String url, String token,
                                          JSONObject body) throws Exception {
        HttpURLConnection conn = (HttpURLConnection) new URL(url).openConnection();
        conn.setConnectTimeout(15000);
        conn.setReadTimeout(30000);
        conn.setRequestMethod(method);
        // 配对接口不带令牌（token 为 null/空时不加鉴权头）
        if (token != null && !token.isEmpty())
            conn.setRequestProperty("Authorization", "Bearer " + token);
        conn.setRequestProperty("Accept", "application/json");
        if (body != null) {
            conn.setDoOutput(true);
            conn.setRequestProperty("Content-Type", "application/json; charset=utf-8");
            byte[] data = body.toString().getBytes(StandardCharsets.UTF_8);
            conn.setFixedLengthStreamingMode(data.length);
            try (OutputStream os = conn.getOutputStream()) { os.write(data); }
        }
        int code = conn.getResponseCode();
        String text = readText(code >= 200 && code < 300
                ? conn.getInputStream() : conn.getErrorStream());
        if (code < 200 || code >= 300) throw new HttpError(code, trimBody(text));
        if (text.trim().isEmpty()) return new JSONObject();
        return new JSONObject(text);
    }

    private static void uploadFile(String base, String token, String fileId,
                                   String mime, byte[] bytes) throws Exception {
        HttpURLConnection conn = (HttpURLConnection)
                new URL(base + "/v1/files").openConnection();
        conn.setConnectTimeout(15000);
        conn.setReadTimeout(60000);
        conn.setRequestMethod("POST");
        conn.setDoOutput(true);
        conn.setRequestProperty("Authorization", "Bearer " + token);
        conn.setRequestProperty("X-File-Id", fileId);
        conn.setRequestProperty("Content-Type", mime);
        conn.setFixedLengthStreamingMode(bytes.length);
        try (OutputStream os = conn.getOutputStream()) { os.write(bytes); }
        int code = conn.getResponseCode();
        String text = readText(code >= 200 && code < 300
                ? conn.getInputStream() : conn.getErrorStream());
        if (code < 200 || code >= 300) throw new HttpError(code, trimBody(text));
    }

    private static void downloadToFile(String url, String token, File dest) throws Exception {
        HttpURLConnection conn = (HttpURLConnection) new URL(url).openConnection();
        conn.setConnectTimeout(15000);
        conn.setReadTimeout(60000);
        conn.setRequestMethod("GET");
        conn.setRequestProperty("Authorization", "Bearer " + token);
        int code = conn.getResponseCode();
        if (code < 200 || code >= 300) {
            readText(conn.getErrorStream());
            throw new HttpError(code, "");
        }
        File tmp = new File(dest.getParentFile(), dest.getName() + ".part");
        long total = 0;
        try (InputStream in = conn.getInputStream();
             OutputStream os = new FileOutputStream(tmp)) {
            byte[] buf = new byte[64 * 1024];
            int n;
            while ((n = in.read(buf)) > 0) {
                total += n;
                if (total > MAX_FILE_BYTES + 1024 * 1024) {
                    throw new FileSkip("远端文件太大");
                }
                os.write(buf, 0, n);
            }
        } catch (Exception e) {
            tmp.delete();
            throw e;
        }
        if (dest.exists()) dest.delete();
        if (!tmp.renameTo(dest)) {
            tmp.delete();
            throw new Exception("save downloaded file failed");
        }
    }

    private static String readText(InputStream is) {
        if (is == null) return "";
        StringBuilder sb = new StringBuilder();
        try (InputStream in = is) {
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) {
                sb.append(new String(buf, 0, n, StandardCharsets.UTF_8));
                if (sb.length() > 16 * 1024 * 1024) break;
            }
        } catch (Exception ignored) {}
        return sb.toString();
    }

    private static String trimBody(String s) {
        if (s == null) return "";
        String t = s.trim();
        return t.length() > 200 ? t.substring(0, 200) : t;
    }

    // ---------------- 小工具 ----------------

    private static void putQuiet(JSONObject o, String key, Object value) {
        try { o.put(key, value == null ? JSONObject.NULL : value); }
        catch (Exception ignored) {}
    }

    private static JSONObject copy(JSONObject o) {
        if (o == null) return new JSONObject();
        try { return new JSONObject(o.toString()); }
        catch (Exception e) { return new JSONObject(); }
    }

    private static JSONArray copy(JSONArray a) {
        if (a == null) return new JSONArray();
        try { return new JSONArray(a.toString()); }
        catch (Exception e) { return new JSONArray(); }
    }

    private static List<JSONObject> toList(JSONArray a) {
        List<JSONObject> list = new ArrayList<>();
        if (a == null) return list;
        for (int i = 0; i < a.length(); i++) {
            JSONObject o = a.optJSONObject(i);
            if (o != null) list.add(o);
        }
        return list;
    }

    /**
     * 内容指纹：不含 sync_id/updated_at/origin，判「改没改」用。
     * 默认值（false / 空串 / 0 / 空数组 / 空对象）一律剥掉再比：
     * 旧版本存的记录没有 deleted 等字段，不能因为补了默认值就误判全改过、
     * 全盖新时间戳，否则首次同步会拿本地旧数据盖掉对面的修改。
     */
    private static String contentKey(JSONObject rec) {
        JSONObject c = copy(rec);
        c.remove("sync_id");
        c.remove("updated_at");
        c.remove("origin");
        List<String> keys = new ArrayList<>();
        Iterator<String> it = c.keys();
        while (it.hasNext()) keys.add(it.next());
        for (String k : keys) {
            Object v = c.opt(k);
            if (v == null || v == JSONObject.NULL
                    || (v instanceof Boolean && !(Boolean) v)
                    || (v instanceof String && ((String) v).isEmpty())
                    || (v instanceof Number && ((Number) v).doubleValue() == 0)
                    || (v instanceof JSONArray && ((JSONArray) v).length() == 0)
                    || (v instanceof JSONObject && ((JSONObject) v).length() == 0)) {
                c.remove(k);
            }
        }
        return canonical(c);
    }

    private static String canonical(Object value) {
        if (value == null || value == JSONObject.NULL) return "null";
        if (value instanceof JSONObject) {
            JSONObject o = (JSONObject) value;
            List<String> keys = new ArrayList<>();
            Iterator<String> it = o.keys();
            while (it.hasNext()) keys.add(it.next());
            Collections.sort(keys);
            StringBuilder sb = new StringBuilder("{");
            for (String k : keys) {
                if (sb.length() > 1) sb.append(',');
                sb.append(JSONObject.quote(k)).append(':').append(canonical(o.opt(k)));
            }
            return sb.append('}').toString();
        }
        if (value instanceof JSONArray) {
            JSONArray a = (JSONArray) value;
            StringBuilder sb = new StringBuilder("[");
            for (int i = 0; i < a.length(); i++) {
                if (i > 0) sb.append(',');
                sb.append(canonical(a.opt(i)));
            }
            return sb.append(']').toString();
        }
        if (value instanceof String) return JSONObject.quote((String) value);
        if (value instanceof Number) {
            double d = ((Number) value).doubleValue();
            if (d == Math.floor(d) && !Double.isInfinite(d))
                return String.valueOf(((Number) value).longValue());
            return String.valueOf(d);
        }
        return String.valueOf(value);
    }

    private static String sha256Hex(String s) {
        return sha256Hex(s.getBytes(StandardCharsets.UTF_8));
    }

    private static String sha256Hex(byte[] data) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(data);
            StringBuilder sb = new StringBuilder();
            for (byte b : digest) sb.append(String.format(Locale.US, "%02x", b));
            return sb.toString();
        } catch (Exception e) {
            return Integer.toHexString(java.util.Arrays.hashCode(data));
        }
    }
}
