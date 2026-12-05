package dev.ryan.tikratu.mods.ui;

import android.content.res.Resources;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewTreeObserver;
import dev.ryan.tikratu.compat.XC_MethodHook;
import dev.ryan.tikratu.compat.XposedBridge;
import dev.ryan.tikratu.compat.XposedHelpers;
import dev.ryan.tikratu.Xposed.RuntimeSettings;
import dev.ryan.tikratu.utils.Prefs;
import dev.ryan.tikratu.utils.log.ModuleLog;

/**
 * Barra inferior (Inicio / Amigos / + / Mensajes / Perfil) translucida, con el
 * video del feed pasando por debajo.
 *
 * Estructura verificada en TikTok 48.0.4 (dumpsys activity top):
 *
 *   VideoSeekBarMaskView (0..2335)            <- nombre de clase estable
 *     yme > ... > viewpager_container (LinearLayout vertical)
 *         top_space
 *         view_pager_layout_wrapper (feed, 0..2203)
 *         cuv: View espaciador (2203..2335) = alto de la barra
 *     cv1: View divisor de 1 px (2202..2203)
 *     osm: la barra (X.048j ofuscada, 2203..2335)
 *
 * Los ids viewpager_container / view_pager_layout_wrapper no estan ofuscados;
 * la barra y el divisor se reconocen por geometria (pegados al borde inferior
 * del VideoSeekBarMaskView). Ocultar el espaciador hace que el feed ocupe
 * tambien la franja de la barra, y al fondo de la barra se le baja la alpha.
 *
 * Es un cambio de layout: solo se instala si el toggle esta activo al abrir
 * TikTok (con el toggle apagado no hay ningun hook).
 */
public class TranslucentNavBlocker {
    private static final String MASK_VIEW = "com.ss.android.ugc.aweme.feed.ui.seekbar.VideoSeekBarMaskView";
    /** Opacidad del fondo de la barra (0-255): ~45 %. */
    private static final int BAR_ALPHA = 115;
    private static final int TAG_BAR_BG = 0x7e0a0002;

    private static int containerId;
    private static int wrapperId;
    private static int videoAreaId;
    private static int videoFrameId;
    private static int stickerAreaId;
    private static int containerAreaId;
    private static int stickerContainerId;
    /** Alto del espaciador original (= alto de la barra) antes de ocultarlo. */
    private static int barSpace;
    private static boolean loggedDiag;

    public void block(ClassLoader classLoader) {
        if (!RuntimeSettings.enabled(Prefs.KEY_TRANSLUCENT_NAV, false)) {
            return;
        }
        Class<?> mask = XposedHelpers.findClassIfExists(MASK_VIEW, classLoader);
        if (mask == null) {
            ModuleLog.line("(TikRatu | TranslucentNav): VideoSeekBarMaskView no existe en esta version");
            return;
        }
        XposedBridge.hookAllConstructors(mask, new XC_MethodHook() {
            protected void afterHookedMethod(XC_MethodHook.MethodHookParam param) {
                final ViewGroup root = (ViewGroup) param.thisObject;
                root.getViewTreeObserver().addOnGlobalLayoutListener(new ViewTreeObserver.OnGlobalLayoutListener() {
                    @Override
                    public void onGlobalLayout() {
                        try {
                            apply(root);
                        } catch (Throwable t) {
                            ModuleLog.line("(TikRatu | TranslucentNav): error (" + t + ")");
                            root.getViewTreeObserver().removeOnGlobalLayoutListener(this);
                        }
                    }
                });
            }
        });
        ModuleLog.line("(TikRatu | TranslucentNav): hooked VideoSeekBarMaskView");
    }

    private static void apply(ViewGroup root) {
        int h = root.getHeight();
        if (h == 0 || !RuntimeSettings.enabled(Prefs.KEY_TRANSLUCENT_NAV, false)) {
            return;
        }
        // 1) Espaciador del feed: el View simple que va despues del wrapper.
        if (containerId == 0) {
            Resources res = root.getResources();
            String pkg = root.getContext().getPackageName();
            containerId = res.getIdentifier("viewpager_container", "id", pkg);
            wrapperId = res.getIdentifier("view_pager_layout_wrapper", "id", pkg);
            videoAreaId = res.getIdentifier("video_visible_area_container", "id", pkg);
            videoFrameId = res.getIdentifier("video_adapted_wrapper_container", "id", pkg);
            stickerAreaId = res.getIdentifier("video_visible_area_container_sticker", "id", pkg);
            containerAreaId = res.getIdentifier("video_container_area", "id", pkg);
            stickerContainerId = res.getIdentifier("video_sticker_container_area", "id", pkg);
        }
        View spacer = null;
        View c = containerId != 0 ? root.findViewById(containerId) : null;
        if (c instanceof ViewGroup) {
            ViewGroup container = (ViewGroup) c;
            boolean afterWrapper = false;
            for (int i = 0; i < container.getChildCount(); i++) {
                View child = container.getChildAt(i);
                if (child.getId() == wrapperId) {
                    afterWrapper = true;
                } else if (afterWrapper && child.getClass() == View.class) {
                    spacer = child;
                    // Medida exacta: lo que el espaciador visible le quitaba al feed.
                    if (child.getVisibility() == View.VISIBLE && child.getHeight() > 0) {
                        barSpace = child.getHeight();
                    }
                    if (barSpace <= 0) {
                        ViewGroup.LayoutParams lp = child.getLayoutParams();
                        if (lp != null && lp.height > 0) barSpace = lp.height;
                        else if (child.getHeight() > 0) barSpace = child.getHeight();
                    }
                    if (child.getVisibility() != View.GONE) {
                        HiddenViews.hide(child, Prefs.KEY_TRANSLUCENT_NAV);
                    }
                }
            }
        }
        // 3) (tras conocer barSpace) Videos: mismo tamano, solo desplazados.
        // Se hace al final del metodo; ver alignVideos.
        // 2) Barra y divisor: hijos directos pegados al borde inferior.
        View bar = null;
        View divider = null;
        for (int i = 0; i < root.getChildCount(); i++) {
            View child = root.getChildAt(i);
            if (child.getVisibility() != View.VISIBLE) continue;
            int top = child.getTop();
            int bottom = child.getBottom();
            if (child instanceof ViewGroup && bottom == h && top > h * 3 / 4 && child.getWidth() == root.getWidth()) {
                bar = child;
                tint(child);
                if (barSpace <= 0) barSpace = child.getHeight();
            } else if (child.getClass() == View.class && child.getHeight() <= 4 && top > h * 3 / 4) {
                divider = child;
                HiddenViews.hide(child, Prefs.KEY_TRANSLUCENT_NAV);
            }
        }
        if (c instanceof ViewGroup) {
            ViewGroup container = (ViewGroup) c;
            for (int i = 0; i < container.getChildCount(); i++) {
                if (container.getChildAt(i).getId() == wrapperId) alignVideos(container.getChildAt(i));
            }
        }
        if (!loggedDiag && bar != null) {
            loggedDiag = true;
            Drawable bg = bar.getBackground();
            ModuleLog.line("(TikRatu | TranslucentNav): barra " + bar.getClass().getName() + " [" + bar.getTop() + "-" + bar.getBottom()
                    + "] fondo=" + (bg == null ? "null" : bg.getClass().getName()) + " espaciador=" + (spacer != null) + " divisor=" + (divider != null) + " barSpace=" + barSpace);
        }
    }

    /**
     * TikTok centra el video en su area; con el feed extendido, un video 9:16
     * deja una banda negra justo detras de la barra. Si el video ocupa casi
     * toda la altura, se baja hasta el borde inferior para que se vea a traves
     * de la barra. Los horizontales (mucho mas bajos) se dejan centrados.
     */
    private static void alignVideos(View wrapper) {
        if (videoAreaId == 0 || videoFrameId == 0 || !(wrapper instanceof ViewGroup)) return;
        ViewGroup w = (ViewGroup) wrapper;
        for (int p = 0; p < w.getChildCount(); p++) {
            // El VerticalViewPager no siempre es el primer hijo (hay un FrameLayout oculto antes).
            View pager = w.getChildAt(p);
            if (pager instanceof ViewGroup && pager.getVisibility() == View.VISIBLE) {
                alignCells((ViewGroup) pager);
            }
        }
    }

    /**
     * Sin tocar el tamaño del video: si el area del reproductor crece, TikTok
     * recalcula el escalado y el video se ve estirado. Por eso el contenedor
     * recibe un padding inferior igual al alto de la barra (el reproductor
     * queda exactamente del tamaño original) y luego solo se desplaza hacia
     * abajo con translationY hasta tocar el borde.
     */
    private static void alignCells(ViewGroup cells) {
        if (barSpace <= 0) return;
        for (int i = 0; i < cells.getChildCount(); i++) {
            View cell = cells.getChildAt(i);
            keepSize(cell.findViewById(containerAreaId));
            keepSize(stickerContainerId != 0 ? cell.findViewById(stickerContainerId) : null);
            View area = cell.findViewById(videoAreaId);
            View frame = area != null ? area.findViewById(videoFrameId) : null;
            if (frame == null || frame.getHeight() == 0 || area.getHeight() == 0) continue;
            int areaH = area.getHeight();
            // Borde inferior del video dentro de la celda (sin contar traslaciones).
            int frameBottom = frame.getBottom();
            for (View v = (View) frame.getParent(); v != null && v != cell; v = (View) v.getParent()) {
                frameBottom += v.getTop();
            }
            // Solo videos casi a pantalla completa; los horizontales quedan como siempre.
            float shift = frame.getHeight() * 5 >= areaH * 4 ? Math.max(cell.getHeight() - frameBottom, 0) : 0f;
            if (area.getTranslationY() != shift) {
                area.setTranslationY(shift);
                View stickers = stickerAreaId != 0 ? cell.findViewById(stickerAreaId) : null;
                if (stickers != null) stickers.setTranslationY(shift);
            }
        }
    }

    private static void keepSize(View v) {
        if (v != null && v.getPaddingBottom() != barSpace) {
            v.setPadding(v.getPaddingLeft(), v.getPaddingTop(), v.getPaddingRight(), barSpace);
            // Si no, el video desplazado se recorta justo donde empieza el padding.
            if (v instanceof ViewGroup) ((ViewGroup) v).setClipToPadding(false);
        }
    }

    /** Baja la alpha del fondo de la barra; se reaplica si TikTok le pone otro (cambio de pestaña). */
    private static void tint(View bar) {
        Drawable bg = bar.getBackground();
        if (bar.getTag(TAG_BAR_BG) == bg && bg != null) {
            return;
        }
        if (bg == null) {
            // En 48.0.4 la barra no tiene fondo propio (el negro era el hueco detras).
            bar.setBackgroundColor(Color.argb(BAR_ALPHA, 0, 0, 0));
            bar.setTag(TAG_BAR_BG, bar.getBackground());
            return;
        }
        if (bg instanceof ColorDrawable) {
            int color = ((ColorDrawable) bg).getColor();
            if (Color.alpha(color) > BAR_ALPHA) {
                bar.setBackgroundColor(Color.argb(BAR_ALPHA, Color.red(color), Color.green(color), Color.blue(color)));
            }
        } else {
            bg = bg.mutate();
            bg.setAlpha(BAR_ALPHA);
        }
        bar.setTag(TAG_BAR_BG, bar.getBackground());
    }
}
