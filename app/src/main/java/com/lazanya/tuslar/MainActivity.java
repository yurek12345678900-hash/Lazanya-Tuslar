package com.lazanya.tuslar;

import android.app.Activity;
import android.content.Intent;
import android.content.pm.ActivityInfo;
import android.content.pm.PackageManager;
import android.graphics.PixelFormat;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.*;
import android.provider.Settings;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.lang.Process;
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
    private OutputStream mouse;
    private float restX, restY;
    private WindowManager wm;
    private boolean shown, editing, fromMenu;
    private final List<Key> keys = new ArrayList<>();
    private Key selected;
    private View gear, bar, picker;
    private TextView status;

    private class Key {
        int i, size;
        TextView view;
        WindowManager.LayoutParams p;
    }

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        showMenu();
    }

    private void showMenu() {
        LinearLayout page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setGravity(Gravity.CENTER);
        page.setPadding(60, 60, 60, 60);
        page.setBackgroundColor(0xFF121212);

        ImageView logo = new ImageView(this);
        logo.setImageResource(R.drawable.logo);
        page.addView(logo, new LinearLayout.LayoutParams(260, 260));
        label(page, "Lazanya Tuşlar", 28, 0xFFFFFFFF);
        label(page, "Bedrock için ekran kontrolleri", 15, 0xFF9E9E9E);
        menuButton(page, "▶  Başlat", 0xFF2E7D32, () -> start());
        menuButton(page, "✎  Kontrolleri Düzenle", 0xFF1565C0, () -> editFromMenu());
        status = label(page, "Önce Shizuku'yu başlat", 14, 0xFFFFB74D);
        setContentView(page);
    }

    private TextView label(LinearLayout page, String s, int sp, int color) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(sp);
        t.setTextColor(color);
        t.setGravity(Gravity.CENTER);
        t.setPadding(0, 16, 0, 16);
        page.addView(t);
        return t;
    }

    private void menuButton(LinearLayout page, String s, int color, Runnable r) {
        TextView t = text(s);
        t.setTextSize(18);
        t.setPadding(0, 40, 0, 40);
        style(t, color);
        t.setOnClickListener(v -> r.run());
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.setMargins(0, 24, 0, 0);
        page.addView(t, lp);
    }

    private boolean overlayAllowed() {
        if (Settings.canDrawOverlays(this)) return true;
        startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                Uri.parse("package:" + getPackageName())));
        return false;
    }

    private void editFromMenu() {
        if (!overlayAllowed()) return;
        if (shown) close();
        fromMenu = true;
        setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE);
        TextView back = text("Tuşları sürükle, sonra ✓ Kaydet'e bas");
        back.setBackgroundColor(0xFF121212);
        setContentView(back);
        handler.postDelayed(() -> {
            showOverlay();
            toggleEdit();
        }, 700);
    }

    private void start() {
        try {
            if (!overlayAllowed()) return;
            if (!Shizuku.pingBinder()) {
                status.setText("Shizuku çalışmıyor");
            } else if (Shizuku.checkSelfPermission() != PackageManager.PERMISSION_GRANTED) {
                status.setText("İzin ver, sonra tekrar Başlat'a bas");
                Shizuku.requestPermission(1);
            } else {
                HiddenApiBypass.addHiddenApiExemptions("");
                IBinder binder = new ShizukuBinderWrapper(
                        SystemServiceHelper.getSystemService("input"));
                input = Class.forName("android.hardware.input.IInputManager$Stub")
                        .getMethod("asInterface", IBinder.class).invoke(null, binder);
                inject = input.getClass()
                        .getMethod("injectInputEvent", InputEvent.class, int.class);
                if (mouse == null) createMouse();
                status.setText("Hazır, oyunu açabilirsin");
                showOverlay();
            }
        } catch (Throwable e) {
            toast(e.toString());
        }
    }

    private void createMouse() throws Exception {
        Method m = Shizuku.class.getDeclaredMethod("newProcess",
                String[].class, String[].class, String.class);
        m.setAccessible(true);
        Process p = (Process) m.invoke(null, new String[]{"uinput", "-"}, null, null);
        mouse = p.getOutputStream();
        write("{\"id\":1,\"command\":\"register\",\"name\":\"Lazanya Mouse\","
                + "\"vid\":6353,\"pid\":4660,\"bus\":\"usb\",\"configuration\":["
                + "{\"type\":100,\"data\":[1,2]},"
                + "{\"type\":101,\"data\":[272,273]},"
                + "{\"type\":102,\"data\":[0,1]}]}");
    }

    private void write(String json) {
        try {
            mouse.write((json + "\n").getBytes());
            mouse.flush();
        } catch (IOException e) {
            mouse = null;
            toast("Fare koptu, Başlat'a tekrar bas");
        }
    }

    private void event(String events) {
        if (mouse != null)
            write("{\"id\":1,\"command\":\"inject\",\"events\":[" + events + ",0,0,0]}");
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
        gear.setOnClickListener(v -> {
            if (fromMenu) close();
            else toggleEdit();
        });
        wm.addView(gear, params(20, 20, 80, 80));
    }

    private void add(int i, int x, int y, int size) {
        Key k = new Key();
        k.i = i;
        k.size = size;
        k.view = text(NAMES[i]);
        k.p = params(x, y, size, size);
        float[] d = new float[4];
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
                if (down) {
                    d[2] = e.getRawX();
                    d[3] = e.getRawY();
                }
                if (a == MotionEvent.ACTION_MOVE) {
                    restX += (e.getRawX() - d[0]) * 1.5f;
                    restY += (e.getRawY() - d[1]) * 1.5f;
                    int x2 = (int) restX, y2 = (int) restY;
                    restX -= x2;
                    restY -= y2;
                    event("2,0," + x2 + ",2,1," + y2);
                }
                d[0] = e.getRawX();
                d[1] = e.getRawY();
                if (a == MotionEvent.ACTION_UP
                        && e.getEventTime() - e.getDownTime() < 250
                        && Math.hypot(e.getRawX() - d[2], e.getRawY() - d[3]) < 20) {
                    handler.postDelayed(() -> event("1,272,1"), 60);
                    handler.postDelayed(() -> event("1,272,0"), 160);
                }
            } else if (code < 0) {
                String button = code == -1 ? "272" : "273";
                if (down) event("1," + button + ",1");
                if (up) handler.postDelayed(() -> event("1," + button + ",0"), 80);
            } else {
                if (down) send(KeyEvent.ACTION_DOWN, code);
                if (up) send(KeyEvent.ACTION_UP, code);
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
            tool(row, "✓ Kaydet", 0xFF1565C0, () -> {
                if (fromMenu) close();
                else toggleEdit();
            });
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
        if (!shown) return;
        if (editing) toggleEdit();
        else save();
        for (Key k : keys) wm.removeView(k.view);
        keys.clear();
        wm.removeView(gear);
        shown = false;
        if (fromMenu) {
            fromMenu = false;
            setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_PORTRAIT);
            showMenu();
        }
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
