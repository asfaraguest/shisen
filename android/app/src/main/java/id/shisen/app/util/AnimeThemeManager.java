package id.shisen.app.util;

import android.app.Activity;
import android.app.Dialog;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.LayerDrawable;
import android.graphics.drawable.RippleDrawable;
import android.graphics.drawable.StateListDrawable;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.CompoundButton;
import android.widget.ImageView;
import android.widget.ProgressBar;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.TextView;

import androidx.core.content.ContextCompat;
import androidx.core.graphics.ColorUtils;

import id.shisen.app.R;

public class AnimeThemeManager {

    private static final String PREF_NAME = "menatap_theme_prefs";
    private static final String KEY_CURRENT_THEME = "current_anime_theme";

    public static final String THEME_NEON_BLUE = "neon_blue";
    public static final String THEME_AINCRAD = "aincrad";
    public static final String THEME_CLASSIC = "classic";
    public static final String THEME_TENSURA = "tensura";
    public static final String THEME_LIQUID_GLASS = "liquid_glass";
    public static final String THEME_AERO = "aero";
    public static final String THEME_CATPPUCCIN = "catppuccin";
    public static final String THEME_YORHA = "yorha";
    public static final String THEME_MANGA_INK = "manga_ink";
    public static final String THEME_SAKURA = "sakura";

    private static volatile boolean tensuraActiveCache = false;
    private static volatile boolean liquidGlassActiveCache = false;
    private static volatile boolean classicActiveCache = false;
    private static volatile boolean aeroActiveCache = false;
    private static volatile boolean catppuccinActiveCache = false;
    private static volatile boolean yorhaActiveCache = false;
    private static volatile boolean mangaInkActiveCache = false;
    private static volatile boolean sakuraActiveCache = false;
    private static volatile String cachedThemeKey = null;
    private static volatile int themeVersion = 1;

    public static int getThemeVersion() {
        return themeVersion;
    }

    /** Aktifkan estetika SAO S1 (Aincrad Night-Clean) khusus Shisen Mobile untuk tema SAO (Biru Neon & Aincrad). */
    public static boolean isMobileSaoEnabled() {
        return !id.shisen.app.ui.player.PlayerKeys.isTv()
                && !tensuraActiveCache && !liquidGlassActiveCache && !classicActiveCache
                && !aeroActiveCache && !catppuccinActiveCache && !yorhaActiveCache
                && !mangaInkActiveCache && !sakuraActiveCache;
    }

    public static boolean isTensuraTheme() {
        return tensuraActiveCache;
    }

    public static boolean isTensuraTheme(Context context) {
        if (context != null) {
            return THEME_TENSURA.equals(getTheme(context));
        }
        return tensuraActiveCache;
    }

    public static boolean isLiquidGlassTheme() {
        return liquidGlassActiveCache;
    }

    public static boolean isLiquidGlassTheme(Context context) {
        if (context != null) {
            return THEME_LIQUID_GLASS.equals(getTheme(context));
        }
        return liquidGlassActiveCache;
    }

    public static boolean isClassicTheme() {
        return classicActiveCache;
    }

    public static boolean isClassicTheme(Context context) {
        if (context != null) {
            return THEME_CLASSIC.equals(getTheme(context));
        }
        return classicActiveCache;
    }

    public static boolean isAeroTheme(Context context) {
        return context != null ? THEME_AERO.equals(getTheme(context)) : aeroActiveCache;
    }

    public static boolean isCatppuccinTheme(Context context) {
        return context != null ? THEME_CATPPUCCIN.equals(getTheme(context)) : catppuccinActiveCache;
    }

    public static boolean isYorhaTheme(Context context) {
        return context != null ? THEME_YORHA.equals(getTheme(context)) : yorhaActiveCache;
    }

    public static boolean isMangaInkTheme(Context context) {
        return context != null ? THEME_MANGA_INK.equals(getTheme(context)) : mangaInkActiveCache;
    }

    public static boolean isSakuraTheme(Context context) {
        return context != null ? THEME_SAKURA.equals(getTheme(context)) : sakuraActiveCache;
    }

    private static void updateThemeCaches(String theme) {
        cachedThemeKey = theme;
        tensuraActiveCache = THEME_TENSURA.equals(theme);
        liquidGlassActiveCache = THEME_LIQUID_GLASS.equals(theme);
        classicActiveCache = THEME_CLASSIC.equals(theme);
        aeroActiveCache = THEME_AERO.equals(theme);
        catppuccinActiveCache = THEME_CATPPUCCIN.equals(theme);
        yorhaActiveCache = THEME_YORHA.equals(theme);
        mangaInkActiveCache = THEME_MANGA_INK.equals(theme);
        sakuraActiveCache = THEME_SAKURA.equals(theme);
    }

    private static String normalizeThemeKey(String raw) {
        if (THEME_AINCRAD.equals(raw) || THEME_CLASSIC.equals(raw)
                || THEME_TENSURA.equals(raw) || THEME_LIQUID_GLASS.equals(raw)
                || THEME_AERO.equals(raw) || THEME_CATPPUCCIN.equals(raw)
                || THEME_YORHA.equals(raw) || THEME_MANGA_INK.equals(raw)
                || THEME_SAKURA.equals(raw)) {
            return raw;
        }
        // Migrasi otomatis tema lama yang dihapus ("shinkai", "cyber", "ghibli") ke Biru Neon (Default)
        return THEME_NEON_BLUE;
    }

    public static String getTheme(Context context) {
        String cached = cachedThemeKey;
        if (cached != null) return cached;
        if (context == null) return THEME_NEON_BLUE;
        SharedPreferences sp = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
        String theme = normalizeThemeKey(sp.getString(KEY_CURRENT_THEME, THEME_NEON_BLUE));
        updateThemeCaches(theme);
        return theme;
    }

    public static void setTheme(Context context, String themeKey) {
        if (context == null) return;
        String normalized = normalizeThemeKey(themeKey);
        boolean changed = !normalized.equals(cachedThemeKey);
        updateThemeCaches(normalized);
        if (changed) {
            themeVersion++;
        }
        SharedPreferences sp = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
        sp.edit().putString(KEY_CURRENT_THEME, normalized).apply();
    }

    public static int getCanvasBackgroundResId(Context context) {
        return getCanvasBackgroundResIdForTheme(getTheme(context));
    }

    public static int getCanvasBackgroundResIdForTheme(String theme) {
        String normalized = normalizeThemeKey(theme);
        switch (normalized) {
            case THEME_TENSURA:
                return R.drawable.bg_tensura_canvas;
            case THEME_SAKURA:
                return R.drawable.bg_anime_canvas_sakura;
            case THEME_CLASSIC:
            case THEME_AINCRAD:
                return R.drawable.bg_anime_canvas_shinkai;
            case THEME_LIQUID_GLASS:
            case THEME_AERO:
            case THEME_CATPPUCCIN:
            case THEME_YORHA:
            case THEME_MANGA_INK:
            case THEME_NEON_BLUE:
            default:
                return R.drawable.bg_anime_canvas_cyber;
        }
    }

    public static int getPrimaryAccentColor(Context context) {
        return getPrimaryAccentColorForTheme(getTheme(context));
    }

    public static int getPrimaryAccentColorForTheme(String theme) {
        String normalized = normalizeThemeKey(theme);
        switch (normalized) {
            case THEME_AINCRAD:
                return 0xFFF59E0B;
            case THEME_CLASSIC:
                return 0xFF38BDF8;
            case THEME_TENSURA:
                return 0xFF4DC3FF;
            case THEME_LIQUID_GLASS:
                return 0xFF67E8F9;
            case THEME_AERO:
                return 0xFF22D3EE;
            case THEME_CATPPUCCIN:
                return 0xFFCBA6F7;
            case THEME_YORHA:
                return 0xFFE2D5B5;
            case THEME_MANGA_INK:
                return 0xFFFF4757;
            case THEME_SAKURA:
                return 0xFFFF8FAB;
            case THEME_NEON_BLUE:
            default:
                return 0xFF00F0FF;
        }
    }

    public static int getSecondaryAccentColor(Context context) {
        return getSecondaryAccentColorForTheme(getTheme(context));
    }

    public static int getSecondaryAccentColorForTheme(String theme) {
        String normalized = normalizeThemeKey(theme);
        switch (normalized) {
            case THEME_AINCRAD:
                return 0xFFFBBF24;
            case THEME_CLASSIC:
                return 0xFF818CF8;
            case THEME_TENSURA:
                return 0xFF38BDF8;
            case THEME_LIQUID_GLASS:
                return 0xFF38BDF8;
            case THEME_AERO:
                return 0xFF34D399;
            case THEME_CATPPUCCIN:
                return 0xFF89B4FA;
            case THEME_YORHA:
                return 0xFFF59E0B;
            case THEME_MANGA_INK:
                return 0xFFF43F5E;
            case THEME_SAKURA:
                return 0xFFF472B6;
            case THEME_NEON_BLUE:
            default:
                return 0xFF38BDF8;
        }
    }

    public static int getSurfaceColor(Context context) {
        return getSurfaceColorForTheme(getTheme(context));
    }

    private static boolean isSaoKeyForMobile(String normalizedTheme) {
        return !id.shisen.app.ui.player.PlayerKeys.isTv()
                && (THEME_NEON_BLUE.equals(normalizedTheme) || THEME_AINCRAD.equals(normalizedTheme));
    }

    public static int getSurfaceColorForTheme(String theme) {
        String normalized = normalizeThemeKey(theme);
        if (isSaoKeyForMobile(normalized)) return getSaoSurfaceColor();
        switch (normalized) {
            case THEME_AINCRAD:
                return 0xFF191C22;
            case THEME_CLASSIC:
                return 0xFF10162A;
            case THEME_TENSURA:
                return 0xC40A1B38;
            case THEME_LIQUID_GLASS:
                return 0x6B121E33;
            case THEME_AERO:
                return 0x8F0F4970;
            case THEME_CATPPUCCIN:
                return 0xFF252538;
            case THEME_YORHA:
                return 0xFF24221A;
            case THEME_MANGA_INK:
                return 0xFF1A1A20;
            case THEME_SAKURA:
                return 0xFF261322;
            case THEME_NEON_BLUE:
            default:
                return 0xFF0E1424;
        }
    }

    public static int getBorderColor(Context context) {
        return getBorderColorForTheme(getTheme(context));
    }

    public static int getBorderColorForTheme(String theme) {
        String normalized = normalizeThemeKey(theme);
        if (isSaoKeyForMobile(normalized)) return getSaoHairlineColor();
        switch (normalized) {
            case THEME_AINCRAD:
                return 0xFF2E3440;
            case THEME_CLASSIC:
                return 0xFF233252;
            case THEME_TENSURA:
                return 0x6638BDF8;
            case THEME_LIQUID_GLASS:
                return 0x59FFFFFF;
            case THEME_AERO:
                return 0x99E0F7FF;
            case THEME_CATPPUCCIN:
                return 0xFF585B70;
            case THEME_YORHA:
                return 0xFF5E5847;
            case THEME_MANGA_INK:
                return 0xA6E4E4E7;
            case THEME_SAKURA:
                return 0x73FFB3C6;
            case THEME_NEON_BLUE:
            default:
                return 0xFF1E2C4A;
        }
    }

    public static int getVoidColor(Context context) {
        return getVoidColorForTheme(getTheme(context));
    }

    public static int getElevatedColor(Context context) {
        if (isMobileSaoEnabled()) return getSaoElevatedColor();
        return blendArgb(getSurfaceColor(context), getBorderColor(context), 0.45f);
    }

    public static int getVoidColorForTheme(String theme) {
        String normalized = normalizeThemeKey(theme);
        if (isSaoKeyForMobile(normalized)) return getSaoVoidColor();
        switch (normalized) {
            case THEME_AINCRAD:
                return 0xFF111317;
            case THEME_CLASSIC:
                return 0xFF0A0D18;
            case THEME_TENSURA:
                return 0xFF050E22;
            case THEME_LIQUID_GLASS:
                return 0xFF060B14;
            case THEME_AERO:
                return 0xFF061E34;
            case THEME_CATPPUCCIN:
                return 0xFF11111B;
            case THEME_YORHA:
                return 0xFF11110E;
            case THEME_MANGA_INK:
                return 0xFF0A0A0E;
            case THEME_SAKURA:
                return 0xFF160B14;
            case THEME_NEON_BLUE:
            default:
                return 0xFF060810;
        }
    }

    public static int getSaoVoidColor() {
        return 0xFF111317;
    }

    public static int getSaoSurfaceColor() {
        return 0xFF191C22;
    }

    public static int getSaoElevatedColor() {
        return 0xFF21252D;
    }

    public static int getSaoHairlineColor() {
        return 0xFF2E3440;
    }

    public static int withAlpha(int color, int alpha) {
        int clamped = Math.max(0, Math.min(255, alpha));
        return (color & 0x00FFFFFF) | ((clamped & 0xFF) << 24);
    }

    public static int blendArgb(int color1, int color2, float ratio) {
        float c = Math.max(0f, Math.min(1f, ratio));
        float inv = 1f - c;
        int a = Math.round(((color1 >>> 24) & 0xFF) * inv + ((color2 >>> 24) & 0xFF) * c);
        int r = Math.round(((color1 >>> 16) & 0xFF) * inv + ((color2 >>> 16) & 0xFF) * c);
        int g = Math.round(((color1 >>> 8) & 0xFF) * inv + ((color2 >>> 8) & 0xFF) * c);
        int b = Math.round((color1 & 0xFF) * inv + (color2 & 0xFF) * c);
        return ((a & 0xFF) << 24) | ((r & 0xFF) << 16) | ((g & 0xFF) << 8) | (b & 0xFF);
    }

    private static float density(Context context) {
        return context != null ? Math.max(1f, context.getResources().getDisplayMetrics().density) : 2f;
    }

    public static int getSaoHoneycombFacetColor(int accentColor) {
        return blendArgb(0xFF13161C, accentColor, 0.06f);
    }

    public static int getSaoHoneycombStrokeColor(int accentColor) {
        return blendArgb(0xFF1A1E26, accentColor, 0.20f);
    }

    /** Kanvas Gray Night Honeycomb bergaya SAO Mobile beraksen warna tema aktif via BitmapShader tiling. */
    public static Drawable createSaoCanvasDrawable(Context context) {
        return new SaoHoneycombDrawable(density(context), getPrimaryAccentColor(context));
    }

    /** Gradien scrim bawah poster agar menyatu ke latar kartu #191C22 tanpa garis navy. */
    public static Drawable createSaoPosterScrimDrawable() {
        int surf = getSaoSurfaceColor();
        return new GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{0x00000000, withAlpha(surf, 0x80), surf}
        );
    }

    private static final class SaoHoneycombDrawable extends Drawable {
        private static float cachedDensity = -1f;
        private static int cachedAccent = 0;
        private static android.graphics.BitmapShader cachedShader;
        private final float d;
        private final int accentColor;
        private final android.graphics.Paint fillPaint = new android.graphics.Paint();

        SaoHoneycombDrawable(float density, int accentColor) {
            this.d = Math.max(1f, density);
            this.accentColor = accentColor;
        }

        private void ensureShader() {
            if (cachedShader != null && Math.abs(cachedDensity - d) < 0.01f && cachedAccent == accentColor) {
                fillPaint.setShader(cachedShader);
                return;
            }
            // Ukuran tile genap agar simpul heksagon berulang mulus tanpa celah
            int hexW = Math.max(24, Math.round(26f * d));
            if ((hexW & 1) != 0) hexW++;
            float ry = (float) (hexW / Math.sqrt(3.0));
            int tileH = Math.max(36, Math.round(3f * ry));
            if ((tileH & 1) != 0) tileH++;

            float hw = hexW / 2f;
            float segY = tileH / 3f;
            float halfH = tileH / 2f;

            android.graphics.Bitmap bmp = android.graphics.Bitmap.createBitmap(
                    hexW, tileH, android.graphics.Bitmap.Config.ARGB_8888);
            android.graphics.Canvas c = new android.graphics.Canvas(bmp);
            c.drawColor(getSaoVoidColor());

            android.graphics.Paint facetPaint = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
            facetPaint.setStyle(android.graphics.Paint.Style.FILL);
            facetPaint.setColor(withAlpha(getSaoHoneycombFacetColor(accentColor), 0x59));
            facetPaint.setMaskFilter(new android.graphics.BlurMaskFilter(
                    Math.max(2f, 2.2f * d), android.graphics.BlurMaskFilter.Blur.NORMAL));

            android.graphics.Paint strokePaint = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
            strokePaint.setStyle(android.graphics.Paint.Style.STROKE);
            strokePaint.setStrokeWidth(Math.max(1.2f, 1.15f * d));
            // Opacity rendah (~32%) agar pola beraksen tema tetap terasa tanpa mencuri fokus dari katalog
            strokePaint.setColor(withAlpha(getSaoHoneycombStrokeColor(accentColor), 0x52));
            strokePaint.setMaskFilter(new android.graphics.BlurMaskFilter(
                    Math.max(1.8f, 1.8f * d), android.graphics.BlurMaskFilter.Blur.NORMAL));

            // Sorot halus faset tengah + salinan horizontal periodik agar halo blur tanpa garis tile
            float[] facetX = {hw - hexW, hw, hw + hexW};
            for (float fx : facetX) {
                c.drawPath(buildHexPath(fx, halfH, hw, segY), facetPaint);
            }

            float[][] centers = {
                    {hw, halfH},
                    {-hw, halfH}, {hexW + hw, halfH},
                    {hw, -halfH}, {hw, tileH + halfH},
                    {0f, 0f}, {hexW, 0f},
                    {0f, tileH}, {hexW, tileH}
            };
            for (float[] pt : centers) {
                c.drawPath(buildHexPath(pt[0], pt[1], hw, segY), strokePaint);
            }

            cachedShader = new android.graphics.BitmapShader(
                    bmp, android.graphics.Shader.TileMode.REPEAT, android.graphics.Shader.TileMode.REPEAT);
            cachedDensity = d;
            cachedAccent = accentColor;
            fillPaint.setFilterBitmap(true);
            fillPaint.setShader(cachedShader);
        }

        private static android.graphics.Path buildHexPath(float cx, float cy, float hw, float ry) {
            android.graphics.Path p = new android.graphics.Path();
            p.moveTo(cx, cy - ry);
            p.lineTo(cx + hw, cy - ry * 0.5f);
            p.lineTo(cx + hw, cy + ry * 0.5f);
            p.lineTo(cx, cy + ry);
            p.lineTo(cx - hw, cy + ry * 0.5f);
            p.lineTo(cx - hw, cy - ry * 0.5f);
            p.close();
            return p;
        }

        @Override
        public void draw(android.graphics.Canvas canvas) {
            ensureShader();
            canvas.drawRect(getBounds(), fillPaint);
        }

        @Override
        public void setAlpha(int alpha) {
            fillPaint.setAlpha(alpha);
        }

        @Override
        public void setColorFilter(android.graphics.ColorFilter colorFilter) {
            fillPaint.setColorFilter(colorFilter);
        }

        @Override
        public int getOpacity() {
            return android.graphics.PixelFormat.OPAQUE;
        }
    }

    /** Header atas HUD ala Sword Art Online (Mobile) atau aurora gradient (TV). */
    public static Drawable createAuroraHeaderDrawable(Context context) {
        return createAuroraHeaderDrawable(context, 0);
    }

    public static Drawable createAuroraHeaderDrawable(Context context, int topInsetPx) {
        int accent = getPrimaryAccentColor(context);
        int secondary = getSecondaryAccentColor(context);
        if (isMobileSaoEnabled()) {
            return new SaoHeaderHudDrawable(density(context), accent, secondary, Math.max(0, topInsetPx));
        }
        if (!id.shisen.app.ui.player.PlayerKeys.isTv() && isTensuraTheme(context)) {
            return new TensuraHeaderDrawable(density(context), accent, Math.max(0, topInsetPx));
        }
        if (!id.shisen.app.ui.player.PlayerKeys.isTv() && isLiquidGlassTheme(context)) {
            return new LiquidGlassHeaderDrawable(density(context));
        }
        if (!id.shisen.app.ui.player.PlayerKeys.isTv() && isAeroTheme(context)) {
            return buildAeroGelLayer(
                    0f,
                    new int[]{0xDE0E5A8A, 0x8A083656, 0x00062038},
                    Math.max(1, Math.round(density(context))),
                    0x55E0F7FF);
        }
        if (!id.shisen.app.ui.player.PlayerKeys.isTv() && (isCatppuccinTheme(context) || isYorhaTheme(context) || isMangaInkTheme(context) || isSakuraTheme(context))) {
            return new GradientDrawable(
                    GradientDrawable.Orientation.TOP_BOTTOM,
                    new int[]{withAlpha(getSurfaceColor(context), 0xE6), withAlpha(getVoidColor(context), 0x99), 0x00000000}
            );
        }
        return new GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{withAlpha(accent, 0x2A), withAlpha(secondary, 0x12), 0x00000000}
        );
    }

    /** Hitung posisi vertikal awal zona HUD SAO di bawah status bar/notch agar tidak bertabrakan. */
    public static int computeSaoHudTop(int topInsetPx, int totalHeightPx, float density) {
        float d = Math.max(1f, density);
        int minHudHeight = Math.round(40f * d);
        int maxTop = Math.max(0, totalHeightPx - minHudHeight);
        return Math.max(0, Math.min(topInsetPx, maxTop));
    }

    /** Warna ujung gradasi gauge SAO agar harmonis dengan tema aktif. */
    public static int getSaoHeaderGaugeEndColor(int accentColor, int secondaryColor) {
        return blendArgb(accentColor, secondaryColor, 0.45f);
    }

    /** Badge kategori aktif pada header SAO (rail vertikal kiri + sudut kanan-atas chamfered 45°). */
    public static Drawable createSaoHeaderBadgeDrawable(Context context) {
        if (!isMobileSaoEnabled()) {
            return createSearchCapsuleDrawable(context);
        }
        int accent = getPrimaryAccentColor(context);
        return createSaoChamferedDrawable(
                context,
                withAlpha(getSaoVoidColor(), 0xD9),
                withAlpha(getSaoHairlineColor(), 0xCC),
                accent,
                5f,
                1f,
                false
        );
    }

    /** Kapsul trigger & terminal pencarian pada header SAO (sudut chamfered 45°). */
    public static Drawable createSaoHeaderSearchDrawable(Context context, boolean isInputTerminal) {
        if (!isMobileSaoEnabled()) {
            return createSearchCapsuleDrawable(context);
        }
        int accent = getPrimaryAccentColor(context);
        int fill = isInputTerminal ? getSaoVoidColor() : getSaoSurfaceColor();
        int stroke = isInputTerminal ? withAlpha(accent, 0xCC) : withAlpha(getSaoHairlineColor(), 0xCC);
        return createSaoChamferedDrawable(context, fill, stroke, Color.TRANSPARENT, 6f, 1f, !isInputTerminal);
    }

    /** Bentuk poligon chamfered 45° khas UI Aincrad SAO untuk header emblem, badge, dan trigger search. */
    public static Drawable createSaoChamferedDrawable(
            Context context,
            int fillColor,
            int strokeColor,
            int leftAccentColor,
            float bevelDp,
            float strokeDp,
            boolean withRipple) {
        float d = density(context);
        SaoChamferedDrawable base = new SaoChamferedDrawable(
                d, fillColor, strokeColor, leftAccentColor, bevelDp, strokeDp);
        if (!withRipple) return base;
        int accent = getPrimaryAccentColor(context);
        return new RippleDrawable(ColorStateList.valueOf(withAlpha(accent, 0x33)), base, null);
    }

    private static final class SaoChamferedDrawable extends Drawable {
        private final float d;
        private final int fillColor;
        private final int strokeColor;
        private final int leftAccentColor;
        private final float bevelPx;
        private final float strokePx;
        private final android.graphics.Paint fillPaint = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
        private final android.graphics.Paint strokePaint = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
        private final android.graphics.Path path = new android.graphics.Path();

        SaoChamferedDrawable(float density, int fillColor, int strokeColor, int leftAccentColor, float bevelDp, float strokeDp) {
            this.d = Math.max(1f, density);
            this.fillColor = fillColor;
            this.strokeColor = strokeColor;
            this.leftAccentColor = leftAccentColor;
            this.bevelPx = Math.max(0f, bevelDp) * this.d;
            this.strokePx = Math.max(0.8f, strokeDp * this.d);

            fillPaint.setStyle(android.graphics.Paint.Style.FILL);
            fillPaint.setColor(fillColor);

            strokePaint.setStyle(android.graphics.Paint.Style.STROKE);
            strokePaint.setStrokeWidth(strokePx);
            strokePaint.setColor(strokeColor);
        }

        @Override
        protected void onBoundsChange(android.graphics.Rect b) {
            super.onBoundsChange(b);
            path.reset();
            if (b.isEmpty()) return;
            float half = strokePx * 0.5f;
            float l = b.left + half;
            float t = b.top + half;
            float r = b.right - half;
            float bot = b.bottom - half;
            float c = Math.min(bevelPx, Math.min((r - l) * 0.4f, (bot - t) * 0.45f));

            if (leftAccentColor != Color.TRANSPARENT) {
                // Sisi kiri lurus untuk rail aksen vertikal, chamfer di sudut kanan atas & bawah
                path.moveTo(l, t);
                path.lineTo(r - c, t);
                path.lineTo(r, t + c);
                path.lineTo(r, bot);
                path.lineTo(l, bot);
                path.close();
            } else {
                // Chamfer diagonal kiri-atas & kanan-bawah
                path.moveTo(l + c, t);
                path.lineTo(r, t);
                path.lineTo(r, bot - c);
                path.lineTo(r - c, bot);
                path.lineTo(l, bot);
                path.lineTo(l, t + c);
                path.close();
            }
        }

        @Override
        public void draw(android.graphics.Canvas canvas) {
            android.graphics.Rect b = getBounds();
            if (b.isEmpty()) return;
            if (fillColor != Color.TRANSPARENT) {
                canvas.drawPath(path, fillPaint);
            }
            if (strokeColor != Color.TRANSPARENT) {
                canvas.drawPath(path, strokePaint);
            }
            if (leftAccentColor != Color.TRANSPARENT) {
                fillPaint.setColor(leftAccentColor);
                float railW = Math.max(2f, 2.2f * d);
                canvas.drawRect(b.left, b.top, b.left + railW, b.bottom, fillPaint);
                fillPaint.setColor(fillColor);
            }
        }

        @Override public void setAlpha(int alpha) { fillPaint.setAlpha(alpha); strokePaint.setAlpha(alpha); }
        @Override public void setColorFilter(android.graphics.ColorFilter cf) { fillPaint.setColorFilter(cf); strokePaint.setColorFilter(cf); }
        @Override @SuppressWarnings("deprecation") public int getOpacity() { return android.graphics.PixelFormat.TRANSLUCENT; }
    }

    /** Kanvas HUD header Sword Art Online: L-bracket, top hairline, dan slanted HP/Sync gauge strip. */
    private static final class SaoHeaderHudDrawable extends Drawable {
        private final float d;
        private final int accentColor;
        private final int secondaryColor;
        private final int topInsetPx;
        private final android.graphics.Paint paint = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
        private final android.graphics.Path trackPath = new android.graphics.Path();
        private final android.graphics.Path fillPath = new android.graphics.Path();
        private android.graphics.Shader bgShader;
        private android.graphics.Shader gaugeShader;

        SaoHeaderHudDrawable(float density, int accentColor, int secondaryColor, int topInsetPx) {
            this.d = Math.max(1f, density);
            this.accentColor = accentColor;
            this.secondaryColor = secondaryColor;
            this.topInsetPx = Math.max(0, topInsetPx);
        }

        @Override
        protected void onBoundsChange(android.graphics.Rect b) {
            super.onBoundsChange(b);
            if (b.isEmpty()) return;
            int voidColor = getSaoVoidColor();
            int hudTop = computeSaoHudTop(topInsetPx, b.height(), d);
            float tHud = Math.min(0.85f, (float) hudTop / Math.max(1f, b.height()));

            bgShader = new android.graphics.LinearGradient(
                    0f, b.top, 0f, b.bottom,
                    new int[]{voidColor, withAlpha(voidColor, 0xEB), withAlpha(0xFF151922, 0xCC), withAlpha(voidColor, 0x00)},
                    new float[]{0f, tHud, Math.min(0.95f, tHud + (1f - tHud) * 0.72f), 1f},
                    android.graphics.Shader.TileMode.CLAMP);

            float padH = 10f * d;
            float gaugeH = 3.2f * d;
            float gaugeBottom = b.bottom - 1.5f * d;
            float gaugeTop = gaugeBottom - gaugeH;
            float gaugeLeft = b.left + padH;
            float gaugeTrackW = Math.min((b.width() - padH * 2f) * 0.44f, 180f * d);
            float slant = gaugeH * 1.15f;

            trackPath.reset();
            trackPath.moveTo(gaugeLeft, gaugeTop);
            trackPath.lineTo(gaugeLeft + gaugeTrackW, gaugeTop);
            trackPath.lineTo(gaugeLeft + gaugeTrackW - slant, gaugeBottom);
            trackPath.lineTo(gaugeLeft, gaugeBottom);
            trackPath.close();

            float gaugeFillW = gaugeTrackW * 0.72f;
            fillPath.reset();
            fillPath.moveTo(gaugeLeft, gaugeTop);
            fillPath.lineTo(gaugeLeft + gaugeFillW, gaugeTop);
            fillPath.lineTo(gaugeLeft + gaugeFillW - slant, gaugeBottom);
            fillPath.lineTo(gaugeLeft, gaugeBottom);
            fillPath.close();

            gaugeShader = new android.graphics.LinearGradient(
                    gaugeLeft, gaugeTop, gaugeLeft + gaugeFillW, gaugeTop,
                    accentColor, getSaoHeaderGaugeEndColor(accentColor, secondaryColor),
                    android.graphics.Shader.TileMode.CLAMP);
        }

        @Override
        public void draw(android.graphics.Canvas canvas) {
            android.graphics.Rect b = getBounds();
            if (b.isEmpty()) return;

            paint.setShader(bgShader);
            paint.setStyle(android.graphics.Paint.Style.FILL);
            canvas.drawRect(b, paint);
            paint.setShader(null);

            int hudTop = computeSaoHudTop(topInsetPx, b.height(), d);
            float padH = 10f * d;
            float topRuleY = hudTop + 1f * d;
            float hairlineThick = Math.max(1f, 0.9f * d);

            // Garis pembatas tipis di bawah status bar + aksen blok kiri
            paint.setColor(withAlpha(getSaoHairlineColor(), 0x73));
            canvas.drawRect(b.left + padH, topRuleY, b.right - padH, topRuleY + hairlineThick, paint);
            paint.setColor(withAlpha(accentColor, 0xCC));
            canvas.drawRect(b.left + padH, topRuleY, b.left + padH + 28f * d, topRuleY + Math.max(1.5f, 1.4f * d), paint);

            // Siku L-bracket kiri-atas & kanan-atas zona HUD
            float arm = 7f * d;
            float bw = Math.max(1.4f, 1.3f * d);
            float bracketTop = hudTop + 3f * d;
            float lX = b.left + 6f * d;
            float rX = b.right - 6f * d;
            paint.setColor(withAlpha(accentColor, 0xD9));
            canvas.drawRect(lX, bracketTop, lX + arm, bracketTop + bw, paint);
            canvas.drawRect(lX, bracketTop, lX + bw, bracketTop + arm, paint);

            paint.setColor(withAlpha(accentColor, 0x99));
            canvas.drawRect(rX - arm, bracketTop, rX, bracketTop + bw, paint);
            canvas.drawRect(rX - bw, bracketTop, rX, bracketTop + arm, paint);

            // SAO Slanted HP/Sync Gauge Track + Active Gradient Fill
            paint.setColor(withAlpha(getSaoHairlineColor(), 0x99));
            canvas.drawPath(trackPath, paint);

            paint.setShader(gaugeShader);
            canvas.drawPath(fillPath, paint);
            paint.setShader(null);

            // Sekat segmen HP gauge ala SAO
            float gaugeH = 3.2f * d;
            float gaugeBottom = b.bottom - 1.5f * d;
            float gaugeTop = gaugeBottom - gaugeH;
            float gaugeLeft = b.left + padH;
            float gaugeTrackW = Math.min((b.width() - padH * 2f) * 0.44f, 180f * d);
            paint.setColor(getSaoVoidColor());
            float notchW = Math.max(1.2f, 1.2f * d);
            canvas.drawRect(gaugeLeft + gaugeTrackW * 0.24f, gaugeTop, gaugeLeft + gaugeTrackW * 0.24f + notchW, gaugeBottom, paint);
            canvas.drawRect(gaugeLeft + gaugeTrackW * 0.48f, gaugeTop, gaugeLeft + gaugeTrackW * 0.48f + notchW, gaugeBottom, paint);

            // Garis telemetri kanan + diamond pip
            float ruleStart = gaugeLeft + gaugeTrackW + 6f * d;
            float ruleEnd = b.right - padH - 6f * d;
            float ruleY = gaugeBottom - gaugeH * 0.5f;
            if (ruleEnd > ruleStart) {
                paint.setColor(withAlpha(getSaoHairlineColor(), 0xB3));
                canvas.drawRect(ruleStart, ruleY, ruleEnd, ruleY + hairlineThick, paint);
            }
            float pipR = 2.2f * d;
            float pipCx = b.right - padH - 1.5f * d;
            paint.setColor(accentColor);
            canvas.save();
            canvas.rotate(45f, pipCx, ruleY + hairlineThick * 0.5f);
            canvas.drawRect(pipCx - pipR, ruleY - pipR, pipCx + pipR, ruleY + pipR, paint);
            canvas.restore();
        }

        @Override public void setAlpha(int alpha) { paint.setAlpha(alpha); }
        @Override public void setColorFilter(android.graphics.ColorFilter cf) { paint.setColorFilter(cf); }
        @Override @SuppressWarnings("deprecation") public int getOpacity() { return android.graphics.PixelFormat.TRANSLUCENT; }
    }

    /** Header kaca azure tembus pandang dengan garis glow cyan di tepi bawah untuk tema Tensura. */
    private static final class TensuraHeaderDrawable extends Drawable {
        private final float d;
        private final int accentColor;
        private final int topInsetPx;
        private final android.graphics.Paint paint = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
        private android.graphics.Shader bgShader;
        private android.graphics.Shader glowShader;

        TensuraHeaderDrawable(float density, int accentColor, int topInsetPx) {
            this.d = Math.max(1f, density);
            this.accentColor = accentColor;
            this.topInsetPx = Math.max(0, topInsetPx);
        }

        @Override
        protected void onBoundsChange(android.graphics.Rect b) {
            super.onBoundsChange(b);
            if (b.isEmpty()) return;
            bgShader = new android.graphics.LinearGradient(
                    0f, b.top, 0f, b.bottom,
                    new int[]{0xE0050E22, 0xCC081834, 0x800A1B38},
                    new float[]{0f, 0.55f, 1f},
                    android.graphics.Shader.TileMode.CLAMP);
            glowShader = new android.graphics.LinearGradient(
                    b.left, 0f, b.right, 0f,
                    new int[]{0x2238BDF8, 0xCC4DC3FF, 0xFF7DD3FC, 0x6638BDF8},
                    new float[]{0f, 0.25f, 0.55f, 1f},
                    android.graphics.Shader.TileMode.CLAMP);
        }

        @Override
        public void draw(android.graphics.Canvas canvas) {
            android.graphics.Rect b = getBounds();
            if (b.isEmpty()) return;
            paint.setShader(bgShader);
            paint.setStyle(android.graphics.Paint.Style.FILL);
            canvas.drawRect(b, paint);
            paint.setShader(glowShader);
            float lineH = Math.max(1.5f, 1.8f * d);
            canvas.drawRect(b.left + 10f * d, b.bottom - lineH, b.right - 10f * d, b.bottom, paint);
            paint.setShader(null);
        }

        @Override public void setAlpha(int alpha) { paint.setAlpha(alpha); }
        @Override public void setColorFilter(android.graphics.ColorFilter cf) { paint.setColorFilter(cf); }
        @Override @SuppressWarnings("deprecation") public int getOpacity() { return android.graphics.PixelFormat.TRANSLUCENT; }
    }

    /** Kanvas Liquid Glass: latar obsidian-slate dengan orb cahaya cyan & indigo agar kaca bening tampak membiaskan warna. */
    public static Drawable createLiquidGlassCanvasDrawable(Context context) {
        return new LiquidGlassCanvasDrawable();
    }

    /** Kanvas akar tunggal (Single Entry Point) untuk semua tema aktif pada Activity root. */
    public static Drawable createRootCanvasDrawable(Context context) {
        if (context == null) return new LiquidGlassCanvasDrawable();
        boolean isTv = id.shisen.app.ui.player.PlayerKeys.isTv();
        if (!isTv && isMobileSaoEnabled()) {
            return createSaoCanvasDrawable(context);
        }
        if (isLiquidGlassTheme(context)) {
            return createLiquidGlassCanvasDrawable(context);
        }
        if (!isTv && isAeroTheme(context)) {
            return new AeroCanvasDrawable(density(context));
        }
        if (!isTv && isCatppuccinTheme(context)) {
            return new TuiScanlineCanvasDrawable(density(context));
        }
        if (!isTv && isYorhaTheme(context)) {
            return new TacticalGridCanvasDrawable(density(context));
        }
        if (!isTv && isMangaInkTheme(context)) {
            return new MangaHalftoneCanvasDrawable(density(context));
        }
        if (isTv && (isAeroTheme(context)
                || isCatppuccinTheme(context) || isYorhaTheme(context) || isMangaInkTheme(context))) {
            int voidCol = getVoidColor(context);
            return new GradientDrawable(
                    GradientDrawable.Orientation.TOP_BOTTOM,
                    new int[]{blendArgb(voidCol, getSurfaceColor(context), 0.35f), voidCol}
            );
        }
        Drawable fallback = ContextCompat.getDrawable(context, getCanvasBackgroundResId(context));
        return fallback != null ? fallback : new android.graphics.drawable.ColorDrawable(getVoidColor(context));
    }

    /** Warna teks kontras di atas latar aksen solid (chip/badge) sesuai tema aktif. */
    public static int getOnAccentTextColor(Context context) {
        if (isMangaInkTheme(context)) return Color.WHITE;
        if (isSakuraTheme(context)) return 0xFF2B0918;
        return 0xFF080C14;
    }

    /** Warna teks kontras di atas tombol aksi utama tema aktif. */
    public static int getPrimaryButtonTextColor(Context context) {
        if (isLiquidGlassTheme(context) || isMangaInkTheme(context)) return Color.WHITE;
        if (isSakuraTheme(context)) return 0xFF2B0918;
        return 0xFF080C14;
    }

    /** Kanvas Frutiger Aero 2007: langit biru-aqua cerah + pita aurora emerald + orba kaca spekular. */
    private static final class AeroCanvasDrawable extends Drawable {
        private final float d;
        private final android.graphics.Paint paint = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
        private android.graphics.Shader skyShader;
        private android.graphics.Shader auroraTop;
        private android.graphics.Shader auroraBottom;

        AeroCanvasDrawable(float density) {
            this.d = Math.max(1f, density);
        }

        @Override
        protected void onBoundsChange(android.graphics.Rect b) {
            super.onBoundsChange(b);
            if (b.isEmpty()) return;
            float w = Math.max(1f, b.width());
            float h = Math.max(1f, b.height());
            skyShader = new android.graphics.LinearGradient(
                    0f, 0f, w * 0.45f, h,
                    new int[]{0xFF073B66, 0xFF0D698B, 0xFF0A4D6E, 0xFF062842},
                    new float[]{0f, 0.34f, 0.72f, 1f},
                    android.graphics.Shader.TileMode.CLAMP);
            auroraTop = new android.graphics.RadialGradient(
                    w * 0.82f, h * 0.14f, Math.max(w, h) * 0.58f,
                    new int[]{0x7834D399, 0x5238BDF8, 0x00073B66},
                    new float[]{0f, 0.46f, 1f},
                    android.graphics.Shader.TileMode.CLAMP);
            auroraBottom = new android.graphics.RadialGradient(
                    w * 0.16f, h * 0.78f, Math.max(w, h) * 0.56f,
                    new int[]{0x660EA5E9, 0x4514B8A6, 0x00062842},
                    new float[]{0f, 0.48f, 1f},
                    android.graphics.Shader.TileMode.CLAMP);
        }

        @Override
        public void draw(android.graphics.Canvas canvas) {
            android.graphics.Rect b = getBounds();
            if (b.isEmpty()) return;
            paint.setStyle(android.graphics.Paint.Style.FILL);
            paint.setShader(skyShader);
            canvas.drawRect(b, paint);
            for (android.graphics.Shader s : new android.graphics.Shader[]{auroraTop, auroraBottom}) {
                if (s != null) {
                    paint.setShader(s);
                    canvas.drawRect(b, paint);
                }
            }
            paint.setShader(null);
            // Orba kaca bokeh 3D khas Frutiger Aero
            float w = b.width();
            float h = b.height();
            float[][] bubbles = {
                    {0.15f, 0.19f, 44f}, {0.78f, 0.28f, 34f},
                    {0.62f, 0.68f, 52f}, {0.24f, 0.84f, 28f}, {0.86f, 0.82f, 22f}
            };
            for (float[] pt : bubbles) {
                float cx = b.left + w * pt[0];
                float cy = b.top + h * pt[1];
                float r = pt[2] * d;
                paint.setStyle(android.graphics.Paint.Style.FILL);
                paint.setShader(new android.graphics.RadialGradient(
                        cx - r * 0.25f, cy - r * 0.25f, r,
                        new int[]{0x38FFFFFF, 0x1AE0F7FF, 0x0838BDF8},
                        new float[]{0f, 0.55f, 1f},
                        android.graphics.Shader.TileMode.CLAMP));
                canvas.drawCircle(cx, cy, r, paint);
                paint.setShader(null);
                paint.setStyle(android.graphics.Paint.Style.STROKE);
                paint.setStrokeWidth(Math.max(1f, 1.2f * d));
                paint.setColor(0x52FFFFFF);
                canvas.drawCircle(cx, cy, r, paint);
                paint.setStyle(android.graphics.Paint.Style.FILL);
                paint.setColor(0x66FFFFFF);
                canvas.drawCircle(cx - r * 0.34f, cy - r * 0.34f, Math.max(2.2f, r * 0.19f), paint);
            }
        }

        @Override public void setAlpha(int alpha) { paint.setAlpha(alpha); }
        @Override public void setColorFilter(android.graphics.ColorFilter cf) { paint.setColorFilter(cf); }
        @Override @SuppressWarnings("deprecation") public int getOpacity() { return android.graphics.PixelFormat.OPAQUE; }
    }

    /** Kanvas Retro TUI Catppuccin Mocha dengan garis scanline CRT halus. */
    private static final class TuiScanlineCanvasDrawable extends Drawable {
        private final float d;
        private final android.graphics.Paint paint = new android.graphics.Paint();
        private android.graphics.BitmapShader shader;

        TuiScanlineCanvasDrawable(float density) {
            this.d = Math.max(1f, density);
        }

        @Override
        public void draw(android.graphics.Canvas canvas) {
            if (shader == null) {
                int step = Math.max(4, Math.round(3f * d));
                android.graphics.Bitmap bmp = android.graphics.Bitmap.createBitmap(
                        step, step, android.graphics.Bitmap.Config.ARGB_8888);
                android.graphics.Canvas c = new android.graphics.Canvas(bmp);
                c.drawColor(0xFF1E1E2E);
                android.graphics.Paint line = new android.graphics.Paint();
                line.setColor(0xFF181825);
                c.drawRect(0f, 0f, step, Math.max(1f, step * 0.38f), line);
                line.setColor(0x1FCBA6F7);
                c.drawPoint(0f, step - 1f, line);
                shader = new android.graphics.BitmapShader(
                        bmp, android.graphics.Shader.TileMode.REPEAT, android.graphics.Shader.TileMode.REPEAT);
                paint.setShader(shader);
            }
            canvas.drawRect(getBounds(), paint);
        }

        @Override public void setAlpha(int alpha) { paint.setAlpha(alpha); }
        @Override public void setColorFilter(android.graphics.ColorFilter cf) { paint.setColorFilter(cf); }
        @Override @SuppressWarnings("deprecation") public int getOpacity() { return android.graphics.PixelFormat.OPAQUE; }
    }

    /** Kanvas YoRHa Tactical HUD dengan kisi teknik dan tanda silang mikro. */
    private static final class TacticalGridCanvasDrawable extends Drawable {
        private final float d;
        private final android.graphics.Paint paint = new android.graphics.Paint();
        private android.graphics.BitmapShader shader;

        TacticalGridCanvasDrawable(float density) {
            this.d = Math.max(1f, density);
        }

        @Override
        public void draw(android.graphics.Canvas canvas) {
            if (shader == null) {
                int cell = Math.max(24, Math.round(28f * d));
                android.graphics.Bitmap bmp = android.graphics.Bitmap.createBitmap(
                        cell, cell, android.graphics.Bitmap.Config.ARGB_8888);
                android.graphics.Canvas c = new android.graphics.Canvas(bmp);
                c.drawColor(0xFF11110E);
                android.graphics.Paint gp = new android.graphics.Paint();
                gp.setColor(0x1AE2D5B5);
                gp.setStrokeWidth(Math.max(1f, d * 0.8f));
                c.drawLine(0f, 0f, cell, 0f, gp);
                c.drawLine(0f, 0f, 0f, cell, gp);
                gp.setColor(0x38E2D5B5);
                c.drawRect(0f, 0f, Math.max(2f, 2.5f * d), Math.max(2f, 2.5f * d), gp);
                shader = new android.graphics.BitmapShader(
                        bmp, android.graphics.Shader.TileMode.REPEAT, android.graphics.Shader.TileMode.REPEAT);
                paint.setShader(shader);
            }
            canvas.drawRect(getBounds(), paint);
        }

        @Override public void setAlpha(int alpha) { paint.setAlpha(alpha); }
        @Override public void setColorFilter(android.graphics.ColorFilter cf) { paint.setColorFilter(cf); }
        @Override @SuppressWarnings("deprecation") public int getOpacity() { return android.graphics.PixelFormat.OPAQUE; }
    }

    /** Kanvas Sumi Manga Ink dengan tekstur titik halftone komik halus. */
    private static final class MangaHalftoneCanvasDrawable extends Drawable {
        private final float d;
        private final android.graphics.Paint paint = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
        private android.graphics.BitmapShader shader;

        MangaHalftoneCanvasDrawable(float density) {
            this.d = Math.max(1f, density);
        }

        @Override
        public void draw(android.graphics.Canvas canvas) {
            if (shader == null) {
                int step = Math.max(10, Math.round(10f * d));
                android.graphics.Bitmap bmp = android.graphics.Bitmap.createBitmap(
                        step, step, android.graphics.Bitmap.Config.ARGB_8888);
                android.graphics.Canvas c = new android.graphics.Canvas(bmp);
                c.drawColor(0xFF0A0A0E);
                android.graphics.Paint dp = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
                dp.setColor(0x18FFFFFF);
                c.drawCircle(step * 0.25f, step * 0.25f, Math.max(1f, 1.0f * d), dp);
                dp.setColor(0x14FF4757);
                c.drawCircle(step * 0.75f, step * 0.75f, Math.max(1f, 0.9f * d), dp);
                shader = new android.graphics.BitmapShader(
                        bmp, android.graphics.Shader.TileMode.REPEAT, android.graphics.Shader.TileMode.REPEAT);
                paint.setShader(shader);
            }
            canvas.drawRect(getBounds(), paint);
        }

        @Override public void setAlpha(int alpha) { paint.setAlpha(alpha); }
        @Override public void setColorFilter(android.graphics.ColorFilter cf) { paint.setColorFilter(cf); }
        @Override @SuppressWarnings("deprecation") public int getOpacity() { return android.graphics.PixelFormat.OPAQUE; }
    }

    private static final class LiquidGlassCanvasDrawable extends Drawable {
        private final android.graphics.Paint paint = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
        private android.graphics.Shader orbTopLeft;
        private android.graphics.Shader orbCenterRight;
        private android.graphics.Shader orbBottomLeft;

        @Override
        protected void onBoundsChange(android.graphics.Rect b) {
            super.onBoundsChange(b);
            if (b.isEmpty()) return;
            float w = Math.max(1f, b.width());
            float h = Math.max(1f, b.height());
            orbTopLeft = new android.graphics.RadialGradient(
                    w * 0.18f, h * 0.14f, Math.max(w, h) * 0.54f,
                    new int[]{0x8C06B6D4, 0x452563EB, 0x00060B14},
                    new float[]{0f, 0.45f, 1f},
                    android.graphics.Shader.TileMode.CLAMP);
            orbCenterRight = new android.graphics.RadialGradient(
                    w * 0.88f, h * 0.46f, Math.max(w, h) * 0.58f,
                    new int[]{0x7A3B82F6, 0x408B5CF6, 0x00060B14},
                    new float[]{0f, 0.5f, 1f},
                    android.graphics.Shader.TileMode.CLAMP);
            orbBottomLeft = new android.graphics.RadialGradient(
                    w * 0.25f, h * 0.86f, Math.max(w, h) * 0.52f,
                    new int[]{0x7338BDF8, 0x38312E81, 0x00060B14},
                    new float[]{0f, 0.48f, 1f},
                    android.graphics.Shader.TileMode.CLAMP);
        }

        @Override
        public void draw(android.graphics.Canvas canvas) {
            android.graphics.Rect b = getBounds();
            if (b.isEmpty()) return;
            paint.setShader(null);
            paint.setColor(0xFF060B14);
            canvas.drawRect(b, paint);
            for (android.graphics.Shader s : new android.graphics.Shader[]{orbTopLeft, orbCenterRight, orbBottomLeft}) {
                if (s != null) {
                    paint.setShader(s);
                    canvas.drawRect(b, paint);
                }
            }
            paint.setShader(null);
        }

        @Override public void setAlpha(int alpha) { paint.setAlpha(alpha); }
        @Override public void setColorFilter(android.graphics.ColorFilter cf) { paint.setColorFilter(cf); }
        @Override @SuppressWarnings("deprecation") public int getOpacity() { return android.graphics.PixelFormat.OPAQUE; }
    }

    /** Header Liquid Glass dengan kilau spekular atas dan garis kristal bawah. */
    private static final class LiquidGlassHeaderDrawable extends Drawable {
        private final float d;
        private final android.graphics.Paint paint = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
        private android.graphics.Shader bgShader;
        private android.graphics.Shader bottomLineShader;

        LiquidGlassHeaderDrawable(float density) {
            this.d = Math.max(1f, density);
        }

        @Override
        protected void onBoundsChange(android.graphics.Rect b) {
            super.onBoundsChange(b);
            if (b.isEmpty()) return;
            bgShader = new android.graphics.LinearGradient(
                    0f, b.top, 0f, b.bottom,
                    new int[]{0x8014233C, 0x590D182B, 0x2E08101C},
                    new float[]{0f, 0.55f, 1f},
                    android.graphics.Shader.TileMode.CLAMP);
            bottomLineShader = new android.graphics.LinearGradient(
                    b.left, 0f, b.right, 0f,
                    new int[]{0x1AFFFFFF, 0x73FFFFFF, 0x1AFFFFFF},
                    new float[]{0f, 0.5f, 1f},
                    android.graphics.Shader.TileMode.CLAMP);
        }

        @Override
        public void draw(android.graphics.Canvas canvas) {
            android.graphics.Rect b = getBounds();
            if (b.isEmpty()) return;
            paint.setShader(bgShader);
            canvas.drawRect(b, paint);
            paint.setShader(null);
            float lineH = Math.max(1f, d);
            paint.setColor(0x33FFFFFF);
            canvas.drawRect(b.left, b.top, b.right, b.top + lineH, paint);
            paint.setShader(bottomLineShader);
            canvas.drawRect(b.left, b.bottom - lineH, b.right, b.bottom, paint);
            paint.setShader(null);
        }

        @Override public void setAlpha(int alpha) { paint.setAlpha(alpha); }
        @Override public void setColorFilter(android.graphics.ColorFilter cf) { paint.setColorFilter(cf); }
        @Override @SuppressWarnings("deprecation") public int getOpacity() { return android.graphics.PixelFormat.TRANSLUCENT; }
    }

    public static Drawable createLiquidGlassFloatingPanelDrawable(Context context) {
        float d = density(context);
        return buildLiquidGlassLayer(
                24f * d,
                new int[]{0x8516243B, 0x6B0B1322},
                Math.max(2, Math.round(1.25f * d)),
                0x73FFFFFF
        );
    }

    public static Drawable createSearchCapsuleDrawable(Context context) {
        float d = density(context);
        if (isMobileSaoEnabled()) {
            return createPillDrawable(context, getSaoSurfaceColor(), withAlpha(getSaoHairlineColor(), 0xAA), 1f, 0f);
        }
        if (isTensuraTheme(context)) {
            return createPillDrawable(context, 0xB8081834, 0x6638BDF8, 1.1f, 20f);
        }
        if (isLiquidGlassTheme(context)) {
            return buildLiquidGlassLayer(
                    20f * d,
                    new int[]{0x5C16243A, 0x450B1424},
                    Math.max(1, Math.round(1.1f * d)),
                    0x5EFFFFFF
            );
        }
        if (isAeroTheme(context)) {
            return buildAeroGelLayer(
                    20f * d,
                    new int[]{0x99124E78, 0x780A3352},
                    Math.max(1, Math.round(1.2f * d)),
                    0x99E0F7FF
            );
        }
        if (isCatppuccinTheme(context) || isYorhaTheme(context) || isMangaInkTheme(context)) {
            float radiusDp = isCatppuccinTheme(context) ? 0f : (isMangaInkTheme(context) ? 2f : 4f);
            return createPillDrawable(context, getSurfaceColor(context), getBorderColor(context), 1.1f, radiusDp);
        }
        GradientDrawable gd = new GradientDrawable();
        gd.setShape(GradientDrawable.RECTANGLE);
        gd.setCornerRadius(18f * d);
        gd.setColor(getSurfaceColor(context));
        gd.setStroke(Math.max(1, (int) (1f * d)), getBorderColor(context));
        return gd;
    }

    public static Drawable createSaoRecessedInputDrawable(Context context) {
        float d = density(context);
        float r = 0f;
        int accent = getPrimaryAccentColor(context);
        int hairline = getSaoHairlineColor();
        int voidSteel = getSaoVoidColor();

        StateListDrawable sld = new StateListDrawable();
        GradientDrawable focused = new GradientDrawable();
        focused.setCornerRadius(r);
        focused.setColor(voidSteel);
        focused.setStroke(Math.max(2, Math.round(1.4f * d)), accent);
        sld.addState(new int[]{android.R.attr.state_focused}, focused);

        GradientDrawable normal = new GradientDrawable();
        normal.setCornerRadius(r);
        normal.setColor(voidSteel);
        normal.setStroke(Math.max(1, Math.round(1f * d)), hairline);
        sld.addState(new int[]{}, normal);
        return sld;
    }

    public static Drawable createSaoCircleBadgeDrawable(Context context, int fillColor, int ringColor, float strokeDp) {
        return createSaoSquareBadgeDrawable(context, fillColor, ringColor, strokeDp);
    }

    public static Drawable createSaoSquareBadgeDrawable(Context context, int fillColor, int ringColor, float strokeDp) {
        float d = density(context);
        GradientDrawable gd = new GradientDrawable();
        gd.setShape(GradientDrawable.RECTANGLE);
        gd.setCornerRadius(0f);
        gd.setColor(fillColor);
        if (strokeDp > 0f && ringColor != Color.TRANSPARENT) {
            gd.setStroke(Math.max(1, Math.round(strokeDp * d)), ringColor);
        }
        return gd;
    }

    public static Drawable createSaoEpisodeTileDrawable(Context context, boolean isCurrent, boolean isWatched) {
        float d = density(context);
        float r = 0f;
        int accent = getPrimaryAccentColor(context);
        int surface = getSaoSurfaceColor();
        int hairline = getSaoHairlineColor();
        int hpGreen = 0xFF22C55E;

        int fill = isCurrent ? blendArgb(surface, accent, 0.16f) : surface;
        int stroke = isCurrent ? accent : withAlpha(hairline, 0xAA);

        GradientDrawable base = new GradientDrawable();
        base.setCornerRadius(r);
        base.setColor(fill);
        base.setStroke(Math.max(1, Math.round((isCurrent ? 1.2f : 0.9f) * d)), stroke);

        if (isWatched && !isCurrent) {
            base.setStroke(Math.max(1, Math.round(1f * d)), withAlpha(hpGreen, 0x80));
        }
        return wrapRipple(base, withAlpha(accent, 0x30), r);
    }

    /** Tile episode flat frosted glass 0dp (atau rounded 10dp/12dp untuk Classic/Tensura/Liquid Glass). */
    public static Drawable createMobileGlassEpisodeTileDrawable(Context context, boolean isCurrent, boolean isWatched) {
        float d = density(context);
        float r = isLiquidGlassTheme(context) ? 12f * d
                : (isAeroTheme(context) ? 16f * d
                : (isSakuraTheme(context) ? 15f * d
                : (isYorhaTheme(context) ? 4f * d
                : (isMangaInkTheme(context) ? 2f * d
                : ((isTensuraTheme(context) || isClassicTheme(context)) ? 10f * d : 0f)))));
        int accent = getPrimaryAccentColor(context);
        int surface = getSurfaceColor(context);
        int hpGreen = 0xFF22C55E;

        int fillColor;
        int strokePx;
        int strokeColor;
        if (isCurrent) {
            fillColor = withAlpha(blendArgb(surface, accent, 0.35f), 0xB8);
            strokePx = Math.max(2, Math.round(1.5f * d));
            strokeColor = accent;
        } else if (isWatched) {
            fillColor = withAlpha(blendArgb(surface, hpGreen, 0.12f), 0x8A);
            strokePx = Math.max(1, Math.round(1.0f * d));
            strokeColor = withAlpha(hpGreen, 0x80);
        } else {
            fillColor = withAlpha(surface, 0x99);
            strokePx = Math.max(1, Math.round(1.0f * d));
            strokeColor = blendArgb(0x44FFFFFF, accent, 0.45f);
        }

        GradientDrawable flatGlass = new GradientDrawable();
        flatGlass.setShape(GradientDrawable.RECTANGLE);
        flatGlass.setCornerRadius(r);
        if (isAeroTheme(context)) {
            int[] bgColors = isCurrent
                    ? new int[]{withAlpha(blendArgb(surface, accent, 0.42f), 0xCC), withAlpha(surface, 0xB8)}
                    : (isWatched
                    ? new int[]{withAlpha(blendArgb(surface, hpGreen, 0.18f), 0xA8), withAlpha(surface, 0x8F)}
                    : new int[]{0x990E476E, 0x78082D47});
            return wrapRipple(buildAeroGelLayer(r, bgColors, strokePx, isCurrent ? accent : (isWatched ? withAlpha(hpGreen, 0x80) : 0x8CE0F7FF)),
                    withAlpha(accent, 0x40), r);
        }
        if (isLiquidGlassTheme(context)) {
            int[] bgColors = isCurrent
                    ? new int[]{withAlpha(blendArgb(surface, accent, 0.35f), 0xB8), withAlpha(surface, 0x8C)}
                    : (isWatched
                    ? new int[]{withAlpha(blendArgb(surface, hpGreen, 0.14f), 0x8A), withAlpha(surface, 0x73)}
                    : new int[]{0x6B121E33, 0x520B1424});
            return wrapRipple(buildLiquidGlassLayer(r, bgColors, strokePx, isCurrent ? accent : (isWatched ? withAlpha(hpGreen, 0x80) : 0x59FFFFFF)),
                    withAlpha(accent, 0x38), r);
        }
        if (!isCurrent && !isWatched && (isCatppuccinTheme(context) || isYorhaTheme(context) || isMangaInkTheme(context) || isSakuraTheme(context))) {
            strokeColor = getBorderColor(context);
        }
        flatGlass.setColor(fillColor);
        flatGlass.setStroke(strokePx, strokeColor);
        return wrapRipple(flatGlass, withAlpha(accent, 0x38), r);
    }

    /** Gradien scrim bawah poster untuk tema Tensura agar menyatu ke kaca azure #0A1B38. */
    public static Drawable createTensuraPosterScrimDrawable() {
        return new GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{0x00081834, 0x80081834, 0xEB081834}
        );
    }

    /** Scrim horizontal kiri->kanan untuk Hero Banner sesuai tema aktif. */
    public static Drawable createHeroHorizontalScrimDrawable(Context context) {
        if (context == null || isTensuraTheme(context)) {
            return createTensuraHeroHorizontalScrimDrawable();
        }
        int v = getVoidColor(context);
        return new GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                new int[]{withAlpha(v, 0xE6), withAlpha(v, 0x99), withAlpha(v, 0x1A)}
        );
    }

    /** Scrim vignette bawah halus untuk Hero Banner sesuai tema aktif. */
    public static Drawable createHeroBottomScrimDrawable(Context context) {
        if (context == null || isTensuraTheme(context)) {
            return createFrostedHeroBottomScrimDrawable();
        }
        int v = getVoidColor(context);
        return new GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{withAlpha(v, 0x00), withAlpha(v, 0x80), withAlpha(v, 0xD9)}
        );
    }

    /** Scrim horizontal kiri->kanan untuk Hero Banner Tensura agar teks kiri terbaca jelas di atas poster. */
    public static Drawable createTensuraHeroHorizontalScrimDrawable() {
        return new GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                new int[]{0xE606152D, 0x99081B38, 0x1A081B38}
        );
    }

    /** Scrim vignette bawah halus agar teks metadata & tombol Hero tetap kontras di tema Tensura/Liquid Glass. */
    public static Drawable createFrostedHeroBottomScrimDrawable() {
        return new GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{0x00071122, 0x80071122, 0xD9071122}
        );
    }

    /** Menerapkan frame rounded translucent azure glass + stroke cyan ala tema Tensura pada MaterialCardView. */
    public static void applyTensuraCardFrame(
            com.google.android.material.card.MaterialCardView card,
            Context context,
            boolean isHero) {
        if (card == null) return;
        float d = density(context);
        card.setRadius((isHero ? 16f : 14f) * d);
        card.setCardElevation(0f);
        card.setCardBackgroundColor(isHero ? 0xC4081A38 : 0xB8081834);
        card.setStrokeWidth(Math.max(1, Math.round((isHero ? 1.3f : 1.1f) * d)));
        card.setStrokeColor(isHero ? 0x884DC3FF : 0x664DC3FF);
        if (card.getForeground() instanceof SaoAccentFrameForegroundDrawable) {
            card.setForeground(null);
        }
    }

    /** Scrim poster untuk tema Liquid Glass agar teks kartu bersih di atas kaca bening. */
    public static Drawable createLiquidGlassPosterScrimDrawable() {
        return new GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{0x000A1322, 0x730B1526, 0xCC0D1829}
        );
    }

    /** Menerapkan frame kaca spekular Liquid Glass pada MaterialCardView. */
    public static void applyLiquidGlassCardFrame(
            com.google.android.material.card.MaterialCardView card,
            Context context,
            boolean isHero) {
        if (card == null) return;
        float d = density(context);
        card.setRadius((isHero ? 18f : 16f) * d);
        card.setCardElevation(0f);
        if (!card.isFocused()) {
            card.setCardBackgroundColor(isHero ? 0x73121E33 : 0x6B121E33);
            card.setStrokeWidth(Math.max(1, Math.round(1.1f * d)));
            card.setStrokeColor(isHero ? 0x73FFFFFF : 0x59FFFFFF);
        }
        if (card.getForeground() instanceof SaoAccentFrameForegroundDrawable) {
            card.setForeground(null);
        }
    }

    /** Memulihkan frame kartu Nordic Cold-Frost build awal Shisen (12dp/16dp rounded). */
    public static void applyClassicCardFrame(
            com.google.android.material.card.MaterialCardView card,
            Context context,
            boolean isHero) {
        if (card == null) return;
        float d = density(context);
        card.setRadius((isHero ? 16f : 12f) * d);
        card.setCardElevation((isHero ? 4f : 2f) * d);
        card.setCardBackgroundColor(0xFF10162A);
        card.setStrokeWidth(Math.max(1, Math.round(1f * d)));
        card.setStrokeColor(0xFF233252);
        if (card.getForeground() instanceof SaoAccentFrameForegroundDrawable) {
            card.setForeground(null);
        }
    }

    /** Menerapkan frame kartu seragam sesuai 5 tema aktif di seluruh view & adapter (Single Source of Truth). */
    public static void applyThemedCardFrame(
            com.google.android.material.card.MaterialCardView card,
            Context context,
            boolean isHero) {
        if (card == null || context == null) return;
        boolean isTv = id.shisen.app.ui.player.PlayerKeys.isTv();
        int surface = getSurfaceColor(context);
        int border = getBorderColor(context);
        if (isMobileSaoEnabled()) {
            applySaoCardAccentFrame(card, context, surface, border, getPrimaryAccentColor(context), isHero);
        } else if (!isTv && isTensuraTheme(context)) {
            applyTensuraCardFrame(card, context, isHero);
        } else if (isLiquidGlassTheme(context)) {
            applyLiquidGlassCardFrame(card, context, isHero);
        } else if (!isTv && isClassicTheme(context)) {
            applyClassicCardFrame(card, context, isHero);
        } else if (!isTv && isAeroTheme(context)) {
            float d = density(context);
            card.setRadius((isHero ? 18f : 16f) * d);
            card.setCardElevation(0f);
            card.setCardBackgroundColor(isHero ? 0xA8125C8A : 0x990F4B73);
            card.setStrokeWidth(Math.max(1, Math.round(1.3f * d)));
            card.setStrokeColor(isHero ? 0xE0E0F7FF : 0xAAE0F7FF);
            if (card.getForeground() instanceof SaoAccentFrameForegroundDrawable) {
                card.setForeground(null);
            }
        } else if (!isTv && (isCatppuccinTheme(context) || isYorhaTheme(context) || isMangaInkTheme(context) || isSakuraTheme(context))) {
            float d = density(context);
            float radDp = getThemeCornerRadiusDp(context, isSakuraTheme(context) ? (isHero ? 18f : 15f) : 4f);
            card.setRadius(radDp * d);
            card.setCardElevation(0f);
            card.setCardBackgroundColor(surface);
            card.setStrokeWidth(Math.max(1, Math.round((isHero || isMangaInkTheme(context) ? 1.4f : 1.15f) * d)));
            card.setStrokeColor(isHero ? getPrimaryAccentColor(context) : border);
            if (card.getForeground() instanceof SaoAccentFrameForegroundDrawable) {
                card.setForeground(null);
            }
        } else {
            card.setCardBackgroundColor(surface);
            if (!card.isFocused()) {
                card.setStrokeColor(border);
            }
            if (card.getForeground() instanceof SaoAccentFrameForegroundDrawable) {
                card.setForeground(null);
            }
        }
    }

    /** Menyatukan gradasi scrim bawah & efek pudar poster (Tensura/Liquid Glass) di semua kartu. */
    public static void applyThemedPosterVisuals(
            android.widget.ImageView posterView,
            View scrimView,
            Context context,
            float fadeRatio) {
        if (context == null) return;
        boolean isTv = id.shisen.app.ui.player.PlayerKeys.isTv();
        boolean sao = isMobileSaoEnabled();
        boolean tensura = !isTv && isTensuraTheme(context);
        boolean liquidGlass = !isTv && isLiquidGlassTheme(context);
        boolean aero = !isTv && isAeroTheme(context);

        if (posterView instanceof id.shisen.app.ui.widget.FadingPosterImageView) {
            ((id.shisen.app.ui.widget.FadingPosterImageView) posterView)
                    .setBottomFadeEnabled(tensura || liquidGlass || aero, fadeRatio);
        }
        if (scrimView != null) {
            if (tensura || liquidGlass || aero) {
                scrimView.setVisibility(View.GONE);
            } else {
                scrimView.setVisibility(View.VISIBLE);
                if (sao) {
                    scrimView.setBackground(createSaoPosterScrimDrawable());
                } else {
                    int surf = getSurfaceColor(context);
                    scrimView.setBackground(new GradientDrawable(
                            GradientDrawable.Orientation.TOP_BOTTOM,
                            new int[]{0x00000000, withAlpha(surf, 0x88), surf}
                    ));
                }
            }
        }
    }

    /** Menyelaraskan kartu opsi pada Dedicated Settings View dengan bentuk & border tema aktif. */
    public static void applySettingsCardSurface(View card, Context context) {
        if (card == null || context == null) return;
        float d = density(context);
        int surface = getSurfaceColor(context);
        int border = getBorderColor(context);
        if (isMobileSaoEnabled()) {
            applyBackgroundPreservingPadding(card,
                    createPillDrawable(context, withAlpha(surface, 0xE6), withAlpha(border, 0xC8), 1f, 0f));
        } else if (isTensuraTheme(context)) {
            applyBackgroundPreservingPadding(card,
                    createPillDrawable(context, 0xB8081834, 0x664DC3FF, 1.1f, 12f));
        } else if (isLiquidGlassTheme(context)) {
            Drawable glass = buildLiquidGlassLayer(
                    14f * d,
                    new int[]{0x73121E33, 0x590B1424},
                    Math.max(1, Math.round(1.1f * d)),
                    0x59FFFFFF);
            applyBackgroundPreservingPadding(card, wrapRipple(glass, withAlpha(getPrimaryAccentColor(context), 0x38), 14f * d));
        } else if (isAeroTheme(context)) {
            Drawable gel = buildAeroGelLayer(
                    16f * d,
                    new int[]{0x940E476E, 0x780A3352},
                    Math.max(1, Math.round(1.2f * d)),
                    0x99E0F7FF);
            applyBackgroundPreservingPadding(card, wrapRipple(gel, withAlpha(getPrimaryAccentColor(context), 0x40), 16f * d));
        } else if (isCatppuccinTheme(context) || isYorhaTheme(context) || isMangaInkTheme(context)) {
            float rDp = isCatppuccinTheme(context) ? 0f : (isMangaInkTheme(context) ? 2f : 4f);
            applyBackgroundPreservingPadding(card,
                    wrapRipple(createPillDrawable(context, surface, border, 1.1f, rDp),
                            withAlpha(getPrimaryAccentColor(context), 0x38), rDp * d));
        } else if (isSakuraTheme(context)) {
            float rDp = getThemeCornerRadiusDp(context, 15f);
            applyBackgroundPreservingPadding(card,
                    wrapRipple(createPillDrawable(context, surface, border, 1.1f, rDp),
                            withAlpha(getPrimaryAccentColor(context), 0x38), rDp * d));
        } else {
            applyBackgroundPreservingPadding(card,
                    createPillDrawable(context, surface, border, 1f, 12f));
        }
    }

    /** Menerapkan aksen garis vertikal kiri & siku L-bracket ala System Menu SAO pada MaterialCardView (0dp). */
    public static void applySaoCardAccentFrame(
            com.google.android.material.card.MaterialCardView card,
            Context context,
            int surface,
            int border,
            int accent,
            boolean isHero) {
        if (card == null) return;
        float d = density(context);
        card.setRadius(0f);
        card.setCardElevation(0f);
        card.setCardBackgroundColor(surface);
        card.setStrokeWidth(Math.max(1, Math.round(d)));
        card.setStrokeColor(isHero ? withAlpha(accent, 0x59) : withAlpha(border, 0xB8));

        Drawable existing = card.getForeground();
        if (existing instanceof SaoAccentFrameForegroundDrawable) {
            ((SaoAccentFrameForegroundDrawable) existing).setAccentColor(accent);
            card.invalidate();
            return;
        }
        SaoAccentLinesDrawable accentLines = new SaoAccentLinesDrawable(d, accent, isHero);
        Drawable[] layers = existing != null ? new Drawable[]{accentLines, existing} : new Drawable[]{accentLines};
        card.setForeground(new SaoAccentFrameForegroundDrawable(layers, accentLines));
    }

    private static final class SaoAccentFrameForegroundDrawable extends LayerDrawable {
        private final SaoAccentLinesDrawable linesDrawable;

        SaoAccentFrameForegroundDrawable(Drawable[] layers, SaoAccentLinesDrawable linesDrawable) {
            super(layers);
            this.linesDrawable = linesDrawable;
        }

        void setAccentColor(int accent) {
            linesDrawable.setAccentColor(accent);
        }

        @Override
        public boolean getPadding(android.graphics.Rect padding) {
            if (padding != null) padding.set(0, 0, 0, 0);
            return false;
        }
    }

    private static final class SaoAccentLinesDrawable extends Drawable {
        private final float d;
        private final boolean isHero;
        private int accent;
        private final android.graphics.Paint paint = new android.graphics.Paint();

        SaoAccentLinesDrawable(float density, int accent, boolean isHero) {
            this.d = Math.max(1f, density);
            this.accent = accent;
            this.isHero = isHero;
        }

        void setAccentColor(int accent) {
            this.accent = accent;
        }

        @Override
        public void draw(android.graphics.Canvas canvas) {
            android.graphics.Rect b = getBounds();
            if (b.isEmpty()) return;

            float railW = Math.max(2f, (isHero ? 2.5f : 2f) * d);
            float armLen = (isHero ? 12f : 7f) * d;
            float bracketW = Math.max(1.5f, (isHero ? 1.8f : 1.4f) * d);

            // Garis aksen vertikal kiri khas System Menu SAO
            paint.setColor(withAlpha(accent, isHero ? 0xF2 : 0xD9));
            canvas.drawRect(b.left, b.top, b.left + railW, b.bottom, paint);

            // Siku corner bracket L kiri-atas & kanan-bawah
            paint.setColor(withAlpha(accent, isHero ? 0xFF : 0xE6));
            canvas.drawRect(b.left, b.top, b.left + armLen, b.top + bracketW, paint);
            canvas.drawRect(b.left, b.top, b.left + bracketW, b.top + armLen, paint);

            canvas.drawRect(b.right - armLen, b.bottom - bracketW, b.right, b.bottom, paint);
            canvas.drawRect(b.right - bracketW, b.bottom - armLen, b.right, b.bottom, paint);
        }

        @Override public void setAlpha(int alpha) { paint.setAlpha(alpha); }
        @Override public void setColorFilter(android.graphics.ColorFilter cf) { paint.setColorFilter(cf); }
        @Override @SuppressWarnings("deprecation") public int getOpacity() { return android.graphics.PixelFormat.TRANSLUCENT; }
    }

    public static Drawable createChipDrawable(Context context, boolean isSelected) {
        float d = density(context);
        int accent = getPrimaryAccentColor(context);
        int surface = getSurfaceColor(context);
        int border = getBorderColor(context);
        int focusStrokePx = Math.max(2, Math.round(2f * d));
        if (isMobileSaoEnabled() || isCatppuccinTheme(context)) {
            int fill = isSelected ? accent : (isCatppuccinTheme(context) ? surface : getSaoElevatedColor());
            int stroke = isSelected ? accent : (isCatppuccinTheme(context) ? border : getSaoHairlineColor());
            Drawable normal = createPillDrawable(context, fill, stroke, isSelected ? 0f : 1f, 0f);
            Drawable focused = createPillDrawable(context, isSelected ? accent : withAlpha(accent, 0x26), isSelected ? Color.WHITE : accent, 2f, 0f);
            return wrapFocusRipple(normal, focused, withAlpha(accent, 0x33), 0f);
        }
        if (isAeroTheme(context)) {
            float r = 18f * d;
            int[] cols = isSelected ? new int[]{0xFF34D399, 0xFF06B6D4} : new int[]{0x8A0E466E, 0x6B092D47};
            LayerDrawable normal = buildAeroGelLayer(r, cols, Math.max(1, Math.round(1.1f * d)), isSelected ? 0xE6FFFFFF : 0x8CE0F7FF);
            LayerDrawable focused = buildAeroGelLayer(r, cols, focusStrokePx, isSelected ? Color.WHITE : accent);
            return wrapFocusRipple(normal, focused, 0x45FFFFFF, r);
        }
        if (isLiquidGlassTheme(context)) {
            float r = 16f * d;
            int[] cols = isSelected
                    ? new int[]{withAlpha(accent, 0xD9), withAlpha(accent, 0xA6)}
                    : new int[]{0x6B121E33, 0x520B1424};
            LayerDrawable normal = buildLiquidGlassLayer(r, cols, Math.max(1, Math.round(1.1f * d)), isSelected ? accent : 0x59FFFFFF);
            LayerDrawable focused = buildLiquidGlassLayer(r, cols, focusStrokePx, isSelected ? Color.WHITE : accent);
            return wrapFocusRipple(normal, focused, withAlpha(accent, 0x38), r);
        }
        if (isTensuraTheme(context)) {
            float rDp = 16f;
            Drawable normal = createPillDrawable(context, isSelected ? accent : 0xB8081834, isSelected ? accent : 0x664DC3FF, isSelected ? 0f : 1.1f, rDp);
            Drawable focused = createPillDrawable(context, isSelected ? accent : withAlpha(accent, 0x2E), isSelected ? Color.WHITE : accent, 2f, rDp);
            return wrapFocusRipple(normal, focused, withAlpha(accent, 0x38), rDp * d);
        }
        float rDp = getThemeCornerRadiusDp(context, 16f);
        Drawable normal = createPillDrawable(context, isSelected ? accent : surface, isSelected ? accent : border, isSelected ? 0f : 1.1f, rDp);
        Drawable focused = createPillDrawable(context, isSelected ? accent : withAlpha(accent, 0x26), isSelected ? Color.WHITE : accent, 2f, rDp);
        return wrapFocusRipple(normal, focused, withAlpha(accent, 0x33), rDp * d);
    }

    public static Drawable createMenuPillDrawable(Context context, boolean isActive) {
        float d = density(context);
        int accent = getPrimaryAccentColor(context);
        if (isMobileSaoEnabled()) {
            float r = 0f;
            int surface = getSaoSurfaceColor();
            int elevated = getSaoElevatedColor();
            int hairline = getSaoHairlineColor();
            GradientDrawable gd = new GradientDrawable();
            gd.setCornerRadius(r);
            if (isActive) {
                gd.setColor(blendArgb(elevated, accent, 0.14f));
                gd.setStroke(Math.max(1, Math.round(1.2f * d)), accent);
            } else {
                gd.setColor(surface);
                gd.setStroke(Math.max(1, Math.round(0.9f * d)), withAlpha(hairline, 0xB8));
            }
            return wrapRipple(gd, withAlpha(accent, 0x33), r);
        }
        if (isLiquidGlassTheme(context)) {
            float r = 18f * d;
            LayerDrawable glass = buildLiquidGlassLayer(
                    r,
                    isActive
                            ? new int[]{0x5267E8F9, 0x2E38BDF8}
                            : new int[]{0x2EFFFFFF, 0x14FFFFFF},
                    Math.max(1, Math.round((isActive ? 1.3f : 1.0f) * d)),
                    isActive ? 0xA6FFFFFF : 0x45FFFFFF
            );
            return wrapRipple(glass, 0x40FFFFFF, r);
        }
        if (isAeroTheme(context)) {
            float r = 20f * d;
            LayerDrawable gel = buildAeroGelLayer(
                    r,
                    isActive
                            ? new int[]{0xAA22D3EE, 0x800284C7}
                            : new int[]{0x660E446B, 0x4D07253D},
                    Math.max(1, Math.round((isActive ? 1.4f : 1.0f) * d)),
                    isActive ? 0xE6FFFFFF : 0x73E0F7FF
            );
            return wrapRipple(gel, 0x48FFFFFF, r);
        }
        if (isCatppuccinTheme(context) || isYorhaTheme(context) || isMangaInkTheme(context)) {
            float rDp = isCatppuccinTheme(context) ? 0f : (isMangaInkTheme(context) ? 2f : 4f);
            int sur = getSurfaceColor(context);
            Drawable pill = createPillDrawable(
                    context,
                    isActive ? blendArgb(sur, accent, 0.16f) : sur,
                    isActive ? accent : getBorderColor(context),
                    isActive ? 1.3f : 1.0f,
                    rDp);
            return wrapRipple(pill, withAlpha(accent, 0x38), rDp * d);
        }
        int surface = getSurfaceColor(context);
        int border = getBorderColor(context);

        GradientDrawable gd = new GradientDrawable();
        gd.setShape(GradientDrawable.RECTANGLE);
        gd.setCornerRadius(22f * d);
        if (isActive) {
            gd.setColor(withAlpha(blendArgb(surface, accent, 0.18f), 0xF5));
            gd.setStroke(Math.max(2, (int) (1.8f * d)), accent);
        } else {
            gd.setColor(withAlpha(surface, 0xEB));
            gd.setStroke(Math.max(1, (int) (1f * d)), border);
        }
        return wrapRipple(gd, withAlpha(accent, 0x33), 22f * d);
    }

    /** Latar track kontainer switcher mode (tanpa ripple) mengikuti permukaan & border tema aktif. */
    public static Drawable createModeSwitcherTrackDrawable(Context context) {
        float d = density(context);
        if (isMobileSaoEnabled()) {
            return createPillDrawable(context, getSaoVoidColor(), withAlpha(getSaoHairlineColor(), 0xB8), 0.9f, 0f);
        }
        if (isLiquidGlassTheme(context)) {
            return buildLiquidGlassLayer(
                    18f * d,
                    new int[]{0x26FFFFFF, 0x10FFFFFF},
                    Math.max(1, Math.round(1.0f * d)),
                    0x45FFFFFF);
        }
        if (isAeroTheme(context)) {
            return buildAeroGelLayer(
                    20f * d,
                    new int[]{0x660E446B, 0x4D07253D},
                    Math.max(1, Math.round(1.0f * d)),
                    0x73E0F7FF);
        }
        float rDp = getThemeCornerRadiusDp(context, 22f);
        int trackFill = withAlpha(blendArgb(getVoidColor(context), getSurfaceColor(context), 0.55f), 0xEB);
        return createPillDrawable(context, trackFill, getBorderColor(context), 1.0f, rDp);
    }

    public static Drawable createFabTriggerDrawable(Context context) {
        float d = density(context);
        int accent = getPrimaryAccentColor(context);
        if (isMobileSaoEnabled()) {
            Drawable rect = createPillDrawable(context, getSaoSurfaceColor(), accent, 1.5f, 0f);
            return wrapRipple(rect, withAlpha(accent, 0x40), 0f);
        }
        if (isTensuraTheme(context)) {
            Drawable rect = createPillDrawable(context, 0xCC081834, withAlpha(accent, 0xCC), 1.4f, 12f);
            return wrapRipple(rect, withAlpha(accent, 0x4D), 12f * d);
        }
        if (isLiquidGlassTheme(context)) {
            float r = 24f * d;
            LayerDrawable glass = buildLiquidGlassLayer(
                    r,
                    new int[]{0x7A182A46, 0x590D182A},
                    Math.max(2, Math.round(1.3f * d)),
                    0x88FFFFFF
            );
            return wrapRipple(glass, 0x4DFFFFFF, r);
        }
        if (isAeroTheme(context)) {
            float r = 24f * d;
            LayerDrawable gel = buildAeroGelLayer(
                    r,
                    new int[]{0xCC22D3EE, 0xAA0284C7},
                    Math.max(2, Math.round(1.4f * d)),
                    0xD9FFFFFF
            );
            return wrapRipple(gel, 0x55FFFFFF, r);
        }
        if (isCatppuccinTheme(context) || isYorhaTheme(context) || isMangaInkTheme(context)) {
            float rDp = isCatppuccinTheme(context) ? 0f : (isMangaInkTheme(context) ? 2f : 4f);
            Drawable box = createPillDrawable(context, getSurfaceColor(context), accent, 1.4f, rDp);
            return wrapRipple(box, withAlpha(accent, 0x40), rDp * d);
        }
        int surface = getSurfaceColor(context);

        GradientDrawable gd = new GradientDrawable();
        gd.setShape(GradientDrawable.OVAL);
        gd.setColor(withAlpha(surface, 0xE6));
        gd.setStroke(Math.max(2, (int) (1.5f * d)), withAlpha(accent, 0x88));

        GradientDrawable mask = new GradientDrawable();
        mask.setShape(GradientDrawable.OVAL);
        mask.setColor(Color.WHITE);
        return new RippleDrawable(ColorStateList.valueOf(withAlpha(accent, 0x4D)), gd, mask);
    }

    public static Drawable createPaginationBarDrawable(Context context) {
        float d = density(context);
        if (isMobileSaoEnabled()) {
            return createPillDrawable(context, getSaoSurfaceColor(), getSaoHairlineColor(), 1f, 0f);
        }
        if (isTensuraTheme(context)) {
            return new android.graphics.drawable.ColorDrawable(Color.TRANSPARENT);
        }
        if (isLiquidGlassTheme(context)) {
            return buildLiquidGlassLayer(
                    24f * d,
                    new int[]{0x66121F34, 0x4D0A1322},
                    Math.max(1, Math.round(1.1f * d)),
                    0x59FFFFFF
            );
        }
        if (isAeroTheme(context)) {
            return buildAeroGelLayer(
                    24f * d,
                    new int[]{0x8A0E466E, 0x6B092D47},
                    Math.max(1, Math.round(1.2f * d)),
                    0x8CE0F7FF
            );
        }
        if (isCatppuccinTheme(context) || isYorhaTheme(context) || isMangaInkTheme(context)) {
            float rDp = isCatppuccinTheme(context) ? 0f : (isMangaInkTheme(context) ? 2f : 4f);
            return createPillDrawable(context, getSurfaceColor(context), getBorderColor(context), 1.1f, rDp);
        }
        int accent = getPrimaryAccentColor(context);
        int surface = getSurfaceColor(context);

        GradientDrawable gd = new GradientDrawable();
        gd.setShape(GradientDrawable.RECTANGLE);
        gd.setCornerRadius(24f * d);
        gd.setColor(withAlpha(surface, 0xE6));
        gd.setStroke(Math.max(2, (int) (1.5f * d)), withAlpha(accent, 0x80));
        return gd;
    }

    /** Drawable individual tombol navigasi halaman rasio 1:1 (Left / Center / Right) selaras 5 tema. */
    public static Drawable createPerfectRatioPageDrawable(Context context, boolean isCenterIndicator) {
        float d = density(context);
        int accent = getPrimaryAccentColor(context);
        int surface = getSurfaceColor(context);
        if (isMobileSaoEnabled()) {
            Drawable tile = createPillDrawable(
                    context,
                    isCenterIndicator ? getSaoVoidColor() : withAlpha(getSaoSurfaceColor(), 0xE8),
                    isCenterIndicator ? withAlpha(accent, 0x99) : getSaoHairlineColor(),
                    isCenterIndicator ? 1.2f : 1f,
                    0f);
            return isCenterIndicator ? tile : wrapRipple(tile, withAlpha(accent, 0x38), 0f);
        }
        if (isTensuraTheme(context)) {
            Drawable tile = createPillDrawable(
                    context,
                    isCenterIndicator ? 0xE60D284D : 0xCC071630,
                    isCenterIndicator ? accent : 0x664DC3FF,
                    isCenterIndicator ? 1.3f : 1.1f,
                    12f);
            return isCenterIndicator ? tile : wrapRipple(tile, withAlpha(accent, 0x40), 12f * d);
        }
        if (isLiquidGlassTheme(context)) {
            float r = 22f * d;
            LayerDrawable glass = buildLiquidGlassLayer(
                    r,
                    isCenterIndicator ? new int[]{0x73182A48, 0x590F1B30} : new int[]{0x66121F34, 0x4D0A1322},
                    Math.max(1, Math.round((isCenterIndicator ? 1.3f : 1.1f) * d)),
                    isCenterIndicator ? 0x88FFFFFF : 0x59FFFFFF
            );
            return isCenterIndicator ? glass : wrapRipple(glass, 0x4DFFFFFF, r);
        }
        if (isAeroTheme(context)) {
            float r = 22f * d;
            LayerDrawable gel = buildAeroGelLayer(
                    r,
                    isCenterIndicator ? new int[]{0xAA166396, 0x880B3B5E} : new int[]{0x880E466E, 0x6B092D47},
                    Math.max(1, Math.round((isCenterIndicator ? 1.3f : 1.1f) * d)),
                    isCenterIndicator ? 0xCCFFFFFF : 0x80E0F7FF
            );
            return isCenterIndicator ? gel : wrapRipple(gel, 0x4DFFFFFF, r);
        }
        if (isCatppuccinTheme(context) || isYorhaTheme(context) || isMangaInkTheme(context)) {
            float rDp = isCatppuccinTheme(context) ? 0f : (isMangaInkTheme(context) ? 2f : 4f);
            Drawable tile = createPillDrawable(
                    context,
                    isCenterIndicator ? getVoidColor(context) : surface,
                    isCenterIndicator ? accent : getBorderColor(context),
                    isCenterIndicator ? 1.3f : 1.0f,
                    rDp);
            return isCenterIndicator ? tile : wrapRipple(tile, withAlpha(accent, 0x38), rDp * d);
        }
        Drawable circle = createPillDrawable(
                context,
                withAlpha(surface, isCenterIndicator ? 0xF0 : 0xE6),
                withAlpha(accent, isCenterIndicator ? 0xAA : 0x73),
                isCenterIndicator ? 1.4f : 1.1f,
                22f);
        return isCenterIndicator ? circle : wrapRipple(circle, withAlpha(accent, 0x40), 22f * d);
    }

    public static float getThemeCornerRadiusDp(Context context, float roundedDefaultDp) {
        if (!id.shisen.app.ui.player.PlayerKeys.isTv() && isMobileSaoEnabled()) return 0f;
        return getThemeCornerRadiusDpForTheme(getTheme(context), roundedDefaultDp);
    }

    public static float getThemeCornerRadiusDpForTheme(String theme, float roundedDefaultDp) {
        String n = normalizeThemeKey(theme);
        if (THEME_NEON_BLUE.equals(n) || THEME_AINCRAD.equals(n) || THEME_CATPPUCCIN.equals(n)) {
            return 0f;
        }
        if (THEME_MANGA_INK.equals(n)) return 2f;
        if (THEME_YORHA.equals(n)) return 4f;
        if (THEME_SAKURA.equals(n)) return roundedDefaultDp >= 10f ? Math.max(roundedDefaultDp, 15f) : roundedDefaultDp;
        return roundedDefaultDp;
    }

    /** Drawable dedicated bottom navbar yang adaptif mengikuti 9 tema dan 3 layout alternatif Mobile. */
    public static Drawable createBottomDockDrawable(Context context) {
        return createBottomDockDrawable(context, AppSettings.getUiLayoutMode(context));
    }

    public static Drawable createBottomDockDrawable(Context context, String layoutMode) {
        String mode = AppSettings.normalizeUiLayoutMode(layoutMode);
        if (AppSettings.LAYOUT_COMPACT.equals(mode)) {
            float d = density(context);
            float rDp = getThemeCornerRadiusDp(context, 24f);
            float rPx = rDp * d;
            if (isAeroTheme(context)) {
                return buildAeroGelLayer(
                        rPx,
                        new int[]{0xD90E476E, 0xC8062038},
                        Math.max(1, Math.round(1.3f * d)),
                        0x99E0F7FF);
            }
            if (isLiquidGlassTheme(context)) {
                return buildLiquidGlassLayer(
                        rPx,
                        new int[]{0xA6142238, 0x8C0A1220},
                        Math.max(1, Math.round(1.2f * d)),
                        0x73FFFFFF);
            }
            if (isTensuraTheme(context)) {
                return createPillDrawable(context, 0xE6081834, 0x884DC3FF, 1.2f, rDp);
            }
            if (isMobileSaoEnabled()) {
                return createPillDrawable(
                        context,
                        withAlpha(getSaoSurfaceColor(), 0xE6),
                        withAlpha(getPrimaryAccentColor(context), 0x73),
                        1.1f,
                        0f);
            }
            return createPillDrawable(
                    context,
                    withAlpha(getSurfaceColor(context), 0xE6),
                    getBottomDockDividerColor(context),
                    isMangaInkTheme(context) ? 1.4f : 1.1f,
                    rDp);
        }

        boolean isShelf = AppSettings.LAYOUT_SHELF.equals(mode);
        if (isAeroTheme(context)) {
            return buildAeroGelLayer(
                    0f,
                    new int[]{isShelf ? 0xE80C466B : 0xF20B3D5E, 0xFA061E34},
                    0,
                    Color.TRANSPARENT);
        }
        if (isLiquidGlassTheme(context)) {
            return buildLiquidGlassLayer(
                    0f,
                    new int[]{isShelf ? 0xA8122036 : 0xBF101C30, 0xCC08101C},
                    0,
                    Color.TRANSPARENT);
        }
        if (isTensuraTheme(context)) {
            return new GradientDrawable(
                    GradientDrawable.Orientation.TOP_BOTTOM,
                    new int[]{isShelf ? 0xDC081834 : 0xEE081834, 0xFA050E22});
        }
        if (isMobileSaoEnabled()) {
            return new GradientDrawable(
                    GradientDrawable.Orientation.TOP_BOTTOM,
                    new int[]{withAlpha(getSaoSurfaceColor(), 0xFA), withAlpha(getSaoVoidColor(), 0xFC)});
        }
        return new GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{withAlpha(getSurfaceColor(context), isShelf ? 0xEA : 0xF8), withAlpha(getVoidColor(context), 0xFC)});
    }

    public static int getBottomDockDividerColor(Context context) {
        if (isMobileSaoEnabled()) return getSaoHairlineColor();
        if (isAeroTheme(context)) return 0x8CE0F7FF;
        if (isLiquidGlassTheme(context)) return 0x59FFFFFF;
        if (isTensuraTheme(context)) return 0x664DC3FF;
        if (isCatppuccinTheme(context)) return 0xFF45475A;
        if (isYorhaTheme(context)) return withAlpha(getPrimaryAccentColor(context), 0x80);
        if (isMangaInkTheme(context)) return withAlpha(getPrimaryAccentColor(context), 0xAA);
        return withAlpha(getBorderColor(context), 0x80);
    }

    /** Drawable indikator item aktif bottom navbar sesuai gaya 3 layout alternatif + 9 tema. */
    public static Drawable createBottomDockItemIndicatorDrawable(Context context, String layoutMode) {
        String mode = AppSettings.normalizeUiLayoutMode(layoutMode);
        float d = density(context);
        int accent = getPrimaryAccentColor(context);

        if (AppSettings.LAYOUT_EDITORIAL.equals(mode)) {
            if (isLiquidGlassTheme(context)) {
                return buildLiquidGlassLayer(
                        getThemeCornerRadiusDp(context, 10f) * d,
                        new int[]{0x5267E8F9, 0x2E38BDF8},
                        Math.max(1, Math.round(1.1f * d)),
                        0x99FFFFFF);
            }
            float rDp = getThemeCornerRadiusDp(context, 4f);
            float rPx = rDp * d;
            GradientDrawable tintBg = new GradientDrawable();
            tintBg.setCornerRadius(rPx);
            tintBg.setColor(withAlpha(accent, isMangaInkTheme(context) ? 0x24 : 0x18));

            // Hindari garis lurus menabrak sudut membulat pada tema rounded
            if (rDp > 2f) {
                tintBg.setStroke(Math.max(1, Math.round(1.1f * d)), withAlpha(accent, 0x80));
                return tintBg;
            }

            GradientDrawable topRule = new GradientDrawable();
            topRule.setColor(accent);

            LayerDrawable layered = new LayerDrawable(new Drawable[]{tintBg, topRule});
            layered.setLayerGravity(1, android.view.Gravity.TOP);
            layered.setLayerHeight(1, Math.max(2, Math.round(2.5f * d)));
            return layered;
        }

        boolean isShelf = AppSettings.LAYOUT_SHELF.equals(mode);
        float rDp = getThemeCornerRadiusDp(context, isShelf ? 14f : 12f);
        float rPx = rDp * d;
        if (isAeroTheme(context)) {
            return buildAeroGelLayer(
                    rPx,
                    new int[]{isShelf ? 0xBA22D3EE : 0xAA22D3EE, isShelf ? 0x850284C7 : 0x7A0284C7},
                    Math.max(1, Math.round((isShelf ? 1.1f : 1.0f) * d)),
                    isShelf ? 0xD9FFFFFF : 0xCCFFFFFF);
        }
        if (isLiquidGlassTheme(context)) {
            return buildLiquidGlassLayer(
                    rPx,
                    new int[]{isShelf ? 0x5967E8F9 : 0x4D67E8F9, isShelf ? 0x3338BDF8 : 0x2938BDF8},
                    Math.max(1, Math.round((isShelf ? 1.1f : 1.0f) * d)),
                    isShelf ? 0x99FFFFFF : 0x8CE0F7FF);
        }
        return createPillDrawable(
                context,
                withAlpha(accent, isShelf ? 0x2E : 0x26),
                withAlpha(accent, isShelf ? 0x8C : 0x73),
                isShelf ? 1.1f : 1.0f,
                rDp);
    }

    public static Drawable createModalItemSurfaceDrawable(Context context, boolean selected, String layoutMode) {
        String mode = AppSettings.normalizeUiLayoutMode(layoutMode);
        if (selected) {
            return createBottomDockItemIndicatorDrawable(context, mode);
        }
        float d = density(context);
        boolean isCompact = AppSettings.LAYOUT_COMPACT.equals(mode);
        float rDp = getThemeCornerRadiusDp(context, isCompact ? 10f : 12f);
        if (isAeroTheme(context)) {
            return buildAeroGelLayer(
                    rDp * d,
                    new int[]{0x850E476E, 0x6B082D47},
                    Math.max(1, Math.round(1.1f * d)),
                    0x80E0F7FF);
        }
        if (isLiquidGlassTheme(context)) {
            return buildLiquidGlassLayer(
                    rDp * d,
                    new int[]{0x4D16243A, 0x380B1424},
                    Math.max(1, Math.round(1f * d)),
                    0x4DFFFFFF);
        }
        return createPillDrawable(
                context,
                withAlpha(getElevatedColor(context), 0xDC),
                getBottomDockDividerColor(context),
                1f,
                rDp);
    }

    public static Drawable createFoldedMenuPanelDrawable(Context context) {
        if (isLiquidGlassTheme(context)) {
            return createLiquidGlassFloatingPanelDrawable(context);
        }
        if (isAeroTheme(context)) {
            float d = density(context);
            return buildAeroGelLayer(
                    20f * d,
                    new int[]{0xC80E476E, 0xB0062038},
                    Math.max(1, Math.round(1.25f * d)),
                    0x99E0F7FF);
        }
        if (isCatppuccinTheme(context) || isYorhaTheme(context) || isMangaInkTheme(context) || isSakuraTheme(context)) {
            return createPillDrawable(
                    context,
                    withAlpha(getSurfaceColor(context), 0xF2),
                    getBottomDockDividerColor(context),
                    1.1f,
                    getThemeCornerRadiusDp(context, 12f));
        }
        return null;
    }

    public static int getFoldedMenuScrimColor(Context context) {
        if (isMobileSaoEnabled()) return 0xC40E1014;
        if (isTensuraTheme(context)) return 0xC8050E22;
        if (isLiquidGlassTheme(context)) return 0x4D040810;
        if (isAeroTheme(context)) return 0x78041729;
        if (isCatppuccinTheme(context)) return 0xBA11111B;
        if (isYorhaTheme(context)) return 0xBA11110E;
        if (isMangaInkTheme(context)) return 0xC408080B;
        if (isSakuraTheme(context)) return 0xBA160B14;
        return 0xB30A0D18;
    }

    public static Drawable createPageIndicatorDrawable(Context context) {
        float d = density(context);
        if (isMobileSaoEnabled()) {
            return createPillDrawable(context, getSaoVoidColor(), withAlpha(getSaoHairlineColor(), 0x80), 1f, 0f);
        }
        if (isTensuraTheme(context)) {
            return createPillDrawable(context, 0xCC0D284D, 0xCC4DC3FF, 1.3f, 18f);
        }
        if (isLiquidGlassTheme(context)) {
            return buildLiquidGlassLayer(
                    18f * d,
                    new int[]{0x4D67E8F9, 0x2638BDF8},
                    Math.max(1, Math.round(1.1f * d)),
                    0x80FFFFFF
            );
        }
        if (isAeroTheme(context)) {
            return buildAeroGelLayer(
                    18f * d,
                    new int[]{0x9922D3EE, 0x660284C7},
                    Math.max(1, Math.round(1.2f * d)),
                    0xB3FFFFFF
            );
        }
        if (isCatppuccinTheme(context) || isYorhaTheme(context) || isMangaInkTheme(context)) {
            float rDp = getThemeCornerRadiusDp(context, 18f);
            return createPillDrawable(
                    context,
                    getVoidColor(context),
                    getPrimaryAccentColor(context),
                    isMangaInkTheme(context) ? 1.4f : 1.2f,
                    rDp);
        }
        int accent = getPrimaryAccentColor(context);
        int surface = getSurfaceColor(context);

        GradientDrawable gd = new GradientDrawable();
        gd.setShape(GradientDrawable.RECTANGLE);
        gd.setCornerRadius(18f * d);
        gd.setColor(withAlpha(surface, 0xE6));
        gd.setStroke(Math.max(1, (int) (1.2f * d)), withAlpha(accent, 0x66));
        return gd;
    }

    public static Drawable createPageButtonDrawable(Context context) {
        float d = density(context);
        int accent = getPrimaryAccentColor(context);
        if (isMobileSaoEnabled()) {
            Drawable btn = createPillDrawable(context, getSaoElevatedColor(), getSaoHairlineColor(), 1f, 0f);
            return wrapRipple(btn, withAlpha(accent, 0x38), 0f);
        }
        if (isTensuraTheme(context)) {
            Drawable pill = createPillDrawable(context, 0xCC071630, 0x664DC3FF, 1.1f, 18f);
            return wrapRipple(pill, withAlpha(accent, 0x4D), 18f * d);
        }
        if (isLiquidGlassTheme(context)) {
            LayerDrawable glass = buildLiquidGlassLayer(
                    18f * d,
                    new int[]{0x38FFFFFF, 0x1AFFFFFF},
                    Math.max(1, Math.round(1f * d)),
                    0x4DFFFFFF
            );
            return wrapRipple(glass, 0x40FFFFFF, 18f * d);
        }
        if (isAeroTheme(context)) {
            LayerDrawable gel = buildAeroGelLayer(
                    18f * d,
                    new int[]{0x800E466E, 0x66092D47},
                    Math.max(1, Math.round(1.1f * d)),
                    0x80E0F7FF
            );
            return wrapRipple(gel, 0x48FFFFFF, 18f * d);
        }
        if (isCatppuccinTheme(context) || isYorhaTheme(context) || isMangaInkTheme(context)) {
            float rDp = isCatppuccinTheme(context) ? 0f : (isMangaInkTheme(context) ? 2f : 4f);
            Drawable btn = createPillDrawable(context, getSurfaceColor(context), getBorderColor(context), 1f, rDp);
            return wrapRipple(btn, withAlpha(accent, 0x38), rDp * d);
        }

        GradientDrawable gd = new GradientDrawable();
        gd.setShape(GradientDrawable.RECTANGLE);
        gd.setCornerRadius(20f * d);
        gd.setColor(withAlpha(accent, 0x1A));
        gd.setStroke(Math.max(1, (int) (1f * d)), withAlpha(accent, 0x40));
        return wrapRipple(gd, withAlpha(accent, 0x4D), 20f * d);
    }

    public static int getSaoDetailHeroTintColor(int accentColor) {
        return blendArgb(getSaoVoidColor(), accentColor, 0.14f);
    }

    public static int getSaoDetailMidTintColor(int accentColor) {
        return blendArgb(getSaoVoidColor(), accentColor, 0.06f);
    }

    public static Drawable createDetailHeroScrimDrawable(Context context) {
        if (isMobileSaoEnabled()) {
            int heroTint = getSaoDetailHeroTintColor(getPrimaryAccentColor(context));
            return new GradientDrawable(
                    GradientDrawable.Orientation.TOP_BOTTOM,
                    new int[]{0x00000000, withAlpha(heroTint, 0x55), withAlpha(heroTint, 0xCC), heroTint}
            );
        }
        int voidColor = getVoidColor(context);
        return new GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{0x00000000, withAlpha(voidColor, 0x55), withAlpha(voidColor, 0xCC), voidColor}
        );
    }

    /**
     * Gradasi vertikal panel Detail Portrait Mobile: menyambung solid di akhir wallpaper 440dp lalu
     * memudar transparan penuh ke paling bawah agar latar honeycomb blur terlihat paling jelas.
     */
    public static Drawable createDetailScrollGradientDrawable(Context context) {
        int accent = getPrimaryAccentColor(context);
        return new DetailScrollGradientDrawable(
                density(context),
                getSaoDetailHeroTintColor(accent),
                getSaoDetailMidTintColor(accent),
                getSaoVoidColor());
    }

    /** Latar sidebar kiri landscape Mobile (adaptif mengikuti tema aktif + hairline kanan). */
    public static Drawable createSaoSideRailDrawable(Context context) {
        float d = density(context);
        if (isLiquidGlassTheme(context)) {
            GradientDrawable fill = new GradientDrawable(
                    GradientDrawable.Orientation.TOP_BOTTOM,
                    new int[]{0xB8101C30, 0xA608111E});
            GradientDrawable specularEdge = new GradientDrawable(
                    GradientDrawable.Orientation.TOP_BOTTOM,
                    new int[]{0x33FFFFFF, 0x66FFFFFF, 0x33FFFFFF});
            android.graphics.drawable.LayerDrawable ld =
                    new android.graphics.drawable.LayerDrawable(new Drawable[]{fill, specularEdge});
            ld.setLayerGravity(1, android.view.Gravity.END | android.view.Gravity.FILL_VERTICAL);
            ld.setLayerWidth(1, Math.max(1, Math.round(d)));
            return ld;
        }
        boolean sao = isMobileSaoEnabled();
        GradientDrawable fill = new GradientDrawable();
        fill.setShape(GradientDrawable.RECTANGLE);
        fill.setColor(withAlpha(sao ? getSaoSurfaceColor() : getSurfaceColor(context), 0xFA));
        GradientDrawable hairline = new GradientDrawable();
        hairline.setShape(GradientDrawable.RECTANGLE);
        hairline.setColor(sao ? getSaoHairlineColor() : getBottomDockDividerColor(context));
        android.graphics.drawable.LayerDrawable ld = new android.graphics.drawable.LayerDrawable(new Drawable[]{fill, hairline});
        int borderPx = Math.max(1, Math.round(d));
        ld.setLayerInset(1, 0, 0, 0, 0);
        // Right border only: place hairline at right edge via gravity
        ld.setLayerGravity(1, android.view.Gravity.END | android.view.Gravity.FILL_VERTICAL);
        ld.setLayerWidth(1, borderPx);
        return ld;
    }

    public static Drawable createDetailLandscapeScrimDrawable(Context context) {
        int v = getVoidColor(context);
        return new GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                new int[]{withAlpha(v, 0xFA), withAlpha(v, 0xC0), withAlpha(v, 0x38)}
        );
    }

    private static final class DetailScrollGradientDrawable extends Drawable {
        private final float d;
        private final int heroTint;
        private final int midTint;
        private final int voidColor;
        private final android.graphics.Paint paint = new android.graphics.Paint();

        DetailScrollGradientDrawable(float density, int heroTint, int midTint, int voidColor) {
            this.d = Math.max(1f, density);
            this.heroTint = heroTint;
            this.midTint = midTint;
            this.voidColor = voidColor;
        }

        @Override
        protected void onBoundsChange(android.graphics.Rect bounds) {
            super.onBoundsChange(bounds);
            float h = Math.max(1f, bounds.height());
            float t0 = Math.min(0.75f, (440f * d) / h);
            float tMid = t0 + (1f - t0) * 0.42f;
            float tLow = t0 + (1f - t0) * 0.78f;
            paint.setShader(new android.graphics.LinearGradient(
                    0f, 0f, 0f, h,
                    new int[]{heroTint, heroTint, withAlpha(midTint, 0xB8), withAlpha(voidColor, 0x33), withAlpha(voidColor, 0x00)},
                    new float[]{0f, t0, tMid, tLow, 1f},
                    android.graphics.Shader.TileMode.CLAMP));
        }

        @Override
        public void draw(android.graphics.Canvas canvas) {
            canvas.drawRect(getBounds(), paint);
        }

        @Override
        public void setAlpha(int alpha) {
            paint.setAlpha(alpha);
        }

        @Override
        public void setColorFilter(android.graphics.ColorFilter colorFilter) {
            paint.setColorFilter(colorFilter);
        }

        @Override
        @SuppressWarnings("deprecation")
        public int getOpacity() {
            return android.graphics.PixelFormat.TRANSLUCENT;
        }
    }

    public static Drawable createFrostedGlassButtonDrawable(Context context, boolean isPrimaryAccent, boolean isActiveState) {
        float d = density(context);
        int accent = getPrimaryAccentColor(context);
        if (isMobileSaoEnabled()) {
            float r = 0f;
            GradientDrawable gd = new GradientDrawable();
            gd.setCornerRadius(r);
            if (isPrimaryAccent) {
                gd.setColor(accent);
            } else if (isActiveState) {
                gd.setColor(blendArgb(getSaoSurfaceColor(), accent, 0.14f));
                gd.setStroke(Math.max(1, Math.round(1.2f * d)), accent);
            } else {
                gd.setColor(getSaoElevatedColor());
                gd.setStroke(Math.max(1, Math.round(1f * d)), getSaoHairlineColor());
            }
            return wrapRipple(gd, withAlpha(accent, 0x38), r);
        }
        if (isTensuraTheme(context)) {
            float r = 22f * d;
            Drawable normal;
            Drawable focused;
            if (isPrimaryAccent) {
                GradientDrawable gd = new GradientDrawable(
                        GradientDrawable.Orientation.LEFT_RIGHT,
                        new int[]{0xFF67E8F9, 0xFF4DC3FF, 0xFF38BDF8});
                gd.setCornerRadius(r);
                normal = gd;
                GradientDrawable fgd = new GradientDrawable(
                        GradientDrawable.Orientation.LEFT_RIGHT,
                        new int[]{0xFF67E8F9, 0xFF4DC3FF, 0xFF38BDF8});
                fgd.setCornerRadius(r);
                fgd.setStroke(Math.max(3, Math.round(2.2f * d)), Color.WHITE);
                focused = fgd;
            } else {
                normal = createPillDrawable(context, isActiveState ? withAlpha(accent, 0x38) : 0x99081834,
                        isActiveState ? accent : withAlpha(accent, 0x80), isActiveState ? 1.2f : 1.1f, 22f);
                focused = createPillDrawable(context, withAlpha(accent, 0x45), accent, 2.2f, 22f);
            }
            return wrapFocusRipple(normal, focused, isPrimaryAccent ? 0x40FFFFFF : withAlpha(accent, 0x40), r);
        }
        if (!id.shisen.app.ui.player.PlayerKeys.isTv() && isClassicTheme(context)) {
            float r = 22f * d;
            Drawable normal = isPrimaryAccent
                    ? createPillDrawable(context, accent, accent, 0f, 22f)
                    : createPillDrawable(context, isActiveState ? withAlpha(accent, 0x26) : 0xE610162A,
                    isActiveState ? accent : 0xFF233252, isActiveState ? 1.2f : 1f, 22f);
            Drawable focused = createPillDrawable(context,
                    isPrimaryAccent ? accent : withAlpha(accent, 0x38),
                    isPrimaryAccent ? Color.WHITE : accent, 2.2f, 22f);
            return wrapFocusRipple(normal, focused, isPrimaryAccent ? 0x40FFFFFF : withAlpha(accent, 0x38), r);
        }
        if (isAeroTheme(context)) {
            float r = 24f * d;
            int[] cols = isPrimaryAccent
                    ? new int[]{0xFF34D399, 0xFF06B6D4}
                    : (isActiveState ? new int[]{0x99166396, 0x780B3B5E} : new int[]{0x800D3B5C, 0x66062238});
            LayerDrawable normal = buildAeroGelLayer(
                    r, cols, Math.max(1, Math.round(1.2f * d)),
                    isPrimaryAccent ? 0xE6FFFFFF : (isActiveState ? 0xCC7DD3FC : 0x80E0F7FF));
            LayerDrawable focused = buildAeroGelLayer(
                    r, cols, Math.max(3, Math.round(2.2f * d)),
                    isPrimaryAccent ? Color.WHITE : accent);
            return wrapFocusRipple(normal, focused, 0x4DFFFFFF, r);
        }
        if (isCatppuccinTheme(context) || isYorhaTheme(context) || isMangaInkTheme(context)) {
            float rDp = isCatppuccinTheme(context) ? 0f : (isMangaInkTheme(context) ? 2f : 4f);
            int sur = getSurfaceColor(context);
            Drawable normal = createPillDrawable(
                    context,
                    isPrimaryAccent ? accent : (isActiveState ? blendArgb(sur, accent, 0.16f) : sur),
                    isPrimaryAccent ? accent : (isActiveState ? accent : getBorderColor(context)),
                    isActiveState ? 1.2f : 1.0f,
                    rDp);
            Drawable focused = createPillDrawable(
                    context,
                    isPrimaryAccent ? accent : blendArgb(sur, accent, 0.28f),
                    isPrimaryAccent ? Color.WHITE : accent,
                    2.2f,
                    rDp);
            return wrapFocusRipple(normal, focused, withAlpha(accent, 0x38), rDp * d);
        }
        if (isSakuraTheme(context)) {
            float rDp = getThemeCornerRadiusDp(context, 16f);
            int sur = getSurfaceColor(context);
            Drawable normal = createPillDrawable(
                    context,
                    isPrimaryAccent ? accent : (isActiveState ? blendArgb(sur, accent, 0.18f) : sur),
                    isPrimaryAccent ? accent : (isActiveState ? accent : getBorderColor(context)),
                    isActiveState ? 1.2f : 1.0f,
                    rDp);
            Drawable focused = createPillDrawable(
                    context,
                    isPrimaryAccent ? blendArgb(accent, Color.WHITE, 0.14f) : blendArgb(sur, accent, 0.28f),
                    isPrimaryAccent ? Color.WHITE : accent,
                    2.2f,
                    rDp);
            return wrapFocusRipple(normal, focused, withAlpha(accent, 0x40), rDp * d);
        }
        if (isLiquidGlassTheme(context)) {
            float radius = 24f * d;
            int[] normalColors = isPrimaryAccent
                    ? new int[]{0xB80EA5E9, 0x8F0284C7}
                    : (isActiveState
                    ? new int[]{0x7A163352, 0x5C0D1F38}
                    : new int[]{0x85121E33, 0x6B09111E});
            int normalStroke = isPrimaryAccent ? 0xCCFFFFFF : (isActiveState ? 0xCC67E8F9 : 0x73FFFFFF);
            int[] focusedColors = isPrimaryAccent
                    ? new int[]{0xD90EA5E9, 0xB80284C7}
                    : (isActiveState
                    ? new int[]{0x99193D63, 0x7A0E2440}
                    : new int[]{0xA6182B47, 0x850D1A2E});
            LayerDrawable normal = buildLiquidGlassLayer(
                    radius,
                    normalColors,
                    Math.max(1, Math.round((isPrimaryAccent ? 1.3f : 1.15f) * d)),
                    normalStroke);
            LayerDrawable focused = buildLiquidGlassLayer(
                    radius,
                    focusedColors,
                    Math.max(4, Math.round(2.4f * d)),
                    isPrimaryAccent ? Color.WHITE : 0xE6FFFFFF);
            return wrapFocusRipple(normal, focused, 0x4DFFFFFF, radius);
        }
        int surface = getSurfaceColor(context);
        float radius = 24f * d;

        LayerDrawable normal = buildGlassLayer(
                radius,
                isPrimaryAccent
                        ? new int[]{withAlpha(accent, 0x78), withAlpha(accent, 0x42)}
                        : (isActiveState
                        ? new int[]{withAlpha(accent, 0x38), withAlpha(surface, 0x99)}
                        : new int[]{withAlpha(surface, 0x99), withAlpha(getVoidColor(context), 0x88)}),
                Math.max(2, (int) (1.2f * d)),
                isPrimaryAccent ? withAlpha(accent, 0xE6) : (isActiveState ? withAlpha(accent, 0xAA) : 0x59FFFFFF)
        );
        LayerDrawable focused = buildGlassLayer(
                radius,
                isPrimaryAccent
                        ? new int[]{withAlpha(accent, 0x80), withAlpha(accent, 0x4D)}
                        : new int[]{withAlpha(accent, 0x4D), withAlpha(surface, 0xB3)},
                Math.max(4, (int) (2.5f * d)),
                isPrimaryAccent ? Color.WHITE : accent
        );

        return wrapFocusRipple(normal, focused, withAlpha(accent, 0x40), radius);
    }

    /** Background baris setting fokus TV (transparan normal, glow+border aksen saat menerima fokus D-pad). */
    public static Drawable createTvSettingsRowFocusDrawable(Context context) {
        int accent = getPrimaryAccentColor(context);
        float d = density(context);
        if (isLiquidGlassTheme(context)) {
            float r = 12f * d;
            Drawable normal = new GradientDrawable();
            Drawable focused = buildLiquidGlassLayer(
                    r,
                    new int[]{0x661A3659, 0x4D0F223B},
                    Math.max(2, Math.round(1.8f * d)),
                    0xD9FFFFFF);
            android.graphics.drawable.StateListDrawable sld = new android.graphics.drawable.StateListDrawable();
            sld.addState(new int[]{android.R.attr.state_focused}, focused);
            sld.addState(new int[]{}, normal);
            return wrapRipple(sld, 0x40FFFFFF, r);
        }
        Drawable normal = new GradientDrawable();
        Drawable focused = createPillDrawable(context, withAlpha(accent, 0x26), accent, 1.5f, 10f);
        android.graphics.drawable.StateListDrawable sld = new android.graphics.drawable.StateListDrawable();
        sld.addState(new int[]{android.R.attr.state_focused}, focused);
        sld.addState(new int[]{}, normal);
        return wrapRipple(sld, withAlpha(accent, 0x33), 10f * d);
    }

    public static Drawable createFrostedGlassButtonDrawable(Context context, boolean isPrimaryAccent) {
        return createFrostedGlassButtonDrawable(context, isPrimaryAccent, isPrimaryAccent);
    }

    public static Drawable createFrostedIconButtonDrawable(Context context) {
        float d = density(context);
        int accent = getPrimaryAccentColor(context);
        if (isMobileSaoEnabled()) {
            Drawable rect = createPillDrawable(
                    context, withAlpha(getSaoSurfaceColor(), 0xD9), getSaoHairlineColor(), 1.2f, 0f);
            return wrapRipple(rect, withAlpha(accent, 0x38), 0f);
        }
        if (isTensuraTheme(context)) {
            Drawable pill = createPillDrawable(context, 0xB8081834, 0x6638BDF8, 1.1f, 17f);
            return wrapRipple(pill, withAlpha(accent, 0x40), 17f * d);
        }
        if (isAeroTheme(context)) {
            float r = 16f * d;
            LayerDrawable gel = buildAeroGelLayer(
                    r,
                    new int[]{0x940E466E, 0x73092D47},
                    Math.max(1, Math.round(1.1f * d)),
                    0x80E0F7FF
            );
            return wrapRipple(gel, 0x45FFFFFF, r);
        }
        if (isCatppuccinTheme(context) || isYorhaTheme(context) || isMangaInkTheme(context)) {
            float rDp = isCatppuccinTheme(context) ? 0f : (isMangaInkTheme(context) ? 2f : 4f);
            Drawable iconBox = createPillDrawable(context, getSurfaceColor(context), getBorderColor(context), 1.1f, rDp);
            return wrapRipple(iconBox, withAlpha(accent, 0x38), rDp * d);
        }
        if (isLiquidGlassTheme(context)) {
            float radius = 14f * d;
            LayerDrawable normal = buildLiquidGlassLayer(
                    radius,
                    new int[]{0x7A142238, 0x5C0A1322},
                    Math.max(1, Math.round(1.1f * d)),
                    0x6BFFFFFF);
            LayerDrawable focused = buildLiquidGlassLayer(
                    radius,
                    new int[]{0x99183454, 0x7A0F223B},
                    Math.max(3, Math.round(2.2f * d)),
                    0xE6FFFFFF);
            return wrapFocusRipple(normal, focused, 0x4DFFFFFF, radius);
        }
        int surface = getSurfaceColor(context);
        float radius = 12f * d;

        LayerDrawable normal = buildGlassLayer(
                radius,
                new int[]{withAlpha(surface, 0x8C), withAlpha(surface, 0x8C)},
                Math.max(1, (int) (1f * d)),
                0x40FFFFFF
        );
        LayerDrawable focused = buildGlassLayer(
                radius,
                new int[]{withAlpha(accent, 0x40), withAlpha(accent, 0x40)},
                Math.max(4, (int) (2.2f * d)),
                accent
        );

        return wrapFocusRipple(normal, focused, withAlpha(accent, 0x40), radius);
    }

    /** Lapisan Liquid Glass ala Apple: lensa bening dengan kilau spekular diagonal dan pantulan refraksi. */
    private static LayerDrawable buildGlassLayer(float radius, int[] bgColors, int strokePx, int strokeColor) {
        GradientDrawable base = new GradientDrawable(GradientDrawable.Orientation.TL_BR, bgColors);
        base.setCornerRadius(radius);

        GradientDrawable sheen = new GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                new int[]{0x45FFFFFF, 0x14FFFFFF, 0x00FFFFFF, 0x22FFFFFF}
        );
        sheen.setCornerRadius(radius);
        if (strokePx > 0 && strokeColor != Color.TRANSPARENT) {
            sheen.setStroke(strokePx, strokeColor);
        }
        return new LayerDrawable(new Drawable[]{base, sheen});
    }

    /** Lapisan kaca 3-lapis khusus LiquidGlass: bodi TL_BR + kilau diagonal + bevel spekular atas/kiri. */
    private static LayerDrawable buildLiquidGlassLayer(float radius, int[] bgColors, int strokePx, int strokeColor) {
        GradientDrawable base = new GradientDrawable(GradientDrawable.Orientation.TL_BR, bgColors);
        base.setCornerRadius(radius);

        GradientDrawable sheen = new GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                new int[]{0x30FFFFFF, 0x0CFFFFFF, 0x00FFFFFF, 0x1EFFFFFF}
        );
        sheen.setCornerRadius(radius);

        GradientDrawable bevel = new GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{0x66FFFFFF, 0x16FFFFFF, 0x00FFFFFF, 0x00FFFFFF}
        );
        bevel.setCornerRadius(radius);
        if (strokePx > 0 && strokeColor != Color.TRANSPARENT) {
            bevel.setStroke(strokePx, strokeColor);
        }
        return new LayerDrawable(new Drawable[]{base, sheen, bevel});
    }

    /** Lapisan gel glossy ala Frutiger Aero / Windows Vista dengan kilau putih lengkung dan rim aqua. */
    private static LayerDrawable buildAeroGelLayer(float radius, int[] bgColors, int strokePx, int strokeColor) {
        GradientDrawable base = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, bgColors);
        base.setCornerRadius(radius);

        GradientDrawable gelShine = new GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{0x80FFFFFF, 0x33FFFFFF, 0x04FFFFFF, 0x14E0F7FF}
        );
        gelShine.setCornerRadius(radius);
        if (strokePx > 0 && strokeColor != Color.TRANSPARENT) {
            gelShine.setStroke(strokePx, strokeColor);
        }
        return new LayerDrawable(new Drawable[]{base, gelShine});
    }

    private static Drawable wrapFocusRipple(Drawable normal, Drawable focused, int rippleColor, float cornerRadiusPx) {
        StateListDrawable states = new StateListDrawable();
        states.addState(new int[]{android.R.attr.state_focused}, focused);
        states.addState(new int[]{}, normal);
        return wrapRipple(states, rippleColor, cornerRadiusPx);
    }

    private static Drawable wrapRipple(Drawable content, int rippleColor, float cornerRadiusPx) {
        GradientDrawable mask = new GradientDrawable();
        mask.setShape(GradientDrawable.RECTANGLE);
        mask.setCornerRadius(cornerRadiusPx);
        mask.setColor(Color.WHITE);
        return new RippleDrawable(ColorStateList.valueOf(rippleColor), content, mask);
    }

    public static int getSystemBarColor(Context context) {
        return getSystemBarColorForTheme(context, getTheme(context));
    }

    public static int getSystemBarColorForTheme(Context context, String theme) {
        String normalized = normalizeThemeKey(theme);
        if (isSaoKeyForMobile(normalized)) {
            return getSaoVoidColor();
        }
        if (context == null) return Color.parseColor("#0A0D18");
        switch (normalized) {
            case THEME_AINCRAD:
                return 0xFF111317;
            case THEME_CLASSIC:
                return 0xFF0A0D18;
            case THEME_TENSURA:
                return 0xFF050E22;
            case THEME_LIQUID_GLASS:
                return 0xFF060B14;
            case THEME_AERO:
                return 0xFF061E34;
            case THEME_CATPPUCCIN:
                return 0xFF11111B;
            case THEME_YORHA:
                return 0xFF11110E;
            case THEME_MANGA_INK:
                return 0xFF0A0A0E;
            case THEME_SAKURA:
                return 0xFF160B14;
            case THEME_NEON_BLUE:
            default:
                return 0xFF060810;
        }
    }

    public static void showThemeSelectorDialog(Activity activity, Runnable onThemeChanged) {
        if (activity == null || activity.isFinishing()) return;

        Dialog dialog = new Dialog(activity);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);

        View view = LayoutInflater.from(activity).inflate(R.layout.dialog_anime_theme_selector, null);
        dialog.setContentView(view);
        SystemUiHelper.setupCustomDialogBounds(dialog, activity);
        applyCustomDialogTheme(view, activity);

        RadioGroup rgThemes = view.findViewById(R.id.rg_anime_themes);
        RadioButton rbNeonBlue = view.findViewById(R.id.rb_theme_neon_blue);
        RadioButton rbAincrad = view.findViewById(R.id.rb_theme_aincrad);
        RadioButton rbClassic = view.findViewById(R.id.rb_theme_classic);
        RadioButton rbTensura = view.findViewById(R.id.rb_theme_tensura);
        RadioButton rbLiquidGlass = view.findViewById(R.id.rb_theme_liquid_glass);
        RadioButton rbAero = view.findViewById(R.id.rb_theme_aero);
        RadioButton rbCatppuccin = view.findViewById(R.id.rb_theme_catppuccin);
        RadioButton rbYorha = view.findViewById(R.id.rb_theme_yorha);
        RadioButton rbMangaInk = view.findViewById(R.id.rb_theme_manga_ink);
        RadioButton rbSakura = view.findViewById(R.id.rb_theme_sakura);
        View btnClose = view.findViewById(R.id.btn_close_theme_dialog);

        String current = getTheme(activity);
        if (THEME_AINCRAD.equals(current) && rbAincrad != null) {
            rbAincrad.setChecked(true);
        } else if (THEME_CLASSIC.equals(current) && rbClassic != null) {
            rbClassic.setChecked(true);
        } else if (THEME_TENSURA.equals(current) && rbTensura != null) {
            rbTensura.setChecked(true);
        } else if (THEME_LIQUID_GLASS.equals(current) && rbLiquidGlass != null) {
            rbLiquidGlass.setChecked(true);
        } else if (THEME_AERO.equals(current) && rbAero != null) {
            rbAero.setChecked(true);
        } else if (THEME_CATPPUCCIN.equals(current) && rbCatppuccin != null) {
            rbCatppuccin.setChecked(true);
        } else if (THEME_YORHA.equals(current) && rbYorha != null) {
            rbYorha.setChecked(true);
        } else if (THEME_MANGA_INK.equals(current) && rbMangaInk != null) {
            rbMangaInk.setChecked(true);
        } else if (THEME_SAKURA.equals(current) && rbSakura != null) {
            rbSakura.setChecked(true);
        } else if (rbNeonBlue != null) {
            rbNeonBlue.setChecked(true);
        }

        rgThemes.setOnCheckedChangeListener((group, checkedId) -> {
            String selected = THEME_NEON_BLUE;
            if (checkedId == R.id.rb_theme_aincrad) {
                selected = THEME_AINCRAD;
            } else if (checkedId == R.id.rb_theme_classic) {
                selected = THEME_CLASSIC;
            } else if (checkedId == R.id.rb_theme_tensura) {
                selected = THEME_TENSURA;
            } else if (checkedId == R.id.rb_theme_liquid_glass) {
                selected = THEME_LIQUID_GLASS;
            } else if (checkedId == R.id.rb_theme_aero) {
                selected = THEME_AERO;
            } else if (checkedId == R.id.rb_theme_catppuccin) {
                selected = THEME_CATPPUCCIN;
            } else if (checkedId == R.id.rb_theme_yorha) {
                selected = THEME_YORHA;
            } else if (checkedId == R.id.rb_theme_manga_ink) {
                selected = THEME_MANGA_INK;
            } else if (checkedId == R.id.rb_theme_sakura) {
                selected = THEME_SAKURA;
            }

            setTheme(activity, selected);
            SystemUiHelper.applySystemBarsTheme(activity, selected);
            applyCustomDialogTheme(view, activity);
            HapticHelper.performClick(group);

            if (onThemeChanged != null) {
                onThemeChanged.run();
            }
        });

        if (btnClose != null) {
            btnClose.setOnClickListener(v -> {
                HapticHelper.performClick(v);
                dialog.dismiss();
            });
        }

        dialog.show();
    }

    public static void applyBackgroundPreservingPadding(android.view.View view, Drawable drawable) {
        if (view == null || drawable == null) return;
        int left = view.getPaddingLeft();
        int top = view.getPaddingTop();
        int right = view.getPaddingRight();
        int bottom = view.getPaddingBottom();
        view.setBackground(drawable);
        view.setPadding(left, top, right, bottom);
    }

    public static Drawable createPillDrawable(Context context, int fillColor, int strokeColor, float strokeDp, float radiusDp) {
        float d = density(context);
        GradientDrawable gd = new GradientDrawable();
        gd.setColor(fillColor);
        if (strokeDp > 0 && strokeColor != Color.TRANSPARENT) {
            gd.setStroke(Math.max(1, (int) (strokeDp * d)), strokeColor);
        }
        gd.setCornerRadius(radiusDp * d);
        return gd;
    }

    public static Drawable createDialogFrostDrawable(Context context) {
        String mode = AppSettings.getUiLayoutMode(context);
        boolean isTv = id.shisen.app.ui.player.PlayerKeys.isTv();
        boolean isEditorial = !isTv && AppSettings.LAYOUT_EDITORIAL.equals(mode);
        boolean isCompact = !isTv && AppSettings.LAYOUT_COMPACT.equals(mode);
        boolean isShelf = !isTv && AppSettings.LAYOUT_SHELF.equals(mode);
        float d = density(context);
        float rDp = getThemeCornerRadiusDp(context, isShelf ? 20f : (isCompact ? 14f : 16f));

        Drawable panel;
        if (isMobileSaoEnabled()) {
            panel = createPillDrawable(context, getSaoSurfaceColor(), withAlpha(getSaoHairlineColor(), 0xB3), 1f, 0f);
        } else if (isLiquidGlassTheme(context)) {
            panel = buildLiquidGlassLayer(
                    rDp * d,
                    new int[]{0xBD121E33, 0xA609111E},
                    Math.max(1, Math.round((isCompact ? 1.1f : 1.3f) * d)),
                    0x7AFFFFFF);
        } else if (isAeroTheme(context)) {
            panel = buildAeroGelLayer(
                    rDp * d,
                    new int[]{0xC80E476E, 0xB8062038},
                    Math.max(1, Math.round(1.3f * d)),
                    0x99E0F7FF);
        } else {
            int strokeColor = (isShelf || (isEditorial && rDp > 2f))
                    ? withAlpha(getPrimaryAccentColor(context), 0x80)
                    : getBottomDockDividerColor(context);
            panel = createPillDrawable(
                    context,
                    withAlpha(getSurfaceColor(context), 0xF5),
                    strokeColor,
                    isMangaInkTheme(context) ? 1.4f : (isCompact ? 1.0f : 1.2f),
                    rDp);
        }

        if (isEditorial && rDp <= 2f) {
            GradientDrawable topRule = new GradientDrawable();
            topRule.setColor(getPrimaryAccentColor(context));
            LayerDrawable editorialPanel = new LayerDrawable(new Drawable[]{panel, topRule});
            editorialPanel.setLayerGravity(1, android.view.Gravity.TOP);
            editorialPanel.setLayerHeight(1, Math.max(2, Math.round(2.5f * d)));
            return editorialPanel;
        }
        return panel;
    }

    public static Drawable createBadgeFrostDrawable(Context context) {
        if (isMobileSaoEnabled()) {
            return createPillDrawable(context, withAlpha(getSaoVoidColor(), 0xCC), withAlpha(getSaoHairlineColor(), 0x99), 1f, 0f);
        }
        if (isTensuraTheme(context)) {
            return createPillDrawable(context, 0xCC06142B, 0x664DC3FF, 1f, 12f);
        }
        if (isLiquidGlassTheme(context)) {
            float d = density(context);
            return buildLiquidGlassLayer(
                    12f * d,
                    new int[]{0x66121E33, 0x4D091220},
                    Math.max(1, Math.round(1f * d)),
                    0x52FFFFFF
            );
        }
        if (isAeroTheme(context)) {
            float d = density(context);
            return buildAeroGelLayer(
                    14f * d,
                    new int[]{0x990D4166, 0x78062038},
                    Math.max(1, Math.round(1f * d)),
                    0x80E0F7FF
            );
        }
        if (isCatppuccinTheme(context) || isYorhaTheme(context) || isMangaInkTheme(context)) {
            float rDp = getThemeCornerRadiusDp(context, 4f);
            int fill = isYorhaTheme(context) ? withAlpha(getSurfaceColor(context), 0xE8) : withAlpha(getVoidColor(context), 0xDE);
            return createPillDrawable(context, fill, getBorderColor(context), isMangaInkTheme(context) ? 1.3f : 1f, rDp);
        }
        return createPillDrawable(context, withAlpha(getVoidColor(context), 0xCC), getBorderColor(context), 1f, 6f);
    }

    public static Drawable createDialogItemSelectorDrawable(Context context) {
        int accent = getPrimaryAccentColor(context);
        float d = density(context);
        float r = getThemeCornerRadiusDp(context, 10f) * d;
        StateListDrawable sld = new StateListDrawable();

        GradientDrawable pressed = new GradientDrawable();
        pressed.setColor(withAlpha(accent, 0x4D));
        pressed.setStroke(Math.max(1, (int) d), accent);
        pressed.setCornerRadius(r);
        sld.addState(new int[]{android.R.attr.state_pressed}, pressed);

        int[] focusAttrs = {
                android.R.attr.state_focused,
                android.R.attr.state_selected,
                android.R.attr.state_checked,
                android.R.attr.state_activated
        };
        for (int attr : focusAttrs) {
            GradientDrawable st = new GradientDrawable();
            st.setColor(withAlpha(accent, 0x26));
            st.setStroke(Math.max(1, (int) (1.2f * d)), accent);
            st.setCornerRadius(r);
            sld.addState(new int[]{attr}, st);
        }

        GradientDrawable normal = new GradientDrawable();
        normal.setColor(Color.TRANSPARENT);
        sld.addState(new int[]{}, normal);
        return sld;
    }

    public static Drawable createRippleSeekDrawable(Context context, boolean isLeft) {
        int accent = getPrimaryAccentColor(context);
        float d = density(context);
        if (isMobileSaoEnabled()) {
            GradientDrawable gd = new GradientDrawable();
            gd.setCornerRadius(0f);
            gd.setColor(withAlpha(accent, 0x26));
            gd.setStroke(Math.max(1, (int) d), withAlpha(accent, 0x40));
            return gd;
        }
        float r = 120f * d;
        GradientDrawable gd = new GradientDrawable();
        gd.setColor(withAlpha(accent, 0x26));
        gd.setStroke(Math.max(1, (int) d), withAlpha(accent, 0x40));
        gd.setCornerRadii(isLeft
                ? new float[]{0f, 0f, r, r, r, r, 0f, 0f}
                : new float[]{r, r, 0f, 0f, 0f, 0f, r, r});
        return gd;
    }

    public static Drawable createExoButtonDrawable(Context context, boolean isCenterPlay) {
        int accent = getPrimaryAccentColor(context);
        int surface = getSurfaceColor(context);
        int voidColor = getVoidColor(context);
        float d = density(context);
        boolean sao = isMobileSaoEnabled();
        // Hilangkan border kotak di tombol play/pause center ExoPlayer agar tampil bersih di Mobile
        int shape = (sao && !isCenterPlay) ? GradientDrawable.RECTANGLE : GradientDrawable.OVAL;
        StateListDrawable sld = new StateListDrawable();

        GradientDrawable focused = new GradientDrawable();
        focused.setShape(shape);
        focused.setColor(blendArgb(surface, accent, 0.12f));
        focused.setStroke(Math.max(2, (int) (2f * d)), accent);
        sld.addState(new int[]{android.R.attr.state_focused}, focused);

        GradientDrawable pressed = new GradientDrawable();
        pressed.setShape(shape);
        pressed.setColor(withAlpha(accent, 0x33));
        sld.addState(new int[]{android.R.attr.state_pressed}, pressed);

        GradientDrawable normal = new GradientDrawable();
        normal.setShape(shape);
        if (!sao) {
            normal.setColor(withAlpha(voidColor, isCenterPlay ? 0xB8 : 0x52));
            normal.setStroke(Math.max(1, (int) d),
                    isCenterPlay ? withAlpha(accent, 0x55) : withAlpha(Color.WHITE, 0x24));
        } else {
            normal.setColor(Color.TRANSPARENT);
        }
        sld.addState(new int[]{}, normal);
        return sld;
    }

    public static Drawable createTvFocusDrawable(Context context, boolean isNavRail) {
        int accent = getPrimaryAccentColor(context);
        float d = density(context);
        if (isLiquidGlassTheme(context)) {
            float r = (isNavRail ? 14f : 12f) * d;
            StateListDrawable sld = new StateListDrawable();
            sld.addState(new int[]{android.R.attr.state_pressed},
                    buildLiquidGlassLayer(r, new int[]{0x7367E8F9, 0x4D38BDF8}, Math.max(2, Math.round(1.5f * d)), 0xCCFFFFFF));
            if (isNavRail) {
                sld.addState(new int[]{android.R.attr.state_focused, android.R.attr.state_selected},
                        buildLiquidGlassLayer(r, new int[]{0x7A67E8F9, 0x5238BDF8}, Math.max(3, Math.round(2.4f * d)), 0xE6FFFFFF));
            }
            sld.addState(new int[]{android.R.attr.state_focused},
                    buildLiquidGlassLayer(r, new int[]{0x661C3B63, 0x4D0F2340},
                            Math.max(3, Math.round((isNavRail ? 2.4f : 2.2f) * d)), 0xD9FFFFFF));
            if (isNavRail) {
                sld.addState(new int[]{android.R.attr.state_selected},
                        buildLiquidGlassLayer(r, new int[]{0x4D67E8F9, 0x2938BDF8}, Math.max(1, Math.round(1.2f * d)), 0xCC67E8F9));
            }
            if (isNavRail) {
                GradientDrawable idle = new GradientDrawable();
                idle.setColor(Color.TRANSPARENT);
                idle.setCornerRadius(r);
                sld.addState(new int[]{}, idle);
            } else {
                sld.addState(new int[]{},
                        buildLiquidGlassLayer(r, new int[]{0x66121E33, 0x4D0A1322}, Math.max(1, Math.round(1.1f * d)), 0x59FFFFFF));
            }
            return sld;
        }
        float r = (isNavRail ? 12f : 10f) * d;
        StateListDrawable sld = new StateListDrawable();

        // 1. Pressed State
        GradientDrawable pressed = new GradientDrawable();
        pressed.setColor(withAlpha(accent, 0x4D));
        pressed.setStroke(Math.max(1, (int) (1.5f * d)), accent);
        pressed.setCornerRadius(r);
        sld.addState(new int[]{android.R.attr.state_pressed}, pressed);

        // 2. Focused & Selected (Peak Luminous Glass State for Rail)
        if (isNavRail) {
            GradientDrawable focusedSelected = new GradientDrawable();
            focusedSelected.setColor(withAlpha(accent, 0x55));
            focusedSelected.setStroke(Math.max(2, (int) (2.5f * d)), Color.WHITE);
            focusedSelected.setCornerRadius(r);
            sld.addState(new int[]{android.R.attr.state_focused, android.R.attr.state_selected}, focusedSelected);
        }

        // 3. Focused Only (Radiant Halo)
        GradientDrawable focused = new GradientDrawable();
        focused.setColor(withAlpha(accent, 0x38));
        focused.setStroke(Math.max(2, (int) ((isNavRail ? 2.5f : 2.2f) * d)), accent);
        focused.setCornerRadius(r);
        sld.addState(new int[]{android.R.attr.state_focused}, focused);

        // 4. Selected Only (Active Tab in Rail)
        if (isNavRail) {
            GradientDrawable selected = new GradientDrawable();
            selected.setColor(withAlpha(accent, 0x24));
            selected.setStroke(Math.max(1, (int) (1.2f * d)), accent);
            selected.setCornerRadius(r);
            sld.addState(new int[]{android.R.attr.state_selected}, selected);
        }

        // 5. Idle / Normal State
        GradientDrawable normal = new GradientDrawable();
        if (isNavRail) {
            normal.setColor(Color.TRANSPARENT);
        } else {
            // Frosted translucent glass pill for TV buttons
            normal.setColor(withAlpha(getSurfaceColor(context), 0x66));
            normal.setStroke(Math.max(1, (int) (1f * d)), withAlpha(getBorderColor(context), 0x99));
        }
        normal.setCornerRadius(r);
        sld.addState(new int[]{}, normal);
        return sld;
    }

    /** Memetakan warna statis Shinkai pada dialog XML kustom agar selaras dengan tema aktif. */
    public static void applyCustomDialogTheme(View root, Context context) {
        if (root == null || context == null) return;
        int accent = getPrimaryAccentColor(context);
        int surface = getSurfaceColor(context);
        int border = getBorderColor(context);
        int elevated = getElevatedColor(context);
        int voidColor = getVoidColor(context);

        View panel = root;
        if (panel instanceof android.widget.FrameLayout && ((ViewGroup) panel).getChildCount() > 0) {
            panel = ((ViewGroup) panel).getChildAt(0);
        }
        if (panel instanceof android.widget.ScrollView && ((ViewGroup) panel).getChildCount() > 0) {
            panel = ((ViewGroup) panel).getChildAt(0);
        }
        if (panel != null && panel.getBackground() != null) {
            applyBackgroundPreservingPadding(panel, createDialogFrostDrawable(context));
        }

        remapDialogChildren(panel, context, accent, surface, border, elevated, voidColor);
    }

    private static boolean isAnyThemeAccent(int c) {
        return c == 0xFF38BDF8 || c == 0xFFF59E0B || c == 0xFFFB7185 || c == 0xFF00F0FF || c == 0xFF10B981
                || c == 0xFF4DC3FF || c == 0xFF67E8F9 || c == 0xFF22D3EE || c == 0xFFCBA6F7
                || c == 0xFFE2D5B5 || c == 0xFFFF4757 || c == 0xFFFF8FAB;
    }

    private static boolean isAnyThemeSurface(int c) {
        return c == 0xFF10162A || c == 0xFF191C22 || c == 0xFF1C1226 || c == 0xFF0E1424 || c == 0xFF0E211E
                || c == 0xC40A1B38 || c == 0x6B121E33 || c == 0xFF252538 || c == 0xFF24221A
                || c == 0xFF1A1A20 || c == 0x8F0F4970 || c == 0x990F4B73 || c == 0xFF261322
                || c == 0xFF181825 || c == 0xFF1C1B17 || c == 0xFF141419 || c == 0x780D3856;
    }

    private static boolean isAnyThemeBorder(int c) {
        return c == 0xFF233252 || c == 0xFF2E3440 || c == 0xFF381D47 || c == 0xFF1E2C4A || c == 0xFF1B3D37 || c == 0xFF243859
                || c == 0x6638BDF8 || c == 0x59FFFFFF || c == 0xFF585B70 || c == 0xFF5E5847
                || c == 0xA6E4E4E7 || c == 0x99E0F7FF || c == 0xAAE0F7FF || c == 0x73FFB3C6
                || c == 0xFF45475A || c == 0xFF4E4A3E || c == 0x8CE4E4E7 || c == 0x8CE0F7FF;
    }

    private static boolean isAnyThemeElevated(int c) {
        return c == 0xFF161F38 || c == 0xFF16233B || c == 0xFF21252D
                || c == blendArgb(0xFF10162A, 0xFF233252, 0.45f)
                || c == blendArgb(0xFF1C1226, 0xFF381D47, 0.45f)
                || c == blendArgb(0xFF0E1424, 0xFF1E2C4A, 0.45f)
                || c == blendArgb(0xFF0E211E, 0xFF1B3D37, 0.45f)
                || c == blendArgb(0xC40A1B38, 0x6638BDF8, 0.45f)
                || c == blendArgb(0x6B121E33, 0x59FFFFFF, 0.45f)
                || c == blendArgb(0xFF252538, 0xFF585B70, 0.45f)
                || c == blendArgb(0xFF24221A, 0xFF5E5847, 0.45f)
                || c == blendArgb(0xFF1A1A20, 0xA6E4E4E7, 0.45f)
                || c == blendArgb(0x8F0F4970, 0x99E0F7FF, 0.45f)
                || c == blendArgb(0xFF261322, 0x73FFB3C6, 0.45f);
    }

    private static void remapDialogChildren(View view, Context context, int accent, int surface, int border, int elevated, int voidColor) {
        if (view == null) return;
        int id = view.getId();
        // Jangan ubah swatch pratinjau warna kartu tema di dialog pengaturan
        if (id == R.id.swatch_theme_neon_blue
                || id == R.id.swatch_theme_aincrad || id == R.id.swatch_theme_classic
                || id == R.id.swatch_theme_tensura || id == R.id.swatch_theme_liquid_glass
                || id == R.id.swatch_theme_aero || id == R.id.swatch_theme_catppuccin
                || id == R.id.swatch_theme_yorha || id == R.id.swatch_theme_manga_ink
                || id == R.id.swatch_theme_sakura) {
            return;
        }

        boolean sao = isMobileSaoEnabled();
        boolean useSharp = sao || isCatppuccinTheme(context);
        String layoutMode = AppSettings.getUiLayoutMode(context);
        float d = density(context);

        if (id == R.id.rb_theme_neon_blue || id == R.id.rb_theme_aincrad
                || id == R.id.rb_theme_classic || id == R.id.rb_theme_tensura
                || id == R.id.rb_theme_liquid_glass || id == R.id.rb_theme_aero
                || id == R.id.rb_theme_catppuccin || id == R.id.rb_theme_yorha
                || id == R.id.rb_theme_manga_ink || id == R.id.rb_theme_sakura) {
            boolean checked = (view instanceof CompoundButton) && ((CompoundButton) view).isChecked();
            applyBackgroundPreservingPadding(view, createModalItemSurfaceDrawable(context, checked, layoutMode));
            return;
        }

        if (view instanceof android.widget.Button) {
            android.widget.Button btn = (android.widget.Button) view;
            ColorStateList bgTint = btn.getBackgroundTintList();
            boolean isPrimaryAccent = (bgTint != null && isAnyThemeAccent(bgTint.getDefaultColor()))
                    || id == R.id.btn_apply_catalog_filter
                    || id == R.id.btn_apply_toku_filter
                    || id == R.id.btn_update_now
                    || id == R.id.btn_surprise_watch
                    || id == R.id.btn_save_ai_key
                    || id == R.id.btn_batch_confirm
                    || id == R.id.btn_sync_rescan;
            btn.setBackgroundTintList(null);
            btn.setStateListAnimator(null);
            if (btn instanceof com.google.android.material.button.MaterialButton) {
                com.google.android.material.button.MaterialButton mb = (com.google.android.material.button.MaterialButton) btn;
                mb.setStrokeWidth(0);
                mb.setCornerRadius(Math.round(getThemeCornerRadiusDp(context, 20f) * d));
                ColorStateList iconTint = mb.getIconTint();
                if (iconTint != null && isAnyThemeAccent(iconTint.getDefaultColor())) {
                    mb.setIconTint(ColorStateList.valueOf(accent));
                }
            }
            if (btn.getText().length() > 0 || bgTint != null) {
                int curTextColor = btn.getCurrentTextColor();
                boolean isDangerText = (curTextColor == 0xFFEF4444 || curTextColor == 0xFFF87171);
                applyBackgroundPreservingPadding(btn, createFrostedGlassButtonDrawable(context, isPrimaryAccent, isPrimaryAccent));
                btn.setTextColor(isPrimaryAccent ? getPrimaryButtonTextColor(context) : (isDangerText ? curTextColor : 0xFFF1F5F9));
            }
        } else if (view instanceof android.widget.EditText) {
            if (sao) {
                applyBackgroundPreservingPadding(view, createSaoRecessedInputDrawable(context));
            } else {
                applyBackgroundPreservingPadding(view, createSearchCapsuleDrawable(context));
            }
        } else if (!(view instanceof ViewGroup) && !(view instanceof TextView) && !(view instanceof ImageView)) {
            ViewGroup.LayoutParams lp = view.getLayoutParams();
            boolean isThinLine = lp != null && ((lp.height > 0 && lp.height <= Math.round(3f * d))
                    || (lp.width > 0 && lp.width <= Math.round(4f * d)));
            if (isThinLine) {
                Drawable bg = view.getBackground();
                if (bg instanceof android.graphics.drawable.ColorDrawable) {
                    int bgColor = ((android.graphics.drawable.ColorDrawable) bg).getColor();
                    if (isAnyThemeAccent(bgColor)) {
                        view.setBackgroundColor(accent);
                    } else if (isAnyThemeBorder(bgColor) || bgColor == 0xFF233252) {
                        view.setBackgroundColor(getBottomDockDividerColor(context));
                    }
                } else if (bg == null) {
                    view.setBackgroundColor(getBottomDockDividerColor(context));
                }
            }
        }

        if (view instanceof androidx.appcompat.widget.SwitchCompat) {
            androidx.appcompat.widget.SwitchCompat sw = (androidx.appcompat.widget.SwitchCompat) view;
            sw.setThumbTintList(ColorStateList.valueOf(accent));
            sw.setTrackTintList(ColorStateList.valueOf(elevated));
        } else if (view instanceof TextView && !(view instanceof android.widget.Button)) {
            TextView tv = (TextView) view;
            int cur = tv.getCurrentTextColor();
            if (isAnyThemeAccent(cur)) {
                tv.setTextColor(accent);
            } else if (cur == 0xFF0A0D18 || cur == 0xFF090D16 || cur == 0xFF0F0815 || cur == 0xFF060810 || cur == 0xFF06100E) {
                tv.setTextColor(getOnAccentTextColor(context));
            }
            if (tv instanceof CompoundButton) {
                ((CompoundButton) tv).setButtonTintList(ColorStateList.valueOf(accent));
            } else if (tv.getBackground() instanceof GradientDrawable || tv.getBackground() instanceof StateListDrawable) {
                applyBackgroundPreservingPadding(tv, createModalItemSurfaceDrawable(context, tv.isSelected(), layoutMode));
            }
        } else if (view instanceof ImageView) {
            ImageView iv = (ImageView) view;
            ColorStateList tint = iv.getImageTintList();
            if (tint != null && isAnyThemeAccent(tint.getDefaultColor())) {
                iv.setImageTintList(ColorStateList.valueOf(accent));
            }
        } else if (view instanceof ProgressBar) {
            ProgressBar pb = (ProgressBar) view;
            pb.setIndeterminateTintList(ColorStateList.valueOf(accent));
            pb.setProgressTintList(ColorStateList.valueOf(accent));
            pb.setProgressBackgroundTintList(ColorStateList.valueOf(border));
        } else if (view instanceof ViewGroup && (view.getBackground() instanceof GradientDrawable || view.getBackground() instanceof StateListDrawable)) {
            if (id != R.id.card_theme_neon_blue && id != R.id.card_theme_aincrad
                    && id != R.id.card_theme_classic && id != R.id.card_theme_tensura
                    && id != R.id.card_theme_liquid_glass && id != R.id.card_theme_aero
                    && id != R.id.card_theme_catppuccin && id != R.id.card_theme_yorha
                    && id != R.id.card_theme_manga_ink && id != R.id.card_theme_sakura) {
                applyBackgroundPreservingPadding(view, createModalItemSurfaceDrawable(context, view.isSelected(), layoutMode));
            }
        } else if (view.getBackground() instanceof android.graphics.drawable.ColorDrawable) {
            int bgColor = ((android.graphics.drawable.ColorDrawable) view.getBackground()).getColor();
            if (isAnyThemeBorder(bgColor)) {
                view.setBackgroundColor(getBottomDockDividerColor(context));
            } else if (isAnyThemeElevated(bgColor)) {
                view.setBackgroundColor(sao && view instanceof TextView ? Color.TRANSPARENT : elevated);
            } else if (isAnyThemeSurface(bgColor)) {
                view.setBackgroundColor(sao ? Color.TRANSPARENT : surface);
            }
        }

        if (view instanceof ViewGroup) {
            ViewGroup vg = (ViewGroup) view;
            for (int i = 0; i < vg.getChildCount(); i++) {
                remapDialogChildren(vg.getChildAt(i), context, accent, surface, border, elevated, voidColor);
            }
        }
    }
}
