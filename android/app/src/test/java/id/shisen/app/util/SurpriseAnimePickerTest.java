package id.shisen.app.util;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;

import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

import id.shisen.app.data.model.Anime;

/** Menguji pemilihan anime acak pada SurpriseAnimePicker (Safe Mode, anti-duplikat, dan pool kosong). */
public class SurpriseAnimePickerTest {

    private Anime makeAnime(int id, String title, String... genres) {
        Anime a = new Anime();
        a.id = id;
        a.anilistId = id;
        a.slug = "anime-" + id;
        a.title = title;
        a.genres = Arrays.asList(genres);
        return a;
    }

    @Test
    public void safeModeFiltersOutEcchiAndHentai() {
        Anime safe = makeAnime(1, "Frieren", "Fantasy", "Adventure");
        Anime ecchi = makeAnime(2, "Highschool DxD", "Action", "Ecchi");
        Anime hentai = makeAnime(3, "Blocked", "Hentai");
        List<Anime> pool = Arrays.asList(ecchi, hentai, safe);

        Anime picked = SurpriseAnimePicker.pickRandomFromPool(pool, true, new HashSet<>(), new Random(42));
        assertNotNull(picked);
        assertEquals(1, picked.id);
    }

    @Test
    public void recentKeysAvoidImmediateRepeatsAndResetWhenExhausted() {
        Anime a1 = makeAnime(10, "One", "Action");
        Anime a2 = makeAnime(20, "Two", "Comedy");
        List<Anime> pool = Arrays.asList(a1, a2);
        Set<String> recent = new HashSet<>();

        Anime first = SurpriseAnimePicker.pickRandomFromPool(pool, true, recent, new Random(1));
        Anime second = SurpriseAnimePicker.pickRandomFromPool(pool, true, recent, new Random(1));
        assertNotNull(first);
        assertNotNull(second);
        assertEquals(2, recent.size());
        assertEquals(true, first.id != second.id);

        // Putaran ketiga harus mereset recentKeys dan tetap mengembalikan anime valid
        Anime third = SurpriseAnimePicker.pickRandomFromPool(pool, true, recent, new Random(1));
        assertNotNull(third);
    }

    @Test
    public void emptyOrAllUnsafePoolReturnsNull() {
        assertNull(SurpriseAnimePicker.pickRandomFromPool(Collections.emptyList(), true, new HashSet<>()));
        Anime hentai = makeAnime(99, "Blocked", "Hentai");
        assertNull(SurpriseAnimePicker.pickRandomFromPool(Collections.singletonList(hentai), false, new HashSet<>()));
    }
}
