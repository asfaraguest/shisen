package id.shisen.app.util;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

import id.shisen.app.data.model.Anime;

/** Menguji pemilihan anime acak pada SurpriseAnimePicker (Safe Mode, anti-duplikat, underrated, & era jadul). */
public class SurpriseAnimePickerTest {

    private Anime makeAnime(int id, String title, double score, String... genres) {
        Anime a = new Anime();
        a.id = id;
        a.anilistId = id;
        a.slug = "anime-" + id;
        a.title = title;
        a.score = score;
        a.genres = Arrays.asList(genres);
        return a;
    }

    @Test
    public void safeModeFiltersOutEcchiAndHentai() {
        Anime safe = makeAnime(1, "Frieren", 9.0, "Fantasy", "Adventure");
        Anime ecchi = makeAnime(2, "Highschool DxD", 7.3, "Action", "Ecchi");
        Anime hentai = makeAnime(3, "Blocked", 6.0, "Hentai");
        List<Anime> pool = Arrays.asList(ecchi, hentai, safe);

        Anime picked = SurpriseAnimePicker.pickRandomFromPool(pool, true, new HashSet<>(), new Random(42));
        assertNotNull(picked);
        assertEquals(1, picked.id);
    }

    @Test
    public void recentKeysAvoidImmediateRepeatsAndResetWhenExhausted() {
        Anime a1 = makeAnime(10, "One", 7.4, "Action");
        Anime a2 = makeAnime(20, "Two", 7.6, "Comedy");
        List<Anime> pool = Arrays.asList(a1, a2);
        Set<String> recent = new HashSet<>();

        Anime first = SurpriseAnimePicker.pickRandomFromPool(pool, true, recent, new Random(1));
        Anime second = SurpriseAnimePicker.pickRandomFromPool(pool, true, recent, new Random(1));
        assertNotNull(first);
        assertNotNull(second);
        assertEquals(2, recent.size());
        assertTrue(first.id != second.id);

        Anime third = SurpriseAnimePicker.pickRandomFromPool(pool, true, recent, new Random(1));
        assertNotNull(third);
    }

    @Test
    public void underratedBandPrefersHiddenGemsAndFallsBackSafely() {
        Anime mainstream = makeAnime(1, "Top Hit", 9.1, "Action");
        Anime spam = makeAnime(2, "Low Spam", 3.2, "Comedy");
        Anime gem = makeAnime(3, "Hidden Gem", 7.1, "Drama");
        List<Anime> pool = Arrays.asList(mainstream, spam, gem);

        Anime picked = SurpriseAnimePicker.pickRandomFromPool(pool, true, new HashSet<>(), new Random(7), true);
        assertNotNull(picked);
        assertEquals(3, picked.id);

        // Fallback tetap berjalan aman bila tidak ada kandidat dalam rentang 5.5..8.0
        List<Anime> noGemPool = Collections.singletonList(mainstream);
        Anime fallback = SurpriseAnimePicker.pickRandomFromPool(noGemPool, true, new HashSet<>(), new Random(7), true);
        assertNotNull(fallback);
        assertEquals(1, fallback.id);
    }

    @Test
    public void buildQuerySpecCoversAllBucketsWithValidSortKeys() {
        Set<String> validSorts = new HashSet<>(Arrays.asList("popular", "score", "trending", "az", "most_favorite"));
        Set<SurpriseAnimePicker.DiscoveryBucket> seenBuckets = EnumSet.noneOf(SurpriseAnimePicker.DiscoveryBucket.class);
        Set<String> seenRetroYears = new HashSet<>();
        Random rng = new Random(12345);

        for (int i = 0; i < 120; i++) {
            SurpriseAnimePicker.QuerySpec spec = SurpriseAnimePicker.buildQuerySpec(rng);
            assertTrue("Sort key harus dikenali AniListClient: " + spec.sort, validSorts.contains(spec.sort));
            assertTrue(spec.page >= 1);
            seenBuckets.add(spec.bucket);
            if (spec.bucket == SurpriseAnimePicker.DiscoveryBucket.CLASSIC_RETRO) {
                seenRetroYears.add(spec.year);
            }
        }
        assertEquals(4, seenBuckets.size());
        assertTrue(seenRetroYears.contains("<2000"));
        assertTrue(seenRetroYears.contains("2000-2009"));
    }

    @Test
    public void emptyOrAllUnsafePoolReturnsNull() {
        assertNull(SurpriseAnimePicker.pickRandomFromPool(Collections.emptyList(), true, new HashSet<>()));
        Anime hentai = makeAnime(99, "Blocked", 6.0, "Hentai");
        assertNull(SurpriseAnimePicker.pickRandomFromPool(Collections.singletonList(hentai), false, new HashSet<>()));
    }
}
