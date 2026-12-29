package dev.ryan.tikratu.Xposed;

import android.app.Application;
import android.content.Context;
import dev.ryan.tikratu.compat.XC_MethodHook;
import dev.ryan.tikratu.compat.XposedHelpers;
import dev.ryan.tikratu.compat.callbacks.XC_LoadPackage;
import dev.ryan.tikratu.mods.ads.AdBlocker;
import dev.ryan.tikratu.mods.ads.AdSignalsBlocker;
import dev.ryan.tikratu.mods.feed.FeedFilterBlocker;
import dev.ryan.tikratu.mods.interaction.CaptchaBlocker;
import dev.ryan.tikratu.mods.interaction.DisableLoginBlocker;
import dev.ryan.tikratu.mods.interaction.GoogleLoginFixBlocker;
import dev.ryan.tikratu.mods.interaction.PlaybackSpeedBlocker;
import dev.ryan.tikratu.mods.interaction.ScreenCaptureBlocker;
import dev.ryan.tikratu.mods.interaction.StopVideoLoopingBlocker;
import dev.ryan.tikratu.mods.ui.PendantBlocker;
import dev.ryan.tikratu.mods.ui.TakoAiBlocker;
import dev.ryan.tikratu.mods.ui.TranslucentNavBlocker;
import dev.ryan.tikratu.mods.media.DownloadUnlockBlocker;
import dev.ryan.tikratu.mods.media.PhotoWatermarkBlocker;
import dev.ryan.tikratu.mods.media.UrlSanitizerBlocker;
import dev.ryan.tikratu.mods.media.WatermarkBlocker;
import dev.ryan.tikratu.mods.region.RegionBlocker;
import dev.ryan.tikratu.mods.region.TelephonyRegionBlocker;
import dev.ryan.tikratu.mods.tracking.AdsIdBlocker;
import dev.ryan.tikratu.mods.tracking.AdsMetadataBlocker;
import dev.ryan.tikratu.mods.tracking.LocationBlocker;
import dev.ryan.tikratu.mods.ui.FontStyleBlocker;
import dev.ryan.tikratu.utils.ModulePackage;
import dev.ryan.tikratu.utils.log.ModuleLog;

/* JADX INFO: loaded from: classes9.dex */
/**
 * Entrada del modulo con la API moderna de LSPosed (libxposed API 102). La capa
 * dev.ryan.tikratu.compat traduce los hooks clasicos (XposedHelpers/XC_MethodHook) a esta API,
 * asi que los blockers no cambian. El ambito (solo TikTok) va en META-INF/xposed/scope.list.
 */
public class Module extends io.github.libxposed.api.XposedModule {
    private static final String TARGET_PACKAGE = "com.zhiliaoapp.musically";
    public static volatile String modulePath;
    private static volatile String processName;

    @Override
    public void onModuleLoaded(io.github.libxposed.api.XposedModuleInterface.ModuleLoadedParam param) {
        dev.ryan.tikratu.compat.XposedBridge.attach(this);
        processName = param.getProcessName();
        try {
            modulePath = getModuleApplicationInfo().sourceDir;
        } catch (Throwable t) {
            ModuleLog.line("(TikRatu): no se pudo leer la ruta del modulo (" + t + ")");
        }
    }

    @Override
    public void onPackageReady(io.github.libxposed.api.XposedModuleInterface.PackageReadyParam param) {
        dev.ryan.tikratu.compat.XposedBridge.attach(this);
        XC_LoadPackage.LoadPackageParam legacy = new XC_LoadPackage.LoadPackageParam();
        legacy.packageName = param.getPackageName();
        legacy.processName = processName != null ? processName : param.getPackageName();
        legacy.classLoader = param.getClassLoader();
        legacy.appInfo = param.getApplicationInfo();
        legacy.isFirstApplication = param.isFirstPackage();
        handleLoadPackage(legacy);
    }

    public void handleLoadPackage(final XC_LoadPackage.LoadPackageParam lpparam) {
        {
            if (!TARGET_PACKAGE.equals(lpparam.packageName)) {
                return;
            }
            // TikTok levanta muchos procesos (:push, :pushservice, :downloader,
            // :miniapp*, :sandboxed...). Todas las features viven en el proceso
            // principal; cargar los hooks en los demas solo gastaba RAM (un hilo,
            // una cache de prefs y decenas de hooks por proceso).
            if (!TARGET_PACKAGE.equals(lpparam.processName)) {
                return;
            }
            ModuleLog.line("(TikRatu): cargando en " + lpparam.packageName);
            XposedHelpers.findAndHookMethod(Application.class, "attach", new Object[]{Context.class, new XC_MethodHook() {
                private boolean done;

                protected void afterHookedMethod(XC_MethodHook.MethodHookParam param) {
                    if (done) {
                        return;
                    }
                    done = true;
                    Module.this.installHooks(lpparam, (Context) param.thisObject);
                }
            }});
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void installHooks(XC_LoadPackage.LoadPackageParam lpparam, Context context) {
        ModuleLog.start(context);
        String tiktok = "?";
        try {
            tiktok = context.getPackageManager().getPackageInfo(context.getPackageName(), 0).versionName;
        } catch (Throwable ignored) {
        }
        ModuleLog.line("(TikRatu): TikRatu " + dev.ryan.tikratu.BuildConfig.VERSION_NAME + " cargado en "
                + context.getPackageName() + " " + tiktok);
        RuntimeSettings.init(context);
        ClassLoader cl = lpparam.classLoader;
        new AdBlocker().block(cl);
        new AdsIdBlocker().block(cl);
        new AdsMetadataBlocker().block(cl);
        new LocationBlocker().block(cl);
        new WatermarkBlocker().block(cl);
        new PhotoWatermarkBlocker().block(cl);
        new DownloadUnlockBlocker().block(cl);
        new AdSignalsBlocker().block(cl);
        new UrlSanitizerBlocker().block(cl);
        new FontStyleBlocker().block(cl);
        new TakoAiBlocker().block(cl);
        new PendantBlocker().block(cl);
        new dev.ryan.tikratu.mods.ui.GlassBlocker().block(cl);
        new dev.ryan.tikratu.mods.flags.FlagOverrideBlocker().block(cl);
        new dev.ryan.tikratu.mods.privacy.GhostModeBlocker().block(cl);
        new dev.ryan.tikratu.mods.interaction.ConfirmTapsBlocker().block(cl);
        new dev.ryan.tikratu.mods.feed.ExactTimeBlocker().block(cl);
        dev.ryan.tikratu.mods.feed.SeenVideos.install(cl);
        new dev.ryan.tikratu.mods.media.PlayerPrivacyBlocker().block(cl);
        new dev.ryan.tikratu.mods.ui.ProfileInboxBlocker().block(cl);
        new dev.ryan.tikratu.mods.interaction.CommentsPhotosBlocker().block(cl);
        new dev.ryan.tikratu.mods.interaction.CommentFilterLiveBlocker().block(cl);
        new dev.ryan.tikratu.mods.media.VideoQualityBlocker().block(cl);
        new dev.ryan.tikratu.mods.ui.SystemBarsBlocker().block(cl);
        new dev.ryan.tikratu.mods.interaction.GesturesBlocker().block(cl);
        new dev.ryan.tikratu.mods.ui.TabsBlocker().block(cl);
        new dev.ryan.tikratu.mods.media.DownloadNameBlocker().block(cl);
        new dev.ryan.tikratu.mods.media.DownloadTrace().block(cl);
        new dev.ryan.tikratu.mods.interaction.StreakBlocker().block(cl);
        new dev.ryan.tikratu.mods.media.AvatarSaveBlocker().block(cl);
        new dev.ryan.tikratu.mods.interaction.MessagingBlocker().block(cl);
        new dev.ryan.tikratu.mods.interaction.ChatCellsBlocker().block(cl);
        new dev.ryan.tikratu.mods.ui.InboxExpandBlocker().block(cl);
        new dev.ryan.tikratu.mods.ui.ProfileExtrasBlocker().block(cl);
        new FeedFilterBlocker().block(cl);
        new StopVideoLoopingBlocker().block(cl);
        new PlaybackSpeedBlocker().block(cl);
        new ScreenCaptureBlocker().block(cl);
        new DisableLoginBlocker().block(cl);
        new CaptchaBlocker().block(cl);
        new RegionBlocker().block(cl);
        new TelephonyRegionBlocker().block(cl);
        new GoogleLoginFixBlocker().block(cl);
    }

}
