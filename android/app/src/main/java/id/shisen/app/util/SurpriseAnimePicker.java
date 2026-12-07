package id.shisen.app.util;

import android.content.Context;

import androidx.annotation.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.Set;

import id.shisen.app.data.model.Anime;
import id.shisen.app.data.service.AniListClient;

/** Memilih anime acak lintas era dan popularitas (mainstream, underrated, & jadul) dengan Safe Mode. */
public final class SurpriseAnimePicker {

    public interface Callback {
        void onPicked(@Nullable Anime anime);
    }

    public enum DiscoveryBucket {
        UNDERRATED_GEM,
        CLASSIC_RETRO,
        DECADE_2010S,
        MAINSTREAM_HITS
    }

    public static final class QuerySpec {
        public final DiscoveryBucket bucket;
        public final String sort;
        public final String year;
        public final String status;
        public final int page;

        public QuerySpec(DiscoveryBucket bucket, String sort, String year, String status, int page) {
            this.bucket = bucket;
            this.sort = sort;
            this.year = year;
            this.status = status;
            this.page = page;
        }
    }

    private static final String[] RETRO_YEARS = {"<2000", "2000-2009"};
    private static final String[] RETRO_SORTS = {"popular", "score", "az", "most_favorite"};
    private static final String[] DECADE_2010_YEARS = {"2010-2014", "2015-2019"};
    private static final String[] DECADE_2010_SORTS = {"score", "az", "most_favorite"};
    private static final String[] MAINSTREAM_SORTS = {"popular", "score", "trending"};
    private static final int MAX_RECENT_KEYS = 30;
    private static final Random DEFAULT_RNG = new Random();

    private SurpriseAnimePicker() {}

    public static String buildAnimeKey(@Nullable Anime anime) {
        if (anime == null) return "";
        if (anime.anilistId > 0) return "id:" + anime.anilistId;
        if (anime.slug != null && !anime.slug.isEmpty()) return "slug:" + anime.slug;
        return anime.title != null ? "title:" + anime.title : "";
    }

    /** Membangun parameter query acak: 35% Underrated, 30% Jadul (<2000 & 2000-2009), 15% 2010s, 20% Mainstream. */
    public static QuerySpec buildQuerySpec(Random rng) {
        Random r = rng != null ? rng : DEFAULT_RNG;
        int roll = r.nextInt(100);
        if (roll < 35) {
            int sub = r.nextInt(3);
            if (sub == 0) {
                return new QuerySpec(DiscoveryBucket.UNDERRATED_GEM, "az", "", "completed", 1 + r.nextInt(80));
            } else if (sub == 1) {
                return new QuerySpec(DiscoveryBucket.UNDERRATED_GEM, "popular", "", "completed", 25 + r.nextInt(65));
            } else {
                return new QuerySpec(DiscoveryBucket.UNDERRATED_GEM, "score", "", "completed", 15 + r.nextInt(40));
            }
        } else if (roll < 65) {
            String year = RETRO_YEARS[r.nextInt(RETRO_YEARS.length)];
            String sort = RETRO_SORTS[r.nextInt(RETRO_SORTS.length)];
            int maxPage = "<2000".equals(year) ? 20 : 25;
            return new QuerySpec(DiscoveryBucket.CLASSIC_RETRO, sort, year, "completed", 1 + r.nextInt(maxPage));
        } else if (roll < 80) {
            String year = DECADE_2010_YEARS[r.nextInt(DECADE_2010_YEARS.length)];
            String sort = DECADE_2010_SORTS[r.nextInt(DECADE_2010_SORTS.length)];
            return new QuerySpec(DiscoveryBucket.DECADE_2010S, sort, year, "completed", 5 + r.nextInt(30));
        } else {
            String sort = MAINSTREAM_SORTS[r.nextInt(MAINSTREAM_SORTS.length)];
            String status = "trending".equals(sort) ? "" : "completed";
            return new QuerySpec(DiscoveryBucket.MAINSTREAM_HITS, sort, "", status, 1 + r.nextInt(15));
        }
    }

    @Nullable
    public static Anime pickRandomFromPool(@Nullable List<Anime> pool, boolean safeMode, @Nullable Set<String> recentKeys) {
        return pickRandomFromPool(pool, safeMode, recentKeys, DEFAULT_RNG, false);
    }

    @Nullable
    public static Anime pickRandomFromPool(@Nullable List<Anime> pool,
                                           boolean safeMode,
                                           @Nullable Set<String> recentKeys,
                                           Random rng) {
        return pickRandomFromPool(pool, safeMode, recentKeys, rng, false);
    }

    @Nullable
    public static Anime pickRandomFromPool(@Nullable List<Anime> pool,
                                           boolean safeMode,
                                           @Nullable Set<String> recentKeys,
                                           Random rng,
                                           boolean preferUnderratedBand) {
        if (pool == null || pool.isEmpty()) return null;

        List<Anime> safeCandidates = new ArrayList<>();
        for (Anime a : pool) {
            if (a != null && AppSettings.isSafeAnime(a, safeMode)) {
                safeCandidates.add(a);
            }
        }
        if (safeCandidates.isEmpty()) return null;

        List<Anime> poolToPick = safeCandidates;
        if (preferUnderratedBand) {
            List<Anime> gemCandidates = new ArrayList<>();
            for (Anime a : safeCandidates) {
                if (a.score >= 5.5 && a.score <= 8.0) {
                    gemCandidates.add(a);
                }
            }
            if (!gemCandidates.isEmpty()) {
                poolToPick = gemCandidates;
            }
        }

        List<Anime> freshCandidates = new ArrayList<>();
        if (recentKeys != null && !recentKeys.isEmpty()) {
            for (Anime a : poolToPick) {
                if (!recentKeys.contains(buildAnimeKey(a))) {
                    freshCandidates.add(a);
                }
            }
        }
        if (freshCandidates.isEmpty()) {
            if (recentKeys != null) recentKeys.clear();
            freshCandidates = poolToPick;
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

    /** Mengambil kandidat acak dari katalog AniList lintas era/rating, dengan fallback ke pool lokal. */
    public static void fetchRandomAsync(Context context,
                                        @Nullable List<Anime> fallbackPool,
                                        @Nullable Set<String> recentKeys,
                                        Callback callback) {
        if (callback == null) return;
        boolean safeMode = AppSettings.isSafeMode(context);
        QuerySpec spec = buildQuerySpec(DEFAULT_RNG);
        boolean preferUnderrated = spec.bucket == DiscoveryBucket.UNDERRATED_GEM;

        AniListClient.getCatalogCrossFiltered(
                spec.sort, spec.year, "", "", "", spec.status, spec.page, 30,
                new AniListClient.Callback<List<Anime>>() {
                    @Override
                    public void onSuccess(List<Anime> result) {
                        Anime picked = pickRandomFromPool(result, safeMode, recentKeys, DEFAULT_RNG, preferUnderrated);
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
