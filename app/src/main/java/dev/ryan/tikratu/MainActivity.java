package dev.ryan.tikratu;

import android.app.AlertDialog;
import android.app.TimePickerDialog;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.view.MenuItem;
import android.view.View;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.TextView;
import android.widget.TimePicker;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.google.android.material.navigation.NavigationBarView;
import dev.ryan.tikratu.streak.StreakReminderScheduler;
import dev.ryan.tikratu.ui.FeatureAdapter;
import dev.ryan.tikratu.ui.FeatureItem;
import dev.ryan.tikratu.utils.AppPrefs;
import dev.ryan.tikratu.utils.Prefs;
import dev.ryan.tikratu.utils.StatusChecker;
import java.util.ArrayList;
import java.util.List;

public class MainActivity extends AppCompatActivity {
    private static final String REPO_URL = "https://github.com/Dev-Ryan-Codex/tikratu";
    private static final String[] SPEED_VALUES = {"0.5", "0.75", Prefs.DEFAULT_PLAYBACK_SPEED, "1.25", "1.5", "2.0", "3.0"};
    private static final String TIKTOK_PACKAGE = "com.zhiliaoapp.musically";
    private FeatureAdapter adapter;
    private FeatureItem fontItem;
    private View infoContainer;
    private List<FeatureItem> items;
    private View recyclerFeatures;
    private FeatureItem regionItem;
    private TextView screenTitle;
    private View settingsContainer;
    private FeatureItem speedItem;
    private FeatureItem statusItem;
    private FeatureItem timeItem;
    private int timeItemPosition;
    private List<FeatureItem> allItems;
    private final List<Cat> catalog = new ArrayList<>();
    private Cat current;
    private String query = "";
    private android.widget.ImageView backButton;
    private android.widget.EditText searchBox;

    /** Categoría de la pantalla principal: icono, color, título, descripción y subcategorías. */
    private static final class Cat {
        final String icon, title, desc;
        final int accent;
        final List<String> subTitles = new ArrayList<>();
        final List<List<FeatureItem>> subItems = new ArrayList<>();

        Cat(String icon, int accent, String title, String desc) {
            this.icon = icon;
            this.accent = accent;
            this.title = title;
            this.desc = desc;
        }
    }

        interface OnInput {
        void onInput(String str);
    }

    @Override // androidx.fragment.app.FragmentActivity, androidx.activity.ComponentActivity, androidx.core.app.ComponentActivity, android.app.Activity
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);
        if (Build.VERSION.SDK_INT >= 33) {
            ActivityCompat.requestPermissions(this, new String[]{"android.permission.POST_NOTIFICATIONS"}, 100);
        }
        this.screenTitle = (TextView) findViewById(R.id.tv_screen_title);
        this.recyclerFeatures = findViewById(R.id.recycler_features);
        this.settingsContainer = findViewById(R.id.settings_container);
        this.infoContainer = findViewById(R.id.info_container);
        this.items = new ArrayList<>();
        this.allItems = buildItems();
        buildCatalog();
        RecyclerView recycler = (RecyclerView) this.recyclerFeatures;
        recycler.setLayoutManager(new LinearLayoutManager(this));
        this.adapter = new FeatureAdapter(this.items, this);
        recycler.setAdapter(this.adapter);
        findViewById(R.id.action_repo).setOnClickListener((view) -> onCreateImpl0(view));
        findViewById(R.id.action_log).setOnClickListener((view) -> startActivity(new android.content.Intent(this, LogActivity.class)));
        BottomNavigationView bottomNav = (BottomNavigationView) findViewById(R.id.bottom_nav);
        bottomNav.setOnItemSelectedListener((menuItem) -> onCreateImpl1(menuItem));
        bottomNav.setSelectedItemId(R.id.nav_home);
        this.backButton = findViewById(R.id.btn_back);
        this.backButton.setOnClickListener(v -> showHome());
        this.searchBox = findViewById(R.id.search_box);
        this.searchBox.addTextChangedListener(new android.text.TextWatcher() {
            public void beforeTextChanged(CharSequence c, int a, int b, int d) { }
            public void onTextChanged(CharSequence c, int a, int b, int d) { }
            public void afterTextChanged(android.text.Editable e) {
                query = e.toString().trim();
                if (query.isEmpty()) showHome(); else showSearch(query);
            }
        });
        getOnBackPressedDispatcher().addCallback(this, new androidx.activity.OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                if (current != null || !query.isEmpty()) {
                    searchBox.setText("");
                    showHome();
                } else {
                    finish();
                }
            }
        });
        showHome();
    }

    private void refresh(FeatureItem item) {
        if (item == null || this.adapter == null) return;
        int i = this.items.indexOf(item);
        if (i >= 0) this.adapter.notifyItemChanged(i);
    }

    private FeatureItem findItem(String id) {
        for (FeatureItem it : this.allItems) {
            if (it.type == FeatureItem.Type.HEADER || it.type == FeatureItem.Type.STATUS) continue;
            if (id.equals(it.prefKey) || id.equals(it.title)) return it;
        }
        return null;
    }

    private void sub(Cat c, String title, String... ids) {
        List<FeatureItem> list = new ArrayList<>();
        for (String id : ids) {
            FeatureItem it = findItem(id.startsWith("@") ? getString(getResources().getIdentifier(id.substring(1), "string", getPackageName())) : id);
            if (it != null && !list.contains(it)) list.add(it);
        }
        if (!list.isEmpty()) {
            c.subTitles.add(title);
            c.subItems.add(list);
        }
    }

    private void buildCatalog() {
        Cat c;
        c = new Cat("\uD83D\uDEE1\uFE0F", 0xFF3A2C24, "Privacidad y anuncios", "Anuncios, rastreo y modo fantasma");
        sub(c, "Anuncios", Prefs.KEY_AD_BLOCKER, Prefs.KEY_ADS_ID_BLOCKER, Prefs.KEY_ADS_METADATA_BLOCKER, Prefs.KEY_AD_SIGNALS_BLOCKER);
        sub(c, "Rastreo y privacidad", Prefs.KEY_LOCATION_BLOCKER, Prefs.KEY_URL_SANITIZER_BLOCKER, Prefs.KEY_PRIVACY_NO_WATCH, Prefs.KEY_PRIVACY_NO_SEARCH, Prefs.KEY_SCREEN_CAPTURE_BLOCKER);
        sub(c, "Modo fantasma", Prefs.KEY_GHOST_READ, Prefs.KEY_GHOST_READ_ON_REPLY, Prefs.KEY_GHOST_TYPING, Prefs.KEY_GHOST_VIEWS, Prefs.KEY_GHOST_STORIES, Prefs.KEY_GHOST_LIVE, Prefs.KEY_GHOST_FOLLOWED);
        catalog.add(c);
        c = new Cat("\uD83D\uDCFA", 0xFF2C2A3A, "Feed", "Qué aparece en Para ti y cómo filtrarlo");
        sub(c, "Ocultar en Para ti", Prefs.KEY_HIDE_LIVE, Prefs.KEY_HIDE_STORY, Prefs.KEY_HIDE_SHOP, Prefs.KEY_HIDE_IMAGE, Prefs.KEY_HIDE_PROMOTED_MUSIC, Prefs.KEY_HIDE_AI, Prefs.KEY_HIDE_SERIES, Prefs.KEY_HIDE_SUB_ONLY, Prefs.KEY_HIDE_VERIFIED, Prefs.KEY_HIDE_FILLER, Prefs.KEY_HIDE_SEEN);
        sub(c, "Filtros", "@feature_max_duration_title", "@feature_min_views_title", "@feature_min_likes_title", "@feature_blocklist_title");
        sub(c, "Región", "@feature_region_title", Prefs.KEY_FORCE_REGION, Prefs.KEY_SIM_REGION);
        catalog.add(c);
        c = new Cat("\u25B6\uFE0F", 0xFF243A2E, "Reproducción y calidad", "Velocidad, calidad de vídeo, gestos y audio");
        sub(c, "Reproducción", "@feature_playback_speed_title", Prefs.KEY_REMEMBER_SPEED, Prefs.KEY_STOP_VIDEO_LOOPING, Prefs.KEY_ORIGINAL_AUDIO, Prefs.KEY_SEEKBAR_ALWAYS, Prefs.KEY_REDUCE_STUTTER);
        sub(c, "Calidad", Prefs.KEY_QUALITY_MAX_WIFI, Prefs.KEY_QUALITY_MAX_MOBILE, Prefs.KEY_FORCE_H264, Prefs.KEY_PHOTO_BEST, Prefs.KEY_NO_FORCED_BRIGHTNESS, Prefs.KEY_LIVE_KEEP_QUALITY, Prefs.KEY_QUIC_OFF);
        sub(c, "Gestos", "@feature_gesture_double_title", "@feature_gesture_long_title");
        catalog.add(c);
        c = new Cat("\u2B07\uFE0F", 0xFF24303A, "Descargas", "Sin marca de agua, máxima calidad y más");
        sub(c, "Marca de agua", Prefs.KEY_WATERMARK_BLOCKER, Prefs.KEY_PHOTO_WATERMARK_BLOCKER, Prefs.KEY_NO_AI_WATERMARK);
        sub(c, "Descargas", Prefs.KEY_DOWNLOAD_UNLOCK_BLOCKER, Prefs.KEY_DOWNLOAD_PICKER, Prefs.KEY_DOWNLOAD_TIKWM, Prefs.KEY_DOWNLOAD_HQ, Prefs.KEY_DOWNLOAD_NAMES, Prefs.KEY_SAVE_AVATAR);
        catalog.add(c);
        c = new Cat("\uD83D\uDCAC", 0xFF3A2433, "Comentarios", "Encuestas, horas exactas y filtros");
        sub(c, "Comentarios", Prefs.KEY_POLL_RESULTS, Prefs.KEY_COMMENT_HANDLE, Prefs.KEY_EXACT_COMMENT_TIME, Prefs.KEY_HIDE_TYPING_SUGGEST, Prefs.KEY_COMMENTS_EXPAND, Prefs.KEY_COMMENTS_DANMAKU, Prefs.KEY_COMMENTS_NEW_EMOJI, Prefs.KEY_COMMENTS_NO_SHRINK, Prefs.KEY_COMMENTS_NO_LONGPRESS_EMOJI);
        sub(c, "Ocultar comentarios", "@feature_comment_block_words_title", "@feature_comment_block_users_title");
        catalog.add(c);
        c = new Cat("\u2709\uFE0F", 0xFF2E3A24, "Mensajes y notificaciones", "Chats, bandeja de entrada y rachas");
        sub(c, "Chats", Prefs.KEY_KEEP_UNSENT, Prefs.KEY_MESSAGE_TIMES, Prefs.KEY_READ_TICKS, Prefs.KEY_IM_LIMITS, Prefs.KEY_DM_STICKER_SUGGEST_OFF);
        sub(c, "Bandeja de entrada", Prefs.KEY_HIDE_INBOX_STORIES, Prefs.KEY_INBOX_EXPAND, Prefs.KEY_HIDE_SUGGESTED_ACCOUNTS);
        sub(c, "Notificaciones", Prefs.KEY_DROP_FOLLOW_PUSH, Prefs.KEY_DROP_SUGGESTED_PUSH, Prefs.KEY_NO_PUSH_ASK);
        sub(c, "Rachas", Prefs.KEY_STREAK_AUTO, "@feature_streak_hour_title", Prefs.KEY_STREAK_ENABLED, "@feature_streak_time_title");
        catalog.add(c);
        c = new Cat("\uD83C\uDFA8", 0xFF3A3324, "Apariencia", "Liquid Glass, pestañas, perfil y pantalla");
        sub(c, "Liquid Glass", Prefs.KEY_GLASS_BAR, Prefs.KEY_GLASS_LIQUID, Prefs.KEY_GLASS_IOS, Prefs.KEY_GLASS_TINTED, Prefs.KEY_GLASS_UNDER, Prefs.KEY_GLASS_FILL);
        sub(c, "Pestañas de abajo", Prefs.KEY_TAB_HIDE_FRIENDS, Prefs.KEY_TAB_HIDE_DISCOVER, Prefs.KEY_TAB_HIDE_SHOP, Prefs.KEY_TAB_HIDE_CREATE, Prefs.KEY_TAB_HIDE_INBOX);
        sub(c, "Pestañas de arriba", Prefs.KEY_TOPTAB_HIDE_LIVE, Prefs.KEY_TOPTAB_HIDE_FRIENDS, Prefs.KEY_TOPTAB_HIDE_FOLLOWING, Prefs.KEY_TOPTAB_HIDE_EXTRAS);
        sub(c, "Pantalla", Prefs.KEY_HIDE_SYSTEM_BARS, "@feature_font_style_title", Prefs.KEY_EXACT_COUNTS, Prefs.KEY_EXACT_POST_TIME, Prefs.KEY_EXACT_TIME_SECONDS);
        sub(c, "Perfil", Prefs.KEY_FOLLOW_STATUS, Prefs.KEY_COPY_PROFILE, Prefs.KEY_PROFILE_HIDE_VIEWS, Prefs.KEY_PROFILE_HIDE_ADD_FRIENDS, Prefs.KEY_HIDE_MENU_BALANCE, Prefs.KEY_HIDE_MENU_MINIS);
        sub(c, "Ocultar elementos", Prefs.KEY_HIDE_PROMOS, Prefs.KEY_HIDE_TAKO_AI, Prefs.KEY_HIDE_PENDANT, Prefs.KEY_HIDE_SEARCH_SUGGEST, Prefs.KEY_FAV_NO_LONGPRESS);
        catalog.add(c);
        c = new Cat("\u270B", 0xFF33243A, "Toques y cuenta", "Confirmaciones e inicio de sesión");
        sub(c, "Confirmar toques", Prefs.KEY_CONFIRM_FOLLOW, Prefs.KEY_CONFIRM_LIKE, Prefs.KEY_CONFIRM_REPOST, Prefs.KEY_CONFIRM_SHARE);
        sub(c, "Cuenta e inicio de sesión", Prefs.KEY_DISABLE_LOGIN, Prefs.KEY_HIDE_CAPTCHA, Prefs.KEY_GOOGLE_LOGIN_FIX);
        catalog.add(c);
        c = new Cat("\uD83E\uDDEA", 0xFF24353A, "Avanzado", "Experimentos internos de TikTok");
        sub(c, "Experimentos de TikTok", Prefs.KEY_FLAGS_ENGINE, Prefs.KEY_FLAGS_DEFAULTS, Prefs.KEY_UPLOAD_ORIGINAL);
        catalog.add(c);
        // Lo que no esté en ninguna categoría va a "Otros" (nada se pierde).
        List<FeatureItem> used = new ArrayList<>();
        for (Cat k : catalog) for (List<FeatureItem> l : k.subItems) used.addAll(l);
        List<FeatureItem> rest = new ArrayList<>();
        for (FeatureItem it : this.allItems) {
            if (it.type == FeatureItem.Type.HEADER || it.type == FeatureItem.Type.STATUS || used.contains(it)) continue;
            rest.add(it);
        }
        if (!rest.isEmpty()) {
            c = new Cat("\u2699\uFE0F", 0xFF2B2B2B, "Otros", "Más ajustes");
            c.subTitles.add("Otros");
            c.subItems.add(rest);
            catalog.add(c);
        }
    }

    private String subtitleFor(Cat c) {
        int total = 0, on = 0;
        for (List<FeatureItem> l : c.subItems) for (FeatureItem it : l) {
            total++;
            if (it.type == FeatureItem.Type.SWITCH && AppPrefs.getBoolean(this, it.prefKey, it.defaultValue)) on++;
        }
        return c.desc + "\n" + total + " opciones · " + on + " activas";
    }

    private void showHome() {
        this.current = null;
        this.items.clear();
        this.items.add(this.statusItem);
        for (final Cat c : catalog) {
            this.items.add(FeatureItem.category(c.icon, c.accent, c.title, subtitleFor(c), () -> showCategory(c)));
        }
        this.adapter.notifyDataSetChanged();
        this.screenTitle.setText(R.string.app_name);
        this.backButton.setVisibility(View.GONE);
        this.searchBox.setVisibility(View.VISIBLE);
        ((RecyclerView) this.recyclerFeatures).scrollToPosition(0);
    }

    private void showCategory(Cat c) {
        this.current = c;
        this.items.clear();
        for (int i = 0; i < c.subTitles.size(); i++) {
            this.items.add(FeatureItem.header(c.subTitles.get(i)));
            this.items.addAll(c.subItems.get(i));
        }
        this.adapter.notifyDataSetChanged();
        this.screenTitle.setText(c.title);
        this.backButton.setVisibility(View.VISIBLE);
        this.searchBox.setVisibility(View.GONE);
        ((RecyclerView) this.recyclerFeatures).scrollToPosition(0);
    }

    private void showSearch(String q) {
        this.current = null;
        String needle = q.toLowerCase(java.util.Locale.ROOT);
        this.items.clear();
        for (Cat c : catalog) {
            boolean header = false;
            for (List<FeatureItem> l : c.subItems) for (FeatureItem it : l) {
                String hay = ((it.title == null ? "" : it.title) + " " + (it.description == null ? "" : it.description)).toLowerCase(java.util.Locale.ROOT);
                if (!hay.contains(needle)) continue;
                if (!header) { this.items.add(FeatureItem.header(c.title)); header = true; }
                this.items.add(it);
            }
        }
        if (this.items.isEmpty()) this.items.add(FeatureItem.header("Sin resultados"));
        this.adapter.notifyDataSetChanged();
        this.backButton.setVisibility(View.VISIBLE);
    }

        public void onCreateImpl0(View v) {
        startActivity(new Intent("android.intent.action.VIEW", Uri.parse(REPO_URL)));
    }

        public boolean onCreateImpl1(MenuItem item) {
        int id = item.getItemId();
        if (id == R.id.nav_home) {
            showTab(this.recyclerFeatures, R.string.app_name);
            if (this.adapter != null && this.backButton != null) {
                this.searchBox.setText("");
                showHome();
            }
            return true;
        }
        if (id == R.id.nav_settings) {
            showTab(this.settingsContainer, R.string.nav_settings);
            return true;
        }
        if (id == R.id.nav_info) {
            showTab(this.infoContainer, R.string.nav_info);
            return true;
        }
        return true;
    }

    @Override // androidx.fragment.app.FragmentActivity, android.app.Activity
    protected void onResume() {
        super.onResume();
        refreshStatus();
        dev.ryan.tikratu.streak.StreakAutoScheduler.schedule(this);
    }

    private void refreshStatus() {
        String str;
        if (this.statusItem == null || this.adapter == null) {
            return;
        }
        FeatureItem featureItem = this.statusItem;
        if (StatusChecker.isModuleActive(this)) {
            str = "Módulo activo (LSPosed lo está cargando)";
        } else {
            str = "Módulo inactivo — activalo en LSPosed Manager";
        }
        featureItem.statusModule = str;
        this.statusItem.statusVersion = getTikTokVersionLabel();
        refresh(this.statusItem);
    }

    private void showTab(View toShow, int titleRes) {
        if (this.searchBox != null) this.searchBox.setVisibility(toShow == this.recyclerFeatures ? View.VISIBLE : View.GONE);
        if (this.backButton != null && toShow != this.recyclerFeatures) this.backButton.setVisibility(View.GONE);
        this.recyclerFeatures.setVisibility(toShow == this.recyclerFeatures ? 0 : 8);
        this.settingsContainer.setVisibility(toShow == this.settingsContainer ? 0 : 8);
        this.infoContainer.setVisibility(toShow != this.infoContainer ? 8 : 0);
        this.screenTitle.setText(titleRes);
    }

    private List<FeatureItem> buildItems() {
        String str;
        List<FeatureItem> list = new ArrayList<>();
        if (StatusChecker.isModuleActive(this)) {
            str = "Módulo activo (LSPosed lo está cargando)";
        } else {
            str = "Módulo inactivo — activalo en LSPosed Manager";
        }
        this.statusItem = FeatureItem.status(str, getTikTokVersionLabel(), () -> openTikTok());
        list.add(this.statusItem);
        list.add(FeatureItem.header(getString(R.string.section_ads)));
        list.add(FeatureItem.toggle(getString(R.string.feature_ad_blocker_title), getString(R.string.feature_ad_blocker_desc), Prefs.KEY_AD_BLOCKER, true));
        list.add(FeatureItem.toggle(getString(R.string.feature_ads_id_title), getString(R.string.feature_ads_id_desc), Prefs.KEY_ADS_ID_BLOCKER, true));
        list.add(FeatureItem.toggle(getString(R.string.feature_ads_metadata_title), getString(R.string.feature_ads_metadata_desc), Prefs.KEY_ADS_METADATA_BLOCKER, true));
        list.add(FeatureItem.toggle(getString(R.string.feature_location_title), getString(R.string.feature_location_desc), Prefs.KEY_LOCATION_BLOCKER, true));
        list.add(FeatureItem.toggle(getString(R.string.feature_ad_signals_title), getString(R.string.feature_ad_signals_desc), Prefs.KEY_AD_SIGNALS_BLOCKER, true));
        list.add(FeatureItem.toggle(getString(R.string.feature_url_sanitizer_title), getString(R.string.feature_url_sanitizer_desc), Prefs.KEY_URL_SANITIZER_BLOCKER, true));
        list.add(FeatureItem.header(getString(R.string.section_feed)));
        list.add(FeatureItem.toggle(getString(R.string.feature_hide_live_title), getString(R.string.feature_hide_live_desc), Prefs.KEY_HIDE_LIVE, false));
        list.add(FeatureItem.toggle(getString(R.string.feature_hide_story_title), getString(R.string.feature_hide_story_desc), Prefs.KEY_HIDE_STORY, false));
        list.add(FeatureItem.toggle(getString(R.string.feature_hide_shop_title), getString(R.string.feature_hide_shop_desc), Prefs.KEY_HIDE_SHOP, false));
        list.add(FeatureItem.toggle(getString(R.string.feature_hide_image_title), getString(R.string.feature_hide_image_desc), Prefs.KEY_HIDE_IMAGE, false));
        list.add(FeatureItem.toggle(getString(R.string.feature_hide_music_title), getString(R.string.feature_hide_music_desc), Prefs.KEY_HIDE_PROMOTED_MUSIC, false));
        list.add(numberAction(R.string.feature_max_duration_title, Prefs.KEY_MAX_DURATION_SEC, 0L));
        list.add(numberAction(R.string.feature_min_views_title, Prefs.KEY_MIN_VIEWS, 0L));
        list.add(numberAction(R.string.feature_min_likes_title, Prefs.KEY_MIN_LIKES, 0L));
        list.add(textAction(R.string.feature_blocklist_title, Prefs.KEY_CAPTION_BLOCKLIST, ""));
        list.add(FeatureItem.toggle(getString(R.string.feature_stop_loop_title), getString(R.string.feature_stop_loop_desc), Prefs.KEY_STOP_VIDEO_LOOPING, false));
        list.add(FeatureItem.header(getString(R.string.section_media)));
        list.add(FeatureItem.toggle(getString(R.string.feature_watermark_title), getString(R.string.feature_watermark_desc), Prefs.KEY_WATERMARK_BLOCKER, true));
        list.add(FeatureItem.toggle(getString(R.string.feature_photo_watermark_title), getString(R.string.feature_photo_watermark_desc), Prefs.KEY_PHOTO_WATERMARK_BLOCKER, true));
        list.add(FeatureItem.toggle(getString(R.string.feature_download_unlock_title), getString(R.string.feature_download_unlock_desc), Prefs.KEY_DOWNLOAD_UNLOCK_BLOCKER, true));
        list.add(FeatureItem.toggle(getString(R.string.feature_download_picker_title), getString(R.string.feature_download_picker_desc), Prefs.KEY_DOWNLOAD_PICKER, true));
        list.add(FeatureItem.toggle(getString(R.string.feature_download_tikwm_title), getString(R.string.feature_download_tikwm_desc), Prefs.KEY_DOWNLOAD_TIKWM, true));
        list.add(FeatureItem.toggle(getString(R.string.feature_download_hq_title), getString(R.string.feature_download_hq_desc), Prefs.KEY_DOWNLOAD_HQ, false));
        list.add(FeatureItem.toggle(getString(R.string.feature_no_ai_watermark_title), getString(R.string.feature_no_ai_watermark_desc), Prefs.KEY_NO_AI_WATERMARK, false));
        list.add(FeatureItem.toggle(getString(R.string.feature_download_names_title), getString(R.string.feature_download_names_desc), Prefs.KEY_DOWNLOAD_NAMES, false));
        list.add(FeatureItem.toggle(getString(R.string.feature_save_avatar_title), getString(R.string.feature_save_avatar_desc), Prefs.KEY_SAVE_AVATAR, false));
        list.add(FeatureItem.header(getString(R.string.section_ui)));
        list.add(FeatureItem.toggle(getString(R.string.feature_hide_tako_title), getString(R.string.feature_hide_tako_desc), Prefs.KEY_HIDE_TAKO_AI, false));
        list.add(FeatureItem.toggle(getString(R.string.feature_screen_capture_title), getString(R.string.feature_screen_capture_desc), Prefs.KEY_SCREEN_CAPTURE_BLOCKER, false));
        list.add(FeatureItem.toggle(getString(R.string.feature_disable_login_title), getString(R.string.feature_disable_login_desc), Prefs.KEY_DISABLE_LOGIN, false));
        list.add(FeatureItem.toggle(getString(R.string.feature_hide_pendant_title), getString(R.string.feature_hide_pendant_desc), Prefs.KEY_HIDE_PENDANT, false));
        list.add(FeatureItem.toggle(getString(R.string.feature_hide_captcha_title), getString(R.string.feature_hide_captcha_desc), Prefs.KEY_HIDE_CAPTCHA, false));
        list.add(FeatureItem.toggle(getString(R.string.feature_google_login_title), getString(R.string.feature_google_login_desc), Prefs.KEY_GOOGLE_LOGIN_FIX, false));
        this.fontItem = FeatureItem.action(getString(R.string.feature_font_style_title), getString(R.string.feature_font_style_desc), currentFontLabel(), () -> showFontPicker());
        list.add(this.fontItem);
        this.speedItem = FeatureItem.action(getString(R.string.feature_playback_speed_title), getString(R.string.feature_playback_speed_desc), currentSpeedLabel(), () -> showSpeedPicker());
        list.add(this.speedItem);
        list.add(FeatureItem.header(getString(R.string.section_glass)));
        list.add(FeatureItem.toggle(getString(R.string.feature_glass_bar_title), getString(R.string.feature_glass_bar_desc), Prefs.KEY_GLASS_BAR, true));
        list.add(FeatureItem.toggle(getString(R.string.feature_glass_liquid_title), getString(R.string.feature_glass_liquid_desc), Prefs.KEY_GLASS_LIQUID, true));
        list.add(FeatureItem.toggle(getString(R.string.feature_glass_ios_title), getString(R.string.feature_glass_ios_desc), Prefs.KEY_GLASS_IOS, false));
        list.add(FeatureItem.toggle(getString(R.string.feature_glass_tinted_title), getString(R.string.feature_glass_tinted_desc), Prefs.KEY_GLASS_TINTED, false));
        list.add(FeatureItem.toggle(getString(R.string.feature_glass_under_title), getString(R.string.feature_glass_under_desc), Prefs.KEY_GLASS_UNDER, false));
        list.add(FeatureItem.toggle(getString(R.string.feature_glass_fill_title), getString(R.string.feature_glass_fill_desc), Prefs.KEY_GLASS_FILL, false));
        list.add(FeatureItem.header(getString(R.string.section_gestures)));
        String[] gestureDouble = {"Me gusta (TikTok)", "Nada", "Copiar enlace del vídeo", "Copiar ID del vídeo"};
        String[] gestureLong = {"Menú de TikTok", "Nada", "Copiar enlace del vídeo", "Copiar ID del vídeo"};
        list.add(choiceAction(R.string.feature_gesture_double_title, Prefs.KEY_GESTURE_DOUBLE, gestureDouble));
        list.add(choiceAction(R.string.feature_gesture_long_title, Prefs.KEY_GESTURE_LONG, gestureLong));
        list.add(FeatureItem.header(getString(R.string.section_tabs)));
        list.add(FeatureItem.toggle(getString(R.string.feature_tab_hide_friends_title), getString(R.string.feature_tab_hide_friends_desc), Prefs.KEY_TAB_HIDE_FRIENDS, false));
        list.add(FeatureItem.toggle(getString(R.string.feature_tab_hide_discover_title), getString(R.string.feature_tab_hide_discover_desc), Prefs.KEY_TAB_HIDE_DISCOVER, false));
        list.add(FeatureItem.toggle(getString(R.string.feature_tab_hide_shop_title), getString(R.string.feature_tab_hide_shop_desc), Prefs.KEY_TAB_HIDE_SHOP, false));
        list.add(FeatureItem.toggle(getString(R.string.feature_tab_hide_create_title), getString(R.string.feature_tab_hide_create_desc), Prefs.KEY_TAB_HIDE_CREATE, false));
        list.add(FeatureItem.toggle(getString(R.string.feature_tab_hide_inbox_title), getString(R.string.feature_tab_hide_inbox_desc), Prefs.KEY_TAB_HIDE_INBOX, false));
        list.add(FeatureItem.toggle(getString(R.string.feature_toptab_hide_live_title), getString(R.string.feature_toptab_hide_live_desc), Prefs.KEY_TOPTAB_HIDE_LIVE, false));
        list.add(FeatureItem.toggle(getString(R.string.feature_toptab_hide_friends_title), getString(R.string.feature_toptab_hide_friends_desc), Prefs.KEY_TOPTAB_HIDE_FRIENDS, false));
        list.add(FeatureItem.toggle(getString(R.string.feature_toptab_hide_following_title), getString(R.string.feature_toptab_hide_following_desc), Prefs.KEY_TOPTAB_HIDE_FOLLOWING, false));
        list.add(FeatureItem.toggle(getString(R.string.feature_toptab_hide_extras_title), getString(R.string.feature_toptab_hide_extras_desc), Prefs.KEY_TOPTAB_HIDE_EXTRAS, false));
        list.add(FeatureItem.header(getString(R.string.section_streaks)));
        list.add(FeatureItem.toggle(getString(R.string.feature_streak_auto_title), getString(R.string.feature_streak_auto_desc), Prefs.KEY_STREAK_AUTO, false, (z) -> dev.ryan.tikratu.streak.StreakAutoScheduler.schedule(this)));
        String[] hours = new String[24];
        for (int h = 0; h < 24; h++) hours[h] = String.format(java.util.Locale.ROOT, "%02d:00", h);
        list.add(choiceAction(R.string.feature_streak_hour_title, Prefs.KEY_STREAK_AUTO_HOUR, hours));
        list.add(FeatureItem.header(getString(R.string.section_ghost)));
        list.add(FeatureItem.toggle(getString(R.string.feature_ghost_read_title), getString(R.string.feature_ghost_read_desc), Prefs.KEY_GHOST_READ, false));
        list.add(FeatureItem.toggle(getString(R.string.feature_ghost_read_on_reply_title), getString(R.string.feature_ghost_read_on_reply_desc), Prefs.KEY_GHOST_READ_ON_REPLY, false));
        list.add(FeatureItem.toggle(getString(R.string.feature_ghost_typing_title), getString(R.string.feature_ghost_typing_desc), Prefs.KEY_GHOST_TYPING, false));
        list.add(FeatureItem.toggle(getString(R.string.feature_ghost_views_title), getString(R.string.feature_ghost_views_desc), Prefs.KEY_GHOST_VIEWS, false));
        list.add(FeatureItem.toggle(getString(R.string.feature_ghost_stories_title), getString(R.string.feature_ghost_stories_desc), Prefs.KEY_GHOST_STORIES, false));
        list.add(FeatureItem.toggle(getString(R.string.feature_ghost_live_title), getString(R.string.feature_ghost_live_desc), Prefs.KEY_GHOST_LIVE, false));
        list.add(FeatureItem.toggle(getString(R.string.feature_ghost_followed_title), getString(R.string.feature_ghost_followed_desc), Prefs.KEY_GHOST_FOLLOWED, false));
        list.add(FeatureItem.header(getString(R.string.section_confirm)));
        list.add(FeatureItem.toggle(getString(R.string.feature_confirm_follow_title), getString(R.string.feature_confirm_follow_desc), Prefs.KEY_CONFIRM_FOLLOW, false));
        list.add(FeatureItem.toggle(getString(R.string.feature_confirm_like_title), getString(R.string.feature_confirm_like_desc), Prefs.KEY_CONFIRM_LIKE, false));
        list.add(FeatureItem.toggle(getString(R.string.feature_confirm_repost_title), getString(R.string.feature_confirm_repost_desc), Prefs.KEY_CONFIRM_REPOST, false));
        list.add(FeatureItem.toggle(getString(R.string.feature_confirm_share_title), getString(R.string.feature_confirm_share_desc), Prefs.KEY_CONFIRM_SHARE, false));
        list.add(FeatureItem.header(getString(R.string.section_foryou)));
        list.add(FeatureItem.toggle(getString(R.string.feature_hide_ai_title), getString(R.string.feature_hide_ai_desc), Prefs.KEY_HIDE_AI, false));
        list.add(FeatureItem.toggle(getString(R.string.feature_hide_series_title), getString(R.string.feature_hide_series_desc), Prefs.KEY_HIDE_SERIES, false));
        list.add(FeatureItem.toggle(getString(R.string.feature_hide_sub_only_title), getString(R.string.feature_hide_sub_only_desc), Prefs.KEY_HIDE_SUB_ONLY, false));
        list.add(FeatureItem.toggle(getString(R.string.feature_hide_verified_title), getString(R.string.feature_hide_verified_desc), Prefs.KEY_HIDE_VERIFIED, false));
        list.add(FeatureItem.toggle(getString(R.string.feature_hide_filler_title), getString(R.string.feature_hide_filler_desc), Prefs.KEY_HIDE_FILLER, false));
        list.add(FeatureItem.toggle(getString(R.string.feature_hide_seen_title), getString(R.string.feature_hide_seen_desc), Prefs.KEY_HIDE_SEEN, false));
        list.add(FeatureItem.header(getString(R.string.section_dates)));
        list.add(FeatureItem.toggle(getString(R.string.feature_exact_post_time_title), getString(R.string.feature_exact_post_time_desc), Prefs.KEY_EXACT_POST_TIME, false));
        list.add(FeatureItem.toggle(getString(R.string.feature_exact_time_seconds_title), getString(R.string.feature_exact_time_seconds_desc), Prefs.KEY_EXACT_TIME_SECONDS, false));
        list.add(FeatureItem.toggle(getString(R.string.feature_exact_comment_time_title), getString(R.string.feature_exact_comment_time_desc), Prefs.KEY_EXACT_COMMENT_TIME, false));
        list.add(FeatureItem.header(getString(R.string.section_extras)));
        list.add(FeatureItem.toggle(getString(R.string.feature_original_audio_title), getString(R.string.feature_original_audio_desc), Prefs.KEY_ORIGINAL_AUDIO, false));
        list.add(FeatureItem.toggle(getString(R.string.feature_remember_speed_title), getString(R.string.feature_remember_speed_desc), Prefs.KEY_REMEMBER_SPEED, false));
        list.add(FeatureItem.toggle(getString(R.string.feature_seekbar_always_title), getString(R.string.feature_seekbar_always_desc), Prefs.KEY_SEEKBAR_ALWAYS, false));
        list.add(FeatureItem.toggle(getString(R.string.feature_hide_system_bars_title), getString(R.string.feature_hide_system_bars_desc), Prefs.KEY_HIDE_SYSTEM_BARS, false));
        list.add(FeatureItem.toggle(getString(R.string.feature_exact_counts_title), getString(R.string.feature_exact_counts_desc), Prefs.KEY_EXACT_COUNTS, false));
        list.add(FeatureItem.toggle(getString(R.string.feature_no_forced_brightness_title), getString(R.string.feature_no_forced_brightness_desc), Prefs.KEY_NO_FORCED_BRIGHTNESS, false));
        list.add(FeatureItem.toggle(getString(R.string.feature_privacy_no_watch_title), getString(R.string.feature_privacy_no_watch_desc), Prefs.KEY_PRIVACY_NO_WATCH, false));
        list.add(FeatureItem.toggle(getString(R.string.feature_privacy_no_search_title), getString(R.string.feature_privacy_no_search_desc), Prefs.KEY_PRIVACY_NO_SEARCH, false));
        list.add(FeatureItem.toggle(getString(R.string.feature_quic_off_title), getString(R.string.feature_quic_off_desc), Prefs.KEY_QUIC_OFF, false));
        list.add(FeatureItem.toggle(getString(R.string.feature_quality_max_wifi_title), getString(R.string.feature_quality_max_wifi_desc), Prefs.KEY_QUALITY_MAX_WIFI, false));
        list.add(FeatureItem.toggle(getString(R.string.feature_quality_max_mobile_title), getString(R.string.feature_quality_max_mobile_desc), Prefs.KEY_QUALITY_MAX_MOBILE, false));
        list.add(FeatureItem.toggle(getString(R.string.feature_force_h264_title), getString(R.string.feature_force_h264_desc), Prefs.KEY_FORCE_H264, false));
        list.add(FeatureItem.header(getString(R.string.section_profile_inbox)));
        list.add(FeatureItem.toggle(getString(R.string.feature_profile_hide_views_title), getString(R.string.feature_profile_hide_views_desc), Prefs.KEY_PROFILE_HIDE_VIEWS, false));
        list.add(FeatureItem.toggle(getString(R.string.feature_profile_hide_add_friends_title), getString(R.string.feature_profile_hide_add_friends_desc), Prefs.KEY_PROFILE_HIDE_ADD_FRIENDS, false));
        list.add(FeatureItem.toggle(getString(R.string.feature_follow_status_title), getString(R.string.feature_follow_status_desc), Prefs.KEY_FOLLOW_STATUS, false));
        list.add(FeatureItem.toggle(getString(R.string.feature_copy_profile_title), getString(R.string.feature_copy_profile_desc), Prefs.KEY_COPY_PROFILE, false));
        list.add(FeatureItem.toggle(getString(R.string.feature_hide_promos_title), getString(R.string.feature_hide_promos_desc), Prefs.KEY_HIDE_PROMOS, false));
        list.add(FeatureItem.toggle(getString(R.string.feature_hide_menu_balance_title), getString(R.string.feature_hide_menu_balance_desc), Prefs.KEY_HIDE_MENU_BALANCE, false));
        list.add(FeatureItem.toggle(getString(R.string.feature_hide_menu_minis_title), getString(R.string.feature_hide_menu_minis_desc), Prefs.KEY_HIDE_MENU_MINIS, false));
        list.add(FeatureItem.toggle(getString(R.string.feature_hide_inbox_stories_title), getString(R.string.feature_hide_inbox_stories_desc), Prefs.KEY_HIDE_INBOX_STORIES, false));
        list.add(FeatureItem.toggle(getString(R.string.feature_inbox_expand_title), getString(R.string.feature_inbox_expand_desc), Prefs.KEY_INBOX_EXPAND, false));
        list.add(FeatureItem.toggle(getString(R.string.feature_hide_suggested_accounts_title), getString(R.string.feature_hide_suggested_accounts_desc), Prefs.KEY_HIDE_SUGGESTED_ACCOUNTS, false));
        list.add(FeatureItem.toggle(getString(R.string.feature_keep_unsent_title), getString(R.string.feature_keep_unsent_desc), Prefs.KEY_KEEP_UNSENT, false));
        list.add(FeatureItem.toggle(getString(R.string.feature_message_times_title), getString(R.string.feature_message_times_desc), Prefs.KEY_MESSAGE_TIMES, false));
        list.add(FeatureItem.toggle(getString(R.string.feature_read_ticks_title), getString(R.string.feature_read_ticks_desc), Prefs.KEY_READ_TICKS, false));
        list.add(FeatureItem.toggle(getString(R.string.feature_im_limits_title), getString(R.string.feature_im_limits_desc), Prefs.KEY_IM_LIMITS, false));
        list.add(FeatureItem.toggle(getString(R.string.feature_drop_follow_push_title), getString(R.string.feature_drop_follow_push_desc), Prefs.KEY_DROP_FOLLOW_PUSH, false));
        list.add(FeatureItem.toggle(getString(R.string.feature_drop_suggested_push_title), getString(R.string.feature_drop_suggested_push_desc), Prefs.KEY_DROP_SUGGESTED_PUSH, false));
        list.add(FeatureItem.toggle(getString(R.string.feature_no_push_ask_title), getString(R.string.feature_no_push_ask_desc), Prefs.KEY_NO_PUSH_ASK, false));
        list.add(FeatureItem.header(getString(R.string.section_comments_photos)));
        list.add(FeatureItem.toggle(getString(R.string.feature_poll_results_title), getString(R.string.feature_poll_results_desc), Prefs.KEY_POLL_RESULTS, false));
        list.add(FeatureItem.toggle(getString(R.string.feature_hide_typing_suggest_title), getString(R.string.feature_hide_typing_suggest_desc), Prefs.KEY_HIDE_TYPING_SUGGEST, false));
        list.add(FeatureItem.toggle(getString(R.string.feature_comment_handle_title), getString(R.string.feature_comment_handle_desc), Prefs.KEY_COMMENT_HANDLE, false));
        list.add(FeatureItem.toggle(getString(R.string.feature_photo_best_title), getString(R.string.feature_photo_best_desc), Prefs.KEY_PHOTO_BEST, false));
        list.add(textAction(R.string.feature_comment_block_words_title, Prefs.KEY_COMMENT_BLOCK_WORDS, ""));
        list.add(textAction(R.string.feature_comment_block_users_title, Prefs.KEY_COMMENT_BLOCK_USERS, ""));
        list.add(FeatureItem.toggle(getString(R.string.feature_live_keep_quality_title), getString(R.string.feature_live_keep_quality_desc), Prefs.KEY_LIVE_KEEP_QUALITY, false));
        list.add(FeatureItem.header(getString(R.string.section_flags)));
        list.add(FeatureItem.toggle(getString(R.string.feature_flags_engine_title), getString(R.string.feature_flags_engine_desc), Prefs.KEY_FLAGS_ENGINE, true));
        list.add(FeatureItem.toggle(getString(R.string.feature_flags_defaults_title), getString(R.string.feature_flags_defaults_desc), Prefs.KEY_FLAGS_DEFAULTS, true));
        list.add(FeatureItem.toggle(getString(R.string.feature_upload_original_title), getString(R.string.feature_upload_original_desc), Prefs.KEY_UPLOAD_ORIGINAL, false));
        list.add(FeatureItem.toggle(getString(R.string.feature_dm_sticker_suggest_off_title), getString(R.string.feature_dm_sticker_suggest_off_desc), Prefs.KEY_DM_STICKER_SUGGEST_OFF, false));
        list.add(FeatureItem.toggle(getString(R.string.feature_hide_search_suggest_title), getString(R.string.feature_hide_search_suggest_desc), Prefs.KEY_HIDE_SEARCH_SUGGEST, false));
        list.add(FeatureItem.toggle(getString(R.string.feature_reduce_stutter_title), getString(R.string.feature_reduce_stutter_desc), Prefs.KEY_REDUCE_STUTTER, false));
        list.add(FeatureItem.toggle(getString(R.string.feature_comments_expand_title), getString(R.string.feature_comments_expand_desc), Prefs.KEY_COMMENTS_EXPAND, false));
        list.add(FeatureItem.toggle(getString(R.string.feature_comments_danmaku_title), getString(R.string.feature_comments_danmaku_desc), Prefs.KEY_COMMENTS_DANMAKU, false));
        list.add(FeatureItem.toggle(getString(R.string.feature_comments_new_emoji_title), getString(R.string.feature_comments_new_emoji_desc), Prefs.KEY_COMMENTS_NEW_EMOJI, false));
        list.add(FeatureItem.toggle(getString(R.string.feature_comments_no_shrink_title), getString(R.string.feature_comments_no_shrink_desc), Prefs.KEY_COMMENTS_NO_SHRINK, false));
        list.add(FeatureItem.toggle(getString(R.string.feature_comments_no_longpress_emoji_title), getString(R.string.feature_comments_no_longpress_emoji_desc), Prefs.KEY_COMMENTS_NO_LONGPRESS_EMOJI, false));
        list.add(FeatureItem.toggle(getString(R.string.feature_fav_no_longpress_title), getString(R.string.feature_fav_no_longpress_desc), Prefs.KEY_FAV_NO_LONGPRESS, false));
        list.add(FeatureItem.header(getString(R.string.section_region)));
        this.regionItem = FeatureItem.action(getString(R.string.feature_region_title), getString(R.string.feature_region_desc), currentRegionLabel(), () -> showRegionPicker());
        list.add(this.regionItem);
        list.add(FeatureItem.toggle(getString(R.string.feature_force_region_title), getString(R.string.feature_force_region_desc), Prefs.KEY_FORCE_REGION, false));
        list.add(FeatureItem.toggle(getString(R.string.feature_sim_region_title), getString(R.string.feature_sim_region_desc), Prefs.KEY_SIM_REGION, false));
        list.add(FeatureItem.header(getString(R.string.section_streak)));
        list.add(FeatureItem.toggle(getString(R.string.feature_streak_title), getString(R.string.feature_streak_desc), Prefs.KEY_STREAK_ENABLED, false, (z) -> buildItemsImpl2(z)));
        int hour = StreakReminderScheduler.getHour(this);
        int minute = StreakReminderScheduler.getMinute(this);
        this.timeItem = FeatureItem.action(getString(R.string.feature_streak_time_title), getString(R.string.feature_streak_time_desc), String.format("%02d:%02d", Integer.valueOf(hour), Integer.valueOf(minute)), () -> showTimePicker());
        list.add(this.timeItem);
        this.timeItemPosition = list.size() - 1;
        return list;
    }

        public void buildItemsImpl2(boolean checked) {
        StreakReminderScheduler.setEnabled(this, checked);
    }

        public void openTikTok() {
        Intent launchIntent = getPackageManager().getLaunchIntentForPackage(TIKTOK_PACKAGE);
        if (launchIntent != null) {
            startActivity(launchIntent);
        } else {
            Toast.makeText(this, R.string.tiktok_not_installed, 0).show();
        }
    }

    private String getTikTokVersionLabel() {
        try {
            PackageInfo info = getPackageManager().getPackageInfo(TIKTOK_PACKAGE, 0);
            long versionCode = info.getLongVersionCode();
            return "TikTok instalado: " + info.versionName + " (" + versionCode + ")";
        } catch (PackageManager.NameNotFoundException e) {
            return getString(R.string.tiktok_not_installed);
        }
    }

    private String numberLabel(long value) {
        return value > 0 ? String.valueOf(value) : getString(R.string.value_disabled);
    }

    private String textLabel(String value) {
        return (value == null || value.trim().isEmpty()) ? getString(R.string.value_disabled) : value;
    }

    private FeatureItem numberAction(final int titleRes, final String key, final long defaultValue) {
        final FeatureItem[] holder = new FeatureItem[1];
        holder[0] = FeatureItem.action(getString(titleRes), numberLabel(AppPrefs.getLong(this, key, defaultValue)), () -> numberActionImpl4(titleRes, key, defaultValue, holder));
        return holder[0];
    }

        public void numberActionImpl4(int titleRes, final String key, long defaultValue, final FeatureItem[] holder) {
        showInputDialog(titleRes, String.valueOf(AppPrefs.getLong(this, key, defaultValue)), 2, (str) -> numberActionImpl3(key, holder, str));
    }

        public void numberActionImpl3(String key, FeatureItem[] holder, String input) {
        long parsed;
        try {
            parsed = input.isEmpty() ? 0L : Long.parseLong(input);
        } catch (NumberFormatException e) {
            parsed = 0;
        }
        AppPrefs.putLong(this, key, Math.max(0L, parsed));
        holder[0].value = numberLabel(Math.max(0L, parsed));
        refresh(holder[0]);
    }

    /** Selector de una opción de una lista; guarda el índice como texto en la clave. */
    private FeatureItem choiceAction(final int titleRes, final String key, final String[] labels) {
        final FeatureItem[] holder = new FeatureItem[1];
        int cur = 0;
        try { cur = Integer.parseInt(AppPrefs.getString(this, key, "0")); } catch (Throwable ignored) { }
        if (cur < 0 || cur >= labels.length) cur = 0;
        holder[0] = FeatureItem.action(getString(titleRes), labels[cur], () -> {
            int checked = 0;
            try { checked = Integer.parseInt(AppPrefs.getString(this, key, "0")); } catch (Throwable ignored) { }
            new AlertDialog.Builder(this).setTitle(titleRes).setSingleChoiceItems(labels, checked, (d, i) -> {
                AppPrefs.putString(this, key, String.valueOf(i));
                dev.ryan.tikratu.streak.StreakAutoScheduler.schedule(this);
                holder[0].value = labels[i];
                refresh(holder[0]);
                d.dismiss();
            }).setNegativeButton(R.string.dialog_cancel, null).show();
        });
        return holder[0];
    }

    private FeatureItem textAction(final int titleRes, final String key, final String defaultValue) {
        final FeatureItem[] holder = new FeatureItem[1];
        holder[0] = FeatureItem.action(getString(titleRes), textLabel(AppPrefs.getString(this, key, defaultValue)), () -> textActionImpl6(titleRes, key, defaultValue, holder));
        return holder[0];
    }

        public void textActionImpl6(int titleRes, final String key, String defaultValue, final FeatureItem[] holder) {
        showInputDialog(titleRes, AppPrefs.getString(this, key, defaultValue), 1, (str) -> textActionImpl5(key, holder, str));
    }

        public void textActionImpl5(String key, FeatureItem[] holder, String input) {
        AppPrefs.putString(this, key, input.trim());
        holder[0].value = textLabel(input);
        refresh(holder[0]);
    }

    private void showInputDialog(int titleRes, String current, int inputType, final OnInput onInput) {
        final EditText input = new EditText(this);
        input.setInputType(inputType);
        if (inputType == 1) {
            input.setHint(R.string.feature_blocklist_hint);
        }
        input.setText("0".equals(current) ? "" : current);
        int pad = (int) (getResources().getDisplayMetrics().density * 20.0f);
        FrameLayout container = new FrameLayout(this);
        container.setPadding(pad, pad / 2, pad, 0);
        container.addView(input);
        new AlertDialog.Builder(this).setTitle(titleRes).setMessage(R.string.feed_filter_note).setView(container).setPositiveButton(R.string.dialog_ok, new DialogInterface.OnClickListener() { // from class: dev.ryan.tikratu.MainActivity$$ExternalSyntheticLambda7
            @Override // android.content.DialogInterface.OnClickListener
            public final void onClick(DialogInterface dialogInterface, int i) {
                onInput.onInput(input.getText().toString());
            }
        }).setNegativeButton(R.string.dialog_cancel, (DialogInterface.OnClickListener) null).show();
    }

    private String currentFontLabel() {
        if (!AppPrefs.getBoolean(this, Prefs.KEY_FONT_STYLE_BLOCKER, false)) {
            return getString(R.string.font_row_default);
        }
        String choice = AppPrefs.getString(this, Prefs.KEY_FONT_CHOICE, "system");
        if (Prefs.FONT_SERIF.equals(choice)) return getString(R.string.font_row_serif);
        if (Prefs.FONT_MONOSPACE.equals(choice)) return getString(R.string.font_row_monospace);
        if (Prefs.FONT_IOS.equals(choice)) return getString(R.string.font_row_ios);
        if (Prefs.FONT_HYPEROS.equals(choice)) return getString(R.string.font_row_hyperos);
        return getString(R.string.font_row_system);
    }

        public void showFontPicker() {
        final String[] choiceKeys = {"default", "system", Prefs.FONT_SERIF, Prefs.FONT_MONOSPACE, Prefs.FONT_IOS, Prefs.FONT_HYPEROS};
        String[] labels = {getString(R.string.font_choice_default), getString(R.string.font_choice_system), getString(R.string.font_choice_serif), getString(R.string.font_choice_monospace), getString(R.string.font_choice_ios), getString(R.string.font_choice_hyperos)};
        boolean enabled = AppPrefs.getBoolean(this, Prefs.KEY_FONT_STYLE_BLOCKER, false);
        String current = enabled ? AppPrefs.getString(this, Prefs.KEY_FONT_CHOICE, "system") : "default";
        int checked = 0;
        for (int i = 0; i < choiceKeys.length; i++) {
            if (choiceKeys[i].equals(current)) {
                checked = i;
                break;
            }
        }
        new AlertDialog.Builder(this).setTitle(R.string.feature_font_style_title).setSingleChoiceItems(labels, checked, (dialogInterface, i2) -> showFontPickerImpl8(choiceKeys, dialogInterface, i2)).setNegativeButton(R.string.dialog_cancel, (DialogInterface.OnClickListener) null).show();
    }

        public void showFontPickerImpl8(String[] choiceKeys, DialogInterface dialog, int which) {
        if ("default".equals(choiceKeys[which])) {
            AppPrefs.putBoolean(this, Prefs.KEY_FONT_STYLE_BLOCKER, false);
        } else {
            AppPrefs.putBoolean(this, Prefs.KEY_FONT_STYLE_BLOCKER, true);
            AppPrefs.putString(this, Prefs.KEY_FONT_CHOICE, choiceKeys[which]);
        }
        this.fontItem.value = currentFontLabel();
        refresh(this.fontItem);
        dialog.dismiss();
    }

    private String currentRegionLabel() {
        String code = AppPrefs.getString(this, Prefs.KEY_REGION_CODE, "");
        if (code == null || code.trim().isEmpty()) {
            return getString(R.string.region_none);
        }
        String[] codes = getResources().getStringArray(R.array.region_codes);
        String[] names = getResources().getStringArray(R.array.region_names);
        for (int i = 0; i < codes.length && i < names.length; i++) {
            if (codes[i].equalsIgnoreCase(code)) {
                return names[i];
            }
        }
        return code.toUpperCase();
    }

        public void showRegionPicker() {
        final String[] codes = getResources().getStringArray(R.array.region_codes);
        String[] names = getResources().getStringArray(R.array.region_names);
        String[] labels = new String[names.length + 1];
        labels[0] = getString(R.string.region_none);
        System.arraycopy(names, 0, labels, 1, names.length);
        String current = AppPrefs.getString(this, Prefs.KEY_REGION_CODE, "");
        int checked = 0;
        if (current != null && !current.trim().isEmpty()) {
            for (int i = 0; i < codes.length; i++) {
                if (codes[i].equalsIgnoreCase(current)) {
                    checked = i + 1;
                    break;
                }
            }
        }
        new AlertDialog.Builder(this).setTitle(R.string.region_dialog_title).setSingleChoiceItems(labels, checked, (dialogInterface, i2) -> showRegionPickerImpl9(codes, dialogInterface, i2)).setNegativeButton(R.string.dialog_cancel, (DialogInterface.OnClickListener) null).show();
    }

        public void showRegionPickerImpl9(String[] codes, DialogInterface dialog, int which) {
        String code = which == 0 ? "" : codes[which - 1];
        AppPrefs.putString(this, Prefs.KEY_REGION_CODE, code);
        this.regionItem.value = currentRegionLabel();
        refresh(this.regionItem);
        dialog.dismiss();
    }

    private String speedLabel(String value) {
        if (value == null || value.trim().equals(Prefs.DEFAULT_PLAYBACK_SPEED)) {
            return getString(R.string.speed_normal);
        }
        return value.trim() + "x";
    }

    private String currentSpeedLabel() {
        return speedLabel(AppPrefs.getString(this, Prefs.KEY_PLAYBACK_SPEED, Prefs.DEFAULT_PLAYBACK_SPEED));
    }

        public void showSpeedPicker() {
        String[] labels = new String[SPEED_VALUES.length];
        for (int i = 0; i < SPEED_VALUES.length; i++) {
            labels[i] = speedLabel(SPEED_VALUES[i]);
        }
        String current = AppPrefs.getString(this, Prefs.KEY_PLAYBACK_SPEED, Prefs.DEFAULT_PLAYBACK_SPEED);
        int checked = 2;
        for (int i2 = 0; i2 < SPEED_VALUES.length; i2++) {
            if (SPEED_VALUES[i2].equals(current)) {
                checked = i2;
                break;
            }
        }
        new AlertDialog.Builder(this).setTitle(R.string.speed_dialog_title).setSingleChoiceItems(labels, checked, (dialogInterface, i3) -> showSpeedPickerImpl10(dialogInterface, i3)).setNegativeButton(R.string.dialog_cancel, (DialogInterface.OnClickListener) null).show();
    }

        public void showSpeedPickerImpl10(DialogInterface dialog, int which) {
        AppPrefs.putString(this, Prefs.KEY_PLAYBACK_SPEED, SPEED_VALUES[which]);
        this.speedItem.value = currentSpeedLabel();
        refresh(this.speedItem);
        dialog.dismiss();
    }

        public void showTimePicker() {
        int hour = StreakReminderScheduler.getHour(this);
        int minute = StreakReminderScheduler.getMinute(this);
        new TimePickerDialog(this, (timePicker, i, i2) -> showTimePickerImpl11(timePicker, i, i2), hour, minute, true).show();
    }

        public void showTimePickerImpl11(TimePicker view, int h, int m) {
        StreakReminderScheduler.setTime(this, h, m);
        this.timeItem.value = String.format("%02d:%02d", Integer.valueOf(h), Integer.valueOf(m));
        refresh(this.timeItem);
    }
}
