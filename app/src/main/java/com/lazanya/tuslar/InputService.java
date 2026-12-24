package com.lazanya.tuslar;

import android.os.SystemClock;
import android.view.InputDevice;
import android.view.InputEvent;
import android.view.MotionEvent;

public class InputService extends IInput.Stub {
    private long downTime;

    @Override
    public void touch(int action, float x, float y) {
        long now = SystemClock.uptimeMillis();
        if (action == MotionEvent.ACTION_DOWN) downTime = now;
        MotionEvent e = MotionEvent.obtain(downTime, now, action, x, y, 0);
        e.setSource(InputDevice.SOURCE_TOUCHSCREEN);
        try {
            Class<?> c = Class.forName("android.hardware.input.InputManagerGlobal");
            Object im = c.getMethod("getInstance").invoke(null);
            c.getMethod("injectInputEvent", InputEvent.class, int.class).invoke(im, e, 0);
        } catch (Exception ex) {
            ex.printStackTrace();
        }
        e.recycle();
    }

    @Override
    public void destroy() {
        System.exit(0);
    }
}
