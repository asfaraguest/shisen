package id.shisen.app.ui.adapter;

import android.content.Context;
import android.graphics.Color;
import android.view.LayoutInflater;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.OvershootInterpolator;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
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

    private static final int TYPE_GRID = 0;
    private static final int TYPE_LIST = 1;

    private final Context context;
    private final List<Episode> items = new ArrayList<>();
    private final java.util.Map<Integer, id.shisen.app.data.db.MenatapDatabase.DownloadRecord> downloadMap = new java.util.HashMap<>();
    private final java.util.Map<Integer, id.shisen.app.data.db.MenatapDatabase.PlaybackProgress> progressMap = new java.util.HashMap<>();
    private int currentPlayingNumber = -1;
    private boolean listMode = false;
    private OnEpisodeClickListener listener;
    private OnEpisodeLongClickListener longClickListener;

    public EpisodeAdapter(Context context) {
        this.context = context;
    }

    public void setListMode(boolean listMode) {
        if (this.listMode != listMode) {
            this.listMode = listMode;
            notifyDataSetChanged();
        }
    }

    @Override
    public int getItemViewType(int position) {
        return listMode ? TYPE_LIST : TYPE_GRID;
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

    public void setProgressMap(java.util.Map<Integer, id.shisen.app.data.db.MenatapDatabase.PlaybackProgress> map) {
        progressMap.clear();
        if (map != null) {
            progressMap.putAll(map);
        }
        notifyDataSetChanged();
    }

    /** Perbarui progres satu episode secara langsung tanpa reload penuh. */
    public void updateEpisodeProgress(int epNumber, long progressMs, long durationMs) {
        progressMap.put(epNumber, new id.shisen.app.data.db.MenatapDatabase.PlaybackProgress(progressMs, durationMs));
        int pos = findPositionByNumber(epNumber);
        if (pos >= 0) {
            notifyItemChanged(pos);
        }
    }

    public static String formatDurationShort(long ms) {
        if (ms <= 0) return "0:00";
        long totalSec = ms / 1000L;
        long h = totalSec / 3600L;
        long m = (totalSec % 3600L) / 60L;
        long s = totalSec % 60L;
        if (h > 0) {
            return String.format(java.util.Locale.US, "%d:%02d:%02d", h, m, s);
        }
        return String.format(java.util.Locale.US, "%d:%02d", m, s);
    }

    public static String formatProgressText(long progressMs, long durationMs) {
        if (durationMs > 0 && progressMs > 0) {
            return formatDurationShort(progressMs) + " / " + formatDurationShort(durationMs);
        }
        if (durationMs > 0) {
            return formatDurationShort(durationMs);
        }
        if (progressMs > 0) {
            return formatDurationShort(progressMs);
        }
        return "";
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
        int layoutId = (viewType == TYPE_LIST) ? R.layout.item_episode_list_row : R.layout.item_episode_tile;
        View view = LayoutInflater.from(context).inflate(layoutId, parent, false);
        return new EpisodeViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull EpisodeViewHolder holder, int position) {
        Episode ep = items.get(position);
        boolean isCurrent = (ep.number == currentPlayingNumber);
        boolean isListRow = (holder.tvRowNumber != null);

        int accent = id.shisen.app.util.AnimeThemeManager.getPrimaryAccentColor(context);
        int border = id.shisen.app.util.AnimeThemeManager.getBorderColor(context);
        int surface = id.shisen.app.util.AnimeThemeManager.getSurfaceColor(context);
        int voidColor = id.shisen.app.util.AnimeThemeManager.getVoidColor(context);
        int activeSurface = androidx.core.graphics.ColorUtils.blendARGB(surface, accent, 0.20f);
        boolean isMobile = !id.shisen.app.ui.player.PlayerKeys.isTv();
        boolean sao = id.shisen.app.util.AnimeThemeManager.isMobileSaoEnabled();

        if (!isListRow) {
            holder.tvTitle.setText(String.valueOf(ep.number));
        }

        if (isMobile) {
            float d = context.getResources().getDisplayMetrics().density;
            holder.card.setCardBackgroundColor(Color.TRANSPARENT);
            holder.card.setStrokeWidth(0);
            holder.card.setCardElevation(isListRow ? 1.5f * d : 2f * d);
            holder.card.setRadius(id.shisen.app.util.AnimeThemeManager.isLiquidGlassTheme(context)
                    ? 12f * d
                    : (id.shisen.app.util.AnimeThemeManager.isAeroTheme(context) ? 16f * d
                    : (id.shisen.app.util.AnimeThemeManager.isSakuraTheme(context) ? 15f * d
                    : (id.shisen.app.util.AnimeThemeManager.isYorhaTheme(context) ? 4f * d
                    : (id.shisen.app.util.AnimeThemeManager.isMangaInkTheme(context) ? 2f * d
                    : ((id.shisen.app.util.AnimeThemeManager.isTensuraTheme(context)
                        || id.shisen.app.util.AnimeThemeManager.isClassicTheme(context)) ? 10f * d : 0f))))));
            if (holder.layoutBody != null) {
                holder.layoutBody.setDuplicateParentStateEnabled(true);
                id.shisen.app.util.AnimeThemeManager.applyBackgroundPreservingPadding(
                        holder.layoutBody,
                        id.shisen.app.util.AnimeThemeManager.createMobileGlassEpisodeTileDrawable(
                                context, isCurrent, ep.isWatched));
            }
            if (isListRow) {
                bindListRowContent(holder, ep, isCurrent, accent, border, surface, voidColor, sao);
            } else if (isCurrent) {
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
        if (dl != null && !isCurrent && !isListRow) {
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
                    int spanCount = 1;
                    if (v.getParent() instanceof RecyclerView) {
                        RecyclerView.LayoutManager lm = ((RecyclerView) v.getParent()).getLayoutManager();
                        if (lm instanceof androidx.recyclerview.widget.GridLayoutManager) {
                            spanCount = Math.max(1, ((androidx.recyclerview.widget.GridLayoutManager) lm).getSpanCount());
                        }
                    }
                    if (keyCode == android.view.KeyEvent.KEYCODE_DPAD_LEFT) {
                        int pos = holder.getBindingAdapterPosition();
                        if (pos != RecyclerView.NO_POSITION && (pos % spanCount == 0)) {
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
                        if (pos != RecyclerView.NO_POSITION && pos < spanCount) {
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
                                    View batchBtn = ((android.app.Activity) context).findViewById(R.id.btn_batch_download);
                                    if (batchBtn != null && batchBtn.getVisibility() == View.VISIBLE && batchBtn.requestFocus()) {
                                        return true;
                                    }
                                    // Tahan DPAD_UP di baris paling atas saat range tabs dan tombol batch tidak tampil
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

    private void bindListRowContent(EpisodeViewHolder holder,
                                    Episode ep,
                                    boolean isCurrent,
                                    int accent,
                                    int border,
                                    int surface,
                                    int voidColor,
                                    boolean sao) {
        String numText = ep.number < 100
                ? String.format(java.util.Locale.US, "%02d", ep.number)
                : String.valueOf(ep.number);
        holder.tvRowNumber.setText(numText);
        holder.tvRowNumber.setTextColor(isCurrent ? accent
                : (ep.isWatched ? ContextCompat.getColor(context, R.color.text_frost_subtle)
                : ContextCompat.getColor(context, R.color.text_frost_bright)));
        int badgeFill = isCurrent
                ? androidx.core.graphics.ColorUtils.blendARGB(surface, accent, 0.22f)
                : id.shisen.app.util.AnimeThemeManager.withAlpha(voidColor, 0x8C);
        int badgeStroke = isCurrent ? accent : id.shisen.app.util.AnimeThemeManager.withAlpha(border, 0xCC);
        id.shisen.app.util.AnimeThemeManager.applyBackgroundPreservingPadding(
                holder.tvRowNumber,
                id.shisen.app.util.AnimeThemeManager.createPillDrawable(
                        context, badgeFill, badgeStroke, 1f,
                        id.shisen.app.util.AnimeThemeManager.getThemeCornerRadiusDp(context, 8f)));

        String rawTitle = ep.title != null ? ep.title.trim() : "";
        boolean hasDescriptiveTitle = !rawTitle.isEmpty()
                && !"null".equalsIgnoreCase(rawTitle)
                && !rawTitle.equals(String.valueOf(ep.number));
        String displayTitle = hasDescriptiveTitle
                ? (rawTitle.toLowerCase(java.util.Locale.US).startsWith("episode")
                    ? rawTitle
                    : (context.getString(R.string.detail_episode_word) + " " + ep.number + " · " + rawTitle))
                : (context.getString(R.string.detail_episode_word) + " " + ep.number);
        holder.tvTitle.setText(displayTitle);
        holder.tvTitle.setTextColor(isCurrent ? accent
                : (ep.isWatched ? ContextCompat.getColor(context, R.color.text_frost_subtle)
                : ContextCompat.getColor(context, R.color.text_frost_bright)));

        id.shisen.app.data.db.MenatapDatabase.PlaybackProgress progRec = progressMap.get(ep.number);
        long progMs = progRec != null && progRec.progressMs > 0 ? progRec.progressMs : ep.progressMs;
        long durMs = progRec != null && progRec.durationMs > 0 ? progRec.durationMs : ep.durationMs;
        String progStr = formatProgressText(progMs, durMs);

        StringBuilder meta = new StringBuilder();
        if (isCurrent) {
            meta.append(context.getString(R.string.episode_now_playing));
            holder.tvStatusBadge.setTextColor(accent);
        } else if (ep.isWatched) {
            meta.append(context.getString(R.string.episode_watched));
            holder.tvStatusBadge.setTextColor(ContextCompat.getColor(context, R.color.accent_mint));
        } else {
            holder.tvStatusBadge.setTextColor(ContextCompat.getColor(context, R.color.text_frost_subtle));
        }
        if (!progStr.isEmpty()) {
            if (meta.length() > 0) meta.append(" · ");
            meta.append(progStr);
        }
        if (meta.length() > 0) {
            holder.tvStatusBadge.setText(meta.toString());
            holder.tvStatusBadge.setVisibility(View.VISIBLE);
        } else {
            holder.tvStatusBadge.setVisibility(View.GONE);
        }

        if (holder.pbRowProgress != null) {
            if (durMs > 0 && progMs > 0) {
                int ratio = (int) Math.max(20L, Math.min(1000L, (progMs * 1000L) / durMs));
                holder.pbRowProgress.setProgress(ratio);
                holder.pbRowProgress.setProgressTintList(android.content.res.ColorStateList.valueOf(accent));
                holder.pbRowProgress.setVisibility(View.VISIBLE);
            } else {
                holder.pbRowProgress.setVisibility(View.GONE);
            }
        }

        id.shisen.app.data.db.MenatapDatabase.DownloadRecord dl = downloadMap.get(ep.number);
        if (holder.tvRowPill != null) {
            if (dl != null) {
                String dlText = "";
                int pillColor = accent;
                if (dl.status == id.shisen.app.data.db.MenatapDatabase.DownloadRecord.STATUS_COMPLETED) {
                    dlText = "OFFLINE";
                } else if (dl.status == id.shisen.app.data.db.MenatapDatabase.DownloadRecord.STATUS_DOWNLOADING) {
                    dlText = "↓ " + dl.progress + "%";
                } else if (dl.status == id.shisen.app.data.db.MenatapDatabase.DownloadRecord.STATUS_QUEUED) {
                    dlText = "↓ …";
                } else if (dl.status == id.shisen.app.data.db.MenatapDatabase.DownloadRecord.STATUS_PAUSED) {
                    dlText = "❚❚ " + dl.progress + "%";
                    pillColor = ContextCompat.getColor(context, R.color.text_frost_subtle);
                }
                if (!dlText.isEmpty()) {
                    holder.tvRowPill.setText(dlText);
                    holder.tvRowPill.setTextColor(pillColor);
                    id.shisen.app.util.AnimeThemeManager.applyBackgroundPreservingPadding(
                            holder.tvRowPill,
                            id.shisen.app.util.AnimeThemeManager.createPillDrawable(
                                    context,
                                    id.shisen.app.util.AnimeThemeManager.withAlpha(pillColor, 0x22),
                                    id.shisen.app.util.AnimeThemeManager.withAlpha(pillColor, 0x66),
                                    0.8f,
                                    id.shisen.app.util.AnimeThemeManager.getThemeCornerRadiusDp(context, 10f)));
                    holder.tvRowPill.setVisibility(View.VISIBLE);
                } else {
                    holder.tvRowPill.setVisibility(View.GONE);
                }
            } else {
                holder.tvRowPill.setVisibility(View.GONE);
            }
        }

        if (holder.ivRowIcon != null) {
            int tint = isCurrent ? accent
                    : (ep.isWatched ? ContextCompat.getColor(context, R.color.accent_mint)
                    : ContextCompat.getColor(context, R.color.text_frost_subtle));
            holder.ivRowIcon.setImageTintList(android.content.res.ColorStateList.valueOf(tint));
        }
    }

    static class EpisodeViewHolder extends RecyclerView.ViewHolder {
        final MaterialCardView card;
        final LinearLayout layoutBody;
        final TextView tvStatusBadge;
        final TextView tvTitle;
        final TextView tvRowNumber;
        final TextView tvRowPill;
        final ImageView ivRowIcon;
        final ProgressBar pbRowProgress;

        EpisodeViewHolder(@NonNull View itemView) {
            super(itemView);
            card = itemView.findViewById(R.id.card_episode);
            layoutBody = itemView.findViewById(R.id.layout_ep_body);
            tvStatusBadge = itemView.findViewById(R.id.tv_ep_status_badge);
            tvTitle = itemView.findViewById(R.id.tv_ep_title);
            tvRowNumber = itemView.findViewById(R.id.tv_ep_row_number);
            tvRowPill = itemView.findViewById(R.id.tv_ep_row_pill);
            ivRowIcon = itemView.findViewById(R.id.iv_ep_row_icon);
            pbRowProgress = itemView.findViewById(R.id.pb_ep_row_progress);
            if (card != null) {
                id.shisen.app.util.TvFocusHelper.attachCardFocus(card, 1.08f);
            }
        }
    }
}
