package id.shisen.app.ui.adapter;

import android.content.Context;
import android.content.Intent;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.TimeZone;

import id.shisen.app.R;
import id.shisen.app.data.model.Anime;
import id.shisen.app.ui.detail.DetailActivity;
import id.shisen.app.util.AppSettings;
import id.shisen.app.util.HapticHelper;
import id.shisen.app.util.ImageLoader;
import id.shisen.app.util.MotionHelper;

public class AnimeAdapter extends RecyclerView.Adapter<RecyclerView.ViewHolder> {
    public static final int VIEW_TYPE_HERO = 0;
    public static final int VIEW_TYPE_CARD = 1;
    public static final int VIEW_TYPE_HEADER = 2;
    public static final int VIEW_TYPE_CARD_EDITORIAL = 3;
    public static final int VIEW_TYPE_CARD_COMPACT = 4;
    public static final int VIEW_TYPE_SWIMLANE = 5;

    public interface OnSwimlaneMoreClickListener {
        void onSeeAll(String moreActionTag);
    }

    public static class SwimlaneSection {
        public final String title;
        public final List<Anime> items;
        public final String moreActionTag;

        public SwimlaneSection(String title, List<Anime> items, String moreActionTag) {
            this.title = title;
            this.items = items;
            this.moreActionTag = moreActionTag;
        }
    }

    private final Context context;
    private final List<Anime> items = new ArrayList<>();
    private final List<SwimlaneSection> swimlanes = new ArrayList<>();
    private final RecyclerView.RecycledViewPool swimlanePool = new RecyclerView.RecycledViewPool();
    private Anime heroAnime = null;
    private String layoutMode = AppSettings.LAYOUT_ORIGINAL;
    private boolean swimlaneActive = false;
    private OnSwimlaneMoreClickListener swimlaneMoreClickListener;

    public AnimeAdapter(Context context) {
        this.context = context;
        this.layoutMode = AppSettings.getUiLayoutMode(context);
    }

    public void setOnSwimlaneMoreClickListener(OnSwimlaneMoreClickListener listener) {
        this.swimlaneMoreClickListener = listener;
    }

    /** Memperbarui mode tata letak aktif dan menyusun ulang rak swimlane bila aktif. */
    public void setLayoutMode(String mode, boolean allowSwimlanes) {
        String normalized = AppSettings.normalizeUiLayoutMode(mode);
        boolean nextSwimlane = AppSettings.LAYOUT_SHELF.equals(normalized) && allowSwimlanes;
        if (normalized.equals(this.layoutMode) && nextSwimlane == this.swimlaneActive) {
            return;
        }
        this.layoutMode = normalized;
        this.swimlaneActive = nextSwimlane;
        rebuildSwimlanes();
        notifyDataSetChanged();
    }

    public void setHeroAnime(Anime hero) {
        this.heroAnime = hero;
        notifyDataSetChanged();
    }

    public List<Anime> getItemsSnapshot() {
        List<Anime> snapshot = new ArrayList<>(items);
        if (heroAnime != null && !snapshot.contains(heroAnime)) {
            snapshot.add(0, heroAnime);
        }
        return snapshot;
    }

    public void setData(List<Anime> newItems) {
        items.clear();
        if (newItems != null) {
            items.addAll(newItems);
        }
        rebuildSwimlanes();
        notifyDataSetChanged();
    }

    /**
     * Memperbarui feed (hero + grid items) secara atomik bebas kedipan.
     * Jika data identik dengan tampilan saat ini, operasi diabaikan (0 layout pass, 0 flicker).
     */
    public void updateFeed(Anime newHero, List<Anime> newItems) {
        if (isFeedIdentical(newHero, newItems)) {
            return;
        }

        this.heroAnime = newHero;
        this.items.clear();
        if (newItems != null) {
            this.items.addAll(newItems);
        }
        rebuildSwimlanes();
        notifyDataSetChanged();
    }

    public boolean isFeedIdentical(Anime newHero, List<Anime> newItems) {
        if (this.heroAnime == null && newHero != null) return false;
        if (this.heroAnime != null && newHero == null) return false;
        if (this.heroAnime != null && !this.heroAnime.isVisuallyEquivalent(newHero)) return false;

        int currentSize = this.items.size();
        int newSize = newItems != null ? newItems.size() : 0;
        if (currentSize != newSize) return false;

        if (newItems != null) {
            for (int i = 0; i < currentSize; i++) {
                Anime a = this.items.get(i);
                Anime b = newItems.get(i);
                if (a == null && b != null) return false;
                if (a != null && b == null) return false;
                if (a != null && !a.isVisuallyEquivalent(b)) return false;
            }
        }
        return true;
    }

    public void appendData(List<Anime> newItems) {
        if (newItems == null || newItems.isEmpty()) return;
        int startPos = items.size() + (heroAnime != null ? 1 : 0);
        items.addAll(newItems);
        if (swimlaneActive) {
            rebuildSwimlanes();
            notifyDataSetChanged();
            return;
        }
        notifyItemRangeInserted(startPos, newItems.size());
    }

    @Override
    public int getItemViewType(int position) {
        if (heroAnime != null && position == 0) {
            return VIEW_TYPE_HERO;
        }
        if (swimlaneActive) {
            return VIEW_TYPE_SWIMLANE;
        }
        int actualPos = (heroAnime != null) ? position - 1 : position;
        if (actualPos >= 0 && actualPos < items.size()) {
            if (items.get(actualPos).isHeader) {
                return VIEW_TYPE_HEADER;
            }
        }
        if (AppSettings.LAYOUT_EDITORIAL.equals(layoutMode)) {
            return VIEW_TYPE_CARD_EDITORIAL;
        }
        if (AppSettings.LAYOUT_COMPACT.equals(layoutMode)) {
            return VIEW_TYPE_CARD_COMPACT;
        }
        return VIEW_TYPE_CARD;
    }

    @Override
    public int getItemCount() {
        int count = swimlaneActive ? swimlanes.size() : items.size();
        if (heroAnime != null) {
            count += 1;
        }
        return count;
    }

    @NonNull
    @Override
    public RecyclerView.ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        if (viewType == VIEW_TYPE_HERO) {
            View view = LayoutInflater.from(context).inflate(R.layout.item_netflix_hero, parent, false);
            return new HeroViewHolder(view);
        } else if (viewType == VIEW_TYPE_HEADER) {
            View view = LayoutInflater.from(context).inflate(R.layout.item_lane_header, parent, false);
            return new HeaderViewHolder(view);
        } else if (viewType == VIEW_TYPE_SWIMLANE) {
            View view = LayoutInflater.from(context).inflate(R.layout.item_netflix_swimlane, parent, false);
            return new SwimlaneViewHolder(view, context, swimlanePool);
        } else if (viewType == VIEW_TYPE_CARD_EDITORIAL) {
            View view = LayoutInflater.from(context).inflate(R.layout.item_anime_editorial, parent, false);
            return new AnimeViewHolder(view);
        } else if (viewType == VIEW_TYPE_CARD_COMPACT) {
            View view = LayoutInflater.from(context).inflate(R.layout.item_anime_card_compact, parent, false);
            return new AnimeViewHolder(view);
        } else {
            View view = LayoutInflater.from(context).inflate(R.layout.item_anime_card, parent, false);
            return new AnimeViewHolder(view);
        }
    }

    @Override
    public void onBindViewHolder(@NonNull RecyclerView.ViewHolder holder, int position) {
        int viewType = getItemViewType(position);
        if (viewType == VIEW_TYPE_HERO) {
            bindHero((HeroViewHolder) holder, heroAnime);
        } else if (viewType == VIEW_TYPE_HEADER) {
            int actualPos = (heroAnime != null) ? position - 1 : position;
            if (actualPos >= 0 && actualPos < items.size()) {
                bindHeader((HeaderViewHolder) holder, items.get(actualPos));
            }
        } else if (viewType == VIEW_TYPE_SWIMLANE) {
            int actualPos = (heroAnime != null) ? position - 1 : position;
            if (actualPos >= 0 && actualPos < swimlanes.size()) {
                bindSwimlane((SwimlaneViewHolder) holder, swimlanes.get(actualPos));
            }
        } else {
            int actualPos = (heroAnime != null) ? position - 1 : position;
            if (actualPos >= 0 && actualPos < items.size()) {
                bindCard((AnimeViewHolder) holder, items.get(actualPos));
            }
        }
    }

    private void bindHeader(HeaderViewHolder holder, Anime header) {
        if (header == null) return;
        int accent = id.shisen.app.util.AnimeThemeManager.getPrimaryAccentColor(context);
        int border = id.shisen.app.util.AnimeThemeManager.getBorderColor(context);
        if (holder.viewLaneIndicator != null) {
            holder.viewLaneIndicator.setBackgroundColor(accent);
        }
        if (holder.tvLaneTitle != null) {
            holder.tvLaneTitle.setTextColor(accent);
        }
        if (holder.itemView instanceof ViewGroup && ((ViewGroup) holder.itemView).getChildCount() > 1) {
            View divider = ((ViewGroup) holder.itemView).getChildAt(1);
            if (id.shisen.app.util.AnimeThemeManager.isMobileSaoEnabled()) {
                // Transisi mulus antar-seksi tanpa garis potong di mobile
                divider.setVisibility(View.GONE);
            } else {
                divider.setVisibility(View.VISIBLE);
                divider.setBackground(new android.graphics.drawable.GradientDrawable(
                        android.graphics.drawable.GradientDrawable.Orientation.LEFT_RIGHT,
                        new int[]{id.shisen.app.util.AnimeThemeManager.withAlpha(accent, 0x80),
                                id.shisen.app.util.AnimeThemeManager.withAlpha(border, 0x66), 0x00000000}));
            }
        }
        if ("CUR".equalsIgnoreCase(header.headerType)) {
            String s = getLocalizedSeasonName(context, header.season);
            holder.tvLaneTitle.setText(context.getString(R.string.lane_header_current_season, s, header.year));
            holder.tvLaneSubtitle.setText(context.getString(R.string.lane_tag_current_season));
            holder.tvLaneSubtitle.setVisibility(View.VISIBLE);
        } else if ("PREV".equalsIgnoreCase(header.headerType)) {
            String s = getLocalizedSeasonName(context, header.season);
            holder.tvLaneTitle.setText(context.getString(R.string.lane_header_prev_season, s, header.year));
            holder.tvLaneSubtitle.setText(context.getString(R.string.lane_tag_prev_season));
            holder.tvLaneSubtitle.setVisibility(View.VISIBLE);
        } else if ("LONG".equalsIgnoreCase(header.headerType)) {
            holder.tvLaneTitle.setText(context.getString(R.string.lane_header_long_running));
            holder.tvLaneSubtitle.setText(context.getString(R.string.lane_tag_long_running));
            holder.tvLaneSubtitle.setVisibility(View.VISIBLE);
        } else {
            holder.tvLaneTitle.setText(header.headerTitle != null && !header.headerTitle.isEmpty() ? header.headerTitle : header.title);
            if (header.headerSubtitle != null && !header.headerSubtitle.isEmpty()) {
                holder.tvLaneSubtitle.setText(header.headerSubtitle);
                holder.tvLaneSubtitle.setVisibility(View.VISIBLE);
            } else {
                holder.tvLaneSubtitle.setVisibility(View.GONE);
            }
        }
    }

    private String resolveHeaderTitle(Anime header) {
        if (header == null) return "";
        if ("CUR".equalsIgnoreCase(header.headerType)) {
            return context.getString(R.string.lane_header_current_season, getLocalizedSeasonName(context, header.season), header.year);
        } else if ("PREV".equalsIgnoreCase(header.headerType)) {
            return context.getString(R.string.lane_header_prev_season, getLocalizedSeasonName(context, header.season), header.year);
        } else if ("LONG".equalsIgnoreCase(header.headerType)) {
            return context.getString(R.string.lane_header_long_running);
        }
        return (header.headerTitle != null && !header.headerTitle.isEmpty()) ? header.headerTitle : header.title;
    }

    private void rebuildSwimlanes() {
        swimlanes.clear();
        if (!swimlaneActive || items.isEmpty()) return;

        boolean hasHeaders = false;
        for (Anime a : items) {
            if (a != null && a.isHeader) {
                hasHeaders = true;
                break;
            }
        }

        if (hasHeaders) {
            String currentTitle = context.getString(R.string.swimlane_highlights);
            List<Anime> bucket = new ArrayList<>();
            for (Anime a : items) {
                if (a == null) continue;
                if (a.isHeader) {
                    if (!bucket.isEmpty()) {
                        swimlanes.add(new SwimlaneSection(currentTitle, bucket, null));
                        bucket = new ArrayList<>();
                    }
                    currentTitle = resolveHeaderTitle(a);
                } else {
                    bucket.add(a);
                }
            }
            if (!bucket.isEmpty()) {
                swimlanes.add(new SwimlaneSection(currentTitle, bucket, null));
            }
            return;
        }

        if (items.size() < 6) {
            swimlanes.add(new SwimlaneSection(context.getString(R.string.swimlane_highlights), new ArrayList<>(items), "catalog"));
            return;
        }

        int splitIdx = Math.min(10, items.size());
        swimlanes.add(new SwimlaneSection(
                context.getString(R.string.swimlane_highlights),
                new ArrayList<>(items.subList(0, splitIdx)),
                "catalog"));

        List<Anime> topRated = new ArrayList<>();
        for (Anime a : items) {
            if (a != null && !a.isHeader && a.score > 0) topRated.add(a);
        }
        if (topRated.size() >= 4) {
            Collections.sort(topRated, (a, b) -> Double.compare(b.score, a.score));
            if (topRated.size() > 10) topRated = new ArrayList<>(topRated.subList(0, 10));
            swimlanes.add(new SwimlaneSection(context.getString(R.string.swimlane_top_rated), topRated, null));
        }

        List<Anime> airingSoon = new ArrayList<>();
        for (Anime a : items) {
            if (a != null && !a.isHeader && a.airingAt > 0L) airingSoon.add(a);
        }
        if (airingSoon.size() >= 4) {
            Collections.sort(airingSoon, (a, b) -> Long.compare(a.airingAt, b.airingAt));
            if (airingSoon.size() > 10) airingSoon = new ArrayList<>(airingSoon.subList(0, 10));
            swimlanes.add(new SwimlaneSection(context.getString(R.string.swimlane_airing_soon), airingSoon, "schedule"));
        }

        if (items.size() > splitIdx) {
            swimlanes.add(new SwimlaneSection(
                    context.getString(R.string.swimlane_more_season),
                    new ArrayList<>(items.subList(splitIdx, items.size())),
                    "catalog"));
        }
    }

    private void bindSwimlane(SwimlaneViewHolder holder, SwimlaneSection section) {
        if (section == null) return;
        int themeVer = id.shisen.app.util.AnimeThemeManager.getThemeVersion();
        int accent = id.shisen.app.util.AnimeThemeManager.getPrimaryAccentColor(context);
        if (holder.boundThemeVersion != themeVer) {
            int bright = androidx.core.content.ContextCompat.getColor(context, R.color.text_frost_bright);
            if (holder.tvTitle != null) holder.tvTitle.setTextColor(bright);
            if (holder.btnMore != null) holder.btnMore.setTextColor(accent);
            holder.boundThemeVersion = themeVer;
        }
        if (holder.tvTitle != null) {
            holder.tvTitle.setText(section.title);
        }
        if (holder.btnMore != null) {
            if (section.moreActionTag != null && swimlaneMoreClickListener != null) {
                holder.btnMore.setVisibility(View.VISIBLE);
                holder.moreActionTag = section.moreActionTag;
                holder.moreClickListener = swimlaneMoreClickListener;
            } else {
                holder.btnMore.setVisibility(View.GONE);
                holder.moreActionTag = null;
            }
        }
        holder.horizontalAdapter.setDataIfChanged(section.items);
    }

    public static String getLocalizedSeasonName(Context context, String season) {
        if (context == null || season == null) return "";
        if ("WINTER".equalsIgnoreCase(season)) return context.getString(R.string.season_winter);
        if ("SPRING".equalsIgnoreCase(season)) return context.getString(R.string.season_spring);
        if ("SUMMER".equalsIgnoreCase(season)) return context.getString(R.string.season_summer);
        if ("FALL".equalsIgnoreCase(season)) return context.getString(R.string.season_fall);
        return season;
    }

    public static String formatAiringSchedule(Context context, long airingAt) {
        if (airingAt <= 0L) return "";
        try {
            long airingMillis = airingAt * 1000L;
            TimeZone wibZone = TimeZone.getTimeZone("Asia/Jakarta");

            Calendar nowCal = Calendar.getInstance(wibZone);
            Calendar airCal = Calendar.getInstance(wibZone);
            airCal.setTimeInMillis(airingMillis);

            boolean isSameDay = nowCal.get(Calendar.YEAR) == airCal.get(Calendar.YEAR) &&
                    nowCal.get(Calendar.DAY_OF_YEAR) == airCal.get(Calendar.DAY_OF_YEAR);

            boolean isTomorrow = false;
            Calendar tomorrowCal = (Calendar) nowCal.clone();
            tomorrowCal.add(Calendar.DAY_OF_YEAR, 1);
            if (tomorrowCal.get(Calendar.YEAR) == airCal.get(Calendar.YEAR) &&
                    tomorrowCal.get(Calendar.DAY_OF_YEAR) == airCal.get(Calendar.DAY_OF_YEAR)) {
                isTomorrow = true;
            }

            java.text.SimpleDateFormat timeFmt = new java.text.SimpleDateFormat("HH:mm 'WIB'", Locale.US);
            timeFmt.setTimeZone(wibZone);
            String timeStr = timeFmt.format(new java.util.Date(airingMillis));

            if (isSameDay) {
                return context != null ? context.getString(R.string.schedule_today_format, timeStr) : ("Hari Ini, " + timeStr);
            } else if (isTomorrow) {
                return context != null ? context.getString(R.string.schedule_tomorrow_format, timeStr) : ("Besok, " + timeStr);
            } else {
                Locale userLocale = (context != null)
                        ? context.getResources().getConfiguration().locale
                        : Locale.getDefault();
                java.text.SimpleDateFormat dayFmt = new java.text.SimpleDateFormat("EEEE", userLocale);
                dayFmt.setTimeZone(wibZone);
                String dayStr = dayFmt.format(new java.util.Date(airingMillis));
                if (dayStr != null && !dayStr.isEmpty()) {
                    dayStr = Character.toUpperCase(dayStr.charAt(0)) + dayStr.substring(1);
                }
                return dayStr + ", " + timeStr;
            }
        } catch (Exception ignored) {
            return "";
        }
    }

    private void bindHero(HeroViewHolder holder, Anime anime) {
        if (anime == null) return;

        int accent = id.shisen.app.util.AnimeThemeManager.getPrimaryAccentColor(context);
        int surface = id.shisen.app.util.AnimeThemeManager.getSurfaceColor(context);
        int border = id.shisen.app.util.AnimeThemeManager.getBorderColor(context);
        boolean sao = id.shisen.app.util.AnimeThemeManager.isMobileSaoEnabled();
        boolean isTv = id.shisen.app.ui.player.PlayerKeys.isTv();
        boolean tensura = !isTv && id.shisen.app.util.AnimeThemeManager.isTensuraTheme(context);
        boolean isLiquidGlassTheme = id.shisen.app.util.AnimeThemeManager.isLiquidGlassTheme(context);
        boolean liquidGlass = !isTv && isLiquidGlassTheme;
        boolean classic = !isTv && id.shisen.app.util.AnimeThemeManager.isClassicTheme(context);
        boolean aero = !isTv && id.shisen.app.util.AnimeThemeManager.isAeroTheme(context);
        boolean catppuccin = !isTv && id.shisen.app.util.AnimeThemeManager.isCatppuccinTheme(context);
        boolean yorha = !isTv && id.shisen.app.util.AnimeThemeManager.isYorhaTheme(context);
        boolean mangaInk = !isTv && id.shisen.app.util.AnimeThemeManager.isMangaInkTheme(context);
        boolean sakura = !isTv && id.shisen.app.util.AnimeThemeManager.isSakuraTheme(context);
        boolean modernSkin = aero || catppuccin || yorha || mangaInk || sakura;
        float d = context.getResources().getDisplayMetrics().density;
        if (holder.cardHero instanceof com.google.android.material.card.MaterialCardView) {
            id.shisen.app.util.AnimeThemeManager.applyThemedCardFrame(
                    (com.google.android.material.card.MaterialCardView) holder.cardHero, context, true);
        }
        if (holder.ivHeroSlimeAccent != null) {
            holder.ivHeroSlimeAccent.setVisibility(tensura ? View.VISIBLE : View.GONE);
        }
        if (holder.ivHeroBackdrop instanceof id.shisen.app.ui.widget.FadingPosterImageView) {
            ((id.shisen.app.ui.widget.FadingPosterImageView) holder.ivHeroBackdrop)
                    .setBottomFadeEnabled(tensura || liquidGlass || aero || isTv, isTv ? 0.36f : 0.42f);
        }
        if (holder.viewHeroScrimHorizontal != null) {
            if (tensura || liquidGlass || aero || isTv) {
                holder.viewHeroScrimHorizontal.setBackground(
                        id.shisen.app.util.AnimeThemeManager.createHeroHorizontalScrimDrawable(context));
                holder.viewHeroScrimHorizontal.setVisibility(View.VISIBLE);
            } else {
                holder.viewHeroScrimHorizontal.setVisibility(View.GONE);
            }
        }
        if (holder.viewHeroScrim != null) {
            holder.viewHeroScrim.setVisibility(View.VISIBLE);
            if (sao) {
                holder.viewHeroScrim.setBackground(id.shisen.app.util.AnimeThemeManager.createSaoPosterScrimDrawable());
            } else if (tensura || liquidGlass || aero || isTv) {
                holder.viewHeroScrim.setBackground(id.shisen.app.util.AnimeThemeManager.createHeroBottomScrimDrawable(context));
            } else if (catppuccin || yorha || mangaInk || sakura) {
                holder.viewHeroScrim.setBackground(new android.graphics.drawable.GradientDrawable(
                        android.graphics.drawable.GradientDrawable.Orientation.TOP_BOTTOM,
                        new int[]{0x00000000,
                                id.shisen.app.util.AnimeThemeManager.withAlpha(surface, 0x8C),
                                id.shisen.app.util.AnimeThemeManager.withAlpha(surface, 0xEB)}));
            } else {
                holder.viewHeroScrim.setBackgroundResource(R.drawable.bg_hero_gradient_scrim);
            }
        }
        if ((sao || tensura || liquidGlass || classic || modernSkin || isTv) && holder.layoutHeroTopChip != null) {
            id.shisen.app.util.AnimeThemeManager.applyBackgroundPreservingPadding(
                    holder.layoutHeroTopChip, id.shisen.app.util.AnimeThemeManager.createBadgeFrostDrawable(context));
        }
        if (holder.tvHeroTopRank != null) {
            holder.tvHeroTopRank.setTextColor(accent);
        }
        if (holder.tvHeroGenres != null) {
            holder.tvHeroGenres.setTextColor(tensura ? 0xFF7DD3FC : accent);
        }
        int playFgColor = id.shisen.app.util.AnimeThemeManager.getPrimaryButtonTextColor(context);
        if (holder.btnHeroPlay != null) {
            if (holder.btnHeroPlay instanceof com.google.android.material.button.MaterialButton) {
                com.google.android.material.button.MaterialButton playMb =
                        (com.google.android.material.button.MaterialButton) holder.btnHeroPlay;
                playMb.setIconResource(R.drawable.ic_play);
                playMb.setIconSize(Math.round(15.5f * d));
                playMb.setIconPadding(Math.round(6f * d));
                playMb.setIconGravity(com.google.android.material.button.MaterialButton.ICON_GRAVITY_TEXT_START);
                playMb.setIconTint(android.content.res.ColorStateList.valueOf(playFgColor));
                playMb.setCornerRadius(Math.round(id.shisen.app.util.AnimeThemeManager.getThemeCornerRadiusDp(context, 22f) * d));
                playMb.setStrokeWidth(0);
            }
            holder.btnHeroPlay.setBackgroundTintList(null);
            holder.btnHeroPlay.setStateListAnimator(null);
            id.shisen.app.util.AnimeThemeManager.applyBackgroundPreservingPadding(
                    holder.btnHeroPlay,
                    DetailActivity.ensureTvFocusRing(
                            context, id.shisen.app.util.AnimeThemeManager.createFrostedGlassButtonDrawable(context, true), true, 22f));
            holder.btnHeroPlay.setTextColor(playFgColor);
        }
        if (holder.btnHeroInfo instanceof com.google.android.material.button.MaterialButton) {
            com.google.android.material.button.MaterialButton infoBtn =
                    (com.google.android.material.button.MaterialButton) holder.btnHeroInfo;
            int infoFg = (tensura || isLiquidGlassTheme)
                    ? 0xFFE8F4FF
                    : androidx.core.content.ContextCompat.getColor(context, R.color.text_frost_bright);
            infoBtn.setIconResource(R.drawable.ic_info);
            infoBtn.setIconSize(Math.round(14.5f * d));
            infoBtn.setIconPadding(Math.round(6f * d));
            infoBtn.setIconGravity(com.google.android.material.button.MaterialButton.ICON_GRAVITY_TEXT_START);
            infoBtn.setIconTint(android.content.res.ColorStateList.valueOf(infoFg));
            infoBtn.setTextColor(infoFg);
            infoBtn.setBackgroundTintList(null);
            infoBtn.setCornerRadius(Math.round(id.shisen.app.util.AnimeThemeManager.getThemeCornerRadiusDp(context, 22f) * d));
            infoBtn.setStrokeWidth(0);
            infoBtn.setStateListAnimator(null);
            id.shisen.app.util.AnimeThemeManager.applyBackgroundPreservingPadding(
                    infoBtn,
                    DetailActivity.ensureTvFocusRing(
                            context, id.shisen.app.util.AnimeThemeManager.createFrostedGlassButtonDrawable(context, false), false, 22f));
        }

        bindTitles(holder.tvHeroTitle, holder.tvHeroAltTitle, anime, "Anime Unggulan");

        if (anime.genres != null && !anime.genres.isEmpty()) {
            StringBuilder sb = new StringBuilder();
            int count = Math.min(3, anime.genres.size());
            for (int i = 0; i < count; i++) {
                sb.append(anime.genres.get(i).toUpperCase(Locale.US));
                if (i < count - 1) sb.append(" • ");
            }
            holder.tvHeroGenres.setText(sb.toString());
            holder.tvHeroGenres.setVisibility(View.VISIBLE);
        } else {
            holder.tvHeroGenres.setVisibility(View.GONE);
        }

        holder.tvHeroFormat.setText(anime.format != null ? anime.format : "TV");
        if (sao || tensura || isLiquidGlassTheme || classic || modernSkin) {
            id.shisen.app.util.AnimeThemeManager.applyBackgroundPreservingPadding(
                    holder.tvHeroFormat, id.shisen.app.util.AnimeThemeManager.createBadgeFrostDrawable(context));
        }

        if (anime.score > 0) {
            holder.tvHeroScore.setVisibility(View.VISIBLE);
            holder.tvHeroScore.setText(String.format(Locale.US, "%.1f", anime.score));
            if (sao || tensura || isLiquidGlassTheme || classic || modernSkin) {
                id.shisen.app.util.AnimeThemeManager.applyBackgroundPreservingPadding(
                        holder.tvHeroScore, id.shisen.app.util.AnimeThemeManager.createBadgeFrostDrawable(context));
            }
        } else {
            holder.tvHeroScore.setVisibility(View.GONE);
        }

        if (holder.tvHeroTrendingTag != null) {
            holder.tvHeroTrendingTag.setText(context.getString(R.string.hero_trending_today));
        }
        if (holder.btnHeroPlay != null) {
            holder.btnHeroPlay.setText(context.getString(R.string.hero_play_now));
        }
        if (holder.btnHeroInfo != null) {
            holder.btnHeroInfo.setText(context.getString(R.string.hero_info_detail));
        }

        String heroEps = getLocalizedHeroEps(context, anime);
        if (heroEps != null && !heroEps.isEmpty()) {
            if (anime.airingAt > 0L) {
                String sched = formatAiringSchedule(context, anime.airingAt);
                if (!sched.isEmpty()) {
                    heroEps = heroEps + " · " + sched;
                }
            }
            holder.tvHeroEps.setText(heroEps);
            holder.tvHeroEps.setVisibility(View.VISIBLE);
        } else {
            holder.tvHeroEps.setVisibility(View.GONE);
        }

        String heroImg = (anime.banner != null && !anime.banner.isEmpty() && !"null".equalsIgnoreCase(anime.banner))
                ? anime.banner : anime.poster;
        ImageLoader.load(heroImg, holder.ivHeroBackdrop);

        // Immediate click navigation to Detail
        View.OnClickListener openDetailAction = v -> {
            HapticHelper.performClick(v);
            Intent intent = new Intent(context, DetailActivity.class);
            intent.putExtra("anime", anime);
            MotionHelper.openDetail(context, intent, holder.ivHeroBackdrop);
        };

        View.OnClickListener playHeroAction = v -> {
            HapticHelper.performClick(v);
            Intent intent = new Intent(context, DetailActivity.class);
            intent.putExtra("anime", anime);
            intent.putExtra("autoPlay", true);
            MotionHelper.openDetail(context, intent, holder.ivHeroBackdrop);
        };

        holder.itemView.setOnClickListener(openDetailAction);
        holder.cardHero.setOnClickListener(openDetailAction);
        holder.btnHeroPlay.setOnClickListener(playHeroAction);
        holder.btnHeroInfo.setOnClickListener(openDetailAction);
    }

    private String buildSeasonYearMeta(Anime anime, boolean hasFormatBadge, String fallbackFormat) {
        String seasonStr = (anime.season != null && !anime.season.isEmpty() && !"null".equalsIgnoreCase(anime.season))
                ? getLocalizedSeasonName(context, anime.season)
                : "";
        String suffix = hasFormatBadge ? "" : (" · " + fallbackFormat);
        if (!seasonStr.isEmpty() && anime.year > 0) {
            return seasonStr + " " + anime.year + suffix;
        }
        if (anime.year > 0) {
            return anime.year + suffix;
        }
        return !seasonStr.isEmpty() ? (seasonStr + suffix) : fallbackFormat;
    }

    private void bindCard(AnimeViewHolder holder, Anime anime) {
        holder.boundAnime = anime;
        int themeVer = id.shisen.app.util.AnimeThemeManager.getThemeVersion();
        boolean themeChanged = (holder.boundThemeVersion != themeVer);
        boolean sao = id.shisen.app.util.AnimeThemeManager.isMobileSaoEnabled();
        boolean tensura = !id.shisen.app.ui.player.PlayerKeys.isTv()
                && id.shisen.app.util.AnimeThemeManager.isTensuraTheme(context);
        if (themeChanged) {
            if (holder.cardAnime instanceof com.google.android.material.card.MaterialCardView) {
                id.shisen.app.util.AnimeThemeManager.applyThemedCardFrame(
                        (com.google.android.material.card.MaterialCardView) holder.cardAnime, context, false);
            }
            id.shisen.app.util.AnimeThemeManager.applyThemedPosterVisuals(
                    holder.ivPoster, holder.viewPosterScrim, context, 0.45f);
            if (holder.tvBadgeType != null) {
                id.shisen.app.util.AnimeThemeManager.applyBackgroundPreservingPadding(
                        holder.tvBadgeType, id.shisen.app.util.AnimeThemeManager.createBadgeFrostDrawable(context));
            }
            if (holder.tvBadgeScore != null) {
                id.shisen.app.util.AnimeThemeManager.applyBackgroundPreservingPadding(
                        holder.tvBadgeScore, id.shisen.app.util.AnimeThemeManager.createBadgeFrostDrawable(context));
            }
            if (holder.tvEditorialGenres != null) {
                holder.tvEditorialGenres.setTextColor(id.shisen.app.util.AnimeThemeManager.getPrimaryAccentColor(context));
            }
        }
        bindTitles(holder.tvTitle, holder.tvAltTitle, anime, "Anime");

        // Format meta string tanpa mengulang format (TV/ONA) bila badge format sudah tampil di poster
        boolean hasFormatBadge = anime.format != null && !anime.format.isEmpty();
        String fallbackFormat = hasFormatBadge ? anime.format : "Anime";
        if (holder.tvMeta != null) {
            String metaText;
            if (anime.lastPlayedEp > 0) {
                metaText = context.getString(R.string.card_last_played, anime.lastPlayedEp);
            } else if (anime.airingDay != null && !anime.airingDay.isEmpty()) {
                metaText = hasFormatBadge ? anime.airingDay : (anime.airingDay + " · " + fallbackFormat);
            } else if (anime.airingAt > 0L) {
                String schedule = formatAiringSchedule(context, anime.airingAt);
                if (!schedule.isEmpty()) {
                    metaText = hasFormatBadge ? schedule : (schedule + " · " + fallbackFormat);
                } else {
                    metaText = buildSeasonYearMeta(anime, hasFormatBadge, fallbackFormat);
                }
            } else {
                metaText = buildSeasonYearMeta(anime, hasFormatBadge, fallbackFormat);
            }
            holder.tvMeta.setText(metaText);
        }

        // Format format badge
        if (holder.tvBadgeType != null) {
            if (hasFormatBadge) {
                holder.tvBadgeType.setVisibility(View.VISIBLE);
                holder.tvBadgeType.setText(anime.format.toUpperCase(Locale.US));
            } else {
                holder.tvBadgeType.setVisibility(View.GONE);
            }
        }

        // Score badge (seragam di seluruh 5 tema)
        if (anime.score > 0) {
            holder.tvBadgeScore.setVisibility(View.VISIBLE);
            holder.tvBadgeScore.setText(String.format(Locale.US, "%.1f", anime.score));
        } else {
            holder.tvBadgeScore.setVisibility(View.GONE);
        }

        // Episode counter / History / Localized Status badge
        String badge = getLocalizedBadge(context, anime);
        if (badge != null && !badge.isEmpty()) {
            holder.tvBadgeEp.setVisibility(View.VISIBLE);
            holder.tvBadgeEp.setText(badge);
            boolean isFinished = "FINISHED".equalsIgnoreCase(anime.status) || "TAMAT".equalsIgnoreCase(anime.status);
            int targetEpBgMode = isFinished ? 2 : 1;
            if (themeChanged || holder.epBadgeBgMode != targetEpBgMode) {
                if (isFinished) {
                    float badgeRadius = id.shisen.app.util.AnimeThemeManager.getThemeCornerRadiusDp(context, 12f);
                    id.shisen.app.util.AnimeThemeManager.applyBackgroundPreservingPadding(
                            holder.tvBadgeEp,
                            id.shisen.app.util.AnimeThemeManager.createPillDrawable(
                                    context, 0xD9064E3B, 0xFF10B981, 1f, badgeRadius));
                } else {
                    id.shisen.app.util.AnimeThemeManager.applyBackgroundPreservingPadding(
                            holder.tvBadgeEp, id.shisen.app.util.AnimeThemeManager.createBadgeFrostDrawable(context));
                }
                holder.epBadgeBgMode = targetEpBgMode;
            }
        } else {
            holder.tvBadgeEp.setVisibility(View.GONE);
        }
        holder.boundThemeVersion = themeVer;

        // Editorial extras (synopsis & genre chips saat kartu Editorial aktif)
        bindEditorialExtras(holder, anime);

        // Muat thumbnail 320x480 untuk efisiensi memori & kelancaran scroll
        String coverUrl = (anime.poster != null && !anime.poster.isEmpty() && !"null".equalsIgnoreCase(anime.poster))
                ? anime.poster : anime.banner;
        ImageLoader.loadThumb(coverUrl, holder.ivPoster);
    }

    public static class HeroViewHolder extends RecyclerView.ViewHolder {
        View cardHero, viewHeroScrim, viewHeroScrimHorizontal, layoutHeroTopChip;
        ImageView ivHeroBackdrop, ivHeroSlimeAccent;
        TextView tvHeroTopRank, tvHeroTrendingTag, tvHeroGenres, tvHeroTitle, tvHeroAltTitle, tvHeroFormat, tvHeroScore, tvHeroEps;
        Button btnHeroPlay, btnHeroInfo;

        public HeroViewHolder(@NonNull View itemView) {
            super(itemView);
            cardHero = itemView.findViewById(R.id.card_hero);
            viewHeroScrim = itemView.findViewById(R.id.view_hero_scrim);
            viewHeroScrimHorizontal = itemView.findViewById(R.id.view_hero_scrim_horizontal);
            layoutHeroTopChip = itemView.findViewById(R.id.layout_hero_top_chip);
            ivHeroBackdrop = itemView.findViewById(R.id.iv_hero_backdrop);
            ivHeroSlimeAccent = itemView.findViewById(R.id.iv_hero_slime_accent);
            tvHeroTopRank = itemView.findViewById(R.id.tv_hero_top_rank);
            tvHeroTrendingTag = itemView.findViewById(R.id.tv_hero_trending_tag);
            tvHeroGenres = itemView.findViewById(R.id.tv_hero_genres);
            tvHeroTitle = itemView.findViewById(R.id.tv_hero_title);
            tvHeroAltTitle = itemView.findViewById(R.id.tv_hero_alt_title);
            tvHeroFormat = itemView.findViewById(R.id.tv_hero_format);
            tvHeroScore = itemView.findViewById(R.id.tv_hero_score);
            tvHeroEps = itemView.findViewById(R.id.tv_hero_eps);
            btnHeroPlay = itemView.findViewById(R.id.btn_hero_play);
            btnHeroInfo = itemView.findViewById(R.id.btn_hero_info);
            if (cardHero != null) {
                cardHero.setFocusable(false);
            }
            if (btnHeroPlay != null) {
                btnHeroPlay.setFocusable(true);
                id.shisen.app.util.TvFocusHelper.attachFocusScale(btnHeroPlay, 1.05f);
                MotionHelper.attachLiquidGlassTouch(btnHeroPlay);
            }
            if (btnHeroInfo != null) {
                btnHeroInfo.setFocusable(true);
                id.shisen.app.util.TvFocusHelper.attachFocusScale(btnHeroInfo, 1.05f);
                MotionHelper.attachLiquidGlassTouch(btnHeroInfo);
            }
        }
    }

    public static class HeaderViewHolder extends RecyclerView.ViewHolder {
        View viewLaneIndicator;
        TextView tvLaneTitle, tvLaneSubtitle;

        public HeaderViewHolder(@NonNull View itemView) {
            super(itemView);
            viewLaneIndicator = itemView.findViewById(R.id.view_lane_indicator);
            tvLaneTitle = itemView.findViewById(R.id.tv_lane_title);
            tvLaneSubtitle = itemView.findViewById(R.id.tv_lane_subtitle);
        }
    }

    private void bindEditorialExtras(AnimeViewHolder holder, Anime anime) {
        if (holder.tvSynopsis != null) {
            String clean = anime.getPlainSynopsis();
            if (!clean.isEmpty()) {
                holder.tvSynopsis.setText(clean);
                holder.tvSynopsis.setVisibility(View.VISIBLE);
            } else {
                holder.tvSynopsis.setVisibility(View.GONE);
            }
        }
        if (holder.tvEditorialGenres != null) {
            if (anime.genres != null && !anime.genres.isEmpty()) {
                StringBuilder sb = new StringBuilder();
                int limit = Math.min(3, anime.genres.size());
                for (int i = 0; i < limit; i++) {
                    String g = anime.genres.get(i);
                    if (g == null || g.trim().isEmpty()) continue;
                    if (sb.length() > 0) sb.append(" · ");
                    sb.append(g.trim());
                }
                if (sb.length() > 0) {
                    holder.tvEditorialGenres.setText(sb.toString());
                    holder.tvEditorialGenres.setVisibility(View.VISIBLE);
                } else {
                    holder.tvEditorialGenres.setVisibility(View.GONE);
                }
            } else {
                holder.tvEditorialGenres.setVisibility(View.GONE);
            }
        }
    }

    public static class SwimlaneViewHolder extends RecyclerView.ViewHolder {
        TextView tvTitle, btnMore;
        RecyclerView rvItems;
        PosterHorizontalAdapter horizontalAdapter;
        int boundThemeVersion = -1;
        String moreActionTag;
        OnSwimlaneMoreClickListener moreClickListener;

        public SwimlaneViewHolder(@NonNull View itemView, Context context, RecyclerView.RecycledViewPool pool) {
            super(itemView);
            tvTitle = itemView.findViewById(R.id.tv_swimlane_title);
            btnMore = itemView.findViewById(R.id.btn_swimlane_more);
            rvItems = itemView.findViewById(R.id.rv_swimlane_items);
            horizontalAdapter = new PosterHorizontalAdapter(context);
            if (rvItems != null) {
                LinearLayoutManager llm = new LinearLayoutManager(context, LinearLayoutManager.HORIZONTAL, false);
                llm.setInitialPrefetchItemCount(4);
                rvItems.setLayoutManager(llm);
                rvItems.setRecycledViewPool(pool);
                rvItems.setNestedScrollingEnabled(false);
                rvItems.setHasFixedSize(false);
                rvItems.setItemViewCacheSize(6);
                rvItems.setAdapter(horizontalAdapter);
            }
            if (btnMore != null) {
                btnMore.setOnClickListener(v -> {
                    HapticHelper.performClick(v);
                    if (moreClickListener != null && moreActionTag != null) {
                        moreClickListener.onSeeAll(moreActionTag);
                    }
                });
            }
        }
    }

    public static class AnimeViewHolder extends RecyclerView.ViewHolder {
        View cardAnime, viewPosterScrim;
        ImageView ivPoster;
        TextView tvTitle, tvAltTitle, tvMeta, tvBadgeEp, tvBadgeScore, tvBadgeType;
        TextView tvSynopsis, tvEditorialGenres;
        int boundThemeVersion = -1;
        int epBadgeBgMode = 0;
        Anime boundAnime;

        public AnimeViewHolder(@NonNull View itemView) {
            super(itemView);
            cardAnime = itemView.findViewById(R.id.card_anime);
            viewPosterScrim = itemView.findViewById(R.id.view_poster_scrim);
            ivPoster = itemView.findViewById(R.id.iv_poster);
            tvTitle = itemView.findViewById(R.id.tv_title);
            tvAltTitle = itemView.findViewById(R.id.tv_alt_title);
            tvMeta = itemView.findViewById(R.id.tv_meta);
            tvBadgeEp = itemView.findViewById(R.id.tv_badge_ep);
            tvBadgeScore = itemView.findViewById(R.id.tv_badge_score);
            tvBadgeType = itemView.findViewById(R.id.tv_badge_type);
            tvSynopsis = itemView.findViewById(R.id.tv_synopsis);
            tvEditorialGenres = itemView.findViewById(R.id.tv_editorial_genres);

            View.OnClickListener openDetail = v -> {
                if (boundAnime == null) return;
                HapticHelper.performClick(v);
                Intent intent = new Intent(v.getContext(), DetailActivity.class);
                intent.putExtra("anime", boundAnime);
                MotionHelper.openDetail(v.getContext(), intent, ivPoster);
            };
            itemView.setOnClickListener(openDetail);
            if (cardAnime != null) {
                cardAnime.setOnClickListener(openDetail);
            }
            MotionHelper.attachPressScale(cardAnime != null ? cardAnime : itemView);

            if (cardAnime instanceof com.google.android.material.card.MaterialCardView) {
                id.shisen.app.util.TvFocusHelper.attachCardFocus((com.google.android.material.card.MaterialCardView) cardAnime, 1.05f);
            }
        }
    }

    public static void bindTitles(TextView primary, TextView secondary, Anime anime, String fallback) {
        if (anime == null) return;
        if (primary != null) {
            primary.setText(anime.getDisplayTitle(fallback));
        }
        if (secondary != null) {
            String eng = anime.getSecondaryEnglishTitle();
            if (!eng.isEmpty()) {
                secondary.setText(eng);
                secondary.setVisibility(View.VISIBLE);
            } else {
                secondary.setVisibility(View.GONE);
            }
        }
    }

    public static String getLocalizedBadge(Context context, Anime anime) {
        if (anime == null || context == null) return "";
        if (anime.isLongRunning) {
            return context.getString(R.string.badge_long_running);
        }
        if (anime.lastPlayedEp > 0) {
            return "Ep " + anime.lastPlayedEp;
        }

        boolean isOngoing = "RELEASING".equalsIgnoreCase(anime.status) || "AIRING".equalsIgnoreCase(anime.status);
        boolean isNotYetAired = "NOT_YET_RELEASED".equalsIgnoreCase(anime.status) ||
                (isOngoing && anime.nextAiringEpisode == 1 && anime.airedEpisodesCount == 0);

        if (isNotYetAired) {
            return context.getString(R.string.badge_not_yet_aired);
        }
        if (isOngoing) {
            if (anime.airedEpisodesCount > 0) {
                if (anime.episodesCount > 0) {
                    return "Ep " + anime.airedEpisodesCount + "/" + anime.episodesCount;
                }
                return "Ep " + anime.airedEpisodesCount;
            }
            return context.getString(R.string.badge_ongoing);
        }
        if ("FINISHED".equalsIgnoreCase(anime.status) || "TAMAT".equalsIgnoreCase(anime.status)) {
            if (anime.episodesCount > 0) {
                return context.getString(R.string.card_episodes_finished_format, anime.episodesCount);
            }
            return context.getString(R.string.badge_finished);
        }
        if (anime.episodesCount > 0) {
            return context.getString(R.string.card_episodes_format, anime.episodesCount);
        }
        if (anime.format != null && !anime.format.isEmpty() && !"null".equalsIgnoreCase(anime.format)) {
            return anime.format.toUpperCase(Locale.US);
        }
        return "";
    }

    public static String getLocalizedHeroEps(Context context, Anime anime) {
        if (anime == null || context == null) return "";
        if (anime.episodesCount > 0) {
            boolean isFinished = "FINISHED".equalsIgnoreCase(anime.status) || "TAMAT".equalsIgnoreCase(anime.status);
            if (isFinished) {
                return context.getString(R.string.card_episodes_finished_format, anime.episodesCount);
            }
            return context.getString(R.string.card_episodes_format, anime.episodesCount);
        }
        return getLocalizedBadge(context, anime);
    }
}
