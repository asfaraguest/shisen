package id.shisen.app.ui.adapter;

import android.content.Context;
import android.graphics.Color;
import android.view.LayoutInflater;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.OvershootInterpolator;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.card.MaterialCardView;

import java.util.ArrayList;
import java.util.List;

import id.shisen.app.R;
import id.shisen.app.data.model.Episode;
import id.shisen.app.util.HapticHelper;

public class EpisodeAdapter extends RecyclerView.Adapter<EpisodeAdapter.EpisodeViewHolder> {

    public interface OnEpisodeClickListener {
        void onEpisodeClick(Episode episode, int position);
    }

    public interface OnEpisodeLongClickListener {
        void onEpisodeLongClick(Episode episode, int position);
    }

    private final Context context;
    private final List<Episode> items = new ArrayList<>();
    private final java.util.Map<Integer, id.shisen.app.data.db.MenatapDatabase.DownloadRecord> downloadMap = new java.util.HashMap<>();
    private int currentPlayingNumber = -1;
    private OnEpisodeClickListener listener;
    private OnEpisodeLongClickListener longClickListener;

    public EpisodeAdapter(Context context) {
        this.context = context;
    }

    public void setListener(OnEpisodeClickListener listener) {
        this.listener = listener;
    }

    public void setLongClickListener(OnEpisodeLongClickListener longClickListener) {
        this.longClickListener = longClickListener;
    }

    public void setDownloadMap(java.util.Map<Integer, id.shisen.app.data.db.MenatapDatabase.DownloadRecord> map) {
        downloadMap.clear();
        if (map != null) {
            downloadMap.putAll(map);
        }
        notifyDataSetChanged();
    }

    public void setData(List<Episode> newItems) {
        items.clear();
        if (newItems != null) {
            items.addAll(newItems);
        }
        notifyDataSetChanged();
    }

    public void setCurrentPlayingNumber(int number) {
        int oldPos = findPositionByNumber(this.currentPlayingNumber);
        this.currentPlayingNumber = number;
        int newPos = findPositionByNumber(number);

        if (oldPos != -1) notifyItemChanged(oldPos);
        if (newPos != -1) notifyItemChanged(newPos);
    }

    public int findPositionByNumber(int number) {
        for (int i = 0; i < items.size(); i++) {
            if (items.get(i).number == number) {
                return i;
            }
        }
        return -1;
    }

    public Episode getItem(int position) {
        if (position >= 0 && position < items.size()) {
            return items.get(position);
        }
        return null;
    }

    @NonNull
    @Override
    public EpisodeViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(context).inflate(R.layout.item_episode_tile, parent, false);
        return new EpisodeViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull EpisodeViewHolder holder, int position) {
        Episode ep = items.get(position);
        boolean isCurrent = (ep.number == currentPlayingNumber);

        holder.tvTitle.setText(String.valueOf(ep.number));
        int accent = id.shisen.app.util.AnimeThemeManager.getPrimaryAccentColor(context);
        int border = id.shisen.app.util.AnimeThemeManager.getBorderColor(context);
        int surface = id.shisen.app.util.AnimeThemeManager.getSurfaceColor(context);
        int activeSurface = androidx.core.graphics.ColorUtils.blendARGB(surface, accent, 0.20f);
        boolean isMobile = !id.shisen.app.ui.player.PlayerKeys.isTv();

        if (isMobile) {
            float d = context.getResources().getDisplayMetrics().density;
            holder.card.setCardBackgroundColor(android.graphics.Color.TRANSPARENT);
            holder.card.setStrokeWidth(0);
            holder.card.setCardElevation(2f * d);
            holder.card.setRadius(id.shisen.app.util.AnimeThemeManager.isLiquidGlassTheme(context)
                    ? 12f * d
                    : ((id.shisen.app.util.AnimeThemeManager.isTensuraTheme(context)
                        || id.shisen.app.util.AnimeThemeManager.isClassicTheme(context)) ? 10f * d : 0f));
            if (holder.layoutBody != null) {
                holder.layoutBody.setDuplicateParentStateEnabled(true);
                id.shisen.app.util.AnimeThemeManager.applyBackgroundPreservingPadding(
                        holder.layoutBody,
                        id.shisen.app.util.AnimeThemeManager.createMobileGlassEpisodeTileDrawable(
                                context, isCurrent, ep.isWatched));
            }
            if (isCurrent) {
                holder.tvTitle.setTextColor(accent);
                holder.tvStatusBadge.setVisibility(View.VISIBLE);
                holder.tvStatusBadge.setText(R.string.episode_now_playing);
                holder.tvStatusBadge.setTextColor(accent);
            } else if (ep.isWatched) {
                holder.tvTitle.setTextColor(ContextCompat.getColor(context, R.color.text_frost_subtle));
                holder.tvStatusBadge.setVisibility(View.VISIBLE);
                holder.tvStatusBadge.setText(R.string.episode_watched);
                holder.tvStatusBadge.setTextColor(ContextCompat.getColor(context, R.color.accent_mint));
            } else {
                holder.tvTitle.setTextColor(ContextCompat.getColor(context, R.color.text_frost_bright));
                holder.tvStatusBadge.setVisibility(View.GONE);
            }
        } else {
            if (isCurrent) {
                // Active playing state
                holder.card.setStrokeColor(accent);
                holder.card.setStrokeWidth((int) (1.5f * context.getResources().getDisplayMetrics().density));
                holder.card.setCardBackgroundColor(activeSurface);
                holder.tvTitle.setTextColor(accent);

                holder.tvStatusBadge.setVisibility(View.VISIBLE);
                holder.tvStatusBadge.setText(R.string.episode_now_playing);
                holder.tvStatusBadge.setTextColor(accent);
            } else if (ep.isWatched) {
                // Watched state
                holder.card.setStrokeColor(border);
                holder.card.setStrokeWidth((int) (1f * context.getResources().getDisplayMetrics().density));
                holder.card.setCardBackgroundColor(surface);
                holder.tvTitle.setTextColor(ContextCompat.getColor(context, R.color.text_frost_subtle));

                holder.tvStatusBadge.setVisibility(View.VISIBLE);
                holder.tvStatusBadge.setText(R.string.episode_watched);
                holder.tvStatusBadge.setTextColor(ContextCompat.getColor(context, R.color.accent_mint));
            } else {
                // Default unplayed state
                holder.card.setStrokeColor(border);
                holder.card.setStrokeWidth((int) (1f * context.getResources().getDisplayMetrics().density));
                holder.card.setCardBackgroundColor(surface);
                holder.tvTitle.setTextColor(ContextCompat.getColor(context, R.color.text_frost_bright));

                holder.tvStatusBadge.setVisibility(View.GONE);
            }

            if (holder.card.hasFocus()) {
                float density = context.getResources().getDisplayMetrics().density;
                holder.card.setStrokeColor(accent);
                holder.card.setStrokeWidth(Math.max(5, (int) (3.0f * density)));
                holder.card.setCardBackgroundColor(activeSurface);
            }
        }

        attachSpringTouchFeedback(holder.card);

        id.shisen.app.data.db.MenatapDatabase.DownloadRecord dl = downloadMap.get(ep.number);
        if (dl != null && !isCurrent) {
            holder.tvStatusBadge.setVisibility(View.VISIBLE);
            if (dl.status == id.shisen.app.data.db.MenatapDatabase.DownloadRecord.STATUS_COMPLETED) {
                holder.tvStatusBadge.setText(ep.isWatched ? "✓ OFFLINE" : "OFFLINE");
                holder.tvStatusBadge.setTextColor(accent);
            } else if (dl.status == id.shisen.app.data.db.MenatapDatabase.DownloadRecord.STATUS_DOWNLOADING) {
                holder.tvStatusBadge.setText("↓ " + dl.progress + "%");
                holder.tvStatusBadge.setTextColor(accent);
            } else if (dl.status == id.shisen.app.data.db.MenatapDatabase.DownloadRecord.STATUS_QUEUED) {
                holder.tvStatusBadge.setText("↓ …");
                holder.tvStatusBadge.setTextColor(accent);
            } else if (dl.status == id.shisen.app.data.db.MenatapDatabase.DownloadRecord.STATUS_PAUSED) {
                holder.tvStatusBadge.setText("❚❚ " + dl.progress + "%");
                holder.tvStatusBadge.setTextColor(ContextCompat.getColor(context, R.color.text_frost_subtle));
            }
        }

        if (id.shisen.app.ui.player.PlayerKeys.isTv()) {
            holder.card.setOnKeyListener((v, keyCode, event) -> {
                if (event.getAction() == android.view.KeyEvent.ACTION_DOWN) {
                    if (keyCode == android.view.KeyEvent.KEYCODE_DPAD_LEFT) {
                        int pos = holder.getBindingAdapterPosition();
                        if (pos != RecyclerView.NO_POSITION && pos % 5 == 0) {
                            if (context instanceof android.app.Activity) {
                                View target = ((android.app.Activity) context).findViewById(R.id.btn_toggle_bookmark);
                                if (target == null) target = ((android.app.Activity) context).findViewById(R.id.btn_play_primary);
                                if (target != null && target.requestFocus()) {
                                    return true;
                                }
                            }
                        }
                    } else if (keyCode == android.view.KeyEvent.KEYCODE_DPAD_UP) {
                        int pos = holder.getBindingAdapterPosition();
                        if (pos != RecyclerView.NO_POSITION && pos < 5) {
                            if (context instanceof android.app.Activity) {
                                View rangeScroll = ((android.app.Activity) context).findViewById(R.id.scroll_episode_ranges);
                                if (rangeScroll != null && rangeScroll.getVisibility() == View.VISIBLE) {
                                    ViewGroup rangeLayout = ((android.app.Activity) context).findViewById(R.id.layout_episode_ranges);
                                    if (rangeLayout != null && rangeLayout.getChildCount() > 0) {
                                        View targetTab = null;
                                        for (int i = 0; i < rangeLayout.getChildCount(); i++) {
                                            View child = rangeLayout.getChildAt(i);
                                            if (child != null && child.isSelected()) {
                                                targetTab = child;
                                                break;
                                            }
                                        }
                                        if (targetTab == null) targetTab = rangeLayout.getChildAt(0);
                                        if (targetTab != null && targetTab.requestFocus()) {
                                            return true;
                                        }
                                    }
                                } else {
                                    // Tahan DPAD_UP di baris paling atas saat range tabs tidak tampil
                                    return true;
                                }
                            }
                        }
                    }
                }
                return false;
            });
        }

        holder.card.setOnClickListener(v -> {
            HapticHelper.performClick(v);
            if (listener != null) {
                listener.onEpisodeClick(ep, holder.getBindingAdapterPosition());
            }
        });

        holder.card.setOnLongClickListener(v -> {
            if (longClickListener != null) {
                HapticHelper.performClick(v);
                longClickListener.onEpisodeLongClick(ep, holder.getBindingAdapterPosition());
                return true;
            }
            return false;
        });
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    private void attachSpringTouchFeedback(View view) {
        view.setOnTouchListener((v, event) -> {
            switch (event.getAction()) {
                case MotionEvent.ACTION_DOWN:
                    HapticHelper.performSelection(v);
                    v.animate()
                            .scaleX(0.95f)
                            .scaleY(0.95f)
                            .setDuration(100)
                            .start();
                    break;
                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL:
                    v.animate()
                            .scaleX(1.0f)
                            .scaleY(1.0f)
                            .setInterpolator(new OvershootInterpolator(2.0f))
                            .setDuration(220)
                            .start();
                    break;
            }
            return false;
        });
    }

    static class EpisodeViewHolder extends RecyclerView.ViewHolder {
        final MaterialCardView card;
        final LinearLayout layoutBody;
        final TextView tvStatusBadge;
        final TextView tvTitle;

        EpisodeViewHolder(@NonNull View itemView) {
            super(itemView);
            card = itemView.findViewById(R.id.card_episode);
            layoutBody = itemView.findViewById(R.id.layout_ep_body);
            tvStatusBadge = itemView.findViewById(R.id.tv_ep_status_badge);
            tvTitle = itemView.findViewById(R.id.tv_ep_title);
            if (card != null) {
                id.shisen.app.util.TvFocusHelper.attachCardFocus(card, 1.08f);
            }
        }
    }
}
