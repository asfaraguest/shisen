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

import id.shisen.app.R;
import id.shisen.app.data.model.Anime;
import id.shisen.app.ui.detail.DetailActivity;
import id.shisen.app.util.HapticHelper;
import id.shisen.app.util.ImageLoader;
import id.shisen.app.util.MotionHelper;

public class RelatedAnimeAdapter extends RecyclerView.Adapter<RelatedAnimeAdapter.RelatedViewHolder> {

    private final Context context;
    private final List<Anime> items = new ArrayList<>();

    public RelatedAnimeAdapter(Context context) {
        this.context = context;
    }

    public void setData(List<Anime> newItems) {
        items.clear();
        if (newItems != null) {
            items.addAll(newItems);
        }
        notifyDataSetChanged();
    }

    public List<Anime> getItems() {
        return items;
    }

    @NonNull
    @Override
    public RelatedViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(context).inflate(R.layout.item_related_card, parent, false);
        return new RelatedViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull RelatedViewHolder holder, int position) {
        Anime anime = items.get(position);

        int accent = id.shisen.app.util.AnimeThemeManager.getPrimaryAccentColor(context);
        if (holder.itemView instanceof com.google.android.material.card.MaterialCardView) {
            id.shisen.app.util.AnimeThemeManager.applyThemedCardFrame(
                    (com.google.android.material.card.MaterialCardView) holder.itemView, context, false);
        }
        id.shisen.app.util.AnimeThemeManager.applyThemedPosterVisuals(
                holder.ivPoster, holder.viewPosterScrim, context, 0.40f);

        AnimeAdapter.bindTitles(holder.tvTitle, holder.tvAltTitle, anime, "Anime");

        StringBuilder meta = new StringBuilder();
        if (anime.year > 0) {
            meta.append(anime.year).append(" · ");
        }
        meta.append(anime.format != null ? anime.format : "TV");
        holder.tvMeta.setText(meta.toString());
        holder.tvMeta.setTextColor(accent);

        if (anime.relationLabel != null && !anime.relationLabel.isEmpty() && !"null".equalsIgnoreCase(anime.relationLabel)) {
            holder.tvBadge.setText(getLocalizedRelationLabel(anime.relationLabel));
            holder.tvBadge.setTextColor(accent);
            id.shisen.app.util.AnimeThemeManager.applyBackgroundPreservingPadding(
                    holder.tvBadge, id.shisen.app.util.AnimeThemeManager.createBadgeFrostDrawable(context));
            holder.tvBadge.setVisibility(View.VISIBLE);
        } else {
            holder.tvBadge.setVisibility(View.GONE);
        }

        String coverUrl = (anime.poster != null && !anime.poster.isEmpty() && !"null".equalsIgnoreCase(anime.poster))
                ? anime.poster : anime.banner;
        ImageLoader.load(coverUrl, holder.ivPoster);

        holder.itemView.setOnClickListener(v -> {
            HapticHelper.performClick(v);
            Intent intent = new Intent(context, DetailActivity.class);
            intent.putExtra("anime", anime);
            MotionHelper.openDetail(context, intent, holder.ivPoster);
        });

        if (id.shisen.app.ui.player.PlayerKeys.isTv()) {
            holder.itemView.setOnKeyListener((v, keyCode, event) -> {
                if (event.getAction() == android.view.KeyEvent.ACTION_DOWN
                        && keyCode == android.view.KeyEvent.KEYCODE_DPAD_LEFT
                        && holder.getBindingAdapterPosition() == 0
                        && context instanceof android.app.Activity) {
                    View target = ((android.app.Activity) context).findViewById(R.id.btn_toggle_bookmark);
                    if (target == null) target = ((android.app.Activity) context).findViewById(R.id.btn_play_primary);
                    return target != null && target.requestFocus();
                }
                return false;
            });
        }
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    private String getLocalizedRelationLabel(String rawLabel) {
        if (context == null || rawLabel == null) return "";
        switch (rawLabel) {
            case "Prekuel":
                return context.getString(R.string.relation_prequel);
            case "Sekuel":
                return context.getString(R.string.relation_sequel);
            case "Seri Utama":
                return context.getString(R.string.relation_parent);
            case "Spesial":
                return context.getString(R.string.relation_special);
            case "Terkait":
                return context.getString(R.string.relation_related);
            case "Prekuel Film":
                return context.getString(R.string.relation_prequel_movie);
            case "Sekuel Film":
                return context.getString(R.string.relation_sequel_movie);
            default:
                return rawLabel;
        }
    }

    static class RelatedViewHolder extends RecyclerView.ViewHolder {
        final View viewPosterScrim;
        final ImageView ivPoster;
        final TextView tvBadge;
        final TextView tvTitle;
        final TextView tvAltTitle;
        final TextView tvMeta;

        RelatedViewHolder(@NonNull View itemView) {
            super(itemView);
            viewPosterScrim = itemView.findViewById(R.id.view_poster_scrim);
            ivPoster = itemView.findViewById(R.id.iv_related_poster);
            tvBadge = itemView.findViewById(R.id.tv_related_badge);
            tvTitle = itemView.findViewById(R.id.tv_related_title);
            tvAltTitle = itemView.findViewById(R.id.tv_related_alt_title);
            tvMeta = itemView.findViewById(R.id.tv_related_meta);
            if (itemView instanceof com.google.android.material.card.MaterialCardView) {
                id.shisen.app.util.TvFocusHelper.attachCardFocus((com.google.android.material.card.MaterialCardView) itemView, 1.06f);
            }
            MotionHelper.attachPressScale(itemView);
        }
    }
}
