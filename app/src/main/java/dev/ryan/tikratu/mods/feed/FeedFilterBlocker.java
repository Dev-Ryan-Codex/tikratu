package dev.ryan.tikratu.mods.feed;

import dev.ryan.tikratu.compat.XC_MethodHook;
import dev.ryan.tikratu.compat.XposedBridge;
import dev.ryan.tikratu.compat.XposedHelpers;
import dev.ryan.tikratu.Xposed.RuntimeSettings;
import dev.ryan.tikratu.utils.Prefs;
import dev.ryan.tikratu.utils.log.ModuleLog;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/* JADX INFO: loaded from: classes3.dex */
public class FeedFilterBlocker {
    private static final int AWEME_TYPE_LIVE = 101;
    private static final String FEED_API_SERVICE = "com.ss.android.ugc.aweme.feed.FeedApiService";
    private static final String FEED_ITEM_LIST = "com.ss.android.ugc.aweme.feed.model.FeedItemList";
    private static final String SHOP_MARKER = "placeholder_product_id";

    /** Ajustes del filtro precalculados; se rehacen solo cuando cambian las prefs. */
    private static final class Config {
        final int generation;
        final boolean hideLive, hideStory, hideShop, hideImage, hidePromotedMusic;
        final boolean hideAi, hidePaid, hideSubOnly, hideVerified, hideFiller, hideSeen;
        final long maxDurationSec, minViews, minLikes;
        final String region;
        final String[] blockedWords;
        final boolean active;

        Config(int generation) {
            this.generation = generation;
            hideLive = RuntimeSettings.enabled(Prefs.KEY_HIDE_LIVE, false);
            hideStory = RuntimeSettings.enabled(Prefs.KEY_HIDE_STORY, false);
            hideShop = RuntimeSettings.enabled(Prefs.KEY_HIDE_SHOP, false);
            hideImage = RuntimeSettings.enabled(Prefs.KEY_HIDE_IMAGE, false);
            hidePromotedMusic = RuntimeSettings.enabled(Prefs.KEY_HIDE_PROMOTED_MUSIC, false);
            hideAi = RuntimeSettings.enabled(Prefs.KEY_HIDE_AI, false);
            hidePaid = RuntimeSettings.enabled(Prefs.KEY_HIDE_SERIES, false);
            hideSubOnly = RuntimeSettings.enabled(Prefs.KEY_HIDE_SUB_ONLY, false);
            hideVerified = RuntimeSettings.enabled(Prefs.KEY_HIDE_VERIFIED, false);
            hideFiller = RuntimeSettings.enabled(Prefs.KEY_HIDE_FILLER, false);
            hideSeen = RuntimeSettings.enabled(Prefs.KEY_HIDE_SEEN, false);
            maxDurationSec = RuntimeSettings.getLong(Prefs.KEY_MAX_DURATION_SEC, 0L);
            minViews = RuntimeSettings.getLong(Prefs.KEY_MIN_VIEWS, 0L);
            minLikes = RuntimeSettings.getLong(Prefs.KEY_MIN_LIKES, 0L);
            String code = RuntimeSettings.getString(Prefs.KEY_REGION_CODE, "").trim();
            region = RuntimeSettings.enabled(Prefs.KEY_FORCE_REGION, false) && !code.isEmpty() ? code : null;
            List<String> words = new ArrayList<>();
            for (String w : RuntimeSettings.getString(Prefs.KEY_CAPTION_BLOCKLIST, "").split(",")) {
                String word = w.trim().toLowerCase(Locale.ROOT);
                if (!word.isEmpty()) words.add(word);
            }
            blockedWords = words.toArray(new String[0]);
            active = hideLive || hideStory || hideShop || hideImage || hidePromotedMusic
                    || hideAi || hidePaid || hideSubOnly || hideVerified || hideFiller || hideSeen
                    || maxDurationSec > 0 || minViews > 0 || minLikes > 0 || region != null || blockedWords.length > 0;
        }
    }

    private static volatile Config config;

    private static Config config() {
        Config c = config;
        int gen = RuntimeSettings.generation();
        if (c == null || c.generation != gen) {
            c = new Config(gen);
            config = c;
        }
        return c;
    }

    static boolean anyActive() {
        return config().active;
    }

    public void block(ClassLoader classLoader) {
        XC_MethodHook filterResult = new XC_MethodHook() { // from class: dev.ryan.tikratu.mods.feed.FeedFilterBlocker.1
            protected void afterHookedMethod(XC_MethodHook.MethodHookParam param) {
                FeedFilterBlocker.this.filterFeedItemList(param.getResult());
            }
        };
        try {
            Class<?> api = XposedHelpers.findClass(FEED_API_SERVICE, classLoader);
            int n = XposedBridge.hookAllMethods(api, "fetchFeedList", filterResult).size();
            ModuleLog.line("(TikRatu | FeedFilterBlocker): hooked com.ss.android.ugc.aweme.feed.FeedApiService.fetchFeedList (" + n + " metodos)");
        } catch (Throwable t) {
            ModuleLog.line("(TikRatu | FeedFilterBlocker): fallo hook fetchFeedList (" + t.getMessage() + ")");
        }
        try {
            XposedHelpers.findAndHookMethod(FEED_ITEM_LIST, classLoader, "getItems", new Object[]{new XC_MethodHook() { // from class: dev.ryan.tikratu.mods.feed.FeedFilterBlocker.2
                protected void afterHookedMethod(XC_MethodHook.MethodHookParam param) {
                    List<Object> filtered;
                    if (anyActive()) {
                        FeedFilterBlocker.this.filterFeedItemList(param.thisObject);
                        Object result = param.getResult();
                        if (!(result instanceof List) || (filtered = FeedFilterBlocker.this.filterList((List) result, false)) == null) {
                            return;
                        }
                        param.setResult(filtered);
                    }
                }
            }});
            ModuleLog.line("(TikRatu | FeedFilterBlocker): hooked com.ss.android.ugc.aweme.feed.model.FeedItemList.getItems()");
        } catch (Throwable t2) {
            ModuleLog.line("(TikRatu | FeedFilterBlocker): fallo hook getItems (" + t2.getMessage() + ")");
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void filterFeedItemList(Object feedItemList) {
        List<Object> filtered;
        if (feedItemList == null || !anyActive()) {
            return;
        }
        try {
            Object raw = XposedHelpers.getObjectField(feedItemList, "items");
            if ((raw instanceof List) && (filtered = filterList((List) raw, true)) != null) {
                XposedHelpers.setObjectField(feedItemList, "items", filtered);
            }
        } catch (Throwable t) {
            ModuleLog.line("(TikRatu | FeedFilterBlocker): error filtrando (" + t.getMessage() + ")");
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public List<Object> filterList(List<?> items, boolean log) {
        Config c = config();
        List<Object> kept = null;
        int size = items.size();
        for (int i = 0; i < size; i++) {
            Object item = items.get(i);
            if (item != null && shouldHide(c, item)) {
                if (kept == null) {
                    // Primer descarte: recien aqui se copia lo anterior.
                    kept = new ArrayList<>(size);
                    for (int j = 0; j < i; j++) kept.add(items.get(j));
                }
            } else if (kept != null) {
                kept.add(item);
            }
        }
        if (kept == null) {
            return null;
        }
        if (log) {
            ModuleLog.line("(TikRatu | FeedFilterBlocker): " + (size - kept.size()) + " de " + size + " items filtrados");
        }
        return kept;
    }

    private boolean shouldHide(Config c, Object aweme) {
        if (c.hideLive && isLive(aweme)) return true;
        if (c.hideStory && bool(aweme, "getIsTikTokStory")) return true;
        if (c.hideShop && isShop(aweme)) return true;
        if (c.hideImage && isImage(aweme)) return true;
        if (c.hidePromotedMusic && bool(aweme, "isWithPromotionalMusic")) return true;
        if (c.hideSeen && SeenVideos.seen((String) call(aweme, "getAid"))) return true;
        if (c.hideAi && isAi(aweme)) return true;
        if (c.hidePaid && (bool(aweme, "isPaidContent") || call(aweme, "getMPaidContentInfo") != null)) return true;
        if (c.hideSubOnly && bool(aweme, "isSubOnlyVideo")) return true;
        if (c.hideVerified && isVerified(call(aweme, "getAuthor"))) return true;
        if (c.hideFiller && (num(aweme, "getRecommendCardType") != 0 || call(aweme, "getCardInsertInfo") != null
                || call(aweme, "getLynxCardStruct") != null)) return true;
        if (c.maxDurationSec > 0 && isLongerThan(aweme, c.maxDurationSec)) return true;
        if (c.minViews > 0 || c.minLikes > 0) {
            Object stats = call(aweme, "getStatistics");
            if (stats != null) {
                if (c.minViews > 0 && num(stats, "getPlayCount") < c.minViews) return true;
                if (c.minLikes > 0 && num(stats, "getDiggCount") < c.minLikes) return true;
            }
        }
        if (c.region != null) {
            Object region = call(aweme, "getRegion");
            if (region instanceof String) {
                String have = ((String) region).trim();
                if (!have.isEmpty() && !have.equalsIgnoreCase(c.region)) return true;
            }
        }
        if (c.blockedWords.length > 0) {
            Object desc = call(aweme, "getDesc");
            if (desc instanceof String) {
                String lower = ((String) desc).toLowerCase(Locale.ROOT);
                for (String word : c.blockedWords) {
                    if (lower.contains(word)) return true;
                }
            }
        }
        return false;
    }

    private static boolean isLive(Object aweme) {
        if (num(aweme, "getLiveId") > 0 || bool(aweme, "isLiveReplay")) {
            return true;
        }
        Object liveType = call(aweme, "getLiveType");
        return ((liveType instanceof String) && !((String) liveType).isEmpty()) || num(aweme, "getAwemeType") == 101;
    }

    private static boolean isShop(Object aweme) {
        Object shareUrl = call(aweme, "getShareUrl");
        return (shareUrl instanceof String) && ((String) shareUrl).contains(SHOP_MARKER);
    }

    private static boolean isImage(Object aweme) {
        Object images = call(aweme, "getImageInfos");
        return ((!(images instanceof List) || ((List) images).isEmpty()) && call(aweme, "getPhotoModeImageInfo") == null && call(aweme, "getPhotoModeTextInfo") == null) ? false : true;
    }

    private static boolean isLongerThan(Object aweme, long maxSec) {
        Object video = call(aweme, "getVideo");
        if (video == null) {
            return false;
        }
        long durationMs = num(video, "getDuration");
        return durationMs > 1000 * maxSec;
    }

    private static Object call(Object obj, String method) {
        try {
            return XposedHelpers.callMethod(obj, method, new Object[0]);
        } catch (Throwable th) {
            return null;
        }
    }

    /** Etiqueta de contenido generado por IA (AIGCInfo) o el aviso de moderación. */
    private static boolean isAi(Object aweme) {
        Object info = call(aweme, "getAigcInfo");
        if (info != null && (num(info, "getAIGCLabelType") > 0 || bool(info, "getCreateByAI"))) return true;
        Object mod = call(aweme, "getModerationAigcInfo");
        return mod != null && num(mod, "getAigcLabelType") > 0;
    }

    private static boolean isVerified(Object user) {
        if (user == null) return false;
        Object cv = call(user, "getCustomVerify"), ev = call(user, "getEnterpriseVerifyReason");
        return (cv instanceof String && !((String) cv).isEmpty()) || (ev instanceof String && !((String) ev).isEmpty())
                || num(user, "getVerificationType") > 0;
    }

    private static boolean bool(Object obj, String method) {
        Object v = call(obj, method);
        return (v instanceof Boolean) && ((Boolean) v).booleanValue();
    }

    private static long num(Object obj, String method) {
        Object v = call(obj, method);
        if (v instanceof Number) {
            return ((Number) v).longValue();
        }
        return 0L;
    }
}
