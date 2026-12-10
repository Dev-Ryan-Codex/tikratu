package dev.ryan.tikratu;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Intent;
import android.graphics.Typeface;
import android.os.Bundle;
import android.text.SpannableStringBuilder;
import android.text.style.ForegroundColorSpan;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import java.io.File;
import java.nio.file.Files;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/** Registro de parches: lo que TikRatu anotó en la última sesión de TikTok (✓ / ✗ / •). */
public class LogActivity extends AppCompatActivity {

    private static final int GREEN = 0xFF34C759, RED = 0xFFFF453A, GRAY = 0xFF9E9E9E;

    private TextView summary, body, stamp;
    private List<String> lines = new ArrayList<>();

    private int dp(float v) {
        return (int) (v * getResources().getDisplayMetrics().density);
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setTitle(R.string.log_title);
        if (getSupportActionBar() != null) getSupportActionBar().setDisplayHomeAsUpEnabled(true);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(16), dp(12), dp(16), dp(12));

        stamp = new TextView(this);
        stamp.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        stamp.setTextColor(GRAY);
        root.addView(stamp);

        summary = new TextView(this);
        summary.setTextSize(TypedValue.COMPLEX_UNIT_SP, 20);
        summary.setTypeface(Typeface.DEFAULT_BOLD);
        summary.setPadding(0, dp(6), 0, dp(10));
        root.addView(summary);

        LinearLayout actions = new LinearLayout(this);
        actions.setOrientation(LinearLayout.HORIZONTAL);
        actions.addView(button(R.string.log_refresh, () -> load()), weight());
        actions.addView(button(R.string.log_copy, () -> {
            ClipboardManager cm = getSystemService(ClipboardManager.class);
            cm.setPrimaryClip(ClipData.newPlainText("TikRatu", String.join("\n", lines)));
            Toast.makeText(this, R.string.log_copied, Toast.LENGTH_SHORT).show();
        }), weight());
        actions.addView(button(R.string.log_share, () -> startActivity(Intent.createChooser(
                new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, String.join("\n", lines)),
                getString(R.string.log_share)))), weight());
        root.addView(actions);

        ScrollView scroll = new ScrollView(this);
        body = new TextView(this);
        body.setTypeface(Typeface.MONOSPACE);
        body.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f);
        body.setLineSpacing(0, 1.15f);
        body.setTextIsSelectable(true);
        body.setPadding(0, dp(12), 0, dp(12));
        scroll.addView(body);
        root.addView(scroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        TextView legend = new TextView(this);
        legend.setText(R.string.log_legend);
        legend.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        legend.setTextColor(GRAY);
        legend.setGravity(Gravity.CENTER);
        root.addView(legend);

        setContentView(root);
        load();
    }

    private LinearLayout.LayoutParams weight() {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        lp.setMarginEnd(dp(6));
        return lp;
    }

    private Button button(int text, Runnable r) {
        Button b = new Button(this);
        b.setText(text);
        b.setAllCaps(false);
        b.setOnClickListener(v -> r.run());
        return b;
    }

    @Override
    public boolean onSupportNavigateUp() {
        finish();
        return true;
    }

    private void load() {
        File f = LogProvider.file(this);
        lines = new ArrayList<>();
        try {
            if (f.exists()) for (String l : Files.readAllLines(f.toPath())) if (!l.trim().isEmpty()) lines.add(l);
        } catch (Throwable ignored) {
        }
        int ok = 0, bad = 0;
        for (String l : lines) {
            if (l.contains("✓")) ok++;
            if (l.contains("✗")) bad++;
        }
        stamp.setText(f.exists()
                ? getString(R.string.log_last_session, new SimpleDateFormat("d MMM, HH:mm:ss", new Locale("es")).format(new Date(f.lastModified())))
                : getString(R.string.log_none_yet));
        summary.setText(getString(R.string.log_summary, ok, bad));
        summary.setTextColor(bad > 0 ? RED : GREEN);
        if (lines.isEmpty()) {
            body.setText(R.string.log_empty);
            body.setTextColor(GRAY);
            return;
        }
        SpannableStringBuilder sb = new SpannableStringBuilder();
        for (String l : lines) {
            int start = sb.length();
            sb.append(l).append('\n');
            int c = l.contains("✗") ? RED : l.contains("✓") ? GREEN : GRAY;
            sb.setSpan(new ForegroundColorSpan(c), start, sb.length(), 0);
        }
        body.setText(sb);
    }
}
