package moe.mgt.deepseekeink;

import android.app.Activity;
import android.graphics.Color;
import android.os.Bundle;
import android.view.KeyEvent;
import android.view.View;
import android.view.Window;

import java.lang.ref.WeakReference;
import java.lang.reflect.Method;

import io.github.libxposed.api.XposedInterface;
import io.github.libxposed.api.XposedModule;
import io.github.libxposed.api.XposedModuleInterface;

public final class HookEntry extends XposedModule {
    static final String TARGET_PACKAGE = "com.deepseek.chat";
    private static final String LOG_TAG = "DeepSeekEInk";

    private static volatile WeakReference<Activity> currentActivity = new WeakReference<>(null);
    private boolean targetProcess;

    @Override
    public void onModuleLoaded(XposedModuleInterface.ModuleLoadedParam param) {
        targetProcess = TARGET_PACKAGE.equals(param.getProcessName());
        if (targetProcess) {
            info("module loaded");
        }
    }

    @Override
    public void onPackageReady(XposedModuleInterface.PackageReadyParam param) {
        if (!targetProcess || !TARGET_PACKAGE.equals(param.getPackageName())) {
            return;
        }

        ClassLoader classLoader = param.getClassLoader();
        MonochromeRenderer.install(this, classLoader);
        StreamPager.install(this, classLoader);
        ThinkingCollapse.install(this, classLoader);
        hookActivityLifecycle(classLoader);
        hookVolumeKeys();
    }

    static Activity activity() {
        return currentActivity.get();
    }

    void info(String message) {
        log(android.util.Log.INFO, LOG_TAG, message);
    }

    void error(String message, Throwable throwable) {
        log(android.util.Log.ERROR, LOG_TAG, message, throwable);
    }

    void hookAllMethods(Class<?> type, String methodName, XposedInterface.Hooker hooker) {
        for (Method method : type.getDeclaredMethods()) {
            if (methodName.equals(method.getName())) {
                hook(method)
                        .setId("dseink:" + method.toGenericString())
                        .setExceptionMode(XposedInterface.ExceptionMode.PROTECTIVE)
                        .intercept(hooker);
            }
        }
    }

    private void hookActivityLifecycle(ClassLoader classLoader) {
        try {
            Class<?> mainActivity = Class.forName(
                    "com.deepseek.chat.MainActivity", false, classLoader);
            Method onCreate = mainActivity.getDeclaredMethod("onCreate", Bundle.class);
            hook(onCreate).setId("dseink:main:onCreate").intercept(chain -> {
                Object result = chain.proceed();
                Activity activity = (Activity) chain.getThisObject();
                currentActivity = new WeakReference<>(activity);
                applyLightWindow(activity);
                info("MainActivity ready");
                return result;
            });

            Method onResume = mainActivity.getDeclaredMethod("onResume");
            hook(onResume).setId("dseink:main:onResume").intercept(chain -> {
                Object result = chain.proceed();
                Activity activity = (Activity) chain.getThisObject();
                currentActivity = new WeakReference<>(activity);
                applyLightWindow(activity);
                return result;
            });
        } catch (Throwable throwable) {
            error("failed to hook MainActivity", throwable);
        }
    }

    private void hookVolumeKeys() {
        hookAllMethods(Activity.class, "dispatchKeyEvent", chain -> {
            KeyEvent event = (KeyEvent) chain.getArg(0);
            int keyCode = event.getKeyCode();
            if (keyCode != KeyEvent.KEYCODE_VOLUME_DOWN
                    && keyCode != KeyEvent.KEYCODE_VOLUME_UP) {
                return chain.proceed();
            }

            Activity activity = (Activity) chain.getThisObject();
            if (!TARGET_PACKAGE.equals(activity.getPackageName())) {
                return chain.proceed();
            }

            if (event.getAction() == KeyEvent.ACTION_DOWN && event.getRepeatCount() == 0) {
                PageScroller.scrollPage(
                        this, activity, keyCode == KeyEvent.KEYCODE_VOLUME_DOWN);
            }
            return Boolean.TRUE;
        });
    }

    private static void applyLightWindow(Activity activity) {
        Window window = activity.getWindow();
        window.setStatusBarColor(Color.WHITE);
        window.setNavigationBarColor(Color.WHITE);
        View decor = window.getDecorView();
        decor.setBackgroundColor(Color.WHITE);
        decor.setSystemUiVisibility(
                decor.getSystemUiVisibility()
                        | View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR
                        | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
    }
}
