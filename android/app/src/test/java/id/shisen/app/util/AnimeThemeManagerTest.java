package id.shisen.app.util;

import org.junit.Test;

import id.shisen.app.R;

import static org.junit.Assert.*;

public class AnimeThemeManagerTest {

    @Test
    public void testThemeConstants() {
        assertEquals("neon_blue", AnimeThemeManager.THEME_NEON_BLUE);
        assertEquals("aincrad", AnimeThemeManager.THEME_AINCRAD);
        assertEquals("classic", AnimeThemeManager.THEME_CLASSIC);
        assertEquals("tensura", AnimeThemeManager.THEME_TENSURA);
        assertEquals("liquid_glass", AnimeThemeManager.THEME_LIQUID_GLASS);
        assertEquals("aero", AnimeThemeManager.THEME_AERO);
        assertEquals("catppuccin", AnimeThemeManager.THEME_CATPPUCCIN);
        assertEquals("yorha", AnimeThemeManager.THEME_YORHA);
        assertEquals("manga_ink", AnimeThemeManager.THEME_MANGA_INK);
        assertEquals("sakura", AnimeThemeManager.THEME_SAKURA);
    }

    @Test
    public void testCanvasBackgroundMapping() {
        assertEquals(R.drawable.bg_anime_canvas_cyber,
                AnimeThemeManager.getCanvasBackgroundResIdForTheme(AnimeThemeManager.THEME_NEON_BLUE));
        assertEquals(R.drawable.bg_anime_canvas_shinkai,
                AnimeThemeManager.getCanvasBackgroundResIdForTheme(AnimeThemeManager.THEME_AINCRAD));
        assertEquals(R.drawable.bg_anime_canvas_shinkai,
                AnimeThemeManager.getCanvasBackgroundResIdForTheme(AnimeThemeManager.THEME_CLASSIC));
        assertEquals(R.drawable.bg_tensura_canvas,
                AnimeThemeManager.getCanvasBackgroundResIdForTheme(AnimeThemeManager.THEME_TENSURA));
        assertEquals(R.drawable.bg_anime_canvas_cyber,
                AnimeThemeManager.getCanvasBackgroundResIdForTheme(AnimeThemeManager.THEME_LIQUID_GLASS));
        assertEquals(R.drawable.bg_anime_canvas_sakura,
                AnimeThemeManager.getCanvasBackgroundResIdForTheme(AnimeThemeManager.THEME_SAKURA));
        // Migrasi otomatis tema lama & fallback null/unknown ke Biru Neon (Default)
        assertEquals(R.drawable.bg_anime_canvas_cyber,
                AnimeThemeManager.getCanvasBackgroundResIdForTheme("shinkai"));
        assertEquals(R.drawable.bg_anime_canvas_cyber,
                AnimeThemeManager.getCanvasBackgroundResIdForTheme("ghibli"));
        assertEquals(R.drawable.bg_anime_canvas_cyber,
                AnimeThemeManager.getCanvasBackgroundResIdForTheme(null));
        assertEquals(R.drawable.bg_anime_canvas_cyber,
                AnimeThemeManager.getCanvasBackgroundResIdForTheme("unknown_custom"));
    }

    @Test
    public void testDefaultThemeWithoutContext() {
        assertEquals(AnimeThemeManager.THEME_NEON_BLUE, AnimeThemeManager.getTheme(null));
    }

    @Test
    public void testPaletteGettersPerTheme() {
        assertEquals(0xFF00F0FF, AnimeThemeManager.getPrimaryAccentColorForTheme(AnimeThemeManager.THEME_NEON_BLUE));
        assertEquals(0xFFF59E0B, AnimeThemeManager.getPrimaryAccentColorForTheme(AnimeThemeManager.THEME_AINCRAD));
        assertEquals(0xFF38BDF8, AnimeThemeManager.getPrimaryAccentColorForTheme(AnimeThemeManager.THEME_CLASSIC));
        assertEquals(0xFF4DC3FF, AnimeThemeManager.getPrimaryAccentColorForTheme(AnimeThemeManager.THEME_TENSURA));
        assertEquals(0xFF67E8F9, AnimeThemeManager.getPrimaryAccentColorForTheme(AnimeThemeManager.THEME_LIQUID_GLASS));
        assertEquals(0xFF00F0FF, AnimeThemeManager.getPrimaryAccentColorForTheme("shinkai"));
        assertEquals(0xFF00F0FF, AnimeThemeManager.getPrimaryAccentColorForTheme(null));

        assertEquals(0xFF38BDF8, AnimeThemeManager.getSecondaryAccentColorForTheme(AnimeThemeManager.THEME_NEON_BLUE));
        assertEquals(0xFFFBBF24, AnimeThemeManager.getSecondaryAccentColorForTheme(AnimeThemeManager.THEME_AINCRAD));
        assertEquals(0xFF818CF8, AnimeThemeManager.getSecondaryAccentColorForTheme(AnimeThemeManager.THEME_CLASSIC));
        assertEquals(0xFF38BDF8, AnimeThemeManager.getSecondaryAccentColorForTheme(AnimeThemeManager.THEME_TENSURA));
        assertEquals(0xFF38BDF8, AnimeThemeManager.getSecondaryAccentColorForTheme(AnimeThemeManager.THEME_LIQUID_GLASS));

        if (AnimeThemeManager.isMobileSaoEnabled()) {
            assertEquals(0xFF191C22, AnimeThemeManager.getSurfaceColorForTheme(AnimeThemeManager.THEME_NEON_BLUE));
            assertEquals(0xFF191C22, AnimeThemeManager.getSurfaceColorForTheme(AnimeThemeManager.THEME_AINCRAD));
            assertEquals(0xFF2E3440, AnimeThemeManager.getBorderColorForTheme(AnimeThemeManager.THEME_NEON_BLUE));
            assertEquals(0xFF111317, AnimeThemeManager.getVoidColorForTheme(AnimeThemeManager.THEME_NEON_BLUE));
        } else {
            assertEquals(0xFF0E1424, AnimeThemeManager.getSurfaceColorForTheme(AnimeThemeManager.THEME_NEON_BLUE));
            assertEquals(0xFF10162A, AnimeThemeManager.getSurfaceColorForTheme(AnimeThemeManager.THEME_CLASSIC));
            assertEquals(0xC40A1B38, AnimeThemeManager.getSurfaceColorForTheme(AnimeThemeManager.THEME_TENSURA));
            assertEquals(0x6B121E33, AnimeThemeManager.getSurfaceColorForTheme(AnimeThemeManager.THEME_LIQUID_GLASS));

            assertEquals(0xFF1E2C4A, AnimeThemeManager.getBorderColorForTheme(AnimeThemeManager.THEME_NEON_BLUE));
            assertEquals(0xFF233252, AnimeThemeManager.getBorderColorForTheme(AnimeThemeManager.THEME_CLASSIC));
            assertEquals(0x6638BDF8, AnimeThemeManager.getBorderColorForTheme(AnimeThemeManager.THEME_TENSURA));
            assertEquals(0x59FFFFFF, AnimeThemeManager.getBorderColorForTheme(AnimeThemeManager.THEME_LIQUID_GLASS));

            assertEquals(0xFF060810, AnimeThemeManager.getVoidColorForTheme(AnimeThemeManager.THEME_NEON_BLUE));
            assertEquals(0xFF0A0D18, AnimeThemeManager.getVoidColorForTheme(AnimeThemeManager.THEME_CLASSIC));
            assertEquals(0xFF050E22, AnimeThemeManager.getVoidColorForTheme(AnimeThemeManager.THEME_TENSURA));
            assertEquals(0xFF060B14, AnimeThemeManager.getVoidColorForTheme(AnimeThemeManager.THEME_LIQUID_GLASS));
        }
    }

    @Test
    public void testSaoPaletteAndBlendArgb() {
        assertEquals(0xFF111317, AnimeThemeManager.getSaoVoidColor());
        assertEquals(0xFF191C22, AnimeThemeManager.getSaoSurfaceColor());
        assertEquals(0xFF21252D, AnimeThemeManager.getSaoElevatedColor());
        assertEquals(0xFF2E3440, AnimeThemeManager.getSaoHairlineColor());
        assertEquals(0xFF000000, AnimeThemeManager.blendArgb(0xFF000000, 0xFFFFFFFF, 0f));
        assertEquals(0xFFFFFFFF, AnimeThemeManager.blendArgb(0xFF000000, 0xFFFFFFFF, 1f));
        assertEquals(0xFF808080, AnimeThemeManager.blendArgb(0xFF000000, 0xFFFFFFFF, 0.5f));
    }

    @Test
    public void testWithAlphaClampingAndComposition() {
        assertEquals(0x80FB7185, AnimeThemeManager.withAlpha(0xFFFB7185, 0x80));
        assertEquals(0x00FB7185, AnimeThemeManager.withAlpha(0xFFFB7185, -20));
        assertEquals(0xFFFB7185, AnimeThemeManager.withAlpha(0xFFFB7185, 400));
    }

    @Test
    public void testMobileSaoScopeMatchesFlavor() {
        assertEquals(!id.shisen.app.ui.player.PlayerKeys.isTv(), AnimeThemeManager.isMobileSaoEnabled());
    }

    @Test
    public void testSaoHoneycombColorsFollowActiveAccent() {
        int neonBlueAccent = AnimeThemeManager.getPrimaryAccentColorForTheme(AnimeThemeManager.THEME_NEON_BLUE);
        int aincradAccent = AnimeThemeManager.getPrimaryAccentColorForTheme(AnimeThemeManager.THEME_AINCRAD);
        assertEquals(AnimeThemeManager.blendArgb(0xFF13161C, neonBlueAccent, 0.06f),
                AnimeThemeManager.getSaoHoneycombFacetColor(neonBlueAccent));
        assertEquals(AnimeThemeManager.blendArgb(0xFF1A1E26, aincradAccent, 0.20f),
                AnimeThemeManager.getSaoHoneycombStrokeColor(aincradAccent));
        assertNotEquals(AnimeThemeManager.getSaoHoneycombStrokeColor(neonBlueAccent),
                AnimeThemeManager.getSaoHoneycombStrokeColor(aincradAccent));
        assertNotEquals(AnimeThemeManager.getSaoHoneycombFacetColor(neonBlueAccent),
                AnimeThemeManager.getSaoHoneycombFacetColor(aincradAccent));
    }

    @Test
    public void testSaoDetailGradientTintColorsFollowActiveAccent() {
        int tensuraAccent = AnimeThemeManager.getPrimaryAccentColorForTheme(AnimeThemeManager.THEME_TENSURA);
        int aincradAccent = AnimeThemeManager.getPrimaryAccentColorForTheme(AnimeThemeManager.THEME_AINCRAD);
        assertEquals(AnimeThemeManager.blendArgb(AnimeThemeManager.getSaoVoidColor(), tensuraAccent, 0.14f),
                AnimeThemeManager.getSaoDetailHeroTintColor(tensuraAccent));
        assertEquals(AnimeThemeManager.blendArgb(AnimeThemeManager.getSaoVoidColor(), aincradAccent, 0.06f),
                AnimeThemeManager.getSaoDetailMidTintColor(aincradAccent));
        assertNotEquals(AnimeThemeManager.getSaoDetailHeroTintColor(tensuraAccent),
                AnimeThemeManager.getSaoDetailHeroTintColor(aincradAccent));
    }

    @Test
    public void testSaoHeaderHudGeometryAndGaugeColors() {
        assertEquals(0, AnimeThemeManager.computeSaoHudTop(-10, 160, 2f));
        assertEquals(48, AnimeThemeManager.computeSaoHudTop(48, 160, 2f));
        // Clamp saat tinggi total hampir habis oleh topInset agar zona HUD minimal 40dp tetap tersisa
        assertEquals(20, AnimeThemeManager.computeSaoHudTop(90, 100, 2f));
        assertEquals(0, AnimeThemeManager.computeSaoHudTop(50, 60, 2f));

        int accent = AnimeThemeManager.getPrimaryAccentColorForTheme(AnimeThemeManager.THEME_NEON_BLUE);
        int secondary = AnimeThemeManager.getSecondaryAccentColorForTheme(AnimeThemeManager.THEME_NEON_BLUE);
        assertEquals(AnimeThemeManager.blendArgb(accent, secondary, 0.45f),
                AnimeThemeManager.getSaoHeaderGaugeEndColor(accent, secondary));
    }

    @Test
    public void testNewThemesAccentAndSecondaryPalettes() {
        assertEquals(0xFF22D3EE, AnimeThemeManager.getPrimaryAccentColorForTheme(AnimeThemeManager.THEME_AERO));
        assertEquals(0xFF34D399, AnimeThemeManager.getSecondaryAccentColorForTheme(AnimeThemeManager.THEME_AERO));
        assertEquals(0xFFCBA6F7, AnimeThemeManager.getPrimaryAccentColorForTheme(AnimeThemeManager.THEME_CATPPUCCIN));
        assertEquals(0xFF89B4FA, AnimeThemeManager.getSecondaryAccentColorForTheme(AnimeThemeManager.THEME_CATPPUCCIN));
        assertEquals(0xFFE2D5B5, AnimeThemeManager.getPrimaryAccentColorForTheme(AnimeThemeManager.THEME_YORHA));
        assertEquals(0xFFF59E0B, AnimeThemeManager.getSecondaryAccentColorForTheme(AnimeThemeManager.THEME_YORHA));
        assertEquals(0xFFFF4757, AnimeThemeManager.getPrimaryAccentColorForTheme(AnimeThemeManager.THEME_MANGA_INK));
        assertEquals(0xFFF43F5E, AnimeThemeManager.getSecondaryAccentColorForTheme(AnimeThemeManager.THEME_MANGA_INK));
    }

    @Test
    public void testThemeCornerRadiusAndBottomDockHelpers() {
        assertEquals(0f, AnimeThemeManager.getThemeCornerRadiusDpForTheme(AnimeThemeManager.THEME_NEON_BLUE, 14f), 0.001f);
        assertEquals(0f, AnimeThemeManager.getThemeCornerRadiusDpForTheme(AnimeThemeManager.THEME_AINCRAD, 14f), 0.001f);
        assertEquals(0f, AnimeThemeManager.getThemeCornerRadiusDpForTheme(AnimeThemeManager.THEME_CATPPUCCIN, 14f), 0.001f);
        assertEquals(2f, AnimeThemeManager.getThemeCornerRadiusDpForTheme(AnimeThemeManager.THEME_MANGA_INK, 14f), 0.001f);
        assertEquals(4f, AnimeThemeManager.getThemeCornerRadiusDpForTheme(AnimeThemeManager.THEME_YORHA, 14f), 0.001f);
        assertEquals(18f, AnimeThemeManager.getThemeCornerRadiusDpForTheme(AnimeThemeManager.THEME_AERO, 18f), 0.001f);
        assertEquals(18f, AnimeThemeManager.getThemeCornerRadiusDpForTheme(AnimeThemeManager.THEME_LIQUID_GLASS, 18f), 0.001f);
        assertEquals(14f, AnimeThemeManager.getThemeCornerRadiusDpForTheme(AnimeThemeManager.THEME_TENSURA, 14f), 0.001f);
        assertEquals(14f, AnimeThemeManager.getThemeCornerRadiusDpForTheme(AnimeThemeManager.THEME_CLASSIC, 14f), 0.001f);

        assertNotEquals(0, AnimeThemeManager.getBottomDockDividerColor(null));
        assertNotEquals(0, AnimeThemeManager.getFoldedMenuScrimColor(null));

        // Pastikan surface & border 4 tema baru berbeda dari Shisen Classic (#10162A / #233252)
        if (!AnimeThemeManager.isMobileSaoEnabled()) {
            assertNotEquals(0xFF10162A, AnimeThemeManager.getSurfaceColorForTheme(AnimeThemeManager.THEME_AERO));
            assertNotEquals(0xFF10162A, AnimeThemeManager.getSurfaceColorForTheme(AnimeThemeManager.THEME_CATPPUCCIN));
            assertNotEquals(0xFF10162A, AnimeThemeManager.getSurfaceColorForTheme(AnimeThemeManager.THEME_YORHA));
            assertNotEquals(0xFF10162A, AnimeThemeManager.getSurfaceColorForTheme(AnimeThemeManager.THEME_MANGA_INK));
            assertEquals(0xFF252538, AnimeThemeManager.getSurfaceColorForTheme(AnimeThemeManager.THEME_CATPPUCCIN));
            assertEquals(0xFF24221A, AnimeThemeManager.getSurfaceColorForTheme(AnimeThemeManager.THEME_YORHA));
            assertEquals(0xFF1A1A20, AnimeThemeManager.getSurfaceColorForTheme(AnimeThemeManager.THEME_MANGA_INK));
            assertEquals(0x8F0F4970, AnimeThemeManager.getSurfaceColorForTheme(AnimeThemeManager.THEME_AERO));
        }
    }
}
