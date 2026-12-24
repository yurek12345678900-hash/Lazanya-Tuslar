package com.lazanya.tuslar;

import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.drawable.GradientDrawable;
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
            "E","Q","T","F","F5","ESC","1","2","3","4","5","6","7","8","9",
            "SOL TIK","SAĞ TIK","FARE","R","G","C","V","Z","X","TAB"};
    private static final int[] CODES = {51,29,47,32,62,59,113,
            33,45,48,34,135,111,8,9,10,11,12,13,14,15,16,
            -1,-2,-3,46,35,31,50,54,52,61};
    private static final int NORMAL = 0x77000000, ACTIVE = 0xDD2E7D32, PANEL = 0xF01E1E1E;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private Object input;
    private Method inject;
    private WindowManager wm;
    private boolean shown, editing;
    private final List<Key> keys = new ArrayList<>();
    private Key selected;
    private View gear, bar, picker, cursor;
    private WindowManager.LayoutParams cp;
    private float cx = 700, cy = 350;
    private int buttons;
    private long mouseDown;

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

        cursor = text("+");
        cp = params((int) cx - 25, (int) cy - 25, 50, 50);
        cp.flags |= WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE;
        cp.alpha = 0.7f;
        wm.addView(cursor, cp);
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
            int code = CODES[k.i];
            boolean down = a == MotionEvent.ACTION_DOWN;
            boolean up = a == MotionEvent.ACTION_UP || a == MotionEvent.ACTION_CANCEL;
            if (editing) {
                if (down) {
                    select(k);
                    d[0] = e.getRawX() - k.p.x;
                    d[1] = e.getRawY() - k.p.y;
                } else if (a == MotionEvent.ACTION_MOVE) {
                    k.p.x = (int) (e.getRawX() - d[0]);
                    k.p.y = (int) (e.getRawY() - d[1]);
                    wm.updateViewLayout(k.view, k.p);
                }
                return true;
