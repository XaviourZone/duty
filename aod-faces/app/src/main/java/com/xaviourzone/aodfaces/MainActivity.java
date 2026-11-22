package com.xaviourzone.aodfaces;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.format.DateFormat;
import android.view.GestureDetector;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;
import android.widget.Toast;

import java.util.TimeZone;

/**
 * The whole app is this one always-on screen.
 * Swipe left/right = change face, swipe up/down = brightness, tap = brighten 5 s,
 * long-press = menu (exit, options). Opening it closes background apps and keeps the screen on.
 */
public class MainActivity extends Activity implements SensorEventListener {

    static final String[][] ZONES = {
            {"UTC", "UTC"}, {"London", "Europe/London"}, {"Dubai", "Asia/Dubai"}, {"Singapore", "Asia/Singapore"},
            {"Tokyo", "Asia/Tokyo"}, {"Sydney", "Australia/Sydney"}, {"New York", "America/New_York"},
            {"San Francisco", "America/Los_Angeles"}, {"India", "Asia/Kolkata"}};

    private FaceView view;
    private WatchFace[] faces;
    private int index;
    private SharedPreferences sp;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private GestureDetector gestures;
    private SensorManager sensors;
    private Sensor stepSensor;
    private boolean receiving, wifiTurnedOff, btTurnedOff, pinned, restored;
    private int shiftStep;
    private float brightness;
    private boolean boosted;
    // swipe direction lock
    private int scrollMode; // 0 none, 1 horizontal, 2 vertical
    private float scrollDx;

    private final Runnable hideBrightness = () -> { view.showBrightness = false; view.invalidate(); };
    private final Runnable hidePager = () -> { view.showPager = false; view.invalidate(); };
    private final Runnable unboost = () -> { boosted = false; applyBrightness(brightness); };

    private final BroadcastReceiver receiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context c, Intent i) {
            if (Intent.ACTION_BATTERY_CHANGED.equals(i.getAction())) {
                Power.readBattery(i, view.data);
            } else {
                // once a minute: nudge pixels against burn-in, refresh alarm
                int[][] pat = {{0, 0}, {1, 0}, {1, 1}, {0, 1}, {-1, 1}, {-1, 0}, {-1, -1}, {0, -1}, {1, -1}};
                int[] s = pat[shiftStep++ % pat.length];
                float px = 2 * getResources().getDisplayMetrics().density;
                view.shiftX = s[0] * px;
                view.shiftY = s[1] * px;
                view.data.alarm = Power.nextAlarm(MainActivity.this, view.data.h24);
            }
            view.invalidate();
        }
    };

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        sp = getSharedPreferences("aod", MODE_PRIVATE);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        //noinspection deprecation
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED);

        faces = Faces.all();
        index = Math.max(0, Math.min(faces.length - 1, sp.getInt("face", 0)));
        brightness = sp.getFloat("brightness", 0.2f);

        view = new FaceView(this);
        view.face = faces[index];
        view.pages = faces.length;
        view.brightness = brightness;
        loadData();
        setContentView(view);
        applyBrightness(brightness);

        gestures = new GestureDetector(this, new GestureDetector.SimpleOnGestureListener() {
            @Override public boolean onDown(MotionEvent e) { scrollMode = 0; scrollDx = 0; return true; }

            @Override public boolean onSingleTapConfirmed(MotionEvent e) { boost(); return true; }

            @Override public void onLongPress(MotionEvent e) { menu(); }

            @Override
            public boolean onScroll(MotionEvent a, MotionEvent e, float dx, float dy) {
                if (scrollMode == 0) scrollMode = Math.abs(dx) > Math.abs(dy) ? 1 : 2;
                if (scrollMode == 2) {
                    // swipe up = brighter, down = darker
                    float h = view.getHeight() > 0 ? view.getHeight() : 720;
                    setBrightness(brightness + dy / h * 1.2f);
                } else {
                    scrollDx += dx;
                }
                return true;
            }

            @Override
            public boolean onFling(MotionEvent a, MotionEvent e, float vx, float vy) {
                if (scrollMode == 1 && Math.abs(vx) > 300) { switchFace(vx < 0 ? 1 : -1); scrollMode = 3; }
                return true;
            }
        });

        sensors = (SensorManager) getSystemService(Context.SENSOR_SERVICE);
        if (sensors != null) stepSensor = sensors.getDefaultSensor(Sensor.TYPE_STEP_COUNTER);

        startPowerSaving();
    }

    private void loadData() {
        WatchFace.Data d = view.data;
        d.h24 = DateFormat.is24HourFormat(this);
        d.stepGoal = 8000;
        d.steps = Power.savedSteps(sp);
        d.alarm = Power.nextAlarm(this, d.h24);
        int z = Math.max(0, Math.min(ZONES.length - 1, sp.getInt("zone", 0)));
        d.zoneName = ZONES[z][0];
        d.zone = TimeZone.getTimeZone(ZONES[z][1]);
        Power.readBattery(this, d);
    }

    @Override
    protected void onResume() {
        super.onResume();
        immersive();
        loadData();
        IntentFilter f = new IntentFilter();
        f.addAction(Intent.ACTION_TIME_TICK);
        f.addAction(Intent.ACTION_TIME_CHANGED);
        f.addAction(Intent.ACTION_TIMEZONE_CHANGED);
        f.addAction(Intent.ACTION_BATTERY_CHANGED);
        registerReceiver(receiver, f);
        receiving = true;
        if (stepSensor != null) {
            if (Build.VERSION.SDK_INT >= 19) sensors.registerListener(this, stepSensor, SensorManager.SENSOR_DELAY_NORMAL, 60_000_000);
            else sensors.registerListener(this, stepSensor, SensorManager.SENSOR_DELAY_NORMAL);
        }
        view.invalidate();
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (receiving) { unregisterReceiver(receiver); receiving = false; }
        if (sensors != null) sensors.unregisterListener(this);
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus) immersive();
    }

    @Override
    public boolean dispatchTouchEvent(MotionEvent ev) {
        gestures.onTouchEvent(ev);
        int a = ev.getActionMasked();
        if ((a == MotionEvent.ACTION_UP || a == MotionEvent.ACTION_CANCEL) && scrollMode == 1) {
            // slow horizontal drag (no fling) still changes face if it went far enough
            if (Math.abs(scrollDx) > view.getWidth() * 0.25f) switchFace(scrollDx > 0 ? 1 : -1);
            scrollMode = 0;
        }
        return true;
    }

    @Override
    public void onBackPressed() {
        Toast.makeText(this, "Long-press the face for the menu", Toast.LENGTH_SHORT).show();
    }

    @Override
    protected void onDestroy() {
        handler.removeCallbacksAndMessages(null);
        restore();
        super.onDestroy();
    }

    private void immersive() {
        getWindow().getDecorView().setSystemUiVisibility(
                View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY | View.SYSTEM_UI_FLAG_FULLSCREEN
                        | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION | View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                        | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION);
    }

    // ------------------------------------------------------------------ faces & brightness

    private void switchFace(int dir) {
        index = ((index + dir) % faces.length + faces.length) % faces.length;
        sp.edit().putInt("face", index).apply();
        view.face = faces[index];
        view.page = index;
        view.pageName = faces[index].name();
        view.showPager = true;
        handler.removeCallbacks(hidePager);
        handler.postDelayed(hidePager, 1500);
        view.invalidate();
    }

    private void setBrightness(float v) {
        brightness = Math.max(0.01f, Math.min(1f, v));
        sp.edit().putFloat("brightness", brightness).apply();
        boosted = false;
        handler.removeCallbacks(unboost);
        applyBrightness(brightness);
        view.brightness = brightness;
        view.showBrightness = true;
        handler.removeCallbacks(hideBrightness);
        handler.postDelayed(hideBrightness, 1200);
        view.invalidate();
    }

    private void applyBrightness(float v) {
        WindowManager.LayoutParams lp = getWindow().getAttributes();
        lp.screenBrightness = v;
        getWindow().setAttributes(lp);
    }

    /** Tap: brighten for 5 seconds so you can read it in sunlight. */
    private void boost() {
        if (brightness >= 0.6f) return;
        boosted = true;
        applyBrightness(0.6f);
        handler.removeCallbacks(unboost);
        handler.postDelayed(unboost, 5000);
    }

    // ------------------------------------------------------------------ power saving

    private void startPowerSaving() {
        final Context app = getApplicationContext();
        final boolean kill = sp.getBoolean("kill", true);
        final boolean wifi = sp.getBoolean("wifiOff", false);
        final boolean bt = sp.getBoolean("btOff", false);
        if (sp.getBoolean("pin", false) && Build.VERSION.SDK_INT >= 21) {
            try { startLockTask(); pinned = true; } catch (Exception ignored) { }
        }
        new Thread(() -> {
            int n = kill ? Power.closeBackgroundApps(app) : -1;
            if (wifi) wifiTurnedOff = Power.setWifi(app, false);
            if (bt) btTurnedOff = Power.setBluetooth(false);
            final StringBuilder msg = new StringBuilder("Power saver on");
            if (n >= 0) msg.append(" • apps closed");
            if (wifiTurnedOff) msg.append(" • Wi-Fi off");
            if (btTurnedOff) msg.append(" • BT off");
            handler.post(() -> {
                view.pageName = msg.toString();
                view.page = index;
                view.showPager = true;
                view.invalidate();
                handler.removeCallbacks(hidePager);
                handler.postDelayed(hidePager, 2500);
            });
        }).start();
    }

    private void restore() {
        if (restored) return;
        restored = true;
        Context app = getApplicationContext();
        if (wifiTurnedOff) Power.setWifi(app, true);
        if (btTurnedOff) Power.setBluetooth(true);
        if (pinned && Build.VERSION.SDK_INT >= 21) {
            try { stopLockTask(); } catch (Exception ignored) { }
        }
    }

    // ------------------------------------------------------------------ menu

    private void menu() {
        applyBrightness(Math.max(brightness, 0.5f));
        final String[] items = {
                "Exit",
                check("kill", true) + "Close background apps on start",
                check("wifiOff", false) + "Turn Wi-Fi off while running",
                check("btOff", false) + "Turn Bluetooth off while running",
                check("pin", false) + "Lock to this app (screen pinning)",
                "Second time zone: " + ZONES[Math.max(0, Math.min(ZONES.length - 1, sp.getInt("zone", 0)))][0]};
        new AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
                .setTitle(faces[index].name())
                .setItems(items, (d, which) -> {
                    switch (which) {
                        case 0: restore(); finish(); return;
                        case 1: toggle("kill", true); break;
                        case 2: toggle("wifiOff", false); break;
                        case 3: toggle("btOff", false); break;
                        case 4: toggle("pin", false); break;
                        default:
                            sp.edit().putInt("zone", (sp.getInt("zone", 0) + 1) % ZONES.length).apply();
                            loadData();
                            view.invalidate();
                            break;
                    }
                    applyBrightness(brightness);
                    if (which >= 1 && which <= 4) Toast.makeText(this, "Applies next time you open the app", Toast.LENGTH_SHORT).show();
                })
                .setOnCancelListener(d -> applyBrightness(brightness))
                .show();
    }

    private String check(String key, boolean def) {
        return sp.getBoolean(key, def) ? "☑ " : "☐ ";
    }

    private void toggle(String key, boolean def) {
        sp.edit().putBoolean(key, !sp.getBoolean(key, def)).apply();
    }

    // ------------------------------------------------------------------ steps

    @Override
    public void onSensorChanged(SensorEvent e) {
        if (e.sensor.getType() == Sensor.TYPE_STEP_COUNTER && e.values.length > 0) {
            view.data.steps = Power.todaySteps(sp, (long) e.values[0]);
            view.invalidate();
        }
    }

    @Override
    public void onAccuracyChanged(Sensor s, int accuracy) {}
}
