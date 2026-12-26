package id.shisen.app.util;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

import id.shisen.app.data.model.Anime;

public class AppSettings {

    private static final String PREFS_NAME = "menatap_app_settings";
    public static final String KEY_SAFE_MODE = "safe_mode_enabled";
    public static final String KEY_HAPTIC_ENABLED = "haptic_enabled";
    public static final String KEY_MOTION_TRANSITIONS = "motion_transitions_enabled";
    public static final String KEY_DEFAULT_SUB_LANG = "pref_default_sub_lang";
    public static final String KEY_DOWNLOAD_STORAGE_TYPE = "pref_download_storage_type";
    public static final String KEY_UI_LAYOUT_MODE = "pref_ui_layout_mode";
    public static final String KEY_TOKUSATSU_MODE = "tokusatsu_mode_enabled";

    public static final String LAYOUT_ORIGINAL = "original";
    public static final String LAYOUT_EDITORIAL = "editorial";
    public static final String LAYOUT_COMPACT = "compact";
    public static final String LAYOUT_SHELF = "shelf";

    public static final String STORAGE_INTERNAL = "internal";
    public static final String STORAGE_SDCARD = "sdcard";

    public static final String SUB_LANG_ID = "id";
    public static final String SUB_LANG_EN = "en";
    public static final String SUB_LANG_OFF = "off";

    public static final String PLAYER_PREFS_NAME = "menatap_player_prefs";
    public static final String KEY_AUTO_SKIP = "pref_auto_skip";
    public static final String KEY_AUTO_NEXT_EPISODE = "pref_auto_next_episode";
    public static final String KEY_SUB_AUTO_SYNC = "pref_sub_auto_sync";
    public static final String KEY_DOWNLOAD_QUALITY = "pref_download_quality";
    public static final String DOWNLOAD_QUALITY_AUTO = "auto";
    public static final String KEY_SUB_POS = "sub_pos";
    public static final String KEY_SUB_BG = "sub_bg";
    public static final String KEY_SUB_SIZE = "sub_size";

    private static final Set<String> ADULT_TAGS = new HashSet<>(Arrays.asList(
            "ecchi", "erotica", "magical-sex-shift", "sexual-violence", "nudity"
    ));

    private static SharedPreferences getPrefs(Context context) {
        if (context == null) return null;
        Context appCtx = context.getApplicationContext() != null ? context.getApplicationContext() : context;
        return appCtx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
    }

    public static boolean isHapticEnabled(Context context) {
        SharedPreferences sp = getPrefs(context);
        return sp == null || sp.getBoolean(KEY_HAPTIC_ENABLED, true);
    }

    public static void setHapticEnabled(Context context, boolean enabled) {
        SharedPreferences sp = getPrefs(context);
        if (sp != null) {
            sp.edit().putBoolean(KEY_HAPTIC_ENABLED, enabled).apply();
        }
    }

    public static boolean isMotionTransitionsEnabled(Context context) {
        SharedPreferences sp = getPrefs(context);
        return sp == null || sp.getBoolean(KEY_MOTION_TRANSITIONS, true);
    }

    public static void setMotionTransitionsEnabled(Context context, boolean enabled) {
        SharedPreferences sp = getPrefs(context);
        if (sp != null) {
            sp.edit().putBoolean(KEY_MOTION_TRANSITIONS, enabled).apply();
        }
    }

    public static boolean isSafeMode(Context context) {
        SharedPreferences sp = getPrefs(context);
        return sp == null || sp.getBoolean(KEY_SAFE_MODE, true);
    }

    public static void setSafeMode(Context context, boolean enabled) {
        SharedPreferences sp = getPrefs(context);
        if (sp != null) {
            sp.edit().putBoolean(KEY_SAFE_MODE, enabled).apply();
        }
    }

    public static boolean isTokusatsuMode(Context context) {
        SharedPreferences sp = getPrefs(context);
        return sp != null && sp.getBoolean(KEY_TOKUSATSU_MODE, false);
    }

    public static void setTokusatsuMode(Context context, boolean enabled) {
        SharedPreferences sp = getPrefs(context);
        if (sp != null) {
            sp.edit().putBoolean(KEY_TOKUSATSU_MODE, enabled).apply();
        }
    }

    public static String getDefaultSubtitleLang(Context context) {
        SharedPreferences sp = getPrefs(context);
        return sp != null ? sp.getString(KEY_DEFAULT_SUB_LANG, SUB_LANG_ID) : SUB_LANG_ID;
    }

    public static void setDefaultSubtitleLang(Context context, String lang) {
        SharedPreferences sp = getPrefs(context);
        if (sp != null) {
            sp.edit().putString(KEY_DEFAULT_SUB_LANG, lang != null ? lang : SUB_LANG_ID).apply();
        }
    }

    public static boolean isSafeQuery(Context context, String query) {
        return isSafeQuery(query, isSafeMode(context));
    }

    public static boolean isSafeQuery(String query, boolean safeMode) {
        if (query == null) return true;
        String q = query.trim().toLowerCase(Locale.US);
        // Hentai is always blocked regardless of Safe Mode
        if (q.contains("hentai")) return false;

        if (safeMode) {
            for (String tag : ADULT_TAGS) {
                if (q.contains(tag)) return false;
            }
        }
        return true;
    }

    public static boolean isSafeAnime(Context context, Anime anime) {
        return isSafeAnime(anime, isSafeMode(context));
    }

    public static boolean isSafeAnime(Anime anime, boolean safeMode) {
        if (anime == null) return false;

        // Blacklist Hentai 100% permanen
        if (anime.genres != null) {
            for (String g : anime.genres) {
                if (g != null && "hentai".equalsIgnoreCase(g.trim())) {
                    return false;
                }
            }
        }
        String t = (anime.title != null ? anime.title : "").toLowerCase(Locale.US);
        String s = (anime.slug != null ? anime.slug : "").toLowerCase(Locale.US);
        if (t.contains("hentai") || s.contains("hentai")) {
            return false;
        }

        // Jika Safe Mode nonaktif, izinkan konten ecchi / erotica
        if (!safeMode) {
            return true;
        }

        // Jika Safe Mode aktif, saring konten isAdult, ecchi, erotica, dan adult tags
        if (anime.isAdult) {
            return false;
        }
        if (anime.genres != null) {
            for (String g : anime.genres) {
                if (g != null && ADULT_TAGS.contains(g.trim().toLowerCase(Locale.US))) {
                    return false;
                }
            }
        }

        for (String tag : ADULT_TAGS) {
            if (t.contains(tag) || s.contains(tag)) {
                return false;
            }
        }

        return true;
    }

    public static List<Anime> filterSafe(Context context, List<Anime> list) {
        return filterSafe(list, isSafeMode(context));
    }

    public static List<Anime> filterSafe(List<Anime> list, boolean safeMode) {
        if (list == null) return new ArrayList<>();
        List<Anime> filtered = new ArrayList<>();
        for (Anime a : list) {
            if (isSafeAnime(a, safeMode)) {
                filtered.add(a);
            }
        }
        return filtered;
    }

    public static String getDownloadStorageType(Context context) {
        SharedPreferences sp = getPrefs(context);
        return sp != null ? sp.getString(KEY_DOWNLOAD_STORAGE_TYPE, STORAGE_INTERNAL) : STORAGE_INTERNAL;
    }

    public static void setDownloadStorageType(Context context, String storageType) {
        SharedPreferences sp = getPrefs(context);
        if (sp != null) {
            sp.edit().putString(KEY_DOWNLOAD_STORAGE_TYPE,
                    STORAGE_SDCARD.equals(storageType) ? STORAGE_SDCARD : STORAGE_INTERNAL).apply();
        }
    }

    public static SharedPreferences getPlayerPrefs(Context context) {
        if (context == null) return null;
        Context appCtx = context.getApplicationContext() != null ? context.getApplicationContext() : context;
        return appCtx.getSharedPreferences(PLAYER_PREFS_NAME, Context.MODE_PRIVATE);
    }

    public static String getDefaultSubtitleSizeKey(boolean isTv) {
        return isTv ? "large" : "medium";
    }

    public static boolean isAutoSkipEnabled(Context context) {
        SharedPreferences sp = getPlayerPrefs(context);
        return sp != null && sp.getBoolean(KEY_AUTO_SKIP, false);
    }

    public static void setAutoSkipEnabled(Context context, boolean enabled) {
        SharedPreferences sp = getPlayerPrefs(context);
        if (sp != null) {
            sp.edit().putBoolean(KEY_AUTO_SKIP, enabled).apply();
        }
    }

    public static boolean isAutoNextEpisodeEnabled(Context context) {
        SharedPreferences sp = getPlayerPrefs(context);
        return sp == null || sp.getBoolean(KEY_AUTO_NEXT_EPISODE, true);
    }

    public static void setAutoNextEpisodeEnabled(Context context, boolean enabled) {
        SharedPreferences sp = getPlayerPrefs(context);
        if (sp != null) {
            sp.edit().putBoolean(KEY_AUTO_NEXT_EPISODE, enabled).apply();
        }
    }

    public static boolean isSubtitleAutoSyncEnabled(Context context) {
        SharedPreferences sp = getPlayerPrefs(context);
        return sp == null || sp.getBoolean(KEY_SUB_AUTO_SYNC, true);
    }

    public static void setSubtitleAutoSyncEnabled(Context context, boolean enabled) {
        SharedPreferences sp = getPlayerPrefs(context);
        if (sp != null) {
            sp.edit().putBoolean(KEY_SUB_AUTO_SYNC, enabled).apply();
        }
    }

    private static String buildSyncPrefSuffix(String slug, String provider) {
        String s = slug != null ? slug.trim().toLowerCase(Locale.US) : "";
        String p = provider != null ? provider.trim().toLowerCase(Locale.US) : "";
        return s + "__" + p;
    }

    public static long getSubtitleOffsetMs(Context context, String slug, String provider) {
        if (slug == null || slug.trim().isEmpty()) return 0L;
        SharedPreferences sp = getPlayerPrefs(context);
        return sp != null ? sp.getLong("sub_offset_" + buildSyncPrefSuffix(slug, provider), 0L) : 0L;
    }

    public static void setSubtitleOffsetMs(Context context, String slug, String provider, long offsetMs) {
        if (slug == null || slug.trim().isEmpty()) return;
        SharedPreferences sp = getPlayerPrefs(context);
        if (sp != null) {
            sp.edit().putLong("sub_offset_" + buildSyncPrefSuffix(slug, provider), offsetMs).apply();
        }
    }

    public static double getSubtitleRateScale(Context context, String slug, String provider) {
        if (slug == null || slug.trim().isEmpty()) return 1.0;
        SharedPreferences sp = getPlayerPrefs(context);
        if (sp == null) return 1.0;
        float val = sp.getFloat("sub_rate_" + buildSyncPrefSuffix(slug, provider), 1.0f);
        return (val >= 0.5f && val <= 2.0f) ? val : 1.0;
    }

    public static void setSubtitleRateScale(Context context, String slug, String provider, double rateScale) {
        if (slug == null || slug.trim().isEmpty()) return;
        SharedPreferences sp = getPlayerPrefs(context);
        if (sp != null) {
            float safe = (rateScale >= 0.5 && rateScale <= 2.0) ? (float) rateScale : 1.0f;
            sp.edit().putFloat("sub_rate_" + buildSyncPrefSuffix(slug, provider), safe).apply();
        }
    }

    /** Menentukan apakah tab ditampilkan di popup menu Lainnya saat docked bottom navbar aktif. */
    public static boolean isTabShownInFoldedMenu(boolean useBottomDock, String tabName) {
        if (!useBottomDock || tabName == null) return true;
        return !"MUSIM".equals(tabName)
                && !"JADWAL".equals(tabName)
                && !"KATALOG".equals(tabName)
                && !"FAVORIT".equals(tabName);
    }

    public static String normalizeDownloadQuality(String quality) {
        if (quality == null) return DOWNLOAD_QUALITY_AUTO;
        String q = quality.trim().toLowerCase(Locale.US).replace("p", "");
        if ("1080".equals(q) || "720".equals(q) || "480".equals(q) || "360".equals(q)) {
            return q;
        }
        return DOWNLOAD_QUALITY_AUTO;
    }

    public static String getPreferredDownloadQuality(Context context) {
        SharedPreferences sp = getPlayerPrefs(context);
        return sp != null ? normalizeDownloadQuality(sp.getString(KEY_DOWNLOAD_QUALITY, DOWNLOAD_QUALITY_AUTO)) : DOWNLOAD_QUALITY_AUTO;
    }

    public static void setPreferredDownloadQuality(Context context, String quality) {
        SharedPreferences sp = getPlayerPrefs(context);
        if (sp != null) {
            sp.edit().putString(KEY_DOWNLOAD_QUALITY, normalizeDownloadQuality(quality)).apply();
        }
    }

    public static String getSubtitlePos(Context context) {
        SharedPreferences sp = getPlayerPrefs(context);
        return sp != null ? sp.getString(KEY_SUB_POS, "low") : "low";
    }

    public static void setSubtitlePos(Context context, String pos) {
        SharedPreferences sp = getPlayerPrefs(context);
        if (sp != null) {
            sp.edit().putString(KEY_SUB_POS, pos != null ? pos : "low").apply();
        }
    }

    public static String getSubtitleBg(Context context) {
        SharedPreferences sp = getPlayerPrefs(context);
        return sp != null ? sp.getString(KEY_SUB_BG, "subtle") : "subtle";
    }

    public static void setSubtitleBg(Context context, String bg) {
        SharedPreferences sp = getPlayerPrefs(context);
        if (sp != null) {
            sp.edit().putString(KEY_SUB_BG, bg != null ? bg : "subtle").apply();
        }
    }

    public static String getSubtitleSize(Context context, boolean isTv) {
        String def = getDefaultSubtitleSizeKey(isTv);
        SharedPreferences sp = getPlayerPrefs(context);
        return sp != null ? sp.getString(KEY_SUB_SIZE, def) : def;
    }

    public static void setSubtitleSize(Context context, String size) {
        SharedPreferences sp = getPlayerPrefs(context);
        if (sp != null) {
            sp.edit().putString(KEY_SUB_SIZE, size != null ? size : "medium").apply();
        }
    }

    public static void resetSubtitleStyle(Context context, boolean isTv) {
        SharedPreferences sp = getPlayerPrefs(context);
        if (sp != null) {
            sp.edit()
                    .putString(KEY_SUB_POS, "low")
                    .putString(KEY_SUB_BG, "subtle")
                    .putString(KEY_SUB_SIZE, getDefaultSubtitleSizeKey(isTv))
                    .apply();
        }
    }

    public static String normalizeUiLayoutMode(String mode) {
        if (mode == null) return LAYOUT_ORIGINAL;
        String m = mode.trim().toLowerCase(Locale.US);
        if (LAYOUT_EDITORIAL.equals(m) || LAYOUT_COMPACT.equals(m) || LAYOUT_SHELF.equals(m)) {
            return m;
        }
        return LAYOUT_ORIGINAL;
    }

    /** Mode tata letak UI aktif (hanya Shisen Mobile; Android TV selalu Original). */
    public static String getUiLayoutMode(Context context) {
        if (id.shisen.app.ui.player.PlayerKeys.isTv()) {
            return LAYOUT_ORIGINAL;
        }
        SharedPreferences sp = getPrefs(context);
        return sp != null
                ? normalizeUiLayoutMode(sp.getString(KEY_UI_LAYOUT_MODE, LAYOUT_ORIGINAL))
                : LAYOUT_ORIGINAL;
    }

    public static void setUiLayoutMode(Context context, String mode) {
        if (id.shisen.app.ui.player.PlayerKeys.isTv()) return;
        SharedPreferences sp = getPrefs(context);
        if (sp != null) {
            sp.edit().putString(KEY_UI_LAYOUT_MODE, normalizeUiLayoutMode(mode)).apply();
        }
    }

    /** True jika Shisen Mobile memakai Bottom Navigation Dock (semua layout non-Original di Portrait). */
    public static boolean usesBottomDockNavigation(Context context) {
        return !id.shisen.app.ui.player.PlayerKeys.isTv()
                && !LAYOUT_ORIGINAL.equals(getUiLayoutMode(context));
    }

    /** Menghitung jumlah kolom grid responsif per mode tata letak Mobile. */
    public static int getGridSpanForWidth(int widthDp, boolean hasSidebar, String layoutMode) {
        String mode = normalizeUiLayoutMode(layoutMode);
        int effectiveWidth = hasSidebar ? Math.max(320, widthDp - 60) : widthDp;
        if (LAYOUT_EDITORIAL.equals(mode)) {
            return effectiveWidth >= 540 ? 2 : 1;
        }
        if (LAYOUT_COMPACT.equals(mode)) {
            if (hasSidebar) {
                if (effectiveWidth >= 720) return 6;
                if (effectiveWidth >= 500) return 5;
                return 4;
            }
            if (effectiveWidth >= 920) return 6;
            if (effectiveWidth >= 640) return 5;
            if (effectiveWidth >= 480) return 4;
            return 3;
        }
        if (hasSidebar) {
            if (effectiveWidth >= 720) return 5;
            if (effectiveWidth >= 500) return 4;
            return 3;
        }
        if (effectiveWidth >= 920) return 5;
        if (effectiveWidth >= 640) return 4;
        if (effectiveWidth >= 480) return 3;
        return 2;
    }
}
