
package com.lazanya.tuslar;

import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.PixelFormat;
import android.net.Uri;
import android.os.*;
import android.provider.Settings;
import android.view.*;
import android.widget.*;
import java.lang.reflect.Method;
import java.util.*;
import org.lsposed.hiddenapibypass.HiddenApiBypass;
import rikka.shizuku.*;

public class MainActivity extends Activity {
    private static final String[] NAMES = {"W","A","S","D","SPACE","SHIFT","CTRL",
            "E","Q","T","F","F5","ESC","1","2","3","4","5","6","7","8","9"};
    private static final int[] CODES = {51,29,47,32,62,59,113,
            33,45,48,34,135,111,8,9,10,11,12,13,14,15,16};

    private Object input;
    private Method inject;
    private WindowManager wm;
    private boolean shown, editing;
    private final List<Key> keys = new ArrayList<>();
    private Key selected;
    private View gear, bar, picker;

    private class Key {
        int i, size;
        TextView view;
        WindowManager.LayoutParams p;
    }

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        Button start = new Button(this);
        start.setText("Başlat");
        start.setOnClickListener(v -> start());
        setContentView(start);
    }

    private void start() {
        try {
            if (!Settings.canDrawOverlays(this)) {
                startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                        Uri.parse("package:" + getPackageName())));
            } else if (!Shizuku.pingBinder()) {
                setTitle("Shizuku calismiyor");
            } else if (Shizuku.checkSelfPermission() != PackageManager.PERMISSION_GRANTED) {
                Shizuku.requestPermission(1);
            } else {
                HiddenApiBypass.addHiddenApiExemptions("");
                IBinder binder = new ShizukuBinderWrapper(
                        SystemServiceHelper.getSystemService("input"));
                input = Class.forName("android.hardware.input.IInputManager$Stub")
                        .getMethod("asInterface", IBinder.class).invoke(null, binder);
                inject = input.getClass()
                        .getMethod("injectInputEvent", InputEvent.class, int.class);
                setTitle("Hazir");
                showOverlay();
            }
        } catch (Throwable e) {
            toast(e.toString());
        }
    }

    private void showOverlay() {
        if (shown) return;
        shown = true;
        wm = (WindowManager) getApplicationContext().getSystemService(WINDOW_SERVICE);
        String saved = getPreferences(0).getString("keys",
                "0,170,300,110;1,50,420,110;2,170,420,110;3,290,420,110;4,1350,450,130;");
        for (String s : saved.split(";")) {
            if (s.isEmpty()) continue;
            String[] a = s.split(",");
            add(Integer.parseInt(a[0]), Integer.parseInt(a[1]),
                    Integer.parseInt(a[2]), Integer.parseInt(a[3]));
        }
        gear = text("⚙");
        gear.setOnClickListener(v -> toggleEdit());
        wm.addView(gear, params(20, 20, 80, 80));
    }

    private void add(int i, int x, int y, int size) {
        Key k = new Key();
        k.i = i;
        k.size = size;
        k.view = text(NAMES[i]);
        k.p = params(x, y, size, size);
        float[] d = new float[2];
        k.view.setOnTouchListener((v, e) -> {
            int a = e.getActionMasked();
            if (editing) {
                if (a == MotionEvent.ACTION_DOWN) {
                    select(k);
                    d[0] = e.getRawX() - k.p.x;
                    d[1] = e.getRawY() - k.p.y;
                } else if (a == MotionEvent.ACTION_MOVE) {
                    k.p.x = (int) (e.getRawX() - d[0]);
                    k.p.y = (int) (e.getRawY() - d[1]);
                    wm.updateViewLayout(k.view, k.p);
                }
            } else if (a == MotionEvent.ACTION_DOWN) {
                send(KeyEvent.ACTION_DOWN, CODES[k.i]);
                d[0] = SystemClock.uptimeMillis();
            } else if (a == MotionEvent.ACTION_UP || a == MotionEvent.ACTION_CANCEL) {
                send(KeyEvent.ACTION_UP, CODES[k.i]);
            }
            return true;
        });
        keys.add(k);
        wm.addView(k.view, k.p);
    }

    private void toggleEdit() {
        editing = !editing;
        if (editing) {
            LinearLayout row = new LinearLayout(this);
            row.addView(tool("+ Ekle", () -> showPicker()));
            row.addView(tool("Sil", () -> {
                if (selected == null) return;
                wm.removeView(selected.view);
                keys.remove(selected);
                selected = null;
            }));
            row.addView(tool("Büyüt", () -> resize(15)));
            row.addView(tool("Küçült", () -> resize(-15)));
            row.addView(tool("Kaydet", () -> toggleEdit()));
            row.addView(tool("Kapat", () -> close()));
            bar = row;
            wm.addView(bar, params(130, 20, -2, -2));
        } else {
            save();
            select(null);
            closePicker();
            wm.removeView(bar);
        }
    }

    private void showPicker() {
        if (picker != null) return;
        GridLayout g = new GridLayout(this);
        g.setColumnCount(8);
        for (int n = 0; n < NAMES.length; n++) {
            int i = n;
            g.addView(tool(NAMES[n], () -> {
                add(i, 700, 300, 110);
                closePicker();
            }));
        }
        picker = g;
        wm.addView(picker, params(130, 140, -2, -2));
    }

    private void closePicker() {
        if (picker != null) wm.removeView(picker);
        picker = null;
    }

    private void select(Key k) {
        if (selected != null) selected.view.setBackgroundColor(0x88000000);
        selected = k;
        if (k != null) k.view.setBackgroundColor(0xCC2E7D32);
    }

    private void resize(int by) {
        if (selected == null) return;
        selected.size = Math.max(60, selected.size + by);
        selected.p.width = selected.size;
        selected.p.height = selected.size;
        wm.updateViewLayout(selected.view, selected.p);
    }

    private void save() {
        StringBuilder s = new StringBuilder();
        for (Key k : keys)
            s.append(k.i + "," + k.p.x + "," + k.p.y + "," + k.size + ";");
        getPreferences(0).edit().putString("keys", s.toString()).apply();
    }

    private void close() {
        save();
        closePicker();
        for (Key k : keys) wm.removeView(k.view);
        keys.clear();
        wm.removeView(bar);
        wm.removeView(gear);
        selected = null;
        editing = false;
        shown = false;
    }

    private void send(int action, int code) {
        long now = SystemClock.uptimeMillis();
