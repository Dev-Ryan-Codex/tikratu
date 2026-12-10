package dev.ryan.tikratu;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.net.Uri;
import android.os.Binder;
import android.os.ParcelFileDescriptor;

import java.io.File;
import java.io.FileNotFoundException;

/**
 * Recibe el registro de TikRatu desde TikTok (como LogMirrorProvider de Insta Dixxi): da a TikTok
 * un descriptor de escritura sobre {@code files/tiktok.log} de esta app. Solo TikTok puede abrirlo,
 * y solo para escribir.
 */
public class LogProvider extends ContentProvider {

    private static final String[] ALLOWED = {"com.zhiliaoapp.musically", "com.ss.android.ugc.trill"};

    public static File file(Context context) {
        return new File(context.getFilesDir(), "tiktok.log");
    }

    @Override
    public boolean onCreate() {
        return true;
    }

    @Override
    public ParcelFileDescriptor openFile(Uri uri, String mode) throws FileNotFoundException {
        Context ctx = getContext();
        if (ctx == null) throw new SecurityException("sin contexto");
        if (!mode.contains("w")) throw new SecurityException("solo escritura");
        String[] pkgs = ctx.getPackageManager().getPackagesForUid(Binder.getCallingUid());
        boolean ok = false;
        if (pkgs != null) for (String p : pkgs) for (String a : ALLOWED) if (a.equals(p)) ok = true;
        if (!ok) throw new SecurityException("solo TikTok");
        int flags = ParcelFileDescriptor.MODE_WRITE_ONLY | ParcelFileDescriptor.MODE_CREATE
                | (mode.contains("t") ? ParcelFileDescriptor.MODE_TRUNCATE : ParcelFileDescriptor.MODE_APPEND);
        return ParcelFileDescriptor.open(file(ctx), flags);
    }

    @Override public Cursor query(Uri u, String[] p, String s, String[] a, String o) { return null; }
    @Override public String getType(Uri uri) { return "text/plain"; }
    @Override public Uri insert(Uri uri, ContentValues values) { return null; }
    @Override public int delete(Uri uri, String s, String[] a) { return 0; }
    @Override public int update(Uri uri, ContentValues v, String s, String[] a) { return 0; }
}
