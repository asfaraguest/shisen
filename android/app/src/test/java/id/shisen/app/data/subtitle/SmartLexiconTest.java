package id.shisen.app.data.subtitle;

import org.junit.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.Assert.*;

public class SmartLexiconTest {

    @Test
    public void testOvergearedSatisfyGameNameCorrections() {
        assertEquals("Selamat datang di Satisfy.",
                SmartLexicon.applyUniversalLexicon("Selamat datang di memuaskan."));

        assertEquals("Aku sedang bermain Satisfy.",
                SmartLexicon.applyUniversalLexicon("Aku sedang bermain memuaskan."));

        assertEquals("Dia adalah pemain Satisfy peringkat satu.",
                SmartLexicon.applyUniversalLexicon("Dia adalah pemain memuaskan peringkat satu."));

        assertEquals("Kapsul Satisfy milikku rusak.",
                SmartLexicon.applyUniversalLexicon("Kapsul memuaskan milikku rusak."));

        assertEquals("Masuk ke Satisfy!",
                SmartLexicon.applyUniversalLexicon("Masuk ke memuaskan!"));

        assertEquals("Di dalam Satisfy, dia sangat kuat.",
                SmartLexicon.applyUniversalLexicon("Di dalam memuaskan, dia sangat kuat."));

        assertEquals("Satisfy adalah game realitas virtual terbaik di dunia.",
                SmartLexicon.applyUniversalLexicon("Memuaskan adalah game realitas virtual terbaik di dunia."));

        assertEquals("Berita Satisfy hari ini sangat heboh.",
                SmartLexicon.applyUniversalLexicon("Berita memuaskan hari ini sangat heboh."));

        assertEquals("Satisfy!",
                SmartLexicon.applyUniversalLexicon("Memuaskan!"));

        assertEquals("Bukan Satisfy!",
                SmartLexicon.applyUniversalLexicon("Bukan memuaskan!"));

        assertEquals("Kompetisi Nasional Satisfy akan segera digelar.",
                SmartLexicon.applyUniversalLexicon("Kompetisi nasional memuaskan akan segera digelar."));

        assertEquals("Terkoneksi ke Satisfy...",
                SmartLexicon.applyUniversalLexicon("Terkoneksi ke memuaskan..."));

        assertEquals("Server Satisfy mengalami pembaruan.",
                SmartLexicon.applyUniversalLexicon("Server memuaskan mengalami pembaruan."));

        assertEquals("Akun Satisfy miliknya telah diblokir.",
                SmartLexicon.applyUniversalLexicon("Akun memuaskan miliknya telah diblokir."));
    }

    @Test
    public void testOvergearedWorldAndCharacterTerms() {
        assertEquals("Keturunan Pagma",
                SmartLexicon.applyUniversalLexicon("penerus pagma"));

        assertEquals("Kitab Langka Pagma",
                SmartLexicon.applyUniversalLexicon("buku langka pagma"));

        assertEquals("Pandai Besi Legendaris",
                SmartLexicon.applyUniversalLexicon("legendary blacksmith"));

        assertEquals("Guild Tzedakah",
                SmartLexicon.applyUniversalLexicon("tzedakah guild"));

        assertEquals("Superkomputer Morpheus",
                SmartLexicon.applyUniversalLexicon("supercomputer morpheus"));

        assertEquals("Cincin Doran",
                SmartLexicon.applyUniversalLexicon("doran's ring"));

        assertEquals("Pavranium",
                SmartLexicon.applyUniversalLexicon("pavranium"));
    }

    @Test
    public void testUniversalRpgAndAnimeGlossary() {
        assertEquals("masuk ke dungeon",
                SmartLexicon.applyUniversalLexicon("masuk ke penjara bawah tanah"));

        assertEquals("guild petualang",
                SmartLexicon.applyUniversalLexicon("serikat petualang"));

        assertEquals("party petualang",
                SmartLexicon.applyUniversalLexicon("pesta petualang"));

        assertEquals("menarik aggro",
                SmartLexicon.applyUniversalLexicon("menarik kebencian"));

        assertEquals("titik spawn",
                SmartLexicon.applyUniversalLexicon("titik bertelur"));

        assertEquals("waktu cooldown",
                SmartLexicon.applyUniversalLexicon("waktu pendinginan"));

        assertEquals("bar HP",
                SmartLexicon.applyUniversalLexicon("bilah kesehatan"));

        assertEquals("Sword Art Online",
                SmartLexicon.applyUniversalLexicon("seni pedang daring"));
    }

    @Test
    public void testSceneContextSanitization() {
        // Percakapan santai
        String casual = SmartLexicon.sanitizeGtxPlusId("saya tidak tahu anda ada di sana", false);
        assertEquals("aku nggak tahu kamu ada di sana", casual);

        // Percakapan formal di istana kerajaan
        String formal = SmartLexicon.sanitizeGtxPlusId("Yang Mulia, saya akan menghadap Paduka besok.", false);
        assertTrue(formal.contains("Yang Mulia"));
        assertTrue(formal.contains("saya") || formal.contains("Saya"));
    }

    @Test
    public void testPronounAutomationOpenSubtitles() {
        List<SubtitleCue> cues = new ArrayList<>();
        cues.add(new SubtitleCue(1000, 3000, "saya tidak mau pergi"));
        cues.add(new SubtitleCue(3500, 5000, "apakah anda serius?"));

        List<SubtitleCue> result = SmartLexicon.automateOpenSubtitlesPronouns(cues, "id", 2, 10.0);
        assertEquals("aku nggak mau pergi", result.get(0).text);
        assertTrue(result.get(1).text.contains("kamu") || result.get(1).text.contains("Apa kamu"));
    }

    @Test
    public void testGemmaMimicPreprocess() {
        assertEquals("All units, deploy now!",
                SmartLexicon.preprocessEnglishForGtx("All units, sortie!"));
        assertEquals("Dodge now!",
                SmartLexicon.preprocessEnglishForGtx("Take evasive action!"));
        assertEquals("Obviously, he was a crybaby.",
                SmartLexicon.preprocessEnglishForGtx("It goes without saying, he was a big baby."));
    }

    @Test
    public void testGemmaMimicPostprocess() {
        assertEquals("lakukan manuver menghindar",
                SmartLexicon.applyUniversalLexicon("ambil tindakan menghindar"));
        assertEquals("kena telak",
                SmartLexicon.applyUniversalLexicon("pukulan langsung"));
        assertEquals("mereka adalah tumbal",
                SmartLexicon.applyUniversalLexicon("mereka adalah domba korban"));
        assertEquals("incaranmu tinggi juga",
                SmartLexicon.applyUniversalLexicon("banjir tinggi"));
        assertEquals("kamu sudah gila",
                SmartLexicon.applyUniversalLexicon("kamu kehilangan akal"));
    }

    @Test
    public void testSanitizeAdsAndWatermarks() {
        List<SubtitleCue> cues = new ArrayList<>();
        cues.add(new SubtitleCue(1000, 3000, "Daftar slot gacor deposit bonus di www.judislot.xyz"));
        cues.add(new SubtitleCue(3500, 5000, "Ayo cepat lari!"));
        cues.add(new SubtitleCue(5500, 7000, "Diterjemahkan oleh Fansub Indonesia"));
        cues.add(new SubtitleCue(7500, 9000, "Tunggu aku! (subscene.com)"));

        List<SubtitleCue> cleaned = SmartLexicon.sanitizeAdsAndWatermarks(cues);
        assertEquals(2, cleaned.size());
        assertEquals("Ayo cepat lari!", cleaned.get(0).text);
        assertEquals("Tunggu aku!", cleaned.get(1).text);
    }

    @Test
    public void testColloquialFansub() {
        assertEquals("kenapa", SmartLexicon.sanitizeGtxPlusId("mengapa", false));
        assertEquals("gimana kalau", SmartLexicon.sanitizeGtxPlusId("bagaimana jika", false));
        assertEquals("kayak gini", SmartLexicon.sanitizeGtxPlusId("seperti ini", false));
        assertEquals("kayak gitu", SmartLexicon.sanitizeGtxPlusId("seperti itu", false));
        assertEquals("tapi", SmartLexicon.sanitizeGtxPlusId("tetapi", false));
        assertEquals("sebenernya", SmartLexicon.sanitizeGtxPlusId("sebenarnya", false));
        assertEquals("ada apa ini sebenarnya?", SmartLexicon.sanitizeGtxPlusId("apa yang sedang terjadi", false));
        assertEquals("nggak usah khawatirin aku", SmartLexicon.sanitizeGtxPlusId("jangan khawatir tentang saya", false));
    }

    @Test
    public void testFansubModePreservesAiPronounsWhileApplyingUniversalAndCasualGlossary() {
        List<SubtitleCue> cues = new ArrayList<>();
        cues.add(new SubtitleCue(0, 2000, "Saya tidak mengerti mengapa dia masuk ke penjara bawah tanah."));
        List<SubtitleCue> result = SmartLexicon.sanitizeCuesWithContext(cues, "fansub", 3, 15.0);
        assertEquals(1, result.size());
        // Mode fansub Tatap menjaga "Saya" (tidak memaksa jadi "aku") sambil menerapkan universal + casual rules
        assertTrue(result.get(0).text.startsWith("Saya "));
        assertTrue(result.get(0).text.contains("kenapa"));
        assertTrue(result.get(0).text.contains("dungeon"));
    }

    @Test
    public void testPreAndPostGtxTermMaskingPreservesSkillAndStun() {
        List<SubtitleCue> cues = java.util.Arrays.asList(
                new SubtitleCue(0, 2000, "Skill: Stun activated!"),
                new SubtitleCue(2000, 4000, "Pagma's Swordsmanship unlocked [Blacksmith's Rage]."),
                new SubtitleCue(4000, 6000, "Pagma's Swordsmanship is a Passive Skill in Satisfy.")
        );
        List<String> candidates = SmartLexicon.extractCandidateTerms(cues, 20);
        assertTrue(candidates.contains("Blacksmith's Rage") || candidates.contains("Pagma's Swordsmanship"));

        java.util.Map<String, String> canonical = new java.util.HashMap<>();
        java.util.regex.Pattern pattern = SmartLexicon.compileMaskPattern(candidates, canonical);
        java.util.Map<String, Integer> termIdx = new java.util.HashMap<>();
        List<String> slots = new ArrayList<>();

        String masked = SmartLexicon.maskProtectedTerms(
                "Activate Skill: Stun and Pagma's Swordsmanship!", pattern, canonical, termIdx, slots);
        assertFalse(masked.contains("Skill"));
        assertFalse(masked.contains("Stun"));
        assertFalse(masked.contains("Pagma's Swordsmanship"));

        // Simulasikan terjemahan mesin yang menyisipkan spasi di token XZ
        String gtxSimulated = masked.replace("XZ0ZX", "XZ 0 ZX");
        String restored = SmartLexicon.unmaskProtectedTerms(gtxSimulated, slots);
        assertTrue(restored.contains("Skill"));
        assertTrue(restored.contains("Stun"));
        assertTrue(restored.contains("Pagma's Swordsmanship"));
    }

    @Test
    public void testOvergearedSkillStunAntiCalqueRules() {
        assertEquals("Skill: Stun aktif!",
                SmartLexicon.applyUniversalLexicon("Keahlian: Setrum aktif!"));
        assertEquals("Skill pasif dalam Overgeared",
                SmartLexicon.applyUniversalLexicon("Keterampilan pasif dalam kelebihan perlengkapan"));
        assertEquals("Musuh terkena Stun!",
                SmartLexicon.applyUniversalLexicon("Musuh terkena setrum!"));
    }

    @Test
    public void testSamplingRegressionFixesNoSentenceCorruption() {
        // 1. "aku melihat" / "kulihat" dan "bertahanlah" tidak boleh ditimpa menjadi "begitu rupanya" / "tunggu sebentar"
        String saw = SmartLexicon.sanitizeGtxPlusId("Baru saja, kupikir aku melihat seseorang berdiri di belakangmu.", false);
        assertTrue("Expected seeing verb preserved, got: " + saw, saw.contains("aku melihat"));
        assertFalse(saw.contains("begitu rupanya"));

        String hang = SmartLexicon.sanitizeGtxPlusId("Bertahanlah! Seseorang akan segera datang menyelamatkan kita!", false);
        assertTrue("Expected Bertahanlah preserved, got: " + hang, hang.startsWith("Bertahanlah!"));

        // 2. "Anda" di tengah kalimat harus menjadi "kamu" huruf kecil, bukan "Kamu" kapital
        String midAnda = SmartLexicon.sanitizeGtxPlusId("Apakah menurut Anda saya akan bergabung dengan Party Anda?", false);
        assertFalse("Mid-sentence Kamu must not be capitalized: " + midAnda, midAnda.contains("menurut Kamu"));
        assertTrue(midAnda.contains("menurut kamu"));
        assertTrue(midAnda.contains("Party-mu"));

        // 3. Pre-GTX harus 100% berbahasa Inggris murni (tanpa kata Indonesia nyasar)
        String pre = SmartLexicon.preprocessEnglishForGtx("Wait, what are you doing here? I see what you mean, it can't be helped.");
        assertFalse(pre.toLowerCase().contains("ngapain"));
        assertFalse(pre.toLowerCase().contains("begitu rupanya"));
        assertFalse(pre.toLowerCase().contains("mau bagaimana"));

        // 4. Safe GTX masking tidak boleh me-mask kata umum seperti "Legendary" atau "Party" secara individual
        java.util.Map<String, String> canon = new java.util.HashMap<>();
        java.util.regex.Pattern safePat = SmartLexicon.compileSafeGtxMaskPattern(
                java.util.Arrays.asList("Legendary", "Party", "Stun", "Pagma's Swordsmanship"), canon);
        java.util.Map<String, Integer> idxMap = new java.util.HashMap<>();
        java.util.List<String> slots = new java.util.ArrayList<>();
        String masked = SmartLexicon.maskProtectedTerms(
                "He is a Legendary Blacksmith in Satisfy using Pagma's Swordsmanship.",
                safePat, canon, idxMap, slots);
        assertTrue("Generic 'Legendary' must remain unmasked for GTX grammar", masked.contains("Legendary"));
        assertFalse("Game title 'Satisfy' must be masked", masked.contains("Satisfy"));
        assertFalse("Multi-word skill must be masked", masked.contains("Pagma's Swordsmanship"));
    }

    @Test
    public void testUntranslatedEnglishDetectionAndFillerCleanup() {
        // Mendeteksi teks English mentah atau gema
        assertTrue(SmartLexicon.isLikelyUntranslatedEnglish(
                "What are you doing here?", "What are you doing here?"));
        assertTrue(SmartLexicon.isLikelyUntranslatedEnglish(
                "Let's go!", "Let's go!"));
        assertTrue(SmartLexicon.isLikelyUntranslatedEnglish(
                "Passive Skill: Pagma's Swordsmanship has been activated.",
                "Passive Skill: Pagma's Swordsmanship has been activated."));
        assertTrue(SmartLexicon.isLikelyUntranslatedEnglish(
                "Wait, are you seriously leaving now?",
                "Wait, are you seriously leaving now?"));
        assertTrue(SmartLexicon.isLikelyUntranslatedEnglish(
                "Run away!", "Run away!"));
        assertTrue(SmartLexicon.isLikelyUntranslatedEnglish(
                "I didn't mean to hurt you, but I think he lied.",
                "Maaf, aku nggak bermaksud, but I think dia bohong."));

        // Tidak boleh false-positive pada kalimat Indonesia dengan istilah RPG/nama karakter
        assertFalse(SmartLexicon.isLikelyUntranslatedEnglish(
                "Activate Skill: Stun!", "Aktifkan Skill: Stun!"));
        assertFalse(SmartLexicon.isLikelyUntranslatedEnglish(
                "Skill: Stun!", "Skill: Stun!"));
        assertFalse(SmartLexicon.isLikelyUntranslatedEnglish(
                "Nibutani?", "Nibutani?"));
        assertFalse(SmartLexicon.isLikelyUntranslatedEnglish(
                "Takashi Sato", "Takashi Sato"));
        assertFalse(SmartLexicon.isLikelyUntranslatedEnglish(
                "I am a player in Satisfy.", "Aku pemain di game Satisfy."));

        // Pembersihan interjeksi / code-switching English umum
        assertEquals("Tunggu, kamu beneran mau pergi sekarang?",
                SmartLexicon.sanitizeGtxPlusId("Wait, kamu beneran mau pergi sekarang?", false));
        assertEquals("Maaf, aku nggak bermaksud begitu.",
                SmartLexicon.sanitizeFansubId("Sorry, aku nggak bermaksud begitu.", false));
        assertEquals("Ngomong-ngomong, kita harus ke guild dulu.",
                SmartLexicon.sanitizeFansubId("Anyway, kita harus ke guild dulu.", false));
        assertEquals("Nggak mungkin!",
                SmartLexicon.sanitizeFansubId("No way!", false));
    }
}
