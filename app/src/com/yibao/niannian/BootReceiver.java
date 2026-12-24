package com.yibao.niannian;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** 开机后把小猫主动消息的下一次闹钟重新排上。 */
public class BootReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context context, Intent intent) {
        if (Intent.ACTION_BOOT_COMPLETED.equals(intent.getAction()))
            ProactiveReceiver.ensureScheduled(context);
    }
}
