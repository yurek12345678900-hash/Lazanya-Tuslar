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
            }
            if (down) style(k.view, ACTIVE);
            if (up) style(k.view, NORMAL);
            if (code == -3) {
                if (a == MotionEvent.ACTION_MOVE)
                    move((e.getRawX() - d[0]) * 1.5f, (e.getRawY() - d[1]) * 1.5f);
                d[0] = e.getRawX();
                d[1] = e.getRawY();
            } else if (code < 0) {
                if (a == MotionEvent.ACTION_UP) handler.postDelayed(() -> click(
                        code == -1 ? MotionEvent.BUTTON_PRIMARY
                                : MotionEvent.BUTTON_SECONDARY), 60);
            } else {
                if (down) send(KeyEvent.ACTION_DOWN, code);
                if (up) send(KeyEvent.ACTION_UP, code);
            }
            return true;
        });
        keys.add(k);
        wm.addView(k.view, k.p);
    }

    private void move(float dx, float dy) {
        Rect r = wm.getCurrentWindowMetrics().getBounds();
        cx = Math.max(0, Math.min(r.width() - 1, cx + dx));
        cy = Math.max(0, Math.min(r.height() - 1, cy + dy));
        cp.x = (int) cx - 25;
        cp.y = (int) cy - 25;
        wm.updateViewLayout(cursor, cp);
        mouse(MotionEvent.ACTION_HOVER_MOVE, dx, dy, 0);
    }

    private void click(int button) {
        mouseDown = SystemClock.uptimeMillis();
        buttons = button;
        mouse(MotionEvent.ACTION_DOWN, 0, 0, 0);
        mouse(MotionEvent.ACTION_BUTTON_PRESS, 0, 0, button);
        handler.postDelayed(() -> {
            buttons = 0;
            mouse(MotionEvent.ACTION_BUTTON_RELEASE, 0, 0, button);
            mouse(MotionEvent.ACTION_UP, 0, 0, 0);
        }, 120);
    }

    private void mouse(int action, float dx, float dy, int button) {
        MotionEvent.PointerProperties pp = new MotionEvent.PointerProperties();
        pp.toolType = MotionEvent.TOOL_TYPE_MOUSE;
        MotionEvent.PointerCoords c = new MotionEvent.PointerCoords();
        c.x = cx;
        c.y = cy;
        c.pressure = buttons == 0 ? 0 : 1;
        c.setAxisValue(MotionEvent.AXIS_RELATIVE_X, dx);
        c.setAxisValue(MotionEvent.AXIS_RELATIVE_Y, dy);
        long now = SystemClock.uptimeMillis();
        long begin = action == MotionEvent.ACTION_HOVER_MOVE ? now : mouseDown;
        MotionEvent e = MotionEvent.obtain(begin, now, action, 1,
                new MotionEvent.PointerProperties[]{pp},
                new MotionEvent.PointerCoords[]{c},
                0, buttons, 1, 1, 0, 0, InputDevice.SOURCE_MOUSE, 0);
        try {
            if (button != 0) MotionEvent.class
                    .getMethod("setActionButton", int.class).invoke(e, button);
            if (!(Boolean) inject.invoke(input, e, 0)) toast("Tik reddedildi: " + action);
        } catch (Throwable ex) {
            toast(String.valueOf(ex.getCause()));
        }
        e.recycle();
    }

    private void toggleEdit() {
        editing = !editing;
        if (editing) {
            LinearLayout row = new LinearLayout(this);
            row.setPadding(8, 8, 8, 8);
            style(row, PANEL);
            tool(row, "＋ Ekle", 0xFF2E7D32, () -> showPicker());
            tool(row, "Sil", 0xFFC62828, () -> {
                if (selected == null) return;
                wm.removeView(selected.view);
                keys.remove(selected);
                selected = null;
            });
            tool(row, "Büyüt", 0xFF424242, () -> resize(15));
            tool(row, "Küçült", 0xFF424242, () -> resize(-15));
            tool(row, "✓ Kaydet", 0xFF1565C0, () -> toggleEdit());
            tool(row, "✕ Kapat", 0xFF424242, () -> close());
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
        if (picker != null) {
            closePicker();
            return;
        }
        GridLayout g = new GridLayout(this);
        g.setColumnCount(8);
        g.setPadding(8, 8, 8, 8);
        style(g, PANEL);
        for (int n = 0; n < NAMES.length; n++) {
            int i = n;
            tool(g, NAMES[n], 0xFF424242, () -> {
                add(i, 700, 300, CODES[i] == -3 ? 300 : 110);
                closePicker();
            });
        }
        picker = g;
        wm.addView(picker, params(130, 140, -2, -2));
    }

    private void closePicker() {
        if (picker != null) wm.removeView(picker);
        picker = null;
    }

    private void select(Key k) {
        if (selected != null) style(selected.view, NORMAL);
        selected = k;
        if (k != null) style(k.view, ACTIVE);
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
        wm.removeView(cursor);
        selected = null;
        editing = false;
        shown = false;
    }

    private void send(int action, int code) {
        long now = SystemClock.uptimeMillis();
        KeyEvent e = new KeyEvent(now, now, action, code, 0, 0,
                KeyCharacterMap.VIRTUAL_KEYBOARD, 0, 0, InputDevice.SOURCE_KEYBOARD);
        try {
            inject.invoke(input, e, 0);
        } catch (Throwable ex) {
            toast(String.valueOf(ex.getCause()));
        }
    }

    private void tool(ViewGroup parent, String s, int color, Runnable r) {
        TextView t = text(s);
        t.setPadding(26, 20, 26, 20);
        style(t, color);
        t.setOnClickListener(v -> r.run());
        ViewGroup.MarginLayoutParams lp = parent instanceof GridLayout
                ? new GridLayout.LayoutParams() : new LinearLayout.LayoutParams(-2, -2);
        lp.setMargins(6, 6, 6, 6);
        parent.addView(t, lp);
    }

    private void style(View v, int color) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(18);
        g.setStroke(2, 0x55FFFFFF);
        v.setBackground(g);
    }

    private TextView text(String s) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextColor(0xFFFFFFFF);
        t.setGravity(Gravity.CENTER);
        style(t, NORMAL);
        return t;
    }

    private WindowManager.LayoutParams params(int x, int y, int w, int h) {
        WindowManager.LayoutParams p = new WindowManager.LayoutParams(w, h,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                        | WindowManager.LayoutParams.FLAG_SPLIT_TOUCH
                        | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT);
        p.gravity = Gravity.TOP | Gravity.LEFT;
        p.layoutInDisplayCutoutMode =
                WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS;
        if (w == -2) p.width = wm.getCurrentWindowMetrics().getBounds().width() - x - 10;
        p.x = x;
        p.y = y;
        return p;
    }

    private void toast(String s) {
        Toast.makeText(this, s, Toast.LENGTH_LONG).show();
    }
}
