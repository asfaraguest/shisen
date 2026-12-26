package id.shisen.app.ui.dialog;

import android.app.Activity;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.os.Handler;
import android.os.Looper;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageButton;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;

import id.shisen.app.R;
import id.shisen.app.data.db.MenatapDatabase;
import id.shisen.app.data.db.MenatapDatabase.DownloadRecord;
import id.shisen.app.data.download.EpisodeDownloadManager;
import id.shisen.app.data.model.Anime;
import id.shisen.app.data.model.Episode;
import id.shisen.app.ui.player.PlaybackDataHolder;
import id.shisen.app.ui.player.PlayerActivity;
import id.shisen.app.ui.player.PlayerKeys;
import id.shisen.app.util.AppSettings;
import id.shisen.app.util.DownloadStorageHelper;
import id.shisen.app.util.HapticHelper;
import id.shisen.app.util.MotionHelper;
import id.shisen.app.util.SystemUiHelper;
import id.shisen.app.util.TvFocusHelper;

/**
 * Dialog Manajer Unduhan untuk memantau antrean, jeda/lanjut, hapus, dan putar episode offline.
 */
public class DownloadsDialog {

    // Executor khusus query SQLite ringan agar render daftar tidak pernah tertahan traversal disk STORAGE_IO
    private static final ExecutorService LIST_IO = Executors.newSingleThreadExecutor();

    public static List<DownloadRecord> filterRecordsBySlug(List<DownloadRecord> allRecords, String slug) {
        List<DownloadRecord> matched = new ArrayList<>();
        if (allRecords == null || slug == null) return matched;
        for (DownloadRecord r : allRecords) {
            if (r != null && slug.equals(r.slug)) {
                matched.add(r);
            }
        }
        return matched;
    }

    static boolean areRecordContentsEqual(DownloadRecord a, DownloadRecord b) {
        if (a == b) return true;
        if (a == null || b == null) return false;
        return a.epNumber == b.epNumber
                && a.status == b.status
                && a.progress == b.progress
                && a.bytesDownloaded == b.bytesDownloaded
                && a.totalBytes == b.totalBytes
                && Objects.equals(a.id, b.id)
                && Objects.equals(a.animeTitle, b.animeTitle)
                && Objects.equals(a.epTitle, b.epTitle);
    }

    private static long computeStorageSignature(List<DownloadRecord> items) {
        int total = items != null ? items.size() : 0;
        int completed = 0;
        if (items != null) {
            for (DownloadRecord r : items) {
                if (r != null && r.status == DownloadRecord.STATUS_COMPLETED) {
                    completed++;
                }
            }
        }
        return (((long) total) << 32) | (completed & 0xFFFFFFFFL);
    }

    public static List<Episode> buildSortedOfflineEpisodes(DownloadRecord targetRec, List<DownloadRecord> records) {
        List<Episode> eps = new ArrayList<>();
        if (records != null) {
            for (DownloadRecord r : records) {
                if (r != null && r.status == DownloadRecord.STATUS_COMPLETED) {
                    Episode e = new Episode(r.epNumber);
                    e.title = r.epTitle;
                    eps.add(e);
                }
            }
        }
        if (eps.isEmpty() && targetRec != null) {
            Episode fallback = new Episode(targetRec.epNumber);
            fallback.title = targetRec.epTitle;
            eps.add(fallback);
        }
        Collections.sort(eps, (a, b) -> Integer.compare(a.number, b.number));
        return eps;
    }

    public static void show(Activity activity) {
        if (activity == null || activity.isFinishing() || activity.isDestroyed()) return;

        View view = LayoutInflater.from(activity).inflate(R.layout.dialog_downloads, null);
        AlertDialog dialog = new AlertDialog.Builder(activity)
                .setView(view)
                .create();
        SystemUiHelper.setupCustomDialogBounds(dialog, activity);

        ImageButton btnClose = view.findViewById(R.id.btn_close_downloads);
        TextView tvStorageInfo = view.findViewById(R.id.tv_downloads_storage_info);
        TextView tvEmpty = view.findViewById(R.id.tv_downloads_empty);
        RecyclerView rv = view.findViewById(R.id.rv_downloads);

        btnClose.setOnClickListener(v -> {
            HapticHelper.performClick(v);
            dialog.dismiss();
        });
        if (PlayerKeys.isTv()) {
            TvFocusHelper.attachFocusScale(btnClose, 1.1f);
        }

        DownloadAdapter adapter = new DownloadAdapter(activity, dialog);
        rv.setLayoutManager(new LinearLayoutManager(activity));
        rv.setAdapter(adapter);

        tvStorageInfo.setText(SettingsDialog.formatActiveStorageSummaryQuick(activity));

        final int[] listSeq = {0};
        final long[] lastStorageSig = {Long.MIN_VALUE};
        final AtomicBoolean storageInFlight = new AtomicBoolean(false);
        final AtomicBoolean storagePending = new AtomicBoolean(false);
        final Handler uiHandler = new Handler(Looper.getMainLooper());

        final Runnable[] refreshStorageRef = new Runnable[1];
        refreshStorageRef[0] = () -> {
            if (!storageInFlight.compareAndSet(false, true)) {
                storagePending.set(true);
                return;
            }
            storagePending.set(false);
            DownloadStorageHelper.loadStorageStatsAsync(activity, (storageType, freeBytes, usedBytes) -> {
                storageInFlight.set(false);
                if (!activity.isFinishing() && !activity.isDestroyed() && dialog.isShowing()) {
                    tvStorageInfo.setText(SettingsDialog.formatStorageSummary(activity, storageType, freeBytes, usedBytes));
                    if (storagePending.getAndSet(false)) {
                        refreshStorageRef[0].run();
                    }
                }
            });
        };

        Runnable refreshList = () -> {
            final int seq = ++listSeq[0];
            LIST_IO.execute(() -> {
                List<DownloadRecord> items = MenatapDatabase.getInstance(activity).getAllDownloads();
                long sig = computeStorageSignature(items);
                uiHandler.post(() -> {
                    if (seq != listSeq[0] || activity.isFinishing() || activity.isDestroyed() || !dialog.isShowing()) {
                        return;
                    }
                    adapter.setData(items);
                    boolean empty = items.isEmpty();
                    tvEmpty.setVisibility(empty ? View.VISIBLE : View.GONE);
                    rv.setVisibility(empty ? View.GONE : View.VISIBLE);
                    if (sig != lastStorageSig[0]) {
                        lastStorageSig[0] = sig;
                        refreshStorageRef[0].run();
                    }
                });
            });
        };

        EpisodeDownloadManager.DownloadListener listener = () -> {
            if (!activity.isFinishing() && !activity.isDestroyed() && dialog.isShowing()) {
                refreshList.run();
            }
        };

        EpisodeDownloadManager.getInstance(activity).addListener(listener);
        dialog.setOnDismissListener(d -> EpisodeDownloadManager.getInstance(activity).removeListener(listener));

        dialog.show();
        refreshList.run();
    }

    private static class DownloadAdapter extends RecyclerView.Adapter<DownloadAdapter.VH> {
        private final Activity activity;
        private final AlertDialog parentDialog;
        private final List<DownloadRecord> items = new ArrayList<>();
        private final int accent;
        private final ColorStateList progressTint;
        private final String layoutMode;
        private final float cornerRadiusDp;

        DownloadAdapter(Activity activity, AlertDialog parentDialog) {
            this.activity = activity;
            this.parentDialog = parentDialog;
            this.accent = id.shisen.app.util.AnimeThemeManager.getPrimaryAccentColor(activity);
            this.progressTint = ColorStateList.valueOf(this.accent);
            this.layoutMode = AppSettings.getUiLayoutMode(activity);
            this.cornerRadiusDp = id.shisen.app.util.AnimeThemeManager.getThemeCornerRadiusDp(activity, 10f);
        }

        void setData(List<DownloadRecord> newItems) {
            List<DownloadRecord> next = newItems != null ? new ArrayList<>(newItems) : new ArrayList<>();
            if (isSameSnapshot(items, next)) {
                return;
            }
            List<DownloadRecord> old = new ArrayList<>(items);
            DiffUtil.DiffResult diff = DiffUtil.calculateDiff(new DiffUtil.Callback() {
                @Override
                public int getOldListSize() {
                    return old.size();
                }

                @Override
                public int getNewListSize() {
                    return next.size();
                }

                @Override
                public boolean areItemsTheSame(int oldPos, int newPos) {
                    return Objects.equals(old.get(oldPos).id, next.get(newPos).id);
                }

                @Override
                public boolean areContentsTheSame(int oldPos, int newPos) {
                    return areRecordContentsEqual(old.get(oldPos), next.get(newPos));
                }
            }, false);
            items.clear();
            items.addAll(next);
            diff.dispatchUpdatesTo(this);
        }

        private static boolean isSameSnapshot(List<DownloadRecord> a, List<DownloadRecord> b) {
            if (a.size() != b.size()) return false;
            for (int i = 0; i < a.size(); i++) {
                if (!areRecordContentsEqual(a.get(i), b.get(i))) {
                    return false;
                }
            }
            return true;
        }

        @NonNull
        @Override
        public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View v = LayoutInflater.from(activity).inflate(R.layout.item_download_row, parent, false);
            VH h = new VH(v);
            if (h.pb != null) {
                h.pb.setProgressTintList(progressTint);
            }
            if (h.btnAction != null) {
                h.btnAction.setTextColor(accent);
                id.shisen.app.util.AnimeThemeManager.applyBackgroundPreservingPadding(
                        h.btnAction,
                        id.shisen.app.util.AnimeThemeManager.createFrostedGlassButtonDrawable(activity, false, false));
            }
            if (h.btnDelete != null) {
                id.shisen.app.util.AnimeThemeManager.applyBackgroundPreservingPadding(
                        h.btnDelete,
                        id.shisen.app.util.AnimeThemeManager.createPillDrawable(activity, 0x33EF4444, 0x80EF4444, 1f, cornerRadiusDp));
            }
            return h;
        }

        @Override
        public void onBindViewHolder(@NonNull VH h, int position) {
            DownloadRecord rec = items.get(position);
            boolean isDownloading = rec.status == DownloadRecord.STATUS_DOWNLOADING;
            if (h.boundDownloading == null || h.boundDownloading != isDownloading) {
                h.boundDownloading = isDownloading;
                id.shisen.app.util.AnimeThemeManager.applyBackgroundPreservingPadding(
                        h.itemView,
                        id.shisen.app.util.AnimeThemeManager.createModalItemSurfaceDrawable(
                                activity, isDownloading, layoutMode));
            }
            h.tvTitle.setText(rec.animeTitle != null && !rec.animeTitle.isEmpty() ? rec.animeTitle : rec.slug);

            String statusText;
            switch (rec.status) {
                case DownloadRecord.STATUS_COMPLETED:
                    statusText = activity.getString(R.string.download_status_completed);
                    h.pb.setVisibility(View.GONE);
                    h.btnAction.setText("▶");
                    break;
                case DownloadRecord.STATUS_DOWNLOADING:
                    statusText = activity.getString(R.string.download_status_downloading, rec.progress);
                    h.pb.setVisibility(View.VISIBLE);
                    h.pb.setProgress(rec.progress);
                    h.btnAction.setText("❚❚");
                    break;
                case DownloadRecord.STATUS_PAUSED:
                    statusText = activity.getString(R.string.download_status_paused, rec.progress);
                    h.pb.setVisibility(View.VISIBLE);
                    h.pb.setProgress(rec.progress);
                    h.btnAction.setText("▶");
                    break;
                case DownloadRecord.STATUS_FAILED:
                    statusText = activity.getString(R.string.download_status_failed);
                    h.pb.setVisibility(View.GONE);
                    h.btnAction.setText("↻");
                    break;
                default:
                    statusText = activity.getString(R.string.download_status_queued);
                    h.pb.setVisibility(View.VISIBLE);
                    h.pb.setProgress(0);
                    h.btnAction.setText("❚❚");
                    break;
            }
            String sizeStr = rec.bytesDownloaded > 0 ? " · " + DownloadStorageHelper.formatBytes(rec.bytesDownloaded) : "";
            h.tvEpInfo.setText("Ep " + rec.epNumber + " · " + statusText + sizeStr);

            View.OnClickListener playOrToggle = v -> {
                HapticHelper.performClick(v);
                if (rec.status == DownloadRecord.STATUS_COMPLETED) {
                    launchOfflinePlayer(rec);
                } else if (rec.status == DownloadRecord.STATUS_DOWNLOADING || rec.status == DownloadRecord.STATUS_QUEUED) {
                    EpisodeDownloadManager.getInstance(activity).pauseDownload(rec.id);
                } else {
                    EpisodeDownloadManager.getInstance(activity).resumeDownload(rec.id);
                }
            };
            h.itemView.setOnClickListener(playOrToggle);
            h.btnAction.setOnClickListener(playOrToggle);

            h.btnDelete.setOnClickListener(v -> {
                HapticHelper.performClick(v);
                EpisodeDownloadManager.getInstance(activity).removeDownload(rec.id);
                Toast.makeText(activity, activity.getString(R.string.download_toast_deleted, rec.epNumber), Toast.LENGTH_SHORT).show();
            });
        }

        private void launchOfflinePlayer(DownloadRecord rec) {
            Anime anime = new Anime();
            anime.slug = rec.slug;
            anime.title = rec.animeTitle;
            anime.poster = rec.poster;

            List<DownloadRecord> allAnimeDownloads = DownloadsDialog.filterRecordsBySlug(items, rec.slug);
            List<Episode> offlineEpisodes = DownloadsDialog.buildSortedOfflineEpisodes(rec, allAnimeDownloads);
            int targetIdx = 0;
            for (int i = 0; i < offlineEpisodes.size(); i++) {
                if (offlineEpisodes.get(i).number == rec.epNumber) {
                    targetIdx = i;
                    break;
                }
            }

            PlaybackDataHolder.set(anime, offlineEpisodes, targetIdx);
            Intent intent = new Intent(activity, PlayerActivity.class);
            intent.putExtra("slug", rec.slug);
            intent.putExtra("selectedIndex", targetIdx);
            activity.startActivity(intent);
            MotionHelper.applyPlayerEnter(activity);
            parentDialog.dismiss();
        }

        @Override
        public int getItemCount() {
            return items.size();
        }

        static class VH extends RecyclerView.ViewHolder {
            final TextView tvTitle, tvEpInfo, btnAction, btnDelete;
            final ProgressBar pb;
            Boolean boundDownloading;

            VH(@NonNull View itemView) {
                super(itemView);
                tvTitle = itemView.findViewById(R.id.tv_dl_anime_title);
                tvEpInfo = itemView.findViewById(R.id.tv_dl_ep_info);
                pb = itemView.findViewById(R.id.pb_dl_progress);
                btnAction = itemView.findViewById(R.id.btn_dl_action);
                btnDelete = itemView.findViewById(R.id.btn_dl_delete);
            }
        }
    }
}
