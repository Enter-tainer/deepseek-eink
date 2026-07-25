package moe.mgt.deepseekeink;

import android.app.Activity;

import java.lang.reflect.Field;
import java.lang.reflect.Method;

final class StreamPager {
    private static final long PAGE_INTERVAL_MS = 4000L;
    private static final long STREAM_RESET_MS = 10000L;
    private static final Object pagingLock = new Object();
    private static long lastPageAt;
    private static long lastStreamEventAt;
    private static float pendingDistance;

    private StreamPager() {
    }

    static void install(HookEntry module, ClassLoader classLoader) {
        try {
            Class<?> streamCoroutine = Class.forName("xy0", false, classLoader);
            Class<?> lazyListState = Class.forName("pq4", false, classLoader);
            Class<?> trackerClass = Class.forName("ar6", false, classLoader);
            Class<?> stateValueClass = Class.forName("jk5", false, classLoader);
            Class<?> unitClass = Class.forName("ui8", false, classLoader);

            Field variant = field(streamCoroutine, "e");
            Field newItemCount = field(streamCoroutine, "g");
            Field tracker = field(streamCoroutine, "h");
            Field listState = field(streamCoroutine, "i");
            Field itemExtent = field(streamCoroutine, "j");
            Field previousItemCount = field(trackerClass, "a");
            Field unitInstance = field(unitClass, "a");

            Method firstVisibleIndex = lazyListState.getDeclaredMethod("h");
            Method firstVisibleOffset = lazyListState.getDeclaredMethod("i");
            Method requestScroll = lazyListState.getDeclaredMethod("l", int.class, int.class);
            Method getValue = stateValueClass.getMethod("getValue");

            module.hookAllMethods(streamCoroutine, "y", chain -> {
                Object coroutine = chain.getThisObject();
                if (variant.getInt(coroutine) != 0) {
                    return chain.proceed();
                }

                Object state = listState.get(coroutine);
                Object countTracker = tracker.get(coroutine);
                Object extentState = itemExtent.get(coroutine);
                if (state == null
                        || countTracker == null
                        || extentState == null
                        || !"pq4".equals(state.getClass().getName())
                        || !"ar6".equals(countTracker.getClass().getName())) {
                    return chain.proceed();
                }

                int itemCount = newItemCount.getInt(coroutine);
                int oldItemCount = previousItemCount.getInt(countTracker);
                previousItemCount.setInt(countTracker, itemCount);
                if (itemCount <= oldItemCount) {
                    return unitInstance.get(null);
                }

                int firstIndex = (Integer) firstVisibleIndex.invoke(state);
                int addedItems = Math.max(1, itemCount - firstIndex - 1);
                float itemPixels = ((Number) getValue.invoke(extentState)).floatValue();
                float requested = itemPixels * addedItems;
                if (requested <= 0.0f) {
                    return unitInstance.get(null);
                }

                Activity activity = HookEntry.activity();
                if (activity == null || activity.getWindow().getDecorView().getHeight() <= 0) {
                    return unitInstance.get(null);
                }

                int halfPage = Math.max(
                        1, activity.getWindow().getDecorView().getHeight() / 2);
                long now = android.os.SystemClock.elapsedRealtime();
                boolean pageNow = false;
                synchronized (pagingLock) {
                    if (now - lastStreamEventAt > STREAM_RESET_MS) {
                        pendingDistance = 0.0f;
                    }
                    lastStreamEventAt = now;
                    pendingDistance += requested;
                    if (pendingDistance >= halfPage
                            && now - lastPageAt >= PAGE_INTERVAL_MS) {
                        pendingDistance -= halfPage;
                        lastPageAt = now;
                        pageNow = true;
                    }
                }

                if (pageNow) {
                    int offset = (Integer) firstVisibleOffset.invoke(state);
                    requestScroll.invoke(state, firstIndex, offset + halfPage);
                    module.info("stream page " + halfPage + "px");
                }
                return unitInstance.get(null);
            });
            module.info("direct stream pager installed for DeepSeek 2.2.2");
        } catch (Throwable throwable) {
            module.error("failed to install stream pager", throwable);
        }
    }

    private static Field field(Class<?> type, String name) throws NoSuchFieldException {
        Field field = type.getDeclaredField(name);
        field.setAccessible(true);
        return field;
    }
}
