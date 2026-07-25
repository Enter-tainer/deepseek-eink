package moe.mgt.deepseekeink;

import android.graphics.Canvas;
import android.graphics.BlurMaskFilter;
import android.graphics.Color;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.RenderNode;
import android.graphics.Shader;
import android.view.View;

import java.lang.reflect.Field;
import java.lang.reflect.Method;

final class MonochromeRenderer {
    private static final float LARGE_SHAPE_DP = 24.0f;
    private static final ThreadLocal<Boolean> internalDraw =
            ThreadLocal.withInitial(() -> Boolean.FALSE);

    private MonochromeRenderer() {
    }

    static void install(HookEntry module, ClassLoader classLoader) {
        hookPaintColors(module);
        hookComposePaint(module, classLoader);
        hookComposeCanvas(module, classLoader);
        hookShadows(module, classLoader);
        hookBackgroundColors(module);
        hookBlackPrimitives(module);
        hookGeometry(module, "drawRect");
        hookGeometry(module, "drawRoundRect");
        hookGeometry(module, "drawOval");
        hookGeometry(module, "drawCircle");
        hookGeometry(module, "drawArc");
        hookGeometry(module, "drawPath");
        hookGeometry(module, "drawPaint");
        module.info("monochrome renderer installed");
    }

    private static void hookComposeCanvas(HookEntry module, ClassLoader classLoader) {
        try {
            Class<?> androidCanvas = Class.forName("hb", false, classLoader);
            Class<?> androidPaint = Class.forName("qe", false, classLoader);
            Class<?> androidPath = Class.forName("ye", false, classLoader);
            Field backingCanvas = androidCanvas.getDeclaredField("a");
            Field backingPaint = androidPaint.getDeclaredField("b");
            Field backingPath = androidPath.getDeclaredField("a");
            backingCanvas.setAccessible(true);
            backingPaint.setAccessible(true);
            backingPath.setAccessible(true);

            module.hookAllMethods(androidCanvas, "g", chain -> {
                if (internalDraw.get()) {
                    return chain.proceed();
                }
                Object[] args = chain.getArgs().toArray();
                Object paintWrapper = args.length == 0 ? null : args[args.length - 1];
                Object paintValue = paintWrapper == null ? null : backingPaint.get(paintWrapper);
                Object canvasValue = backingCanvas.get(chain.getThisObject());
                if (!(paintValue instanceof Paint)
                        || !(canvasValue instanceof Canvas)
                        || args.length < 4) {
                    return chain.proceed();
                }

                Paint paint = (Paint) paintValue;
                Canvas canvas = (Canvas) canvasValue;
                RectF bounds = new RectF(
                        (Float) args[0],
                        (Float) args[1],
                        (Float) args[2],
                        (Float) args[3]);
                float density = android.content.res.Resources.getSystem()
                        .getDisplayMetrics().density;
                if (paint.getStyle() == Paint.Style.STROKE) {
                    return drawBlackStroke(chain, paint, density);
                }
                float threshold = LARGE_SHAPE_DP * density;
                boolean large = bounds.width() * bounds.height()
                        >= threshold * threshold;
                boolean fullCanvas = bounds.width() >= canvas.getWidth() * 0.9f
                        && bounds.height() >= canvas.getHeight() * 0.9f;
                // The Compose input field at the bottom draws its background as a
                // wide fill but no stroke, so it has no visible border. Force a
                // black outline on any wide fill sitting in the bottom input band.
                boolean inputBand = bounds.top >= canvas.getHeight() * 0.70f
                        && bounds.width() >= canvas.getWidth() * 0.70f;
                // Skip the top band: the thinking-process header and other
                // title strips live there and should not get an auto-outline.
                boolean topBand = bounds.top < canvas.getHeight() * 0.25f;
                boolean outline = (!topBand && large && !fullCanvas) || inputBand;
                if (!outline) {
                    return chain.proceed();
                }

                PaintState state = new PaintState(paint);
                Method method = (Method) chain.getExecutable();
                method.setAccessible(true);
                internalDraw.set(Boolean.TRUE);
                try {
                    Object result = chain.proceed();
                    paint.setShader(null);
                    paint.setStyle(Paint.Style.STROKE);
                    paint.setColor(Color.BLACK);
                    paint.setAlpha(255);
                    paint.setStrokeWidth(Math.max(1.0f, density));
                    method.invoke(chain.getThisObject(), args);
                    return result;
                } finally {
                    state.restore();
                    internalDraw.set(Boolean.FALSE);
                }
            });

            // k = drawRect(left, top, right, bottom, paint): plain (non-rounded)
            // fills. Same input-band outline treatment as g.
            module.hookAllMethods(androidCanvas, "k", chain -> {
                if (internalDraw.get()) {
                    return chain.proceed();
                }
                Object[] args = chain.getArgs().toArray();
                Object paintWrapper = args.length == 0 ? null : args[args.length - 1];
                Object paintValue = paintWrapper == null ? null : backingPaint.get(paintWrapper);
                Object canvasValue = backingCanvas.get(chain.getThisObject());
                if (!(paintValue instanceof Paint)
                        || !(canvasValue instanceof Canvas)
                        || args.length < 4
                        || !(args[0] instanceof Float)) {
                    return chain.proceed();
                }
                Paint paint = (Paint) paintValue;
                Canvas canvas = (Canvas) canvasValue;
                RectF bounds = new RectF(
                        (Float) args[0], (Float) args[1],
                        (Float) args[2], (Float) args[3]);
                float density = android.content.res.Resources.getSystem()
                        .getDisplayMetrics().density;
                if (paint.getStyle() == Paint.Style.STROKE) {
                    return drawBlackStroke(chain, paint, density);
                }
                float threshold = LARGE_SHAPE_DP * density;
                boolean large = bounds.width() * bounds.height()
                        >= threshold * threshold;
                boolean fullCanvas = bounds.width() >= canvas.getWidth() * 0.9f
                        && bounds.height() >= canvas.getHeight() * 0.9f;
                boolean inputBand = bounds.top >= canvas.getHeight() * 0.70f
                        && bounds.width() >= canvas.getWidth() * 0.70f;
                boolean topBand = bounds.top < canvas.getHeight() * 0.25f;
                boolean outline = (!topBand && large && !fullCanvas) || inputBand;
                if (!outline) {
                    return chain.proceed();
                }
                PaintState state = new PaintState(paint);
                Method method = (Method) chain.getExecutable();
                method.setAccessible(true);
                internalDraw.set(Boolean.TRUE);
                try {
                    Object result = chain.proceed();
                    paint.setShader(null);
                    paint.setStyle(Paint.Style.STROKE);
                    paint.setColor(Color.BLACK);
                    paint.setAlpha(255);
                    paint.setStrokeWidth(Math.max(1.0f, density));
                    method.invoke(chain.getThisObject(), args);
                    return result;
                } finally {
                    state.restore();
                    internalDraw.set(Boolean.FALSE);
                }
            });

            module.hookAllMethods(androidCanvas, "e", chain -> {
                if (internalDraw.get()) {
                    return chain.proceed();
                }
                Object[] args = chain.getArgs().toArray();
                if (args.length < 2) {
                    return chain.proceed();
                }
                Object paintValue = backingPaint.get(args[args.length - 1]);
                Object pathValue = backingPath.get(args[0]);
                Object canvasValue = backingCanvas.get(chain.getThisObject());
                if (!(paintValue instanceof Paint)
                        || !(pathValue instanceof Path)
                        || !(canvasValue instanceof Canvas)) {
                    return chain.proceed();
                }

                Paint paint = (Paint) paintValue;
                Canvas canvas = (Canvas) canvasValue;
                RectF bounds = new RectF();
                ((Path) pathValue).computeBounds(bounds, true);
                float density = android.content.res.Resources.getSystem()
                        .getDisplayMetrics().density;
                if (paint.getStyle() == Paint.Style.STROKE) {
                    return drawBlackStroke(chain, paint, density);
                }
                float threshold = LARGE_SHAPE_DP * density;
                boolean large = bounds.width() * bounds.height()
                        >= threshold * threshold;
                boolean fullCanvas = bounds.width() >= canvas.getWidth() * 0.9f
                        && bounds.height() >= canvas.getHeight() * 0.9f;
                // Skip the top band so the thinking-process header (and other
                // title strips near the top) does not get an auto-outline.
                boolean topBand = bounds.top < canvas.getHeight() * 0.25f;
                if (!large || fullCanvas || topBand) {
                    return chain.proceed();
                }

                PaintState state = new PaintState(paint);
                Method method = (Method) chain.getExecutable();
                method.setAccessible(true);
                internalDraw.set(Boolean.TRUE);
                try {
                    Object result = chain.proceed();
                    paint.setShader(null);
                    paint.setStyle(Paint.Style.STROKE);
                    paint.setColor(Color.BLACK);
                    paint.setAlpha(255);
                    paint.setStrokeWidth(Math.max(1.0f, density));
                    method.invoke(chain.getThisObject(), args);
                    return result;
                } finally {
                    state.restore();
                    internalDraw.set(Boolean.FALSE);
                }
            });
            module.info("Compose containers outlined");
        } catch (Throwable throwable) {
            module.error("failed to hook Compose AndroidCanvas", throwable);
        }
    }

    private static Object drawBlackStroke(
            io.github.libxposed.api.XposedInterface.Chain chain,
            Paint paint,
            float density) throws Throwable {
        PaintState state = new PaintState(paint);
        internalDraw.set(Boolean.TRUE);
        try {
            paint.setShader(null);
            paint.setColor(Color.BLACK);
            paint.setAlpha(255);
            paint.setStrokeWidth(Math.max(1.0f, density));
            return chain.proceed();
        } finally {
            state.restore();
            internalDraw.set(Boolean.FALSE);
        }
    }

    private static void hookShadows(HookEntry module, ClassLoader classLoader) {
        safeHook(module, Paint.class, "setShadowLayer", chain -> {
            Object[] args = chain.getArgs().toArray();
            if (args.length == 4) {
                args[0] = 0.0f;
                args[1] = 0.0f;
                args[2] = 0.0f;
                args[3] = Color.TRANSPARENT;
            }
            return chain.proceed(args);
        });
        safeHook(module, Paint.class, "setMaskFilter", chain -> {
            if (chain.getArgs().size() == 1
                    && chain.getArg(0) instanceof BlurMaskFilter) {
                return chain.proceed(new Object[]{null});
            }
            return chain.proceed();
        });
        safeHook(module, View.class, "setElevation", chain ->
                chain.proceed(new Object[]{0.0f}));
        safeHook(module, View.class, "setTranslationZ", chain ->
                chain.proceed(new Object[]{0.0f}));
        safeHook(module, View.class, "setOutlineAmbientShadowColor", chain ->
                chain.proceed(new Object[]{Color.TRANSPARENT}));
        safeHook(module, View.class, "setOutlineSpotShadowColor", chain ->
                chain.proceed(new Object[]{Color.TRANSPARENT}));
        safeHook(module, RenderNode.class, "setElevation", chain ->
                chain.proceed(new Object[]{0.0f}));
        safeHook(module, RenderNode.class, "setAmbientShadowColor", chain ->
                chain.proceed(new Object[]{Color.TRANSPARENT}));
        safeHook(module, RenderNode.class, "setSpotShadowColor", chain ->
                chain.proceed(new Object[]{Color.TRANSPARENT}));
        safeHook(module, Canvas.class, "drawRenderNode", chain -> {
            if (chain.getArgs().size() == 1
                    && chain.getArg(0) instanceof RenderNode) {
                RenderNode node = (RenderNode) chain.getArg(0);
                node.setElevation(0.0f);
                node.setAmbientShadowColor(Color.TRANSPARENT);
                node.setSpotShadowColor(Color.TRANSPARENT);
            }
            return chain.proceed();
        });
        try {
            Class<?> shadowPainter = Class.forName("mn2", false, classLoader);
            module.hookAllMethods(shadowPainter, "a", chain -> null);
            module.info("Compose drop-shadow painter disabled");
        } catch (Throwable throwable) {
            module.error("failed to disable Compose drop-shadow painter", throwable);
        }
        for (String layerClassName : new String[]{"lh3", "mh3", "oh3"}) {
            try {
                Class<?> layerClass = Class.forName(layerClassName, false, classLoader);
                module.hookAllMethods(layerClass, "c", chain -> {
                    if (chain.getArgs().size() == 1
                            && chain.getArg(0) instanceof Float) {
                        return chain.proceed(new Object[]{0.0f});
                    }
                    return chain.proceed();
                });
            } catch (Throwable throwable) {
                module.error("failed to hook Compose layer " + layerClassName, throwable);
            }
        }
        module.info("shadows disabled");
    }

    private static void safeHook(
            HookEntry module,
            Class<?> type,
            String methodName,
            io.github.libxposed.api.XposedInterface.Hooker hooker) {
        try {
            module.hookAllMethods(type, methodName, hooker);
        } catch (Throwable throwable) {
            module.error("failed to hook " + type.getName() + "." + methodName, throwable);
        }
    }

    private static void hookComposePaint(HookEntry module, ClassLoader classLoader) {
        try {
            Class<?> androidPaint = Class.forName("qe", false, classLoader);
            Class<?> colorConversions = Class.forName("f34", false, classLoader);
            Field backingPaint = androidPaint.getDeclaredField("b");
            backingPaint.setAccessible(true);
            Method toArgb = colorConversions.getDeclaredMethod("Z", long.class);
            module.hookAllMethods(colorConversions, "Z", chain -> {
                Object result = chain.proceed();
                return result instanceof Integer ? quantize((Integer) result) : result;
            });
            module.hookAllMethods(androidPaint, "f", chain -> {
                Object result = chain.proceed();
                Object value = backingPaint.get(chain.getThisObject());
                if (value instanceof Paint && chain.getArg(0) instanceof Long) {
                    Paint paint = (Paint) value;
                    int argb = (Integer) toArgb.invoke(null, (Long) chain.getArg(0));
                    internalDraw.set(Boolean.TRUE);
                    try {
                        paint.setColor(
                                paint.getStyle() == Paint.Style.STROKE
                                        ? Color.BLACK
                                        : quantize(argb));
                    } finally {
                        internalDraw.set(Boolean.FALSE);
                    }
                }
                return result;
            });
            module.hookAllMethods(androidPaint, "m", chain -> {
                Object result = chain.proceed();
                Object value = backingPaint.get(chain.getThisObject());
                if (value instanceof Paint
                        && ((Paint) value).getStyle() == Paint.Style.STROKE) {
                    internalDraw.set(Boolean.TRUE);
                    try {
                        Paint paint = (Paint) value;
                        paint.setColor(Color.BLACK);
                        paint.setAlpha(255);
                        paint.setStrokeWidth(Math.max(
                                paint.getStrokeWidth(),
                                android.content.res.Resources.getSystem()
                                        .getDisplayMetrics().density));
                    } finally {
                        internalDraw.set(Boolean.FALSE);
                    }
                }
                return result;
            });
            module.info("Compose AndroidPaint hooked");
        } catch (Throwable throwable) {
            module.error("failed to hook Compose AndroidPaint", throwable);
        }
    }

    private static void hookPaintColors(HookEntry module) {
        module.hookAllMethods(Paint.class, "setColor", chain -> {
            if (internalDraw.get()
                    || chain.getArgs().size() != 1
                    || !(chain.getArg(0) instanceof Integer)) {
                return chain.proceed();
            }
            Object[] args = chain.getArgs().toArray();
            args[0] = quantize((Integer) args[0]);
            return chain.proceed(args);
        });

        module.hookAllMethods(Paint.class, "setAlpha", chain -> {
            if (internalDraw.get()
                    || chain.getArgs().size() != 1
                    || !(chain.getArg(0) instanceof Integer)) {
                return chain.proceed();
            }
            Object[] args = chain.getArgs().toArray();
            int alpha = (Integer) args[0];
            args[0] = alpha == 0 ? 0 : (alpha < 128 ? 0 : 255);
            return chain.proceed(args);
        });
    }

    private static void hookBackgroundColors(HookEntry module) {
        module.hookAllMethods(Canvas.class, "drawColor", chain -> {
            if (internalDraw.get()
                    || chain.getArgs().isEmpty()
                    || !(chain.getArg(0) instanceof Integer)) {
                return chain.proceed();
            }
            Object[] args = chain.getArgs().toArray();
            int color = (Integer) args[0];
            args[0] = Color.alpha(color) == 0 ? Color.TRANSPARENT : Color.WHITE;
            return chain.proceed(args);
        });
    }

    private static void hookBlackPrimitives(HookEntry module) {
        String[] methods = {
                "drawText",
                "drawTextRun",
                "drawTextOnPath",
                "drawGlyphs",
                "drawLine",
                "drawLines",
                "drawPoint",
                "drawPoints"
        };
        for (String method : methods) {
            module.hookAllMethods(Canvas.class, method, chain -> {
                if (internalDraw.get()) {
                    return chain.proceed();
                }
                Paint paint = findPaint(chain.getArgs().toArray());
                if (paint == null) {
                    return chain.proceed();
                }
                PaintState state = new PaintState(paint);
                internalDraw.set(Boolean.TRUE);
                try {
                    paint.setShader(null);
                    paint.setColor(Color.BLACK);
                    paint.setAlpha(255);
                } finally {
                    internalDraw.set(Boolean.FALSE);
                }
                try {
                    return chain.proceed();
                } finally {
                    state.restore();
                }
            });
        }
    }

    private static void hookGeometry(HookEntry module, String methodName) {
        module.hookAllMethods(Canvas.class, methodName, chain -> {
            if (internalDraw.get()) {
                return chain.proceed();
            }

            Object[] args = chain.getArgs().toArray();
            Paint paint = findPaint(args);
            if (paint == null) {
                return chain.proceed();
            }

            Canvas canvas = (Canvas) chain.getThisObject();
            Method method = (Method) chain.getExecutable();
            RectF bounds = boundsOf(args, method, canvas);
            if (bounds == null) {
                return chain.proceed();
            }

            PaintState paintState = new PaintState(paint);
            boolean fill = paint.getStyle() != Paint.Style.STROKE;
            float density = android.content.res.Resources.getSystem()
                    .getDisplayMetrics().density;
            float threshold = LARGE_SHAPE_DP * density;
            boolean large = bounds.width() * bounds.height() >= threshold * threshold;
            boolean fullCanvas = bounds.width() >= canvas.getWidth() * 0.9f
                    && bounds.height() >= canvas.getHeight() * 0.9f;
            boolean whiteFill = fill && large;
            boolean topBand = bounds.top < canvas.getHeight() * 0.25f;
            boolean addBorder = whiteFill && !fullCanvas && !topBand;

            internalDraw.set(Boolean.TRUE);
            try {
                paint.setShader(null);
                paint.setAlpha(255);
                paint.setColor(whiteFill ? Color.WHITE : Color.BLACK);
                if (!fill) {
                    paint.setStrokeWidth(Math.max(paint.getStrokeWidth(), density));
                }
            } finally {
                internalDraw.set(Boolean.FALSE);
            }

            try {
                Object result = chain.proceed();
                if (addBorder) {
                    internalDraw.set(Boolean.TRUE);
                    paint.setShader(null);
                    paint.setStyle(Paint.Style.STROKE);
                    paint.setStrokeWidth(Math.max(1.0f, density));
                    paint.setColor(Color.BLACK);
                    paint.setAlpha(255);
                    method.invoke(canvas, args);
                }
                return result;
            } finally {
                paintState.restore();
                internalDraw.set(Boolean.FALSE);
            }
        });
    }

    private static int quantize(int color) {
        int alpha = Color.alpha(color);
        if (alpha == 0 || alpha < 128) {
            return Color.TRANSPARENT;
        }
        double luminance = (0.2126 * Color.red(color)
                + 0.7152 * Color.green(color)
                + 0.0722 * Color.blue(color)) / 255.0;
        return luminance >= 0.86 ? Color.WHITE : Color.BLACK;
    }

    private static Paint findPaint(Object[] args) {
        for (int index = args.length - 1; index >= 0; index--) {
            if (args[index] instanceof Paint) {
                return (Paint) args[index];
            }
        }
        return null;
    }

    private static RectF boundsOf(Object[] args, Method method, Canvas canvas) {
        String name = method.getName();
        if ("drawPaint".equals(name)) {
            return new RectF(0, 0, canvas.getWidth(), canvas.getHeight());
        }
        if ("drawPath".equals(name) && args.length > 0 && args[0] instanceof Path) {
            RectF bounds = new RectF();
            ((Path) args[0]).computeBounds(bounds, true);
            return bounds;
        }
        if ("drawCircle".equals(name) && args.length >= 3) {
            float x = (Float) args[0];
            float y = (Float) args[1];
            float radius = (Float) args[2];
            return new RectF(x - radius, y - radius, x + radius, y + radius);
        }
        if (args.length > 0 && args[0] instanceof RectF) {
            return new RectF((RectF) args[0]);
        }
        if (args.length > 0 && args[0] instanceof Rect) {
            return new RectF((Rect) args[0]);
        }
        if (args.length >= 4
                && args[0] instanceof Float
                && args[1] instanceof Float
                && args[2] instanceof Float
                && args[3] instanceof Float) {
            return new RectF(
                    (Float) args[0],
                    (Float) args[1],
                    (Float) args[2],
                    (Float) args[3]);
        }
        return null;
    }

    private static final class PaintState {
        final Paint paint;
        final int color;
        final int alpha;
        final Paint.Style style;
        final float strokeWidth;
        final Shader shader;
        final ColorFilter colorFilter;

        PaintState(Paint paint) {
            this.paint = paint;
            this.color = paint.getColor();
            this.alpha = paint.getAlpha();
            this.style = paint.getStyle();
            this.strokeWidth = paint.getStrokeWidth();
            this.shader = paint.getShader();
            this.colorFilter = paint.getColorFilter();
        }

        void restore() {
            internalDraw.set(Boolean.TRUE);
            try {
                paint.setShader(shader);
                paint.setColorFilter(colorFilter);
                paint.setStyle(style);
                paint.setStrokeWidth(strokeWidth);
                paint.setColor(color);
                paint.setAlpha(alpha);
            } finally {
                internalDraw.set(Boolean.FALSE);
            }
        }
    }
}
