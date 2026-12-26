package com.yibao.niannian;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.ServiceInfo;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.PowerManager;

/**
 * 后台陪伴前台服务：进程被系统/省电杀掉时，闹钟接收器拉起它来发消息；
 * 平时常驻一条低调通知保活，并每分钟自检塔罗/主动计划是否到点（闹钟被系统吞掉时的兜底）。
 */
public class ProactiveService extends Service {
    private final Handler handler = new Handler(Looper.getMainLooper());
    private boolean ticking = false;
    private PowerManager.WakeLock wakeLock;

    public static void start(Context ctx, String action) {
        try {
            SharedPreferences prefs =
                    ctx.getSharedPreferences("niannian", Context.MODE_PRIVATE);
            if (!prefs.getBoolean("lab_proactive", true)) return;
            Intent i = new Intent(ctx, ProactiveService.class);
            if (action != null) i.setAction(action);
            if (Build.VERSION.SDK_INT >= 26) ctx.startForegroundService(i);
            else ctx.startService(i);
        } catch (Exception ignored) {
            // 后台启动前台服务被系统拒绝时，调用方走 goAsync 兜底
            throw new IllegalStateException("fgs-denied");
        }
    }

    @Override public IBinder onBind(Intent intent) { return null; }

    @Override public void onCreate() {
        super.onCreate();
        NotificationManager nm = (NotificationManager)
                getSystemService(NOTIFICATION_SERVICE);
        if (nm != null && Build.VERSION.SDK_INT >= 26)
            nm.createNotificationChannel(new NotificationChannel(
                    "niannian_keepalive", "小猫陪伴",
                    NotificationManager.IMPORTANCE_LOW));
        Intent open = new Intent(this, MainActivity.class);
        open.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        PendingIntent pi = PendingIntent.getActivity(this, 7300, open,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        Notification.Builder b = Build.VERSION.SDK_INT >= 26
                ? new Notification.Builder(this, "niannian_keepalive")
                : new Notification.Builder(this);
        Notification n = b.setSmallIcon(android.R.drawable.sym_action_chat)
                .setContentTitle("念念陪着你")
                .setContentText("小猫会按计划来找你聊天")
                .setOngoing(true).setShowWhen(false)
                .setPriority(Notification.PRIORITY_LOW)
                .setContentIntent(pi).build();
        try {
            if (Build.VERSION.SDK_INT >= 34)
                startForeground(7300, n,
                        ServiceInfo.FOREGROUND_SERVICE_TYPE_REMOTE_MESSAGING);
            else startForeground(7300, n);
        } catch (Exception ignored) {}
        try {
            PowerManager pm = (PowerManager) getSystemService(POWER_SERVICE);
            if (pm != null) {
                wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK,
                        "niannian:proactive");
                wakeLock.setReferenceCounted(false);
            }
        } catch (Exception ignored) {}
        startTicking();
    }

    private void startTicking() {
        if (ticking) return;
        ticking = true;
        handler.postDelayed(new Runnable() {
            @Override public void run() {
                try { ProactiveReceiver.watchdogTick(ProactiveService.this); }
                catch (Exception ignored) {}
                handler.postDelayed(this, 60_000L);
            }
        }, 60_000L);
    }

    @Override public int onStartCommand(Intent intent, int flags, int startId) {
        final String action = intent == null ? null : intent.getAction();
        if (action != null && action.startsWith("com.yibao.niannian.PROACTIVE")) {
            if (wakeLock != null && !wakeLock.isHeld())
                try { wakeLock.acquire(3 * 60_000L); } catch (Exception ignored) {}
            new Thread(() -> {
                try { ProactiveReceiver.handleAction(this, action); }
                catch (Exception ignored) {}
                finally {
                    if (wakeLock != null && wakeLock.isHeld())
                        try { wakeLock.release(); } catch (Exception ignored) {}
                }
            }).start();
        } else {
            ProactiveReceiver.ensureScheduled(this);
        }
        return START_STICKY;
    }

    @Override public void onDestroy() {
        ticking = false;
        handler.removeCallbacksAndMessages(null);
        super.onDestroy();
    }
}
