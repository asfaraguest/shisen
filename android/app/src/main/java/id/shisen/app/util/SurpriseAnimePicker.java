package id.shisen.app.util;

import android.content.Context;

import androidx.annotation.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.Set;

import id.shisen.app.data.model.Anime;
import id.shisen.app.data.service.AniListClient;

/** Memilih anime acak dengan menghormati Safe Mode dan mencegah duplikasi berurutan. */
public final class SurpriseAnimePicker {

    public interface Callback {
        void onPicked(@Nullable Anime anime);
    }

    private static final String[] DISCOVER_SORTS = {"POPULARITY_DESC", "SCORE_DESC", "TRENDING_DESC"};
    private static final int MAX_DISCOVER_PAGE = 15;
    private static final int MAX_RECENT_KEYS = 30;
    private static final Random DEFAULT_RNG = new Random();

    private SurpriseAnimePicker() {}

    public static String buildAnimeKey(@Nullable Anime anime) {
        if (anime == null) return "";
        if (anime.anilistId > 0) return "id:" + anime.anilistId;
        if (anime.slug != null && !anime.slug.isEmpty()) return "slug:" + anime.slug;
        return anime.title != null ? "title:" + anime.title : "";
    }

    @Nullable
    public static Anime pickRandomFromPool(@Nullable List<Anime> pool, boolean safeMode, @Nullable Set<String> recentKeys) {
        return pickRandomFromPool(pool, safeMode, recentKeys, DEFAULT_RNG);
    }

    @Nullable
    public static Anime pickRandomFromPool(@Nullable List<Anime> pool,
                                           boolean safeMode,
                                           @Nullable Set<String> recentKeys,
                                           Random rng) {
        if (pool == null || pool.isEmpty()) return null;

        List<Anime> safeCandidates = new ArrayList<>();
        for (Anime a : pool) {
            if (a != null && AppSettings.isSafeAnime(a, safeMode)) {
                safeCandidates.add(a);
            }
        }
        if (safeCandidates.isEmpty()) return null;

        List<Anime> freshCandidates = new ArrayList<>();
        if (recentKeys != null && !recentKeys.isEmpty()) {
            for (Anime a : safeCandidates) {
                if (!recentKeys.contains(buildAnimeKey(a))) {
                    freshCandidates.add(a);
                }
            }
        }
        if (freshCandidates.isEmpty()) {
            if (recentKeys != null) recentKeys.clear();
            freshCandidates = safeCandidates;
        }

        Anime chosen = freshCandidates.get((rng != null ? rng : DEFAULT_RNG).nextInt(freshCandidates.size()));
        if (recentKeys != null) {
            if (recentKeys.size() >= MAX_RECENT_KEYS) {
                recentKeys.clear();
            }
            String key = buildAnimeKey(chosen);
            if (!key.isEmpty()) recentKeys.add(key);
        }
        return chosen;
    }

    /** Mengambil kandidat acak dari katalog AniList, dengan fallback otomatis ke pool lokal bila offline/gagal. */
    public static void fetchRandomAsync(Context context,
                                        @Nullable List<Anime> fallbackPool,
                                        @Nullable Set<String> recentKeys,
                                        Callback callback) {
        if (callback == null) return;
        boolean safeMode = AppSettings.isSafeMode(context);
        String sort = DISCOVER_SORTS[DEFAULT_RNG.nextInt(DISCOVER_SORTS.length)];
        int page = 1 + DEFAULT_RNG.nextInt(MAX_DISCOVER_PAGE);

        AniListClient.getCatalog("", sort, page, 30, new AniListClient.Callback<List<Anime>>() {
            @Override
            public void onSuccess(List<Anime> result) {
                Anime picked = pickRandomFromPool(result, safeMode, recentKeys);
                if (picked == null) {
                    picked = pickRandomFromPool(fallbackPool, safeMode, recentKeys);
                }
                callback.onPicked(picked);
            }

            @Override
            public void onError(Throwable t) {
                callback.onPicked(pickRandomFromPool(fallbackPool, safeMode, recentKeys));
            }
        });
    }
}
