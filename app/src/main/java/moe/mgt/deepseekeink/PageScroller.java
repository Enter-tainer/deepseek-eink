package moe.mgt.deepseekeink;

import android.app.Activity;
import android.os.SystemClock;
import android.view.InputDevice;
import android.view.MotionEvent;
import android.view.View;

final class PageScroller {
    private static final int MOVE_STEPS = 8;
    private static final long GESTURE_DURATION_MS = 360L;

    private PageScroller() {
    }

    static void scrollPage(HookEntry module, Activity activity, boolean forward) {
        View decor = activity.getWindow().getDecorView();
        if (decor.getWidth() <= 0 || decor.getHeight() <= 0) {
            return;
        }

        float x = decor.getWidth() * 0.5f;
        float upperY = decor.getHeight() * 0.12f;
        float lowerY = decor.getHeight() * 0.82f;
        float startY = forward ? lowerY : upperY;
        float endY = forward ? upperY : lowerY;
        long downTime = SystemClock.uptimeMillis();

        dispatch(decor, downTime, downTime, MotionEvent.ACTION_DOWN, x, startY);
        for (int step = 1; step <= MOVE_STEPS; step++) {
            float progress = step / (float) MOVE_STEPS;
            float y = startY + ((endY - startY) * progress);
            long eventTime = downTime + Math.round(GESTURE_DURATION_MS * progress);
            dispatch(decor, downTime, eventTime, MotionEvent.ACTION_MOVE, x, y);
        }
        dispatch(
                decor,
                downTime,
                downTime + GESTURE_DURATION_MS,
                MotionEvent.ACTION_UP,
                x,
                endY);
        module.info(forward ? "page down" : "page up");
    }

    private static void dispatch(
            View view,
            long downTime,
            long eventTime,
            int action,
            float x,
            float y) {
        MotionEvent event = MotionEvent.obtain(downTime, eventTime, action, x, y, 0);
        event.setSource(InputDevice.SOURCE_TOUCHSCREEN);
        try {
            view.dispatchTouchEvent(event);
        } finally {
            event.recycle();
        }
    }
}
