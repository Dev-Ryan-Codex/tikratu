package dev.ryan.tikratu.utils.log;

import android.content.Context;
import android.net.Uri;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.ParcelFileDescriptor;

import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

import dev.ryan.tikratu.compat.XposedBridge;

/**
 * Registro del módulo (como el de Insta Dixxi): cada línea va al log de LSPosed y, dentro de
 * TikTok, a un registro de la sesión con hora y marca (✓ hook aplicado, ✗ fallo, • información)
 * que se copia a la app TikRatu por {@code content://dev.ryan.tikratu.log/log} (LogProvider,
 * solo escritura). Las líneas repetidas se anotan una vez; como mucho 600 por sesión.
 */
public final class ModuleLog {
    private ModuleLog() {
    }

    private static final Uri MIRROR = Uri.parse("content://dev.ryan.tikratu.log/log");
    private static final int MAX_LINES = 600;
    private static final List<String> lines = new ArrayList<>();
    private static final Set<String> seen = new HashSet<>();
    private static volatile Context context;
    private static Handler writer;
    private static boolean flushPending;

    /** Activa el registro de la sesión (llamar una vez, con el contexto de TikTok). */
    public static synchronized void start(Context ctx) {
        if (context != null || ctx == null) return;
        context = ctx.getApplicationContext() != null ? ctx.getApplicationContext() : ctx;
        HandlerThread t = new HandlerThread("TikRatuLog");
        t.start();
        writer = new Handler(t.getLooper());
        scheduleFlush();
    }

    public static void line(String message) {
        XposedBridge.log(message);
        record(message);
    }

    private static synchronized void record(String message) {
        if (message == null || lines.size() >= MAX_LINES) return;
        String text = message.replace("(TikRatu | ", "(").replace("(TikRatu): ", "").trim();
        if (!seen.add(text)) return;
        String time = new SimpleDateFormat("HH:mm:ss", Locale.ROOT).format(new Date());
        lines.add(time + "  " + mark(text) + " " + text);
        scheduleFlush();
    }

    /** ✗ fallo, ✓ hook aplicado, • información. */
    static String mark(String m) {
        String l = m.toLowerCase(Locale.ROOT);
        if (l.contains("(normal)")) return "•";
        if (m.contains("❌") || l.contains("error") || l.contains("fallo") || l.contains("falló")
                || l.contains("no se pudo") || l.contains("no existe") || l.contains("not found")
                || l.contains("ningún") || l.contains("ninguno") || l.contains("exception")) return "✗";
        if (m.contains("✅") || l.contains("hooked") || l.contains("neutralizado") || l.contains("desactivado")
                || l.contains("forzado") || l.contains("instalado")) return "✓";
        return "•";
    }

    private static void scheduleFlush() {
        if (writer == null || flushPending) return;
        flushPending = true;
        writer.postDelayed(ModuleLog::flush, 1500);
    }

    /** Reescribe el registro completo en la app TikRatu (si TikTok puede verla). */
    private static void flush() {
        String text;
        synchronized (ModuleLog.class) {
            flushPending = false;
            text = String.join("\n", lines) + "\n";
        }
        Context ctx = context;
        if (ctx == null) return;
        try (ParcelFileDescriptor pfd = ctx.getContentResolver().openFileDescriptor(MIRROR, "wt")) {
            if (pfd == null) return;
            try (FileOutputStream out = new FileOutputStream(pfd.getFileDescriptor())) {
                out.write(text.getBytes(StandardCharsets.UTF_8));
            }
        } catch (Throwable ignored) {
            // La app TikRatu no está instalada o no es visible: queda solo el log de LSPosed.
        }
    }
}
