package dev.ryan.tikratu.mods.ui;

import android.app.Activity;
import android.content.Context;
import android.content.ContextWrapper;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorFilter;
import android.graphics.ColorMatrix;
import android.graphics.ColorMatrixColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Outline;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RecordingCanvas;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.RenderEffect;
import android.graphics.RenderNode;
import android.graphics.RuntimeShader;
import android.graphics.Shader;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.ActionMode;
import android.view.KeyEvent;
import android.view.KeyboardShortcutGroup;
import android.view.Menu;
import android.view.MenuItem;
import android.view.MotionEvent;
import android.view.PixelCopy;
import android.view.SearchEvent;
import android.view.SurfaceView;
import android.view.TextureView;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.ViewGroup;
import android.view.ViewOutlineProvider;
import android.view.ViewTreeObserver;
import android.view.Window;
import android.view.WindowManager;
import android.view.accessibility.AccessibilityEvent;
import android.widget.AbsListView;
import android.widget.ScrollView;
import android.widget.TextView;
import dev.ryan.tikratu.Xposed.RuntimeSettings;
import dev.ryan.tikratu.utils.Prefs;
import dev.ryan.tikratu.utils.log.ModuleLog;
import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

/* JADX INFO: loaded from: C:\Audit\equipos\_analisis\tigrik-48.3.3\mod\classes45.dex */
public final class LiquidGlass {
    public static final int MIN_SDK = 29;
    private static final float TINT_DARK = 0.3f;
    private static final float TINT_LIGHT = 0.15f;
    private static String barClass;
    private static int fillMisses;
    private static boolean foundAhead;
    private static volatile boolean said;
    private static volatile boolean toldFill;
    private static String toldFillMiss;
    private static volatile boolean toldGrip;
    private static volatile boolean toldHandOver;
    private static int toldLowered;
    public static final String KEY = "glass_bar";
    private static final String KEY_CLASS = "glass_bar_class";
    public static final String KEY_FILL = "glass_fill";
    public static final String KEY_IOS = "glass_ios";
    public static final String KEY_LIQUID = "glass_liquid";
    public static final String KEY_TINTED = "glass_tinted";
    public static final String KEY_UNDER = "glass_under";
    private static final String LENS = "uniform shader content;uniform float2 area;uniform float2 centre;uniform float2 size;uniform float radius;uniform float bend;uniform float depth;uniform float split;uniform float glow;uniform float angle;uniform float rimWidth;float sdRoundedRect(float2 c, float2 h, float r) {  float2 q = abs(c) - (h - float2(r));  return length(max(q, 0.0)) - r + min(max(q.x, q.y), 0.0);}float2 gradRoundedRect(float2 c, float2 h, float r) {  float2 q = abs(c) - (h - float2(r));  float2 m = max(q, 0.0);  if (m.x + m.y > 0.0001) { return sign(c) * normalize(m); }  float gx = step(q.y, q.x);  return sign(c) * float2(gx, 1.0 - gx);}half4 inside(float2 at) {  return content.eval(clamp(at, float2(0.5), area - float2(0.5)));}half4 disperse(float2 at, float2 spread) {  half4 o = half4(0.0);  half4 s = inside(at + spread);  o.r += s.r / 3.5; o.a += s.a / 7.0;  s = inside(at + spread * (2.0 / 3.0));  o.r += s.r / 3.5; o.g += s.g / 7.0; o.a += s.a / 7.0;  s = inside(at + spread * (1.0 / 3.0));  o.r += s.r / 3.5; o.g += s.g / 3.5; o.a += s.a / 7.0;  s = inside(at);  o.g += s.g / 3.5; o.a += s.a / 7.0;  s = inside(at - spread * (1.0 / 3.0));  o.g += s.g / 3.5; o.b += s.b / 3.0; o.a += s.a / 7.0;  s = inside(at - spread * (2.0 / 3.0));  o.b += s.b / 3.0; o.a += s.a / 7.0;  s = inside(at - spread);  o.r += s.r / 7.0; o.b += s.b / 3.0; o.a += s.a / 7.0;  return o;}half4 main(float2 coord) {  float2 halfSize = size * 0.5;  float2 c = coord - centre;  float sd = sdRoundedRect(c, halfSize, radius);  if (sd > 0.0) { return content.eval(coord); }  float inner = -sd;  float2 edge = gradRoundedRect(c, halfSize, min(radius * 1.5, min(halfSize.x, halfSize.y)));  float2 way = edge + c / max(length(c), 0.0001);  float2 grad = way / max(length(way), 0.0001);  half4 o;  if (inner < bend) {    float x = 1.0 - inner / bend;    float d = (1.0 - sqrt(1.0 - x * x)) * depth;    float k = split * c.y / halfSize.y;    o = disperse(coord - d * grad, d * grad * k);  } else {    o = content.eval(coord);  }  float rim = 1.0 - smoothstep(0.0, rimWidth, inner);  float lit = abs(dot(edge, float2(cos(angle), sin(angle)))) * rim * glow;  o.rgb = min(o.rgb + half3(lit), half3(1.0));  o.a = max(o.a, half(lit));  return o;}";
    private static final String PANE = "uniform shader content;uniform float2 area;uniform float2 origin;uniform float2 size;uniform float radius;uniform float bend;uniform float depth;uniform float split;uniform float4 tint;uniform float clear;uniform float4 glint;uniform float angle;uniform float rimWidth;uniform float shade;uniform float shadeReach;uniform float4 face;uniform float4 faceFill;float sdRoundedRect(float2 c, float2 h, float r) {  float2 q = abs(c) - (h - float2(r));  return length(max(q, 0.0)) - r + min(max(q.x, q.y), 0.0);}float2 gradRoundedRect(float2 c, float2 h, float r) {  float2 q = abs(c) - (h - float2(r));  float2 m = max(q, 0.0);  if (m.x + m.y > 0.0001) { return sign(c) * normalize(m); }  float gx = step(q.y, q.x);  return sign(c) * float2(gx, 1.0 - gx);}half4 inside(float2 at) {  return content.eval(clamp(at, float2(0.5), area - float2(0.5)));}half4 disperse(float2 at, float2 spread) {  half4 o = half4(0.0);  half4 s = inside(at + spread);  o.r += s.r / 3.5; o.a += s.a / 7.0;  s = inside(at + spread * (2.0 / 3.0));  o.r += s.r / 3.5; o.g += s.g / 7.0; o.a += s.a / 7.0;  s = inside(at + spread * (1.0 / 3.0));  o.r += s.r / 3.5; o.g += s.g / 3.5; o.a += s.a / 7.0;  s = inside(at);  o.g += s.g / 3.5; o.a += s.a / 7.0;  s = inside(at - spread * (1.0 / 3.0));  o.g += s.g / 3.5; o.b += s.b / 3.0; o.a += s.a / 7.0;  s = inside(at - spread * (2.0 / 3.0));  o.b += s.b / 3.0; o.a += s.a / 7.0;  s = inside(at - spread);  o.r += s.r / 7.0; o.b += s.b / 3.0; o.a += s.a / 7.0;  return o;}float3 material(float3 c) {  float l = dot(c, float3(0.2126, 0.7152, 0.0722));  if (face.w > 0.0) {    float g = clamp(1.0 - l * face.w, 0.0, 1.0);    c = mix(float3(l * g), c * g, 1.0 + 0.3 * (1.0 - g));    l = dot(c, float3(0.2126, 0.7152, 0.0722));  }  c = (l * (face.z - face.y) + face.y) + (c - l) * face.x;  return clamp(mix(c, faceFill.rgb, faceFill.a), 0.0, 1.0);}half4 main(float2 coord) {  float2 halfSize = size * 0.5;  float2 c = coord - origin - halfSize;  float inner = -sdRoundedRect(c, halfSize, radius);  float2 grad = gradRoundedRect(c, halfSize, min(radius * 1.5, min(halfSize.x, halfSize.y)));  float band = 0.0;  half4 seen;  if (inner < bend) {    float x = 1.0 - clamp(inner, 0.0, bend) / bend;    float d = (1.0 - sqrt(1.0 - x * x)) * depth;    seen = disperse(coord - d * grad, d * grad * split);    band = x;  } else {    seen = content.eval(coord);  }  float cover = tint.a * (1.0 - clear * band);  half3 rgb = mix(half3(material(float3(seen.rgb))), half3(tint.rgb), half(cover));  float fall = sdRoundedRect(c - float2(0.0, shadeReach), halfSize, radius);  rgb *= half(1.0 - shade * smoothstep(-shadeReach, shadeReach, fall));  float rim = 1.0 - smoothstep(0.0, rimWidth, inner);  float lit = abs(dot(grad, float2(cos(angle), sin(angle)))) * rim * glint.a;  rgb = min(rgb + half3(glint.rgb) * half(lit), half3(1.0));  return half4(rgb, 1.0);}";
    private static final String SHAPE = "float sdRoundedRect(float2 c, float2 h, float r) {  float2 q = abs(c) - (h - float2(r));  return length(max(q, 0.0)) - r + min(max(q.x, q.y), 0.0);}float2 gradRoundedRect(float2 c, float2 h, float r) {  float2 q = abs(c) - (h - float2(r));  float2 m = max(q, 0.0);  if (m.x + m.y > 0.0001) { return sign(c) * normalize(m); }  float gx = step(q.y, q.x);  return sign(c) * float2(gx, 1.0 - gx);}half4 inside(float2 at) {  return content.eval(clamp(at, float2(0.5), area - float2(0.5)));}half4 disperse(float2 at, float2 spread) {  half4 o = half4(0.0);  half4 s = inside(at + spread);  o.r += s.r / 3.5; o.a += s.a / 7.0;  s = inside(at + spread * (2.0 / 3.0));  o.r += s.r / 3.5; o.g += s.g / 7.0; o.a += s.a / 7.0;  s = inside(at + spread * (1.0 / 3.0));  o.r += s.r / 3.5; o.g += s.g / 3.5; o.a += s.a / 7.0;  s = inside(at);  o.g += s.g / 3.5; o.a += s.a / 7.0;  s = inside(at - spread * (1.0 / 3.0));  o.g += s.g / 3.5; o.b += s.b / 3.0; o.a += s.a / 7.0;  s = inside(at - spread * (2.0 / 3.0));  o.b += s.b / 3.0; o.a += s.a / 7.0;  s = inside(at - spread);  o.r += s.r / 7.0; o.b += s.b / 3.0; o.a += s.a / 7.0;  return o;}";
    private static final float[] MATERIAL_LIGHT = {1.2f, 0.4f, 1.03f, 0.0f};
    private static final float[] MATERIAL_DARK = {1.3f, 0.125f, 1.125f, 0.65f};
    private static final float[] FILL_LIGHT = {1.0f, 1.0f, 1.0f, 0.2f};
    private static final float[] FILL_DARK = {0.0f, 0.0f, 0.0f, 0.0f};
    private static final WeakHashMap<View, WeakReference<Pane>> panes = new WeakHashMap<>();
    private static final Map<Window, Boolean> gripped = new WeakHashMap();
    private static final Map<View, Float> filled = new WeakHashMap();
    private static final Map<View, Boolean> watched = new WeakHashMap();
    private static final Map<View, int[]> eased = new WeakHashMap();
    private static final Map<View, int[]> lowered = new WeakHashMap();
    private static final Set<Integer> told = new HashSet();

    private static final class Frost {
        static volatile boolean blind;
        static volatile boolean broken;
        static volatile boolean flat;
        boolean faced;
        final Rect from;
        int high;
        boolean lightWas;
        final RenderNode node;

        /* JADX INFO: renamed from: of, reason: collision with root package name */
        Bitmap f104of;
        final Paint picture;
        RuntimeShader shader;
        int styleWas;
        View through;
        final Paint tint;
        final Rect to;
        int wide;

        private Frost() {
            this.node = new RenderNode("glass");
            this.picture = new Paint(2);
            this.tint = new Paint();
            this.from = new Rect();
            this.to = new Rect();
            this.styleWas = -1;
        }

        /* JADX WARN: Removed duplicated region for block: B:28:0x011f  */
        /* JADX WARN: Removed duplicated region for block: B:31:0x0129  */
        /*
            Code decompiled incorrectly, please refer to instructions dump.
        */
        private RuntimeShader shaded(int i, int i2, boolean z, Pixels pixels) {
            float[] fArr;
            float[] fArr2;
            float f;
            float f2;
            RuntimeShader runtimeShader = this.shader;
            if (runtimeShader == null) {
                runtimeShader = new RuntimeShader("uniform shader content;uniform float2 area;uniform float2 origin;uniform float2 size;uniform float radius;uniform float bend;uniform float depth;uniform float split;uniform float4 tint;uniform float clear;uniform float4 glint;uniform float angle;uniform float rimWidth;uniform float shade;uniform float shadeReach;uniform float4 face;uniform float4 faceFill;float sdRoundedRect(float2 c, float2 h, float r) {  float2 q = abs(c) - (h - float2(r));  return length(max(q, 0.0)) - r + min(max(q.x, q.y), 0.0);}float2 gradRoundedRect(float2 c, float2 h, float r) {  float2 q = abs(c) - (h - float2(r));  float2 m = max(q, 0.0);  if (m.x + m.y > 0.0001) { return sign(c) * normalize(m); }  float gx = step(q.y, q.x);  return sign(c) * float2(gx, 1.0 - gx);}half4 inside(float2 at) {  return content.eval(clamp(at, float2(0.5), area - float2(0.5)));}half4 disperse(float2 at, float2 spread) {  half4 o = half4(0.0);  half4 s = inside(at + spread);  o.r += s.r / 3.5; o.a += s.a / 7.0;  s = inside(at + spread * (2.0 / 3.0));  o.r += s.r / 3.5; o.g += s.g / 7.0; o.a += s.a / 7.0;  s = inside(at + spread * (1.0 / 3.0));  o.r += s.r / 3.5; o.g += s.g / 3.5; o.a += s.a / 7.0;  s = inside(at);  o.g += s.g / 3.5; o.a += s.a / 7.0;  s = inside(at - spread * (1.0 / 3.0));  o.g += s.g / 3.5; o.b += s.b / 3.0; o.a += s.a / 7.0;  s = inside(at - spread * (2.0 / 3.0));  o.b += s.b / 3.0; o.a += s.a / 7.0;  s = inside(at - spread);  o.r += s.r / 7.0; o.b += s.b / 3.0; o.a += s.a / 7.0;  return o;}float3 material(float3 c) {  float l = dot(c, float3(0.2126, 0.7152, 0.0722));  if (face.w > 0.0) {    float g = clamp(1.0 - l * face.w, 0.0, 1.0);    c = mix(float3(l * g), c * g, 1.0 + 0.3 * (1.0 - g));    l = dot(c, float3(0.2126, 0.7152, 0.0722));  }  c = (l * (face.z - face.y) + face.y) + (c - l) * face.x;  return clamp(mix(c, faceFill.rgb, faceFill.a), 0.0, 1.0);}half4 main(float2 coord) {  float2 halfSize = size * 0.5;  float2 c = coord - origin - halfSize;  float inner = -sdRoundedRect(c, halfSize, radius);  float2 grad = gradRoundedRect(c, halfSize, min(radius * 1.5, min(halfSize.x, halfSize.y)));  float band = 0.0;  half4 seen;  if (inner < bend) {    float x = 1.0 - clamp(inner, 0.0, bend) / bend;    float d = (1.0 - sqrt(1.0 - x * x)) * depth;    seen = disperse(coord - d * grad, d * grad * split);    band = x;  } else {    seen = content.eval(coord);  }  float cover = tint.a * (1.0 - clear * band);  half3 rgb = mix(half3(material(float3(seen.rgb))), half3(tint.rgb), half(cover));  float fall = sdRoundedRect(c - float2(0.0, shadeReach), halfSize, radius);  rgb *= half(1.0 - shade * smoothstep(-shadeReach, shadeReach, fall));  float rim = 1.0 - smoothstep(0.0, rimWidth, inner);  float lit = abs(dot(grad, float2(cos(angle), sin(angle)))) * rim * glint.a;  rgb = min(rgb + half3(glint.rgb) * half(lit), half3(1.0));  return half4(rgb, 1.0);}");
                this.shader = runtimeShader;
            }
            RuntimeShader runtimeShader2 = runtimeShader;
            runtimeShader2.setFloatUniform("origin", 0.0f, 0.0f);
            float f3 = i;
            float f4 = i2;
            runtimeShader2.setFloatUniform("size", f3, f4);
            runtimeShader2.setFloatUniform("area", f3, f4);
            float f5 = f4 / 2.0f;
            runtimeShader2.setFloatUniform("radius", f5);
            runtimeShader2.setFloatUniform("bend", Math.min(pixels.bend, f5));
            runtimeShader2.setFloatUniform("depth", pixels.depth);
            boolean z2 = pixels.ios;
            float f6 = LiquidGlass.TINT_DARK;
            runtimeShader2.setFloatUniform("split", z2 ? 0.3f : 0.8f);
            if (z) {
                fArr = LiquidGlass.MATERIAL_LIGHT;
                fArr2 = LiquidGlass.FILL_LIGHT;
            } else {
                fArr = LiquidGlass.MATERIAL_DARK;
                fArr2 = LiquidGlass.FILL_DARK;
            }
            float[] fArr3 = fArr2;
            runtimeShader2.setFloatUniform("face", fArr[0], fArr[1], fArr[2], fArr[3]);
            runtimeShader2.setFloatUniform("faceFill", fArr3[0], fArr3[1], fArr3[2], fArr3[3]);
            int iTintColour = LiquidGlass.tintColour(z);
            runtimeShader2.setFloatUniform("tint", ((iTintColour >> 16) & 255) / 255.0f, ((iTintColour >> 8) & 255) / 255.0f, (iTintColour & 255) / 255.0f, LiquidGlass.tint(z));
            runtimeShader2.setFloatUniform("clear", z2 ? 0.25f : 0.45f);
            // Brillo del borde y sombra (rama duplicada que jadx eliminó, reconstruida).
            f2 = z2 ? (z ? 0.7f : 0.35f) : (z ? 0.6f : 0.5f);
            runtimeShader2.setFloatUniform("glint", 1.0f, 1.0f, 1.0f, f2);
            runtimeShader2.setFloatUniform("angle", 0.7853982f);
            runtimeShader2.setFloatUniform("rimWidth", pixels.glintWidth);
            f6 = z2 ? (z ? LiquidGlass.TINT_LIGHT : LiquidGlass.TINT_DARK) : (z ? 0.05f : 0.1f);
            runtimeShader2.setFloatUniform("shade", f6);
            runtimeShader2.setFloatUniform("shadeReach", Math.min(pixels.shadeReach, f4 * 0.35f));
            return runtimeShader2;
        }

        boolean draw(Canvas canvas, Rect rect, Bitmap bitmap, boolean z, Pixels pixels) {
            if (!canvas.isHardwareAccelerated()) {
                return false;
            }
            int iWidth = rect.width();
            int iHeight = rect.height();
            int iStyle = LiquidGlass.style();
            View view = blind ? null : pixels.under;
            if (view == null && (bitmap == null || bitmap.isRecycled())) {
                return false;
            }
            boolean z2 = (iWidth == this.wide && iHeight == this.high && z == this.lightWas && iStyle == this.styleWas && view == this.through) ? false : true;
            boolean z3 = this.faced != (Build.VERSION.SDK_INT >= 33 && !flat);
            if (view != null) {
                if (!record(view, pixels.underX, pixels.underY, iWidth, iHeight)) {
                    if (bitmap == null || bitmap.isRecycled()) {
                        return false;
                    }
                    view = null;
                    z2 = true;
                }
                this.f104of = null;
            }
            this.through = view;
            if (view == null && (bitmap != this.f104of || z2 || z3)) {
                this.f104of = bitmap;
                face(z);
                this.node.setPosition(0, 0, iWidth, iHeight);
                RecordingCanvas recordingCanvasBeginRecording = this.node.beginRecording(iWidth, iHeight);
                this.from.set(0, 0, bitmap.getWidth(), bitmap.getHeight());
                this.to.set(0, 0, iWidth, iHeight);
                recordingCanvasBeginRecording.drawBitmap(bitmap, this.from, this.to, this.picture);
                this.node.endRecording();
            }
            if (z2) {
                this.wide = iWidth;
                this.high = iHeight;
                this.lightWas = z;
                this.styleWas = iStyle;
                float f = pixels.frost;
                if (view != null) {
                    f *= 1.5f;
                }
                RenderEffect renderEffectCreateBlurEffect = RenderEffect.createBlurEffect(f, f, Shader.TileMode.CLAMP);
                RenderEffect renderEffectCreateColorFilterEffect = (view == null || (Build.VERSION.SDK_INT >= 33 && !flat)) ? renderEffectCreateBlurEffect : RenderEffect.createColorFilterEffect(new ColorMatrixColorFilter(LiquidGlass.materialMatrix(z)), renderEffectCreateBlurEffect);
                if (Build.VERSION.SDK_INT >= 33 && !flat) {
                    try {
                        renderEffectCreateColorFilterEffect = RenderEffect.createChainEffect(RenderEffect.createRuntimeShaderEffect(shaded(iWidth, iHeight, z, pixels), "content"), renderEffectCreateBlurEffect);
                    } catch (Throwable th) {
                        flat = true;
                        LiquidGlass.note("glass bar: refraction -- " + String.valueOf(th));
                    }
                }
                this.node.setRenderEffect(renderEffectCreateColorFilterEffect);
            }
            int iSave = canvas.save();
            canvas.translate(rect.left, rect.top);
            canvas.drawRenderNode(this.node);
            canvas.restoreToCount(iSave);
            if (Build.VERSION.SDK_INT < 33 || flat) {
                this.tint.setColor((Math.round(LiquidGlass.tint(z) * 255.0f) << 24) | LiquidGlass.tintColour(z));
                canvas.drawRect(rect, this.tint);
            }
            return true;
        }

        void face(boolean z) {
            boolean z2 = Build.VERSION.SDK_INT >= 33 && !flat;
            this.faced = z2;
            this.picture.setColorFilter(z2 ? null : new ColorMatrixColorFilter(LiquidGlass.materialMatrix(z)));
        }

        boolean record(View view, float f, float f2, int i, int i2) {
            if (i <= 0 || i2 <= 0) {
                return true;
            }
            try {
                this.node.setPosition(0, 0, i, i2);
                RecordingCanvas recordingCanvasBeginRecording = this.node.beginRecording(i, i2);
                try {
                    recordingCanvasBeginRecording.translate(-f, -f2);
                    view.draw(recordingCanvasBeginRecording);
                    return true;
                } finally {
                    this.node.endRecording();
                }
            } catch (Throwable th) {
                blind = true;
                LiquidGlass.note("glass bar: the page under it would not draw -- " + String.valueOf(th));
                return false;
            }
        }
    }

    private static final class Grip implements Window.Callback {
        float downX;
        float downY;
        boolean dragging;
        final Window.Callback inner;
        Pane pane;
        final Window window;

        Grip(Window.Callback callback, Window window) {
            this.inner = callback;
            this.window = window;
        }

        private boolean handle(MotionEvent motionEvent) {
            Pane pane;
            Pane pane2;
            int actionMasked = motionEvent.getActionMasked();
            if (actionMasked == 0) {
                this.dragging = false;
                this.downX = motionEvent.getRawX();
                this.downY = motionEvent.getRawY();
                this.pane = LiquidGlass.isLiquid() ? LiquidGlass.paneUnder(this.window, this.downX, this.downY) : null;
                return false;
            }
            if (actionMasked == 1) {
                if (!this.dragging || (pane = this.pane) == null) {
                    this.pane = null;
                    return false;
                }
                int i = pane.selected;
                int iDragEnd = this.pane.dragEnd(true);
                if (iDragEnd >= 0 && iDragEnd != i) {
                    tap(this.pane, iDragEnd);
                }
                this.pane = null;
                this.dragging = false;
                return true;
            }
            if (actionMasked != 2) {
                boolean z = this.dragging;
                if (actionMasked != 3) {
                    return z;
                }
                if (z && (pane2 = this.pane) != null) {
                    pane2.dragEnd(false);
                }
                boolean z2 = this.dragging;
                this.pane = null;
                this.dragging = false;
                return z2;
            }
            if (this.pane == null) {
                return false;
            }
            if (!this.dragging) {
                float fAbs = Math.abs(motionEvent.getRawX() - this.downX);
                float fAbs2 = Math.abs(motionEvent.getRawY() - this.downY);
                if (fAbs < ViewConfiguration.get(this.pane.bar.getContext()).getScaledTouchSlop() || fAbs < fAbs2) {
                    return false;
                }
                this.dragging = true;
                MotionEvent motionEventObtain = MotionEvent.obtain(motionEvent);
                motionEventObtain.setAction(3);
                this.inner.dispatchTouchEvent(motionEventObtain);
                motionEventObtain.recycle();
                this.pane.dragStart(this.downX);
            }
            this.pane.dragTo(motionEvent.getRawX());
            return true;
        }

        private void tap(Pane pane, int i) {
            if (pane.bar instanceof ViewGroup) {
                ViewGroup viewGroup = (ViewGroup) pane.bar;
                if (i >= viewGroup.getChildCount()) {
                    return;
                }
                View childAt = viewGroup.getChildAt(i);
                int[] r13 = new int[2];
                childAt.getLocationInWindow(r13);
                float width = r13[0] + ((childAt.getWidth() * childAt.getScaleX()) / 2.0f);
                float height = r13[1] + (childAt.getHeight() / 2.0f);
                long jUptimeMillis = SystemClock.uptimeMillis();
                MotionEvent motionEventObtain = MotionEvent.obtain(jUptimeMillis, jUptimeMillis, 0, width, height, 0);
                MotionEvent motionEventObtain2 = MotionEvent.obtain(jUptimeMillis, jUptimeMillis + 40, 1, width, height, 0);
                try {
                    this.inner.dispatchTouchEvent(motionEventObtain);
                    this.inner.dispatchTouchEvent(motionEventObtain2);
                } finally {
                    motionEventObtain.recycle();
                    motionEventObtain2.recycle();
                }
            }
        }

        @Override // android.view.Window.Callback
        public boolean dispatchGenericMotionEvent(MotionEvent motionEvent) {
            return this.inner.dispatchGenericMotionEvent(motionEvent);
        }

        @Override // android.view.Window.Callback
        public boolean dispatchKeyEvent(KeyEvent keyEvent) {
            return this.inner.dispatchKeyEvent(keyEvent);
        }

        @Override // android.view.Window.Callback
        public boolean dispatchKeyShortcutEvent(KeyEvent keyEvent) {
            return this.inner.dispatchKeyShortcutEvent(keyEvent);
        }

        @Override // android.view.Window.Callback
        public boolean dispatchPopulateAccessibilityEvent(AccessibilityEvent accessibilityEvent) {
            return this.inner.dispatchPopulateAccessibilityEvent(accessibilityEvent);
        }

        @Override // android.view.Window.Callback
        public boolean dispatchTouchEvent(MotionEvent motionEvent) {
            try {
                if (handle(motionEvent)) {
                    return true;
                }
            } catch (Throwable th) {
                LiquidGlass.note("glass bar: grip -- " + String.valueOf(th));
                this.pane = null;
                this.dragging = false;
            }
            return this.inner.dispatchTouchEvent(motionEvent);
        }

        @Override // android.view.Window.Callback
        public boolean dispatchTrackballEvent(MotionEvent motionEvent) {
            return this.inner.dispatchTrackballEvent(motionEvent);
        }

        @Override // android.view.Window.Callback
        public void onActionModeFinished(ActionMode actionMode) {
            this.inner.onActionModeFinished(actionMode);
        }

        @Override // android.view.Window.Callback
        public void onActionModeStarted(ActionMode actionMode) {
            this.inner.onActionModeStarted(actionMode);
        }

        @Override // android.view.Window.Callback
        public void onAttachedToWindow() {
            this.inner.onAttachedToWindow();
        }

        @Override // android.view.Window.Callback
        public void onContentChanged() {
            this.inner.onContentChanged();
        }

        @Override // android.view.Window.Callback
        public boolean onCreatePanelMenu(int i, Menu menu) {
            return this.inner.onCreatePanelMenu(i, menu);
        }

        @Override // android.view.Window.Callback
        public View onCreatePanelView(int i) {
            return this.inner.onCreatePanelView(i);
        }

        @Override // android.view.Window.Callback
        public void onDetachedFromWindow() {
            this.inner.onDetachedFromWindow();
        }

        @Override // android.view.Window.Callback
        public boolean onMenuItemSelected(int i, MenuItem menuItem) {
            return this.inner.onMenuItemSelected(i, menuItem);
        }

        @Override // android.view.Window.Callback
        public boolean onMenuOpened(int i, Menu menu) {
            return this.inner.onMenuOpened(i, menu);
        }

        @Override // android.view.Window.Callback
        public void onPanelClosed(int i, Menu menu) {
            this.inner.onPanelClosed(i, menu);
        }

        @Override // android.view.Window.Callback
        public void onPointerCaptureChanged(boolean z) {
            this.inner.onPointerCaptureChanged(z);
        }

        @Override // android.view.Window.Callback
        public boolean onPreparePanel(int i, View view, Menu menu) {
            return this.inner.onPreparePanel(i, view, menu);
        }

        @Override // android.view.Window.Callback
        public void onProvideKeyboardShortcuts(List<KeyboardShortcutGroup> list, Menu menu, int i) {
            this.inner.onProvideKeyboardShortcuts(list, menu, i);
        }

        @Override // android.view.Window.Callback
        public boolean onSearchRequested() {
            return this.inner.onSearchRequested();
        }

        @Override // android.view.Window.Callback
        public boolean onSearchRequested(SearchEvent searchEvent) {
            return this.inner.onSearchRequested(searchEvent);
        }

        @Override // android.view.Window.Callback
        public void onWindowAttributesChanged(WindowManager.LayoutParams layoutParams) {
            this.inner.onWindowAttributesChanged(layoutParams);
        }

        @Override // android.view.Window.Callback
        public void onWindowFocusChanged(boolean z) {
            this.inner.onWindowFocusChanged(z);
        }

        @Override // android.view.Window.Callback
        public ActionMode onWindowStartingActionMode(ActionMode.Callback callback) {
            return this.inner.onWindowStartingActionMode(callback);
        }

        @Override // android.view.Window.Callback
        public ActionMode onWindowStartingActionMode(ActionMode.Callback callback, int i) {
            return this.inner.onWindowStartingActionMode(callback, i);
        }
    }

    private static final class Pane implements ViewTreeObserver.OnPreDrawListener, View.OnAttachStateChangeListener {
        static final long MIN_LIFT = 220;
        static final long PENDING = 900;
        static final float STIFFNESS = 631.65466f;
        static final int STILL_COPIES = 10;
        boolean animating;
        boolean attached;
        final View bar;
        boolean copying;
        View divider;
        int dividerWas;
        boolean dragging;
        boolean dressed;
        final Pixels glass;
        float grabbedAt;
        long lastFrame;
        long liftedAt;
        Drawable native_;
        final int oldBottom;
        final boolean oldClip;
        final float oldElevation;
        final int oldLeft;
        final ViewOutlineProvider oldOutline;
        final int oldRight;
        long pendingAt;
        Rim rim;
        ViewGroup rimOn;
        boolean sampling;
        Object shader;
        Bitmap shown;
        long slideAt;
        Bitmap spare;
        float speedLens;
        float speedW;
        float speedX;
        int stillFor;
        float targetW;
        float targetX;
        boolean ticking;
        String toldHow;
        String toldShape;
        boolean toldUnder;
        View under;
        boolean warned;
        long lastSum = Long.MIN_VALUE;
        final Runnable tick = new Runnable() { // from class: mg.LiquidGlass.Pane.1
            @Override // java.lang.Runnable
            public void run() {
                boolean z = Pane.this.attached;
                Pane pane = Pane.this;
                if (!z) {
                    pane.ticking = false;
                    return;
                }
                pane.settle();
                Pane.this.backdrop();
                try {
                    if (Pane.this.dressed) {
                        LiquidGlass.fill(LiquidGlass.activityOf(Pane.this.bar.getContext()));
                    }
                } catch (Throwable th) {
                    if (!Pane.this.warned) {
                        Pane.this.warned = true;
                        LiquidGlass.note("glass fill: " + String.valueOf(th));
                    }
                }
                Pane.this.bar.postDelayed(this, 400L);
            }
        };
        final Runnable sample = new Runnable() { // from class: mg.LiquidGlass.Pane.2
            @Override // java.lang.Runnable
            public void run() {
                boolean z = Pane.this.attached;
                Pane pane = Pane.this;
                if (z) {
                    pane.bar.postDelayed(this, Pane.this.capture());
                } else {
                    pane.sampling = false;
                }
            }
        };
        int styleWas = -1;
        int selected = -1;
        int pending = -1;
        final Runnable frame = new Runnable() { // from class: mg.LiquidGlass.Pane.4
            @Override // java.lang.Runnable
            public void run() {
                try {
                    Pane.this.step();
                } catch (Throwable th) {
                    LiquidGlass.note("glass bar: motion -- " + String.valueOf(th));
                    Pane.this.finish();
                }
            }
        };
        int tickTab = -1;

        Pane(View view) {
            this.bar = view;
            this.native_ = view.getBackground();
            this.oldClip = view.getClipToOutline();
            this.oldElevation = view.getElevation();
            this.oldOutline = view.getOutlineProvider();
            ViewGroup.LayoutParams layoutParams = view.getLayoutParams();
            if (layoutParams instanceof ViewGroup.MarginLayoutParams) {
                ViewGroup.MarginLayoutParams marginLayoutParams = (ViewGroup.MarginLayoutParams) layoutParams;
                this.oldLeft = marginLayoutParams.leftMargin;
                this.oldRight = marginLayoutParams.rightMargin;
                this.oldBottom = marginLayoutParams.bottomMargin;
            } else {
                this.oldBottom = 0;
                this.oldRight = 0;
                this.oldLeft = 0;
            }
            this.glass = new Pixels(view.getContext());
            view.addOnAttachStateChangeListener(this);
        }

        static /* synthetic */ int lambda$labelled$0(float[] fArr, float[] fArr2) {
            return Float.compare(fArr[0], fArr2[0]);
        }

        static int nearest(float[][] fArr, float f) {
            int i = -1;
            float f2 = Float.MAX_VALUE;
            for (float[] fArr2 : fArr) {
                float fAbs = Math.abs(fArr2[0] - f);
                if (fAbs < f2) {
                    i = (int) fArr2[2];
                    f2 = fAbs;
                }
            }
            return i;
        }

        static long roughSum(Bitmap bitmap) {
            int width = bitmap.getWidth();
            int height = bitmap.getHeight();
            int[] iArr = new int[width];
            long j = 0;
            int i = 0;
            while (i < height) {
                Bitmap bitmap2 = bitmap;
                bitmap2.getPixels(iArr, 0, width, 0, i, width, 1);
                for (int i2 = i % 7; i2 < width; i2 += 7) {
                    j = (j * 31) + ((long) iArr[i2]);
                }
                i += 3;
                bitmap = bitmap2;
            }
            return j;
        }

        static float widthAt(float[][] fArr, float f) {
            float[] fArr2 = fArr[0];
            if (f <= fArr2[0]) {
                return fArr2[1];
            }
            for (int i = 1; i < fArr.length; i++) {
                float f2 = fArr[i][0];
                if (f <= f2) {
                    int i2 = i - 1;
                    float f3 = fArr[i2][0];
                    float fMax = (f - f3) / Math.max(1.0f, f2 - f3);
                    float f4 = fArr[i2][1];
                    return f4 + ((fArr[i][1] - f4) * fMax);
                }
            }
            return fArr[fArr.length - 1][1];
        }

        float along(float f) {
            int[] r0 = new int[2];
            this.bar.getLocationOnScreen(r0);
            return (f - r0[0]) / Math.max(0.5f, this.bar.getScaleX());
        }

        void apply() {
            if (!this.dressed && this.ticking) {
                this.bar.removeCallbacks(this.tick);
                this.bar.post(this.tick);
                if (this.sampling) {
                    this.bar.removeCallbacks(this.sample);
                    this.bar.post(this.sample);
                }
            }
            this.dressed = true;
            Drawable background = this.bar.getBackground();
            Pixels pixels = this.glass;
            if (background != pixels) {
                this.native_ = background;
            }
            pixels.light = light();
            int iStyle = LiquidGlass.style();
            this.styleWas = iStyle;
            this.glass.ios = iStyle == 2;
            Pixels pixels2 = this.glass;
            if (background != pixels2) {
                this.bar.setBackground(pixels2);
            }
            this.glass.invalidateSelf();
            this.bar.setOutlineProvider(ViewOutlineProvider.BACKGROUND);
            this.bar.setClipToOutline(true);
            this.bar.setElevation(LiquidGlass.gpu() ? LiquidGlass.dp(this.bar.getContext(), 6.0f) : 0.0f);
            ViewGroup.LayoutParams layoutParams = this.bar.getLayoutParams();
            if (layoutParams instanceof ViewGroup.MarginLayoutParams) {
                ViewGroup.MarginLayoutParams marginLayoutParams = (ViewGroup.MarginLayoutParams) layoutParams;
                int iDp = LiquidGlass.dp(this.bar.getContext(), this.glass.ios ? 16.0f : 12.0f);
                int i = this.oldBottom;
                if (marginLayoutParams.leftMargin == iDp && marginLayoutParams.rightMargin == iDp && marginLayoutParams.bottomMargin == i) {
                    return;
                }
                marginLayoutParams.leftMargin = iDp;
                marginLayoutParams.rightMargin = iDp;
                marginLayoutParams.bottomMargin = i;
                this.bar.setLayoutParams(marginLayoutParams);
            }
        }

        void attach() {
            if (this.attached) {
                return;
            }
            this.attached = true;
            this.bar.getViewTreeObserver().addOnPreDrawListener(this);
            if (barLike()) {
                findDivider();
                apply();
            }
            if (!this.ticking) {
                this.ticking = true;
                this.bar.post(this.tick);
            }
            if (this.sampling) {
                return;
            }
            this.sampling = true;
            this.bar.post(this.sample);
        }

        /* JADX WARN: Removed duplicated region for block: B:23:0x004b  */
        /*
            Code decompiled incorrectly, please refer to instructions dump.
        */
        void backdrop() {
            View view = null;
            String strD = "glass bar: the page under it shown through -- ";
            try {
                if (this.dressed && LiquidGlass.isUnder() && LiquidGlass.gpu() && !Frost.blind) {
                    View view2 = this.under;
                    if (view2 == null || view2.getParent() != this.bar.getParent()) {
                        this.under = behind();
                    }
                    View view3 = this.under;
                    if (view3 != null && view3.isShown() && !LiquidGlass.feed(this.bar.getRootView())) {
                        view = this.under;
                    }
                } else {
                    view = null;
                }
                if (view != null) {
                    LiquidGlass.lower(this.bar, view);
                } else if (!LiquidGlass.isUnder()) {
                    LiquidGlass.raise();
                }
                if (this.glass.under != view) {
                    this.glass.under = view;
                    this.glass.invalidateSelf();
                    if (view == null || this.toldUnder) {
                        return;
                    }
                    this.toldUnder = true;
                    LiquidGlass.note(strD + LiquidGlass.describe(view));
                }
            } catch (Throwable th) {
                this.glass.under = null;
                LiquidGlass.note("glass bar: backdrop -- " + String.valueOf(th));
            }
        }

        boolean barLike() {
            int width = this.bar.getWidth();
            int height = this.bar.getHeight();
            boolean z = false;
            if (width > 0 && height > 0 && this.bar.isAttachedToWindow()) {
                View rootView = this.bar.getRootView();
                int[] iArr = new int[2];
                this.bar.getLocationInWindow(iArr);
                if (height <= LiquidGlass.dp(this.bar.getContext(), 110.0f) && width >= rootView.getWidth() / 2 && iArr[1] + height >= (rootView.getHeight() << 2) / 5) {
                    z = true;
                }
                if (!z) {
                    String str = width + "x" + height + "@" + iArr[1];
                    if (!str.equals(this.toldShape)) {
                        this.toldShape = str;
                        LiquidGlass.note("glass bar: not a bar now, left as it was -- " + LiquidGlass.describe(this.bar));
                    }
                }
            }
            return z;
        }

        View behind() {
            View childAt;
            if (!(this.bar.getParent() instanceof ViewGroup)) {
                return null;
            }
            ViewGroup viewGroup = (ViewGroup) this.bar.getParent();
            for (int i = 0; i < viewGroup.getChildCount() && (childAt = viewGroup.getChildAt(i)) != this.bar; i++) {
                if (childAt.getVisibility() == 0 && (childAt instanceof ViewGroup) && childAt.getWidth() >= viewGroup.getWidth() && childAt.getHeight() >= (viewGroup.getHeight() * 9) / 10 && childAt.getBottom() >= this.bar.getBottom()) {
                    return childAt;
                }
            }
            return null;
        }

        long capture() {
            if (this.copying) {
                return 50L;
            }
            if (this.glass.under != null) {
                return 400L;
            }
            try {
                Activity activityActivityOf = LiquidGlass.activityOf(this.bar.getContext());
                if (!this.dressed || activityActivityOf == null || activityActivityOf.getWindow() == null || !this.bar.isShown() || this.bar.getWidth() <= 0 || this.bar.getHeight() <= 0) {
                    return this.shown == null ? 120L : 800L;
                }
                int[] iArr = new int[2];
                this.bar.getLocationInWindow(iArr);
                int width = this.bar.getWidth();
                int height = this.bar.getHeight();
                int i = iArr[1] - height;
                if (i < 0) {
                    return 800L;
                }
                final boolean zGpu = LiquidGlass.gpu();
                int i2 = zGpu ? 4 : 12;
                int iMax = Math.max(8, width / i2);
                int iMax2 = Math.max(4, height / i2);
                Bitmap bitmap = this.spare;
                if (bitmap == null || bitmap.getWidth() != iMax || this.spare.getHeight() != iMax2) {
                    this.spare = Bitmap.createBitmap(iMax, iMax2, Bitmap.Config.ARGB_8888);
                }
                final Bitmap bitmap2 = this.spare;
                this.copying = true;
                Window window = activityActivityOf.getWindow();
                int i3 = iArr[0];
                PixelCopy.request(window, new Rect(i3, i, width + i3, iArr[1]), bitmap2, new PixelCopy.OnPixelCopyFinishedListener() { // from class: mg.LiquidGlass.Pane.5
                    @Override // android.view.PixelCopy.OnPixelCopyFinishedListener
                    public void onPixelCopyFinished(int i4) {
                        Pane.this.copying = false;
                        if (i4 != 0) {
                            return;
                        }
                        long jRoughSum = Pane.roughSum(bitmap2);
                        if (jRoughSum == Pane.this.lastSum && Pane.this.shown != null) {
                            Pane.this.stillFor++;
                            return;
                        }
                        Pane.this.stillFor = 0;
                        Pane.this.lastSum = jRoughSum;
                        if (!zGpu) {
                            LiquidGlass.blur(bitmap2);
                        }
                        Pane pane = Pane.this;
                        pane.spare = pane.shown;
                        Pane.this.shown = bitmap2;
                        Pane.this.glass.image(bitmap2);
                    }
                }, new Handler(Looper.getMainLooper()));
                return (zGpu && this.stillFor < 10) ? 50L : 400L;
            } catch (Throwable unused) {
                this.copying = false;
                return 2000L;
            }
        }

        int chosen(ViewGroup viewGroup) {
            int childCount = viewGroup.getChildCount();
            int i = -1;
            int i2 = 0;
            for (int i3 = 0; i3 < childCount; i3++) {
                if (LiquidGlass.selectedInside(viewGroup.getChildAt(i3), 0)) {
                    i2++;
                    i = i3;
                }
            }
            if (i2 == 1) {
                said("by its selected state");
                return i;
            }
            float f = -1.0f;
            int i4 = -1;
            float f2 = -1.0f;
            for (int i5 = 0; i5 < childCount; i5++) {
                TextView textViewTabName = LiquidGlass.tabName(viewGroup.getChildAt(i5), 0);
                if (textViewTabName != null) {
                    int currentTextColor = textViewTabName.getCurrentTextColor();
                    float fRed = ((((Color.red(currentTextColor) * 0.299f) + (Color.green(currentTextColor) * 0.587f)) + (Color.blue(currentTextColor) * 0.114f)) / 255.0f) * (Color.alpha(currentTextColor) / 255.0f) * textViewTabName.getAlpha();
                    if (this.glass.light) {
                        fRed = 1.0f - fRed;
                    }
                    if (fRed > f) {
                        f2 = f;
                        i4 = i5;
                        f = fRed;
                    } else if (fRed > f2) {
                        f2 = fRed;
                    }
                }
            }
            if (i4 < 0 || f - f2 <= 0.08f) {
                return -1;
            }
            said("by the brightest label");
            return i4;
        }

        int dragEnd(boolean z) {
            this.dragging = false;
            this.liftedAt = SystemClock.uptimeMillis();
            float[][] fArrLabelled = labelled();
            int i = -1;
            if (z && fArrLabelled.length > 0) {
                float f = Float.MAX_VALUE;
                for (float[] fArr : fArrLabelled) {
                    float fAbs = Math.abs(fArr[0] - this.glass.bubbleX);
                    if (fAbs < f) {
                        i = (int) fArr[2];
                        f = fAbs;
                    }
                }
            }
            if (i < 0) {
                i = this.selected;
            }
            if (i >= 0) {
                View view = this.bar;
                if ((view instanceof ViewGroup) && i < ((ViewGroup) view).getChildCount()) {
                    View childAt = ((ViewGroup) this.bar).getChildAt(i);
                    this.targetX = (childAt.getLeft() + childAt.getRight()) / 2.0f;
                    this.targetW = childAt.getWidth();
                }
            }
            if (!this.animating) {
                start();
            }
            return i;
        }

        void dragStart(float f) {
            this.dragging = true;
            this.grabbedAt = along(f) - this.glass.bubbleX;
            this.targetX = this.glass.bubbleX;
            this.targetW = this.glass.bubbleW;
            this.liftedAt = SystemClock.uptimeMillis();
            this.tickTab = nearest(labelled(), this.glass.bubbleX);
            start();
        }

        void dragTo(float f) {
            float[][] fArrLabelled = labelled();
            if (fArrLabelled.length != 0) {
                float fAlong = along(f) - this.grabbedAt;
                float f2 = fArrLabelled[0][0];
                float f3 = fArrLabelled[fArrLabelled.length - 1][0];
                if (fAlong < f2) {
                    fAlong = f2 - ((f2 - fAlong) * 0.25f);
                }
                if (fAlong > f3) {
                    fAlong = ((fAlong - f3) * 0.25f) + f3;
                }
                this.targetX = fAlong;
                this.targetW = widthAt(fArrLabelled, fAlong);
                int iNearest = nearest(fArrLabelled, fAlong);
                if (iNearest != this.tickTab) {
                    this.tickTab = iNearest;
                    this.bar.performHapticFeedback(4);
                }
                if (this.animating) {
                    return;
                }
                start();
            }
        }

        void findDivider() {
            if (this.bar.getParent() instanceof ViewGroup) {
                ViewGroup viewGroup = (ViewGroup) this.bar.getParent();
                int iDp = LiquidGlass.dp(this.bar.getContext(), 2.0f);
                for (int i = 0; i < viewGroup.getChildCount(); i++) {
                    View childAt = viewGroup.getChildAt(i);
                    ViewGroup.LayoutParams layoutParams = childAt.getLayoutParams();
                    if (childAt != this.bar && childAt.getClass() == View.class && layoutParams != null && layoutParams.height > 0 && layoutParams.height <= iDp && layoutParams.width == -1) {
                        this.divider = childAt;
                        this.dividerWas = childAt.getVisibility();
                        childAt.setVisibility(4);
                        return;
                    }
                }
            }
        }

        void finish() {
            this.animating = false;
            this.dragging = false;
            this.bar.removeCallbacks(this.frame);
            this.speedLens = 0.0f;
            this.speedW = 0.0f;
            this.speedX = 0.0f;
            this.glass.lens = 0.0f;
            this.bar.setScaleX(1.0f);
            lens();
            rimOff();
            this.glass.invalidateSelf();
        }

        void follow() {
            int i;
            if (!LiquidGlass.isLiquid()) {
                if (this.glass.bubble) {
                    this.glass.bubble = false;
                    this.selected = -1;
                    this.glass.invalidateSelf();
                    return;
                }
                return;
            }
            View view = this.bar;
            if (!(view instanceof ViewGroup) || this.dragging) {
                return;
            }
            ViewGroup viewGroup = (ViewGroup) view;
            int iChosen = chosen(viewGroup);
            long jUptimeMillis = SystemClock.uptimeMillis();
            int iPressedTab = pressedTab(viewGroup);
            if (iPressedTab >= 0) {
                this.pending = iPressedTab;
                this.pendingAt = jUptimeMillis;
            }
            int i2 = this.pending;
            if (i2 >= 0) {
                if (i2 >= viewGroup.getChildCount() || iChosen == (i = this.pending) || jUptimeMillis - this.pendingAt > PENDING) {
                    this.pending = -1;
                } else {
                    iChosen = i;
                }
            }
            if (iChosen < 0 || iChosen >= viewGroup.getChildCount()) {
                return;
            }
            View childAt = viewGroup.getChildAt(iChosen);
            if (childAt.getWidth() > 0) {
                float left = (childAt.getLeft() + childAt.getRight()) / 2.0f;
                float width = childAt.getWidth();
                if (iChosen == this.selected && this.glass.bubble) {
                    if (this.animating) {
                        return;
                    }
                    if (this.glass.bubbleX == left && this.glass.bubbleW == width) {
                        return;
                    }
                    this.glass.bubbleX = left;
                    this.glass.bubbleW = width;
                    this.glass.invalidateSelf();
                    return;
                }
                boolean z = this.selected < 0 || !this.glass.bubble;
                this.selected = iChosen;
                if (LiquidGlass.isUnder()) {
                    this.bar.post(new Runnable() { // from class: mg.LiquidGlass.Pane.3
                        @Override // java.lang.Runnable
                        public void run() {
                            Pane.this.backdrop();
                        }
                    });
                }
                if (!z) {
                    slide(left, width);
                    return;
                }
                this.glass.bubble = true;
                this.glass.bubbleX = left;
                this.glass.bubbleW = width;
                this.glass.lens = 0.0f;
                this.glass.invalidateSelf();
            }
        }

        float[][] labelled() {
            View view = this.bar;
            if (!(view instanceof ViewGroup)) {
                return new float[0][];
            }
            ViewGroup viewGroup = (ViewGroup) view;
            ArrayList arrayList = new ArrayList();
            for (int i = 0; i < viewGroup.getChildCount(); i++) {
                View childAt = viewGroup.getChildAt(i);
                if (childAt.getWidth() > 0 && childAt.getVisibility() == 0 && LiquidGlass.tabName(childAt, 0) != null) {
                    arrayList.add(new float[]{(childAt.getLeft() + childAt.getRight()) / 2.0f, childAt.getWidth(), i});
                }
            }
            Collections.sort(arrayList, new Comparator() { // from class: mg.LiquidGlass.Pane.0
                @Override // java.util.Comparator
                public final int compare(Object obj, Object obj2) {
                    return Pane.lambda$labelled$0((float[]) obj, (float[]) obj2);
                }
            });
            return (float[][]) arrayList.toArray(new float[0][]);
        }

        void lens() {
            if (Build.VERSION.SDK_INT < 33 || this.shader == Boolean.FALSE) {
                return;
            }
            try {
                if (this.glass.lens <= 0.01f) {
                    this.bar.setRenderEffect(null);
                    return;
                }
                if (this.shader == null) {
                    this.shader = new RuntimeShader("uniform shader content;uniform float2 area;uniform float2 centre;uniform float2 size;uniform float radius;uniform float bend;uniform float depth;uniform float split;uniform float glow;uniform float angle;uniform float rimWidth;float sdRoundedRect(float2 c, float2 h, float r) {  float2 q = abs(c) - (h - float2(r));  return length(max(q, 0.0)) - r + min(max(q.x, q.y), 0.0);}float2 gradRoundedRect(float2 c, float2 h, float r) {  float2 q = abs(c) - (h - float2(r));  float2 m = max(q, 0.0);  if (m.x + m.y > 0.0001) { return sign(c) * normalize(m); }  float gx = step(q.y, q.x);  return sign(c) * float2(gx, 1.0 - gx);}half4 inside(float2 at) {  return content.eval(clamp(at, float2(0.5), area - float2(0.5)));}half4 disperse(float2 at, float2 spread) {  half4 o = half4(0.0);  half4 s = inside(at + spread);  o.r += s.r / 3.5; o.a += s.a / 7.0;  s = inside(at + spread * (2.0 / 3.0));  o.r += s.r / 3.5; o.g += s.g / 7.0; o.a += s.a / 7.0;  s = inside(at + spread * (1.0 / 3.0));  o.r += s.r / 3.5; o.g += s.g / 3.5; o.a += s.a / 7.0;  s = inside(at);  o.g += s.g / 3.5; o.a += s.a / 7.0;  s = inside(at - spread * (1.0 / 3.0));  o.g += s.g / 3.5; o.b += s.b / 3.0; o.a += s.a / 7.0;  s = inside(at - spread * (2.0 / 3.0));  o.b += s.b / 3.0; o.a += s.a / 7.0;  s = inside(at - spread);  o.r += s.r / 7.0; o.b += s.b / 3.0; o.a += s.a / 7.0;  return o;}half4 main(float2 coord) {  float2 halfSize = size * 0.5;  float2 c = coord - centre;  float sd = sdRoundedRect(c, halfSize, radius);  if (sd > 0.0) { return content.eval(coord); }  float inner = -sd;  float2 edge = gradRoundedRect(c, halfSize, min(radius * 1.5, min(halfSize.x, halfSize.y)));  float2 way = edge + c / max(length(c), 0.0001);  float2 grad = way / max(length(way), 0.0001);  half4 o;  if (inner < bend) {    float x = 1.0 - inner / bend;    float d = (1.0 - sqrt(1.0 - x * x)) * depth;    float k = split * c.y / halfSize.y;    o = disperse(coord - d * grad, d * grad * k);  } else {    o = content.eval(coord);  }  float rim = 1.0 - smoothstep(0.0, rimWidth, inner);  float lit = abs(dot(edge, float2(cos(angle), sin(angle)))) * rim * glow;  o.rgb = min(o.rgb + half3(lit), half3(1.0));  o.a = max(o.a, half(lit));  return o;}");
                }
                RuntimeShader runtimeShader = (RuntimeShader) this.shader;
                RectF rectFBubbleRect = this.glass.bubbleRect();
                float fMax = Math.max(1.0f, rectFBubbleRect.height());
                float fMax2 = Math.max(fMax, rectFBubbleRect.width());
                runtimeShader.setFloatUniform("centre", rectFBubbleRect.centerX(), rectFBubbleRect.centerY());
                runtimeShader.setFloatUniform("size", fMax2, fMax);
                runtimeShader.setFloatUniform("radius", fMax / 2.0f);
                float f = fMax * 0.25f;
                runtimeShader.setFloatUniform("bend", Math.min(f, this.glass.bend * 1.4f));
                runtimeShader.setFloatUniform("depth", Math.min(f, this.glass.depth * 1.2f) * this.glass.lens);
                runtimeShader.setFloatUniform("area", Math.max(1, this.bar.getWidth()), Math.max(1, this.bar.getHeight()));
                runtimeShader.setFloatUniform("split", this.glass.lens * 0.12f);
                runtimeShader.setFloatUniform("glow", this.glass.lens * 0.6f);
                runtimeShader.setFloatUniform("angle", 0.7853982f);
                runtimeShader.setFloatUniform("rimWidth", this.glass.glintWidth);
                this.bar.setRenderEffect(RenderEffect.createRuntimeShaderEffect(runtimeShader, "content"));
                this.glass.shaded = true;
            } catch (Throwable th) {
                this.shader = Boolean.FALSE;
                this.glass.shaded = false;
                this.bar.setRenderEffect(null);
                if (this.warned) {
                    return;
                }
                this.warned = true;
                LiquidGlass.note("glass bar: lens -- " + String.valueOf(th));
            }
        }

        boolean light() {
            TextView textViewTabName = LiquidGlass.tabName(this.bar, 0);
            if (textViewTabName != null) {
                int currentTextColor = textViewTabName.getCurrentTextColor();
                return (((Color.red(currentTextColor) * 299) + (Color.green(currentTextColor) * 587)) + (Color.blue(currentTextColor) * 114)) / 1000 < 128;
            }
            Drawable drawable = this.native_;
            if (!(drawable instanceof ColorDrawable)) {
                return !LiquidGlass.darkUi();
            }
            int color = ((ColorDrawable) drawable).getColor();
            return (((Color.red(color) * 299) + (Color.green(color) * 587)) + (Color.blue(color) * 114)) / 1000 >= 128;
        }

        boolean onBubble(float f, float f2) {
            if (this.dressed && this.glass.bubble && LiquidGlass.isLiquid() && this.bar.isShown()) {
                int[] r0 = new int[2];
                this.bar.getLocationOnScreen(r0);
                float f3 = f2 - r0[1];
                if (f3 >= 0.0f && f3 <= this.bar.getHeight()) {
                    RectF rectFBubbleRect = this.glass.bubbleRect();
                    float fDp = LiquidGlass.dp(this.bar.getContext(), 8.0f);
                    float fAlong = along(f);
                    if (fAlong >= rectFBubbleRect.left - fDp && fAlong <= rectFBubbleRect.right + fDp) {
                        return true;
                    }
                }
            }
            return false;
        }

        @Override // android.view.ViewTreeObserver.OnPreDrawListener
        public boolean onPreDraw() {
            try {
            } catch (Throwable th) {
                if (!this.warned) {
                    this.warned = true;
                    LiquidGlass.note("glass bar: " + String.valueOf(th));
                }
            }
            if (!LiquidGlass.isEnabled()) {
                restore();
                return true;
            }
            if (!barLike()) {
                peel();
                return true;
            }
            if (!this.dressed) {
                findDivider();
            }
            if (!this.dressed || this.bar.getBackground() != this.glass || light() != this.glass.light || LiquidGlass.style() != this.styleWas) {
                apply();
            }
            View view = this.divider;
            if (view != null && view.getVisibility() == 0) {
                this.divider.setVisibility(4);
            }
            follow();
            if (this.glass.under != null) {
                this.glass.through(this.bar);
            }
            return true;
        }

        @Override // android.view.View.OnAttachStateChangeListener
        public void onViewAttachedToWindow(View view) {
        }

        @Override // android.view.View.OnAttachStateChangeListener
        public void onViewDetachedFromWindow(View view) {
        }

        void peel() {
            if (this.dressed) {
                this.dressed = false;
                this.glass.under = null;
                this.bar.setBackground(this.native_);
                this.bar.setClipToOutline(this.oldClip);
                this.bar.setOutlineProvider(this.oldOutline);
                this.bar.setElevation(this.oldElevation);
                ViewGroup.LayoutParams layoutParams = this.bar.getLayoutParams();
                if (layoutParams instanceof ViewGroup.MarginLayoutParams) {
                    ViewGroup.MarginLayoutParams marginLayoutParams = (ViewGroup.MarginLayoutParams) layoutParams;
                    marginLayoutParams.leftMargin = this.oldLeft;
                    marginLayoutParams.rightMargin = this.oldRight;
                    marginLayoutParams.bottomMargin = this.oldBottom;
                    this.bar.setLayoutParams(marginLayoutParams);
                }
                View view = this.divider;
                if (view != null) {
                    view.setVisibility(this.dividerWas);
                }
                if (this.animating) {
                    finish();
                }
                rimOff();
                this.glass.lens = 0.0f;
                this.glass.bubble = false;
                this.selected = -1;
                this.bar.setScaleX(1.0f);
                if (Build.VERSION.SDK_INT >= 31) {
                    this.bar.setRenderEffect(null);
                }
            }
        }

        int pressedTab(ViewGroup viewGroup) {
            for (int i = 0; i < viewGroup.getChildCount(); i++) {
                View childAt = viewGroup.getChildAt(i);
                if (LiquidGlass.pressedInside(childAt, 0) && LiquidGlass.tabName(childAt, 0) != null) {
                    return i;
                }
            }
            return -1;
        }

        void restore() {
            this.attached = false;
            this.bar.getViewTreeObserver().removeOnPreDrawListener(this);
            peel();
            this.bar.removeOnAttachStateChangeListener(this);
            LiquidGlass.panes.remove(this.bar);
        }

        void rimOff() {
            try {
                ViewGroup viewGroup = this.rimOn;
                if (viewGroup != null && this.rim != null) {
                    viewGroup.getOverlay().remove(this.rim);
                }
            } catch (Throwable unused) {
            }
            this.rimOn = null;
            this.glass.outside = false;
        }

        void rimOn() {
            try {
                if (this.rimOn == null && (this.bar.getRootView() instanceof ViewGroup)) {
                    if (this.rim == null) {
                        this.rim = new Rim(this);
                    }
                    ViewGroup viewGroup = (ViewGroup) this.bar.getRootView();
                    this.rim.setBounds(0, 0, Math.max(1, viewGroup.getWidth()), Math.max(1, viewGroup.getHeight()));
                    viewGroup.getOverlay().add(this.rim);
                    this.rimOn = viewGroup;
                    this.glass.outside = true;
                }
            } catch (Throwable th) {
                this.glass.outside = false;
                LiquidGlass.note("glass bar: rim -- " + String.valueOf(th));
            }
        }

        void said(String str) {
            if (str.equals(this.toldHow)) {
                return;
            }
            this.toldHow = str;
            LiquidGlass.note("glass bar: the chosen tab found " + str);
        }

        void settle() {
            try {
                long jUptimeMillis = SystemClock.uptimeMillis();
                if (this.animating && !this.dragging && jUptimeMillis - this.slideAt > 3000) {
                    LiquidGlass.note("glass bar: a slide stuck, put to rest");
                    finish();
                }
                if (this.animating) {
                    return;
                }
                if (this.rimOn != null || this.glass.lens > 0.0f) {
                    rimOff();
                    this.glass.lens = 0.0f;
                    this.bar.setScaleX(1.0f);
                    if (Build.VERSION.SDK_INT >= 31) {
                        this.bar.setRenderEffect(null);
                    }
                    this.glass.invalidateSelf();
                }
            } catch (Throwable th) {
                LiquidGlass.note("glass bar: settle -- " + String.valueOf(th));
            }
        }

        void slide(float f, float f2) {
            this.targetX = f;
            this.targetW = f2;
            this.liftedAt = SystemClock.uptimeMillis();
            start();
        }

        void start() {
            if (this.animating) {
                return;
            }
            this.animating = true;
            this.slideAt = SystemClock.uptimeMillis();
            this.lastFrame = 0L;
            rimOn();
            this.bar.postOnAnimation(this.frame);
        }

        void step() {
            if (this.animating) {
                long jNanoTime = System.nanoTime();
                long r3 = this.lastFrame;
                this.lastFrame = jNanoTime;
                float fDp = LiquidGlass.dp(this.bar.getContext(), 1.0f);
                boolean z = this.dragging || SystemClock.uptimeMillis() - this.liftedAt < MIN_LIFT || Math.abs(this.glass.bubbleX - this.targetX) > fDp;
                float f = this.glass.bubbleX;
                float f2 = this.glass.bubbleW;
                float f3 = this.glass.lens;
                float f4 = z ? 1.0f : 0.0f;
                for (float fMin = r3 == 0 ? 0.016666668f : Math.min(0.05f, (jNanoTime - r3) / 1.0E9f); fMin > 0.0f; fMin -= 0.004f) {
                    float fMin2 = Math.min(0.004f, fMin);
                    float f5 = this.speedX;
                    float f6 = f5 + ((((f - this.targetX) * (-631.65466f)) - (50.26548f * f5)) * fMin2);
                    this.speedX = f6;
                    f += f6 * fMin2;
                    float f7 = this.speedW;
                    float f8 = f7 + ((((f2 - this.targetW) * (-631.65466f)) - (50.26548f * f7)) * fMin2);
                    this.speedW = f8;
                    f2 += f8 * fMin2;
                    float f9 = this.speedLens;
                    float f10 = f9 + ((((f3 - f4) * (-631.65466f)) - (50.26548f * f9)) * fMin2);
                    this.speedLens = f10;
                    f3 += f10 * fMin2;
                }
                this.glass.bubbleX = f;
                this.glass.bubbleW = f2;
                this.glass.lens = Math.max(0.0f, Math.min(1.0f, f3));
                this.bar.setScaleX((this.glass.lens * 0.03f) + 1.0f);
                lens();
                this.glass.invalidateSelf();
                Rim rim = this.rim;
                if (rim != null) {
                    rim.invalidateSelf();
                }
                if (z || Math.abs(f - this.targetX) >= 0.5f || Math.abs(this.speedX) >= fDp * 4.0f || Math.abs(f2 - this.targetW) >= 0.5f || this.glass.lens >= 0.005f || Math.abs(this.speedLens) >= 0.05f) {
                    this.bar.postOnAnimation(this.frame);
                    return;
                }
                this.glass.bubbleX = this.targetX;
                this.glass.bubbleW = this.targetW;
                finish();
            }
        }
    }

    private static final class Pixels extends Drawable {
        final float bend;
        Bitmap bitmap;
        final RectF box;
        boolean bubble;
        float bubbleW;
        float bubbleX;
        final float depth;
        final Paint edge;
        final Paint fill;
        final Matrix fit;
        final float fringe;
        final float frost;
        Object frost_;
        final float glintWidth;
        final float inset;
        boolean ios;
        float lens;
        boolean light;
        boolean outside;
        final Path path;
        final Paint rim;
        final float shadeReach;
        boolean shaded;
        final RectF spot;
        View under;
        float underX;
        float underY;
        final Paint image = new Paint(3);
        final Paint tint = new Paint(1);

        Pixels(Context context) {
            Paint paint = new Paint(1);
            this.rim = paint;
            this.path = new Path();
            this.box = new RectF();
            this.fit = new Matrix();
            this.fill = new Paint(1);
            Paint paint2 = new Paint(1);
            this.edge = paint2;
            this.spot = new RectF();
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(Math.max(1, LiquidGlass.dp(context, 1.0f)));
            paint2.setStyle(Paint.Style.STROKE);
            paint2.setStrokeWidth(Math.max(1, LiquidGlass.dp(context, 1.2f)));
            this.inset = LiquidGlass.dp(context, 5.0f);
            this.fringe = Math.max(1, LiquidGlass.dp(context, 1.5f));
            this.bend = LiquidGlass.dp(context, 12.0f);
            this.depth = LiquidGlass.dp(context, 16.0f);
            this.glintWidth = Math.max(1, LiquidGlass.dp(context, 1.5f));
            this.shadeReach = LiquidGlass.dp(context, 24.0f);
            this.frost = LiquidGlass.dp(context, 14.0f);
        }

        private void drawBubble(Canvas canvas) {
            int i;
            RectF rectFBubbleRect = bubbleRect();
            float fHeight = rectFBubbleRect.height() / 2.0f;
            boolean z = this.ios;
            boolean z2 = this.light;
            if (z) {
                i = z2 ? 385875968 : 788529151;
                int iRound = Math.round((i >>> 24) * (1.0f - (this.lens * 0.45f)));
                this.fill.setShader(null);
                this.fill.setColor((iRound << 24) | (i & 16777215));
                canvas.drawRoundRect(rectFBubbleRect, fHeight, fHeight, this.fill);
                float f = this.lens;
                if (f <= 0.02f || this.outside) {
                    return;
                }
                this.edge.setColor(Color.argb(Math.round(f * 255.0f) / 2, 255, 255, 255));
                canvas.drawRoundRect(rectFBubbleRect, fHeight, fHeight, this.edge);
                return;
            }
            i = z2 ? 469762048 : 788529151;
            float fMin = Math.min(255, Math.round((i >>> 24) * ((this.lens * (-0.45f)) + 1.0f)));
            int i2 = i & 16777215;
            this.fill.setShader(new LinearGradient(0.0f, rectFBubbleRect.top, 0.0f, rectFBubbleRect.bottom, (Math.min(255, Math.round(1.5f * fMin)) << 24) | i2, (Math.round(fMin * 0.6f) << 24) | i2, Shader.TileMode.CLAMP));
            canvas.drawRoundRect(rectFBubbleRect, fHeight, fHeight, this.fill);
            float f2 = this.lens;
            if (f2 <= 0.02f) {
                this.edge.setColor(this.light ? 335544320 : 654311423);
                float strokeWidth = this.edge.getStrokeWidth() / 2.0f;
                float f3 = fHeight - strokeWidth;
                canvas.drawRoundRect(rectFBubbleRect.left + strokeWidth, rectFBubbleRect.top + strokeWidth, rectFBubbleRect.right - strokeWidth, rectFBubbleRect.bottom - strokeWidth, f3, f3, this.edge);
                return;
            }
            if (this.outside) {
                return;
            }
            int iRound2 = Math.round(f2 * 255.0f);
            this.edge.setColor(Color.argb((iRound2 * 7) / 10, 255, 255, 255));
            canvas.drawRoundRect(rectFBubbleRect, fHeight, fHeight, this.edge);
            int i3 = (iRound2 << 1) / 5;
            this.edge.setColor(Color.argb(i3, 255, 70, 90));
            canvas.drawRoundRect(rectFBubbleRect.left - this.fringe, rectFBubbleRect.top, rectFBubbleRect.right - this.fringe, rectFBubbleRect.bottom, fHeight, fHeight, this.edge);
            this.edge.setColor(Color.argb(i3, 70, 140, 255));
            canvas.drawRoundRect(rectFBubbleRect.left + this.fringe, rectFBubbleRect.top, rectFBubbleRect.right + this.fringe, rectFBubbleRect.bottom, fHeight, fHeight, this.edge);
        }

        private boolean frosted(Canvas canvas, Rect rect) {
            if (!LiquidGlass.gpu()) {
                return false;
            }
            Bitmap bitmap;
            if (this.under == null && ((bitmap = this.bitmap) == null || bitmap.isRecycled())) {
                return false;
            }
            try {
                if (this.frost_ == null) {
                    this.frost_ = new Frost();
                }
                return ((Frost) this.frost_).draw(canvas, rect, this.bitmap, this.light, this);
            } catch (Throwable th) {
                Frost.broken = true;
                this.frost_ = null;
                LiquidGlass.note("glass bar: frost -- " + String.valueOf(th));
                return false;
            }
        }

        private void refit() {
            Rect bounds = getBounds();
            if (this.bitmap == null || bounds.isEmpty()) {
                return;
            }
            this.fit.reset();
            this.fit.setScale(bounds.width() / this.bitmap.getWidth(), bounds.height() / this.bitmap.getHeight());
            this.fit.postTranslate(bounds.left, bounds.top);
        }

        RectF bubbleRect() {
            Rect bounds = getBounds();
            float fMax = Math.max(1.0f, bounds.height() - (this.inset * 2.0f));
            float fMax2 = Math.max(fMax, this.bubbleW - (this.inset * 2.0f));
            float f = this.lens;
            float f2 = bounds.left + this.bubbleX;
            float fExactCenterY = bounds.exactCenterY();
            float f3 = (fMax2 * ((0.2032f * f) + 1.0f)) / 2.0f;
            float f4 = (fMax * ((f * 0.2963f) + 1.0f)) / 2.0f;
            this.spot.set(f2 - f3, fExactCenterY - f4, f2 + f3, fExactCenterY + f4);
            float f5 = bounds.left + (this.inset / 2.0f);
            float f6 = bounds.right - (this.inset / 2.0f);
            if (this.spot.width() <= f6 - f5) {
                float f7 = this.spot.left;
                RectF rectF = this.spot;
                if (f7 < f5) {
                    rectF.offset(f5 - rectF.left, 0.0f);
                } else if (rectF.right > f6) {
                    RectF rectF2 = this.spot;
                    rectF2.offset(f6 - rectF2.right, 0.0f);
                }
            }
            return this.spot;
        }

        @Override // android.graphics.drawable.Drawable
        public void draw(Canvas canvas) {
            Rect bounds = getBounds();
            if (bounds.isEmpty()) {
                return;
            }
            int iSave = canvas.save();
            canvas.clipPath(this.path);
            if (!frosted(canvas, bounds)) {
                Bitmap bitmap = this.bitmap;
                if (bitmap != null && !bitmap.isRecycled()) {
                    canvas.drawBitmap(this.bitmap, this.fit, this.image);
                }
                if (this.bitmap == null) {
                    this.tint.setColor(this.light ? -336268044 : -535686638);
                } else {
                    boolean z = this.ios;
                    Paint paint = this.tint;
                    if (z) {
                        paint.setColor(this.light ? -923404811 : -601216470);
                    } else {
                        paint.setColor(this.light ? -688392201 : -805306368);
                    }
                }
                canvas.drawRect(this.box, this.tint);
            }
            if (this.bubble) {
                drawBubble(canvas);
            }
            canvas.restoreToCount(iSave);
            boolean z2 = this.ios;
            Paint paint2 = this.rim;
            if (z2) {
                paint2.setColor(this.light ? 251658240 : 536870911);
            } else {
                paint2.setColor(this.light ? 436207616 : 788529151);
            }
            float strokeWidth = this.rim.getStrokeWidth() / 2.0f;
            float fHeight = (bounds.height() / 2.0f) - strokeWidth;
            canvas.drawRoundRect(this.box.left + strokeWidth, this.box.top + strokeWidth, this.box.right - strokeWidth, this.box.bottom - strokeWidth, fHeight, fHeight, this.rim);
        }

        @Override // android.graphics.drawable.Drawable
        public int getOpacity() {
            return -3;
        }

        @Override // android.graphics.drawable.Drawable
        public void getOutline(Outline outline) {
            Rect r2 = getBounds();
            outline.setRoundRect(r2, r2.height() / 2.0f);
        }

        void image(Bitmap bitmap) {
            this.bitmap = bitmap;
            refit();
            invalidateSelf();
        }

        @Override // android.graphics.drawable.Drawable
        protected void onBoundsChange(Rect rect) {
            this.box.set(rect);
            float fHeight = rect.height() / 2.0f;
            this.path.reset();
            this.path.addRoundRect(this.box, fHeight, fHeight, Path.Direction.CW);
            refit();
        }

        @Override // android.graphics.drawable.Drawable
        public void setAlpha(int i) {
        }

        @Override // android.graphics.drawable.Drawable
        public void setColorFilter(ColorFilter colorFilter) {
        }

        void through(View view) {
            View view2 = this.under;
            if (view2 == null || this.frost_ == null || Frost.blind) {
                return;
            }
            this.underX = view.getX() - view2.getX();
            this.underY = view.getY() - view2.getY();
            Rect bounds = getBounds();
            Frost frost = (Frost) this.frost_;
            if (frost.through != view2 || frost.record(view2, this.underX, this.underY, bounds.width(), bounds.height())) {
                return;
            }
            this.under = null;
            invalidateSelf();
        }
    }

    private static final class Rim extends Drawable {
        final RectF at;
        final Paint edge;
        final float fringe;
        final int[] origin;
        final Pane pane;
        final Paint shine;
        final int[] where;

        Rim(Pane pane) {
            Paint paint = new Paint(1);
            this.edge = paint;
            this.shine = new Paint(1);
            this.at = new RectF();
            this.where = new int[2];
            this.origin = new int[2];
            this.pane = pane;
            Context context = pane.bar.getContext();
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(Math.max(2, LiquidGlass.dp(context, 2.0f)));
            this.fringe = Math.max(1, LiquidGlass.dp(context, 2.0f));
        }

        @Override // android.graphics.drawable.Drawable
        public void draw(Canvas canvas) {
            float f = this.pane.glass.lens;
            if (f > 0.02f) {
                View view = this.pane.bar;
                if (this.pane.animating && this.pane.dressed && view.isShown()) {
                    RectF rectFBubbleRect = this.pane.glass.bubbleRect();
                    if (rectFBubbleRect.height() <= view.getHeight() * 1.6f) {
                        view.getLocationInWindow(this.where);
                        view.getRootView().getLocationInWindow(this.origin);
                        float scaleX = view.getScaleX();
                        int[] iArr = this.where;
                        int i = iArr[0];
                        int[] iArr2 = this.origin;
                        float f2 = i - iArr2[0];
                        float f3 = iArr[1] - iArr2[1];
                        this.at.set((rectFBubbleRect.left * scaleX) + f2, rectFBubbleRect.top + f3, f2 + (rectFBubbleRect.right * scaleX), f3 + rectFBubbleRect.bottom);
                        float fHeight = this.at.height() / 2.0f;
                        int iRound = Math.round(f * 255.0f);
                        this.shine.setShader(new LinearGradient(0.0f, this.at.top, 0.0f, this.at.bottom, Color.argb((iRound * 34) / 100, 255, 255, 255), Color.argb((iRound * 12) / 100, 255, 255, 255), Shader.TileMode.CLAMP));
                        canvas.drawRoundRect(this.at, fHeight, fHeight, this.shine);
                        boolean z = this.pane.glass.ios;
                        Paint paint = this.edge;
                        if (z) {
                            paint.setColor(Color.argb((iRound * 50) / 100, 255, 255, 255));
                            canvas.drawRoundRect(this.at, fHeight, fHeight, this.edge);
                            return;
                        }
                        int i2 = (iRound * 45) / 100;
                        paint.setColor(Color.argb(i2, 255, 60, 90));
                        canvas.drawRoundRect(this.at.left - this.fringe, this.at.top, this.at.right - this.fringe, this.at.bottom, fHeight, fHeight, this.edge);
                        this.edge.setColor(Color.argb(i2, 60, 140, 255));
                        canvas.drawRoundRect(this.fringe + this.at.left, this.at.top, this.fringe + this.at.right, this.at.bottom, fHeight, fHeight, this.edge);
                        this.edge.setColor(Color.argb((iRound * 85) / 100, 255, 255, 255));
                        canvas.drawRoundRect(this.at, fHeight, fHeight, this.edge);
                    }
                }
            }
        }

        @Override // android.graphics.drawable.Drawable
        public int getOpacity() {
            return -3;
        }

        @Override // android.graphics.drawable.Drawable
        public void setAlpha(int i) {
        }

        @Override // android.graphics.drawable.Drawable
        public void setColorFilter(ColorFilter colorFilter) {
        }
    }

    private LiquidGlass() {
    }

    /* JADX INFO: Access modifiers changed from: private */
    public static Activity activityOf(Context context) {
        while (context instanceof ContextWrapper) {
            if (context instanceof Activity) {
                return (Activity) context;
            }
            context = ((ContextWrapper) context).getBaseContext();
        }
        return null;
    }

    public static void bar(ViewGroup viewGroup) {
        // (Tigrik: etiquetas de pestañas propias)
        if (viewGroup == null || !supported()) {
            return;
        }
        try {
            Pane panePaneOf = paneOf(viewGroup);
            if (panePaneOf == null) {
                if (!isEnabled()) {
                    return;
                }
                panePaneOf = new Pane(viewGroup);
                panes.put(viewGroup, new WeakReference<>(panePaneOf));
                told(viewGroup);
                remember(viewGroup);
            }
            panePaneOf.attach();
        } catch (Throwable th) {
            LiquidGlass.note("glass bar: " + String.valueOf(th));
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public static void blur(Bitmap bitmap) {
        int width = bitmap.getWidth();
        int height = bitmap.getHeight();
        int i = width * height;
        int[] iArr = new int[i];
        int[] iArr2 = new int[i];
        bitmap.getPixels(iArr, 0, width, 0, 0, width, height);
        int i2 = 0;
        while (i2 < 2) {
            for (int i3 = 0; i3 < height; i3++) {
                for (int i4 = 0; i4 < width; i4++) {
                    int i5 = -1;
                    int i6 = 0;
                    int i7 = 0;
                    int i8 = 0;
                    int i9 = 0;
                    while (i5 <= 1) {
                        {
                            int i10 = i3 + i5;
                            if (i10 >= 0 && i10 < height) {
                                int i11 = -1;
                                for (int i12 = 1; i11 <= i12; i12 = 1) {
                                    int i13 = i4 + i11;
                                    if (i13 >= 0 && i13 < width) {
                                        int i14 = iArr[(i10 * width) + i13];
                                        i6 += (i14 >> 16) & 255;
                                        i8 += (i14 >> 8) & 255;
                                        i9 += i14 & 255;
                                        i7++;
                                    }
                                    i11++;
                                }
                            }
                            i5++;
                        }
                    }
                    iArr2[(i3 * width) + i4] = ((i6 / i7) << 16) | (-16777216) | ((i8 / i7) << 8) | (i9 / i7);
                }
            }
            i2++;
            int[] iArr3 = iArr2;
            iArr2 = iArr;
            iArr = iArr3;
        }
        bitmap.setPixels(iArr, 0, width, 0, 0, width, height);
    }

    private static ViewGroup byClass(View view, String str, int i) {
        if (view == null || i > 40 || view.getVisibility() == 8 || !(view instanceof ViewGroup)) {
            return null;
        }
        ViewGroup viewGroup = (ViewGroup) view;
        int childCount = viewGroup.getChildCount();
        if (childCount >= 3 && childCount <= 7 && viewGroup.getClass().getName().equals(str)) {
            return viewGroup;
        }
        for (int i2 = 0; i2 < childCount; i2++) {
            ViewGroup viewGroupByClass = byClass(viewGroup.getChildAt(i2), str, i + 1);
            if (viewGroupByClass != null) {
                return viewGroupByClass;
            }
        }
        return null;
    }

    /* JADX INFO: Access modifiers changed from: private */
    public static String describe(View view) {
        StringBuilder sb = new StringBuilder(view.getClass().getName());
        try {
            if (view.getId() != -1) {
                sb.append(" #");
                sb.append(view.getResources().getResourceEntryName(view.getId()));
            }
        } catch (Throwable unused) {
            sb.append(" #?");
        }
        int[] iArr = new int[2];
        view.getLocationInWindow(iArr);
        sb.append(" [");
        sb.append(iArr[0]);
        sb.append(',');
        sb.append(iArr[1]);
        sb.append(' ');
        sb.append(view.getWidth());
        sb.append('x');
        sb.append(view.getHeight());
        sb.append(']');
        if (view.getVisibility() != 0) {
            sb.append(" vis=");
            sb.append(view.getVisibility());
        }
        if (view.getPaddingTop() != 0 || view.getPaddingBottom() != 0) {
            sb.append(" pad=");
            sb.append(view.getPaddingTop());
            sb.append('/');
            sb.append(view.getPaddingBottom());
        }
        ViewGroup.LayoutParams layoutParams = view.getLayoutParams();
        if (layoutParams != null) {
            sb.append(" lp=");
            sb.append(layoutParams.getClass().getSimpleName());
            sb.append('(');
            sb.append(layoutParams.width);
            sb.append(',');
            sb.append(layoutParams.height);
            if (layoutParams instanceof ViewGroup.MarginLayoutParams) {
                ViewGroup.MarginLayoutParams marginLayoutParams = (ViewGroup.MarginLayoutParams) layoutParams;
                if (marginLayoutParams.topMargin != 0 || marginLayoutParams.bottomMargin != 0) {
                    sb.append(" m=");
                    sb.append(marginLayoutParams.topMargin);
                    sb.append('/');
                    sb.append(marginLayoutParams.bottomMargin);
                }
            }
            sb.append(')');
        }
        if (view.getFitsSystemWindows()) {
            sb.append(" fits");
        }
        Drawable background = view.getBackground();
        if (background instanceof ColorDrawable) {
            sb.append(" bg=#");
            sb.append(Integer.toHexString(((ColorDrawable) background).getColor()));
        } else if (background != null) {
            sb.append(" bg=");
            sb.append(background.getClass().getSimpleName());
        }
        return sb.toString();
    }

    static int dp(Context context, float f) {
        return Math.round(f * context.getResources().getDisplayMetrics().density);
    }

    /* JADX INFO: Access modifiers changed from: private */
    public static boolean feed(View view) {
        View viewVideo;
        return view != null && view.getWidth() > 0 && (viewVideo = video(view, view.getWidth() / 2, view.getHeight() / 2, 0)) != null && viewVideo.getWidth() >= (view.getWidth() * 95) / 100;
    }

    public static void fill(Activity activity) {
        if (activity != null) {
            try {
                if (!isFill()) {
                    unfill();
                    return;
                }
                View decorView = activity.getWindow().getDecorView();
                for (Pane pane : live()) {
                    if (pane != null && pane.dressed && pane.bar.getRootView() == decorView) {
                        ArrayList arrayList = new ArrayList();
                        surfaces(decorView, arrayList, 0);
                        Iterator it2 = arrayList.iterator();
                        while (it2.hasNext()) {
                            fillOne((View) it2.next(), decorView.getWidth());
                        }
                        return;
                    }
                }
            } catch (Throwable th) {
                LiquidGlass.note("glass fill: " + String.valueOf(th));
            }
        }
    }

    private static void fillOne(View view, int i) {
        int width = view.getWidth();
        int height = view.getHeight();
        if (width <= 0 || height <= 0 || width < (i * 95) / 100 || height < (width * 6) / 5) {
            return;
        }
        Map<View, Float> map = filled;
        Float f = map.get(view);
        float scaleY = view.getScaleY();
        if ((Math.abs(scaleY - 1.0f) <= 0.001f || (f != null && Math.abs(scaleY - f.floatValue()) <= 0.001f)) && (view.getParent() instanceof View)) {
            View view2 = (View) view.getParent();
            float y = view.getY();
            float height2 = view2.getHeight() - y;
            if (height2 <= height + 2) {
                missFill("its room ends where it does: top " + y + " (moved " + view.getTranslationY() + "), " + height + " of " + view2.getHeight() + " in " + describe(view2));
                return;
            }
            float fMin = Math.min(1.3f, height2 / height);
            if (fMin < 1.01f) {
                if (f != null) {
                    restore(view);
                    map.remove(view);
                    return;
                }
                return;
            }
            if (f == null || Math.abs(f.floatValue() - fMin) >= 0.001f) {
                view.setPivotX(width / 2.0f);
                view.setPivotY(0.0f);
                view.setScaleX(fMin);
                view.setScaleY(fMin);
                map.put(view, Float.valueOf(fMin));
                watch(view);
                if (toldFill) {
                    return;
                }
                toldFill = true;
                LiquidGlass.note("glass fill: " + view.getClass().getName() + " " + width + "x" + height + " scaled " + fMin + " to reach the bottom of " + describe(view2));
            }
        }
    }

    private static void gaps(View view, View view2, int i, int i2, List<View> list, int i3) {
        if (view == null || view == view2 || i3 > 45 || list.size() >= 30 || view.getVisibility() == 8) {
            return;
        }
        if (view.getWidth() >= (i2 * 9) / 10 && holdsGap(view, i)) {
            list.add(view);
        }
        if (view instanceof ViewGroup) {
            ViewGroup viewGroup = (ViewGroup) view;
            for (int i4 = 0; i4 < viewGroup.getChildCount(); i4++) {
                gaps(viewGroup.getChildAt(i4), view2, i, i2, list, i3 + 1);
            }
        }
    }

    static boolean gpu() {
        return Build.VERSION.SDK_INT >= 31 && !Frost.broken;
    }

    static void grip(Activity activity) {
        Window.Callback callback;
        Window window = activity.getWindow();
        if (window != null) {
            Map<Window, Boolean> map = gripped;
            if (map.containsKey(window) || (callback = window.getCallback()) == null) {
                return;
            }
            window.setCallback(new Grip(callback, window));
            map.put(window, Boolean.TRUE);
            if (toldGrip) {
                return;
            }
            toldGrip = true;
            LiquidGlass.note("glass bar: the bubble can be dragged on " + activity.getClass().getName());
        }
    }

    private static boolean holdsGap(View view, int i) {
        int iMax = Math.max(6, i / 20);
        if (i > 0 && Math.abs(view.getPaddingBottom() - i) <= iMax) {
            return true;
        }
        ViewGroup.LayoutParams layoutParams = view.getLayoutParams();
        return (layoutParams instanceof ViewGroup.MarginLayoutParams) && i > 0 && Math.abs(((ViewGroup.MarginLayoutParams) layoutParams).bottomMargin - i) <= iMax;
    }

    public static boolean isEnabled() {
        return supported() && RuntimeSettings.enabled(Prefs.KEY_GLASS_BAR, true);
    }

    public static boolean isFill() {
        return isEnabled() && RuntimeSettings.enabled(Prefs.KEY_GLASS_FILL, false);
    }

    public static boolean isIos() {
        return isEnabled() && RuntimeSettings.enabled(Prefs.KEY_GLASS_IOS, false);
    }

    public static boolean isLiquid() {
        return isEnabled() && RuntimeSettings.enabled(Prefs.KEY_GLASS_LIQUID, true);
    }

    public static boolean isTinted() {
        return isEnabled() && RuntimeSettings.enabled(Prefs.KEY_GLASS_TINTED, false);
    }

    public static boolean isUnder() {
        return underSupported() && isEnabled() && RuntimeSettings.enabled(Prefs.KEY_GLASS_UNDER, false);
    }

    private static View list(View view, int i, int i2, int i3) {
        View list;
        if (view == null || i3 > 25 || view.getVisibility() != 0 || !(view instanceof ViewGroup)) {
            return null;
        }
        if (scrolls(view) && view.getHeight() > i2 * 3) {
            int[] iArr = new int[2];
            view.getLocationInWindow(iArr);
            if (Math.abs((iArr[1] + view.getHeight()) - i) <= 3) {
                return view;
            }
        }
        ViewGroup viewGroup = (ViewGroup) view;
        for (int childCount = viewGroup.getChildCount() - 1; childCount >= 0; childCount--) {
            View childAt = viewGroup.getChildAt(childCount);
            if (childAt.getWidth() >= (view.getWidth() * 9) / 10 && (list = list(childAt, i, i2, i3 + 1)) != null) {
                return list;
            }
        }
        return null;
    }

    private static List<Pane> live() {
        ArrayList arrayList = new ArrayList();
        Iterator<WeakReference<Pane>> it2 = panes.values().iterator();
        while (it2.hasNext()) {
            WeakReference<Pane> next = it2.next();
            Pane pane = next == null ? null : next.get();
            if (pane != null) {
                arrayList.add(pane);
            }
        }
        return arrayList;
    }

    public static void look(Activity activity) {
        if (activity != null) {
            try {
                if (isEnabled()) {
                    if (isLiquid()) {
                        grip(activity);
                    }
                    View decorView = activity.getWindow().getDecorView();
                    for (Pane pane : live()) {
                        if (pane != null && pane.attached && pane.bar.getRootView() == decorView) {
                            return;
                        }
                    }
                    String string = barClass;
                    if (string == null) {
                        SharedPreferences sharedPreferencesPrefs = LiquidGlass.prefs();
                        string = sharedPreferencesPrefs == null ? null : sharedPreferencesPrefs.getString("glass_bar_class", null);
                        barClass = string;
                        if (string == null) {
                            return;
                        }
                    }
                    ViewGroup viewGroupByClass = byClass(decorView, string, 0);
                    if (viewGroupByClass != null) {
                        if (!foundAhead) {
                            foundAhead = true;
                            LiquidGlass.note("glass bar: found on screen ahead of TikTok");
                        }
                        bar(viewGroupByClass);
                    }
                }
            } catch (Throwable th) {
                LiquidGlass.note("glass bar: look -- " + String.valueOf(th));
            }
        }
    }

    static void lower(View view, View view2) {
        String strD;
        int i;
        boolean z;
        String strD2 = "glass under: ";
        try {
            int height = view.getHeight();
            if (height > 0) {
                int[] iArr = new int[2];
                view.getLocationInWindow(iArr);
                boolean z2 = true;
                int i2 = iArr[1];
                ArrayList arrayList = new ArrayList();
                gaps(view2, view, height, view.getRootView().getWidth(), arrayList, 0);
                Iterator it2 = arrayList.iterator();
                while (true) {
                    boolean zHasNext = it2.hasNext();
                    strD = " runs under the bar";
                    if (!zHasNext) {
                        break;
                    }
                    View view3 = (View) it2.next();
                    if ((view3 instanceof ViewGroup) && view3.isShown()) {
                        Map<View, int[]> map = lowered;
                        if (!map.containsKey(view3)) {
                            View list = list(view3, i2, height, 0);
                            if (list == null) {
                                Set<Integer> set = told;
                                if (set.size() < 12 && set.add(Integer.valueOf(System.identityHashCode(view3)))) {
                                    LiquidGlass.note("glass under: no list ends at the bar in " + describe(view3) + ", left as it is");
                                }
                            } else {
                                boolean z3 = Math.abs(view3.getPaddingBottom() - height) <= Math.max(6, height / 20);
                                if (z3) {
                                    Map<View, int[]> map2 = eased;
                                    if (!map2.containsKey(view3)) {
                                        map2.put(view3, new int[]{0, view3.getPaddingBottom()});
                                    }
                                    view3.setPadding(view3.getPaddingLeft(), view3.getPaddingTop(), view3.getPaddingRight(), 0);
                                } else {
                                    ViewGroup.MarginLayoutParams marginLayoutParams = (ViewGroup.MarginLayoutParams) view3.getLayoutParams();
                                    Map<View, int[]> map3 = eased;
                                    if (!map3.containsKey(view3)) {
                                        map3.put(view3, new int[]{1, marginLayoutParams.bottomMargin});
                                    }
                                    marginLayoutParams.bottomMargin = 0;
                                    view3.setLayoutParams(marginLayoutParams);
                                }
                                if (!map.containsKey(list)) {
                                    ViewGroup viewGroup = (ViewGroup) list;
                                    map.put(list, new int[]{list.getPaddingBottom(), viewGroup.getClipToPadding() ? 1 : 0});
                                    viewGroup.setClipToPadding(false);
                                    list.setPadding(list.getPaddingLeft(), list.getPaddingTop(), list.getPaddingRight(), list.getPaddingBottom() + height);
                                }
                                int i3 = toldLowered;
                                if (i3 < 12) {
                                    toldLowered = i3 + 1;
                                    String strD3 = z3 ? "padding" : "margin";
                                    LiquidGlass.note(strD2 + strD3 + " given back by " + describe(view3) + ", the list " + describe(list) + strD);
                                }
                            }
                        }
                    }
                }
                View list2 = list(view2, i2, height, 0);
                if (list2 == null || lowered.containsKey(list2)) {
                    return;
                }
                View view4 = null;
                View view5 = list2;
                int i4 = 0;
                while (i4 < 14 && view5 != view2 && (view5.getParent() instanceof ViewGroup)) {
                    ViewGroup viewGroup2 = (ViewGroup) view5.getParent();
                    int i5 = 0;
                    while (i5 < viewGroup2.getChildCount() && view4 == null) {
                        View childAt = viewGroup2.getChildAt(i5);
                        if (childAt == view5 || childAt.getVisibility() != 0) {
                            z = z2;
                        } else {
                            z = z2;
                            if (childAt.getWidth() >= (viewGroup2.getWidth() * 9) / 10 && Math.abs(childAt.getHeight() - height) <= Math.max(6, height / 20) && Math.abs(childAt.getTop() - view5.getBottom()) <= 3) {
                                view4 = childAt;
                            }
                        }
                        i5++;
                        z2 = z;
                    }
                    boolean z4 = z2;
                    if (view4 != null) {
                        break;
                    }
                    i4++;
                    view5 = viewGroup2;
                    z2 = z4;
                }
                if (view4 != null) {
                    eased.put(view4, new int[]{2, 0});
                    view4.setVisibility(8);
                    ViewGroup viewGroup3 = (ViewGroup) list2;
                    lowered.put(list2, new int[]{list2.getPaddingBottom(), viewGroup3.getClipToPadding() ? 1 : 0});
                    viewGroup3.setClipToPadding(false);
                    list2.setPadding(list2.getPaddingLeft(), list2.getPaddingTop(), list2.getPaddingRight(), list2.getPaddingBottom() + height);
                    int i6 = toldLowered;
                    if (i6 < 12) {
                        toldLowered = i6 + 1;
                        LiquidGlass.note("glass under: the spacer " + describe(view4) + " taken out, the list " + describe(list2) + strD);
                        return;
                    }
                    return;
                }
                Set<Integer> set2 = told;
                if (set2.size() >= 12 || !set2.add(Integer.valueOf(System.identityHashCode(list2)))) {
                    return;
                }
                LiquidGlass.note("glass under: stops at the bar, nothing found holding it there -- " + describe(list2));
                for (i = 0; i < 12 && list2 != view2 && (list2.getParent() instanceof View); i++) {
                    list2 = (View) list2.getParent();
                    LiquidGlass.note("glass under:   in " + describe(list2));
                }
            }
        } catch (Throwable th) {
            LiquidGlass.note(strD2 + String.valueOf(th));
        }
    }

    static ColorMatrix materialMatrix(boolean z) {
        float[] fArr;
        float[] fArr2;
        if (z) {
            fArr = MATERIAL_LIGHT;
            fArr2 = FILL_LIGHT;
        } else {
            fArr = MATERIAL_DARK;
            fArr2 = FILL_DARK;
        }
        float f = fArr[0];
        float f2 = fArr[1];
        float f3 = fArr[2];
        float f4 = 1.0f - fArr2[3];
        float[] fArr3 = {0.2126f, 0.7152f, 0.0722f};
        float[] fArr4 = new float[20];
        int i = 0;
        while (i < 3) {
            int i2 = 0;
            while (i2 < 3) {
                fArr4[(i * 5) + i2] = ((((f3 - f2) - f) * fArr3[i2]) + (i == i2 ? f : 0.0f)) * f4;
                i2++;
            }
            fArr4[(i * 5) + 4] = ((f2 * f4) + (fArr2[i] * fArr2[3])) * 255.0f;
            i++;
        }
        fArr4[18] = 1.0f;
        return new ColorMatrix(fArr4);
    }

    private static void missFill(String str) {
        int i;
        if (str.equals(toldFillMiss) || (i = fillMisses) >= 10) {
            return;
        }
        fillMisses = i + 1;
        toldFillMiss = str;
        LiquidGlass.note("glass fill: not -- " + str);
    }

    private static Pane paneOf(View view) {
        WeakReference<Pane> weakReference = panes.get(view);
        if (weakReference == null) {
            return null;
        }
        return weakReference.get();
    }

    /* JADX INFO: Access modifiers changed from: private */
    public static Pane paneUnder(Window window, float f, float f2) {
        View decorView = window.getDecorView();
        for (Pane pane : live()) {
            if (pane != null && pane.attached && pane.bar.getRootView() == decorView && pane.onBubble(f, f2)) {
                return pane;
            }
        }
        return null;
    }

    /* JADX INFO: Access modifiers changed from: private */
    public static boolean pressedInside(View view, int i) {
        if (view != null && i <= 4) {
            if (view.isPressed()) {
                return true;
            }
            if (view instanceof ViewGroup) {
                ViewGroup viewGroup = (ViewGroup) view;
                for (int i2 = 0; i2 < viewGroup.getChildCount(); i2++) {
                    if (pressedInside(viewGroup.getChildAt(i2), i + 1)) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    static void raise() {
        Map<View, int[]> map = eased;
        if (map.isEmpty() && lowered.isEmpty()) {
            return;
        }
        try {
            for (Map.Entry<View, int[]> entry : map.entrySet()) {
                View key = entry.getKey();
                int[] value = entry.getValue();
                if (key != null && value != null) {
                    int i = value[0];
                    if (i == 2) {
                        if (key.getVisibility() == 8) {
                            key.setVisibility(0);
                        }
                    } else if (i == 0) {
                        key.setPadding(key.getPaddingLeft(), key.getPaddingTop(), key.getPaddingRight(), value[1]);
                    } else if (key.getLayoutParams() instanceof ViewGroup.MarginLayoutParams) {
                        ViewGroup.MarginLayoutParams marginLayoutParams = (ViewGroup.MarginLayoutParams) key.getLayoutParams();
                        marginLayoutParams.bottomMargin = value[1];
                        key.setLayoutParams(marginLayoutParams);
                    }
                }
            }
            for (Map.Entry<View, int[]> entry2 : lowered.entrySet()) {
                View key2 = entry2.getKey();
                int[] value2 = entry2.getValue();
                if (key2 != null && value2 != null) {
                    key2.setPadding(key2.getPaddingLeft(), key2.getPaddingTop(), key2.getPaddingRight(), value2[0]);
                    if (key2 instanceof ViewGroup) {
                        ((ViewGroup) key2).setClipToPadding(value2[1] == 1);
                    }
                }
            }
            LiquidGlass.note("glass under: " + eased.size() + " gaps and " + lowered.size() + " lists put back");
        } catch (Throwable th) {
            LiquidGlass.note("glass under: putting back -- " + String.valueOf(th));
        }
        eased.clear();
        lowered.clear();
    }

    private static void remember(ViewGroup viewGroup) {
        String name = viewGroup.getClass().getName();
        if (name.equals(barClass)) {
            return;
        }
        barClass = name;
        SharedPreferences sharedPreferencesPrefs = LiquidGlass.prefs();
        if (sharedPreferencesPrefs != null) {
            String strD = "glass_bar_class";
            if (name.equals(sharedPreferencesPrefs.getString(strD, null))) {
                return;
            }
            sharedPreferencesPrefs.edit().putString(strD, name).apply();
        }
    }

    private static void restore(View view) {
        view.setScaleX(1.0f);
        view.setScaleY(1.0f);
        view.resetPivot();
    }

    private static boolean scrolls(View view) {
        if ((view instanceof AbsListView) || (view instanceof ScrollView)) {
            return true;
        }
        for (Class<?> superclass = view.getClass(); superclass != null && superclass != ViewGroup.class; superclass = superclass.getSuperclass()) {
            String name = superclass.getName();
            if (name.endsWith(".RecyclerView") || name.endsWith(".NestedScrollView")) {
                return view.canScrollVertically(1) || view.canScrollVertically(-1);
            }
        }
        return false;
    }

    /* JADX INFO: Access modifiers changed from: private */
    public static boolean selectedInside(View view, int i) {
        if (view != null && i <= 4) {
            if (view.isSelected()) {
                return true;
            }
            if (view instanceof ViewGroup) {
                ViewGroup viewGroup = (ViewGroup) view;
                for (int i2 = 0; i2 < viewGroup.getChildCount(); i2++) {
                    if (selectedInside(viewGroup.getChildAt(i2), i + 1)) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    public static void setEnabled(boolean z) {
        SharedPreferences sharedPreferencesPrefs = LiquidGlass.prefs();
        if (sharedPreferencesPrefs != null) {
            sharedPreferencesPrefs.edit().putBoolean("glass_bar", z).apply();
        }
    }

    public static void setFill(boolean z) {
        SharedPreferences sharedPreferencesPrefs = LiquidGlass.prefs();
        if (sharedPreferencesPrefs != null) {
            sharedPreferencesPrefs.edit().putBoolean("glass_fill", z).apply();
        }
    }

    public static void setIos(boolean z) {
        SharedPreferences sharedPreferencesPrefs = LiquidGlass.prefs();
        if (sharedPreferencesPrefs != null) {
            SharedPreferences.Editor editorPutBoolean = sharedPreferencesPrefs.edit().putBoolean("glass_ios", z);
            if (z) {
                editorPutBoolean.putBoolean("glass_tinted", false);
            }
            editorPutBoolean.apply();
        }
        for (Pane pane : live()) {
            if (pane != null) {
                pane.glass.invalidateSelf();
            }
        }
    }

    public static void setLiquid(boolean z) {
        SharedPreferences sharedPreferencesPrefs = LiquidGlass.prefs();
        if (sharedPreferencesPrefs != null) {
            sharedPreferencesPrefs.edit().putBoolean("glass_liquid", z).apply();
        }
    }

    public static void setTinted(boolean z) {
        SharedPreferences sharedPreferencesPrefs = LiquidGlass.prefs();
        if (sharedPreferencesPrefs != null) {
            SharedPreferences.Editor editorPutBoolean = sharedPreferencesPrefs.edit().putBoolean("glass_tinted", z);
            if (z) {
                editorPutBoolean.putBoolean("glass_ios", false);
            }
            editorPutBoolean.apply();
        }
        for (Pane pane : live()) {
            if (pane != null) {
                pane.glass.invalidateSelf();
            }
        }
    }

    public static void setUnder(boolean z) {
        SharedPreferences sharedPreferencesPrefs = LiquidGlass.prefs();
        if (sharedPreferencesPrefs != null) {
            sharedPreferencesPrefs.edit().putBoolean("glass_under", z).apply();
        }
        for (Pane pane : live()) {
            if (pane != null) {
                pane.glass.invalidateSelf();
            }
        }
    }

    static int style() {
        if (isIos()) {
            return 2;
        }
        return isTinted() ? 1 : 0;
    }

    public static boolean supported() {
        return Build.VERSION.SDK_INT >= 29;
    }

    private static void surfaces(View view, List<View> list, int i) {
        if (view == null || i > 40 || list.size() >= 4) {
            return;
        }
        if ((view instanceof TextureView) || (view instanceof SurfaceView)) {
            list.add(view);
            return;
        }
        if (view instanceof ViewGroup) {
            ViewGroup viewGroup = (ViewGroup) view;
            for (int i2 = 0; i2 < viewGroup.getChildCount(); i2++) {
                surfaces(viewGroup.getChildAt(i2), list, i + 1);
            }
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public static TextView tabName(View view, int i) {
        if (view != null && i <= 8) {
            if (view instanceof TextView) {
                TextView textView = (TextView) view;
                CharSequence text = textView.getText();
                if (text == null || text.length() <= 0 || false) {
                    return null;
                }
                return textView;
            }
            if (view instanceof ViewGroup) {
                ViewGroup viewGroup = (ViewGroup) view;
                for (int i2 = 0; i2 < viewGroup.getChildCount(); i2++) {
                    TextView textViewTabName = tabName(viewGroup.getChildAt(i2), i + 1);
                    if (textViewTabName != null) {
                        return textViewTabName;
                    }
                }
            }
        }
        return null;
    }

    static float tint(boolean z) {
        return isIos() ? z ? 0.62f : 0.8f : isTinted() ? z ? 0.84f : 0.815f : z ? TINT_LIGHT : TINT_DARK;
    }

    static int tintColour(boolean z) {
        return isIos() ? z ? 16119285 : 2763306 : z ? 16250871 : 0;
    }

    private static void told(ViewGroup viewGroup) {
        if (said) {
            return;
        }
        said = true;
        LiquidGlass.note("glass bar: on " + viewGroup.getClass().getName() + ", " + viewGroup.getChildCount() + " tabs");
    }

    public static boolean underSupported() {
        return Build.VERSION.SDK_INT >= 31;
    }

    private static void unfill() {
        Map<View, Float> map = filled;
        if (map.isEmpty()) {
            return;
        }
        for (Map.Entry<View, Float> entry : map.entrySet()) {
            View key = entry.getKey();
            Float value = entry.getValue();
            if (key != null && value != null) {
                if (Math.abs(key.getScaleY() - value.floatValue()) < 0.001f) {
                    restore(key);
                } else {
                    key.resetPivot();
                }
            }
        }
        filled.clear();
    }

    private static View video(View view, int i, int i2, int i3) {
        if (view != null && i3 <= 40 && view.getVisibility() == 0) {
            if (!(view instanceof TextureView) && !(view instanceof SurfaceView)) {
                if (!(view instanceof ViewGroup)) {
                    return null;
                }
                ViewGroup viewGroup = (ViewGroup) view;
                for (int i4 = 0; i4 < viewGroup.getChildCount(); i4++) {
                    View viewVideo = video(viewGroup.getChildAt(i4), i, i2, i3 + 1);
                    if (viewVideo != null) {
                        return viewVideo;
                    }
                }
                return null;
            }
            Rect rect = new Rect();
            if (view.getGlobalVisibleRect(rect) && rect.contains(i, i2)) {
                return view;
            }
        }
        return null;
    }

    private static void watch(final View view) {
        Map<View, Boolean> map = watched;
        if (map.containsKey(view)) {
            return;
        }
        map.put(view, Boolean.TRUE);
        view.getViewTreeObserver().addOnPreDrawListener(new ViewTreeObserver.OnPreDrawListener() { // from class: mg.LiquidGlass.1
            @Override // android.view.ViewTreeObserver.OnPreDrawListener
            public boolean onPreDraw() {
                String strD = "glass fill: TikTok scales the video (";
                try {
                    Float f = (Float) LiquidGlass.filled.get(view);
                    if (f != null && Math.abs(view.getScaleY() - f.floatValue()) > 0.001f) {
                        view.resetPivot();
                        LiquidGlass.filled.remove(view);
                        if (!LiquidGlass.toldHandOver) {
                            LiquidGlass.toldHandOver = true;
                            LiquidGlass.note(strD + view.getScaleY() + "), pivot back to its middle");
                        }
                    }
                } catch (Throwable th) {
                    LiquidGlass.note("glass fill: frame check " + String.valueOf(th));
                }
                return true;
            }
        });
    }

    // ---- TikRatu: sustitutos de las utilidades del mod ----
    static void note(String s) {
        ModuleLog.line("(TikRatu | Glass): " + s);
    }

    static SharedPreferences prefs() {
        Context c = RuntimeSettings.context();
        return c == null ? null : c.getSharedPreferences("tikratu_glass", Context.MODE_PRIVATE);
    }

    static boolean darkUi() {
        Context c = RuntimeSettings.context();
        if (c == null) return true;
        int m = c.getResources().getConfiguration().uiMode & android.content.res.Configuration.UI_MODE_NIGHT_MASK;
        return m == android.content.res.Configuration.UI_MODE_NIGHT_YES;
    }
}
