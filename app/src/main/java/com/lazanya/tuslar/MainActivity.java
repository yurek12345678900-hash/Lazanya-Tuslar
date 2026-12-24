package com.lazanya.tuslar;

import android.app.Activity;
import android.content.*;
import android.content.pm.PackageManager;
import android.graphics.PixelFormat;
import android.net.Uri;
import android.os.*;
import android.provider.Settings;
import android.view.*;
import android.widget.*;
import rikka.shizuku.Shizuku;

public class MainActivity extends Activity {
    private IInput input;
    private WindowManager wm;
    private boolean shown;
    private final int[] target = new int[2];

    private final ServiceConnection connection = new ServiceConnection() {
        public void onServiceConnected(ComponentName n, IBinder b) {
            input = IInput.Stub.asInterface(b);
            setTitle("Servis baglandi");
            showOverlay();
        }
        public void onServiceDisconnected(ComponentName n) { input = null; }
    };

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
                setTitle("Shizuku izni yok");
                Shizuku.requestPermission(1);
            } else {
                setTitle("Servise baglaniyor...");
                Shizuku.bindUserService(new Shizuku.UserServiceArgs(
                        new ComponentName(getPackageName(), InputService.class.getName()))
                        .daemon(false).processNameSuffix("input").version(2), connection);
                new Handler(Looper.getMainLooper()).postDelayed(() -> {
                    if (input == null) setTitle("Servis baglanmadi");
                }, 5000);
            }
        } catch (Throwable e) {
            setTitle(e.toString());
            toast(e.toString());
        }
    }

    private void showOverlay() {
        if (shown) return;
        shown = true;
        wm = (WindowManager) getApplicationContext().getSystemService(WINDOW_SERVICE);

        TextView aim = button("HEDEF");
        WindowManager.LayoutParams ap = params(600, 300);
        aim.setOnTouchListener((v, e) -> {
            ap.x = (int) e.getRawX() - v.getWidth() / 2;
            ap.y = (int) e.getRawY() - v.getHeight() / 2;
            wm.updateViewLayout(v, ap);
            return true;
        });

        TextView jump = button("KİLİTLE");
        jump.setOnTouchListener((v, e) -> {
            int a = e.getActionMasked();
            if (jump.getText().equals("KİLİTLE")) {
                if (a == MotionEvent.ACTION_UP) {
                    aim.getLocationOnScreen(target);
                    target[0] += aim.getWidth() / 2;
                    target[1] += aim.getHeight() / 2;
                    wm.removeView(aim);
                    jump.setText("ZIPLA");
                }
            } else if (a == MotionEvent.ACTION_DOWN) {
                send(MotionEvent.ACTION_DOWN);
            } else if (a == MotionEvent.ACTION_UP || a == MotionEvent.ACTION_CANCEL) {
                send(MotionEvent.ACTION_UP);
            }
            return true;
        });

        wm.addView(aim, ap);
        wm.addView(jump, params(100, 300));
    }

    private void send(int action) {
        try {
            input.touch(action, target[0], target[1]);
        } catch (Exception e) {
            toast("Bağlantı koptu");
        }
    }

    private TextView button(String text) {
        TextView t = new TextView(this);
        t.setText(text);
        t.setTextColor(0xFFFFFFFF);
        t.setBackgroundColor(0x88000000);
        t.setGravity(Gravity.CENTER);
        return t;
    }

    private WindowManager.LayoutParams params(int x, int y) {
        WindowManager.LayoutParams p = new WindowManager.LayoutParams(180, 180,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                        | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT);
        p.gravity = Gravity.TOP | Gravity.LEFT;
        p.layoutInDisplayCutoutMode =
                WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS;
        p.x = x;
        p.y = y;
        return p;
    }

    private void toast(String s) {
        Toast.makeText(this, s, Toast.LENGTH_SHORT).show();
    }
}
