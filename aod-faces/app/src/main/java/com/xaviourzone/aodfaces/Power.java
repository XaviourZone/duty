package com.xaviourzone.aodfaces;

import android.app.ActivityManager;
import android.app.AlarmManager;
import android.bluetooth.BluetoothAdapter;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.content.pm.ApplicationInfo;
import android.net.wifi.WifiManager;
import android.os.BatteryManager;
import android.os.Build;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/** Power-saving actions, battery, steps and next alarm. */
final class Power {

    private Power() {}

    static int closeBackgroundApps(Context c) {
        ActivityManager am = (ActivityManager) c.getSystemService(Context.ACTIVITY_SERVICE);
        if (am == null) return 0;
        int n = 0;
        for (ApplicationInfo ai : c.getPackageManager().getInstalledApplications(0)) {
            if (ai.packageName.equals(c.getPackageName())) continue;
            try {
                am.killBackgroundProcesses(ai.packageName);
                if ((ai.flags & ApplicationInfo.FLAG_SYSTEM) == 0) n++;
            } catch (Exception ignored) {
            }
        }
        return n;
    }

    @SuppressWarnings("deprecation")
    static boolean setWifi(Context c, boolean on) {
        try {
            WifiManager wm = (WifiManager) c.getApplicationContext().getSystemService(Context.WIFI_SERVICE);
            if (wm == null || wm.isWifiEnabled() == on) return false;
            return wm.setWifiEnabled(on);
        } catch (Exception e) {
            return false;
        }
    }

    @SuppressWarnings({"deprecation", "MissingPermission"})
    static boolean setBluetooth(boolean on) {
        try {
            BluetoothAdapter a = BluetoothAdapter.getDefaultAdapter();
            if (a == null || a.isEnabled() == on) return false;
            return on ? a.enable() : a.disable();
        } catch (Exception e) {
            return false;
        }
    }

    static void readBattery(Intent i, WatchFace.Data d) {
        if (i == null) return;
        int level = i.getIntExtra(BatteryManager.EXTRA_LEVEL, -1);
        int scale = i.getIntExtra(BatteryManager.EXTRA_SCALE, 100);
        int status = i.getIntExtra(BatteryManager.EXTRA_STATUS, -1);
        if (level >= 0 && scale > 0) d.battery = Math.round(level * 100f / scale);
        d.charging = status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL;
    }

    static void readBattery(Context c, WatchFace.Data d) {
        readBattery(c.registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED)), d);
    }

    static String nextAlarm(Context c, boolean h24) {
        if (Build.VERSION.SDK_INT < 21) return null;
        AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
        if (am == null) return null;
        AlarmManager.AlarmClockInfo info = am.getNextAlarmClock();
        if (info == null) return null;
        return new SimpleDateFormat(h24 ? "HH:mm" : "h:mm a", Locale.getDefault()).format(new Date(info.getTriggerTime()));
    }

    /** The step sensor counts since boot; keep a per-day baseline so faces show today's steps. */
    static int todaySteps(SharedPreferences sp, long total) {
        String today = new SimpleDateFormat("yyyyMMdd", Locale.US).format(new Date());
        long base;
        if (!today.equals(sp.getString("stepDay", "")) || !sp.contains("stepBase")) {
            base = total;
        } else {
            base = sp.getLong("stepBase", total);
            if (total < base) base = total - sp.getLong("stepLast", 0); // rebooted
        }
        long steps = Math.max(0, total - base);
        sp.edit().putString("stepDay", today).putLong("stepBase", base).putLong("stepLast", steps).apply();
        return (int) steps;
    }

    static int savedSteps(SharedPreferences sp) {
        String today = new SimpleDateFormat("yyyyMMdd", Locale.US).format(new Date());
        return today.equals(sp.getString("stepDay", "")) ? (int) sp.getLong("stepLast", 0) : 0;
    }
}
