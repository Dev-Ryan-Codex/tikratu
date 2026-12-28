package dev.ryan.tikratu.mods.media;

import android.app.Activity;
import android.content.ContentResolver;
import android.content.ContentValues;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.provider.MediaStore;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.Serializable;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.List;

import dev.ryan.tikratu.Xposed.RuntimeSettings;
import dev.ryan.tikratu.compat.XC_MethodHook;
import dev.ryan.tikratu.compat.XposedHelpers;
import dev.ryan.tikratu.utils.Prefs;
import dev.ryan.tikratu.utils.log.ModuleLog;

/**
 * Guardar foto de perfil (Tigrik 2.0.0: byB2.addSaveAvatar + aTpR.save): en la pantalla del
 * avatar ampliado se añade un botón que descarga user_key.getAvatarLarger() a Pictures/TikTok.
 */
public class AvatarSaveBlocker {
    private static final String TAG = "(TikRatu | Avatar): ";
    private static final int MARK = 0x7e0c0001;

    public void block(ClassLoader cl) {
        try {
            XposedHelpers.findAndHookMethod(Activity.class, "onResume", new XC_MethodHook() {
                @Override
                protected void afterHookedMethod(MethodHookParam param) {
                    Activity a = (Activity) param.thisObject;
                    String n = a.getClass().getName();
                    if (!n.endsWith(".EnlargeAvatarActivity") && !n.endsWith(".EnlargeAvatarOptActivity")) return;
                    if (!RuntimeSettings.enabled(Prefs.KEY_SAVE_AVATAR, false)) return;
                    addButton(a);
                }
            });
            ModuleLog.line(TAG + "hooked pantalla de avatar");
        } catch (Throwable t) {
            ModuleLog.line(TAG + "fallo (" + t.getMessage() + ")");
        }
    }

    private static void addButton(final Activity a) {
        ViewGroup content = a.findViewById(android.R.id.content);
        if (content == null || content.getTag(MARK) != null) return;
        content.setTag(MARK, Boolean.TRUE);
        float d = a.getResources().getDisplayMetrics().density;
        TextView b = new TextView(a);
        b.setText("Guardar foto de perfil");
        b.setTextColor(0xFFFFFFFF);
        b.setTextSize(14);
        b.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        b.setGravity(Gravity.CENTER);
        b.setPadding((int) (22 * d), (int) (11 * d), (int) (22 * d), (int) (11 * d));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(0xFFFE2C55);
        bg.setCornerRadius(22 * d);
        b.setBackground(bg);
        b.setOnClickListener(v -> save(a));
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(-2, -2);
        lp.gravity = Gravity.TOP | Gravity.CENTER_HORIZONTAL;
        lp.topMargin = (int) (a.getResources().getDisplayMetrics().heightPixels * 0.74f);
        content.addView(b, lp);
    }

    private static void save(Activity a) {
        String url = null, who = "avatar";
        try {
            Serializable u = a.getIntent().getSerializableExtra("user_key");
            if (u != null) {
                Object model = XposedHelpers.callMethod(u, "getAvatarLarger");
                Object list = model == null ? null : XposedHelpers.callMethod(model, "getUrlList");
                if (list instanceof List && !((List<?>) list).isEmpty()) url = String.valueOf(((List<?>) list).get(0));
                Object id = XposedHelpers.callMethod(u, "getUniqueId");
                if (id != null) who = "@" + id;
            }
        } catch (Throwable ignored) {
        }
        if (url == null) {
            Toast.makeText(a, "No se encontró la foto de perfil", Toast.LENGTH_SHORT).show();
            return;
        }
        final String fUrl = url, fWho = who;
        final ContentResolver cr = a.getContentResolver();
        final Handler ui = new Handler(Looper.getMainLooper());
        new Thread(() -> {
            boolean ok = false;
            try {
                HttpURLConnection c = (HttpURLConnection) new URL(fUrl).openConnection();
                c.setConnectTimeout(8000);
                c.setReadTimeout(15000);
                ByteArrayOutputStream bo = new ByteArrayOutputStream();
                try (InputStream in = c.getInputStream()) {
                    byte[] buf = new byte[8192];
                    int r;
                    while ((r = in.read(buf)) > 0) bo.write(buf, 0, r);
                }
                String mime = fUrl.contains(".webp") ? "image/webp" : fUrl.contains(".png") ? "image/png" : "image/jpeg";
                String ext = mime.substring(6).replace("jpeg", "jpg");
                ContentValues cv = new ContentValues();
                cv.put(MediaStore.Images.Media.DISPLAY_NAME, fWho + "_avatar_" + System.currentTimeMillis() + "." + ext);
                cv.put(MediaStore.Images.Media.MIME_TYPE, mime);
                cv.put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/TikTok");
                Uri uri = cr.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, cv);
                if (uri != null) {
                    try (OutputStream out = cr.openOutputStream(uri)) {
                        out.write(bo.toByteArray());
                        ok = true;
                    }
                }
            } catch (Throwable t) {
                ModuleLog.line(TAG + "fallo al guardar (" + t.getMessage() + ")");
            }
            final boolean saved = ok;
            ui.post(() -> Toast.makeText(a, saved ? "Foto guardada en Imágenes/TikTok" : "No se pudo guardar", Toast.LENGTH_SHORT).show());
        }).start();
    }
}
