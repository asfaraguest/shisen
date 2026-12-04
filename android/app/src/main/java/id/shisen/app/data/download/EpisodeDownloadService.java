package id.shisen.app.data.download;

import android.app.Notification;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.media3.common.util.NotificationUtil;
import androidx.media3.common.util.Util;
import androidx.media3.exoplayer.offline.Download;
import androidx.media3.exoplayer.offline.DownloadManager;
import androidx.media3.exoplayer.offline.DownloadNotificationHelper;
import androidx.media3.exoplayer.offline.DownloadService;
import androidx.media3.exoplayer.scheduler.Scheduler;

import java.util.List;

import id.shisen.app.R;

/**
 * Foreground service Media3 untuk menjalankan antrean unduhan episode secara stabil di background.
 */
public class EpisodeDownloadService extends DownloadService {

    public static final String CHANNEL_ID = "shisen_episode_downloads";
    private static final int FOREGROUND_NOTIFICATION_ID = 4102;

    public EpisodeDownloadService() {
        super(
                FOREGROUND_NOTIFICATION_ID,
                DEFAULT_FOREGROUND_NOTIFICATION_UPDATE_INTERVAL,
                CHANNEL_ID,
                R.string.download_channel_name,
                R.string.download_channel_desc
        );
    }

    @NonNull
    @Override
    protected DownloadManager getDownloadManager() {
        return EpisodeDownloadManager.getInstance(this).getMedia3DownloadManager();
    }

    @Nullable
    @Override
    protected Scheduler getScheduler() {
        return null;
    }

    @NonNull
    @Override
    protected Notification getForegroundNotification(
            @NonNull List<Download> downloads,
            int notMetRequirements) {
        DownloadNotificationHelper helper = new DownloadNotificationHelper(this, CHANNEL_ID);
        return helper.buildProgressNotification(
                this,
                android.R.drawable.stat_sys_download,
                null,
                null,
                downloads,
                notMetRequirements
        );
    }

    @Override
    public void onCreate() {
        super.onCreate();
        if (Util.SDK_INT >= 26) {
            NotificationUtil.createNotificationChannel(
                    this,
                    CHANNEL_ID,
                    R.string.download_channel_name,
                    R.string.download_channel_desc,
                    NotificationUtil.IMPORTANCE_LOW
            );
        }
    }
}
