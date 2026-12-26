package id.shisen.app.ui.adapter;

import android.content.Context;
import android.content.Intent;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import id.shisen.app.R;
import id.shisen.app.data.model.Anime;
import id.shisen.app.ui.detail.DetailActivity;
import id.shisen.app.util.HapticHelper;
import id.shisen.app.util.ImageLoader;
import id.shisen.app.util.MotionHelper;

public class PosterHorizontalAdapter extends RecyclerView.Adapter<PosterHorizontalAdapter.PosterViewHolder> {

    private final Context context;
    private final List<Anime> items = new ArrayList<>();
    private int boundListThemeVersion = -1;

    public PosterHorizontalAdapter(Context context) {
        this.context = context;
    }

    public void setDataIfChanged(List<Anime> newItems) {
        int themeVer = id.shisen.app.util.AnimeThemeManager.getThemeVersion();
        int newSize = newItems != null ? newItems.size() : 0;
        if (boundListThemeVersion == themeVer && items.size() == newSize) {
            boolean identical = true;
            if (newItems != null) {
                for (int i = 0; i < newSize; i++) {
                    Anime a = items.get(i);
                    Anime b = newItems.get(i);
                    if (a != b && (a == null || !a.isVisuallyEquivalent(b))) {
                        identical = false;
                        break;
                    }
                }
            }
            if (identical) return;
        }
        boundListThemeVersion = themeVer;
        setData(newItems);
    }

    public void setData(List<Anime> newItems) {
        items.clear();
        if (newItems != null) {
            items.addAll(newItems);
        }
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public PosterViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(context).inflate(R.layout.item_anime_poster_h, parent, false);
        return new PosterViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull PosterViewHolder holder, int position) {
        Anime anime = items.get(position);
        holder.boundAnime = anime;
        int themeVer = id.shisen.app.util.AnimeThemeManager.getThemeVersion();
        if (holder.boundThemeVersion != themeVer) {
            if (holder.cardPoster instanceof com.google.android.material.card.MaterialCardView) {
                id.shisen.app.util.AnimeThemeManager.applyThemedCardFrame(
                        (com.google.android.material.card.MaterialCardView) holder.cardPoster, context, false);
            }
            id.shisen.app.util.AnimeThemeManager.applyThemedPosterVisuals(
                    holder.ivPoster, holder.viewPosterScrim, context, 0.42f);
            id.shisen.app.util.AnimeThemeManager.applyBackgroundPreservingPadding(
                    holder.tvBadgeScore, id.shisen.app.util.AnimeThemeManager.createBadgeFrostDrawable(context));
            id.shisen.app.util.AnimeThemeManager.applyBackgroundPreservingPadding(
                    holder.tvBadgeEp, id.shisen.app.util.AnimeThemeManager.createBadgeFrostDrawable(context));
            holder.boundThemeVersion = themeVer;
        }

        AnimeAdapter.bindTitles(holder.tvTitle, holder.tvAltTitle, anime, "Anime");

        String meta = (anime.year > 0 ? (anime.year + " · ") : "") + (anime.format != null ? anime.format : "TV");
        holder.tvMeta.setText(meta);

        if (anime.score > 0) {
            holder.tvBadgeScore.setVisibility(View.VISIBLE);
            holder.tvBadgeScore.setText(String.format(Locale.US, "%.1f", anime.score));
        } else {
            holder.tvBadgeScore.setVisibility(View.GONE);
        }

        String badge = AnimeAdapter.getLocalizedBadge(context, anime);
        if (badge != null && !badge.isEmpty()) {
            holder.tvBadgeEp.setVisibility(View.VISIBLE);
            holder.tvBadgeEp.setText(badge);
        } else if (anime.epsCounter != null && !anime.epsCounter.isEmpty() && !"null".equalsIgnoreCase(anime.epsCounter)) {
            holder.tvBadgeEp.setVisibility(View.VISIBLE);
            holder.tvBadgeEp.setText(anime.epsCounter);
        } else {
            holder.tvBadgeEp.setVisibility(View.GONE);
        }

        String coverUrl = (anime.poster != null && !anime.poster.isEmpty() && !"null".equalsIgnoreCase(anime.poster))
                ? anime.poster : anime.banner;
        ImageLoader.loadThumb(coverUrl, holder.ivPoster);
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static class PosterViewHolder extends RecyclerView.ViewHolder {
        View cardPoster;
        View viewPosterScrim;
        ImageView ivPoster;
        TextView tvBadgeScore;
        TextView tvBadgeEp;
        TextView tvTitle;
        TextView tvAltTitle;
        TextView tvMeta;
        int boundThemeVersion = -1;
        Anime boundAnime;

        public PosterViewHolder(@NonNull View itemView) {
            super(itemView);
            cardPoster = itemView.findViewById(R.id.card_poster);
            viewPosterScrim = itemView.findViewById(R.id.view_poster_scrim);
            ivPoster = itemView.findViewById(R.id.iv_poster);
            tvBadgeScore = itemView.findViewById(R.id.tv_badge_score);
            tvBadgeEp = itemView.findViewById(R.id.tv_badge_ep);
            tvTitle = itemView.findViewById(R.id.tv_title);
            tvAltTitle = itemView.findViewById(R.id.tv_alt_title);
            tvMeta = itemView.findViewById(R.id.tv_meta);

            MotionHelper.attachPressScale(itemView);
            itemView.setOnClickListener(v -> {
                if (boundAnime == null) return;
                HapticHelper.performClick(v);
                Intent intent = new Intent(v.getContext(), DetailActivity.class);
                intent.putExtra("anime", boundAnime);
                MotionHelper.openDetail(v.getContext(), intent, ivPoster);
            });
        }
    }
}
