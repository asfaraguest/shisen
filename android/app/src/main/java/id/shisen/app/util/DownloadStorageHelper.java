package id.shisen.app.util;

import android.content.Context;
import android.os.Environment;
import android.os.StatFs;
import android.util.Log;

import androidx.core.content.ContextCompat;
import androidx.core.os.EnvironmentCompat;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Mengelola lokasi penyimpanan unduhan (Internal App Storage <-> SD Card Eksternal)
 * beserta kalkulasi kapasitas dan migrasi data antar volume.
 */
public final class DownloadStorageHelper {

    private static final String TAG = "DownloadStorageHelper";
    private static final String ROOT_FOLDER_NAME = "shisen_downloads";
    private static final String MEDIA_CACHE_DIR = "media_cache";
    private static final String SUBS_DIR = "subs";

    private DownloadStorageHelper() {}

    public static class StorageOption {
        public final String type;
        public final File baseDir;
        public final long availableBytes;
        public final long totalBytes;
        public final boolean available;

        public StorageOption(String type, File baseDir, long availableBytes, long totalBytes, boolean available) {
            this.type = type;
            this.baseDir = baseDir;
            this.availableBytes = availableBytes;
            this.totalBytes = totalBytes;
            this.available = available;
        }
    }

    public interface MigrationCallback {
        void onProgress(int percent, String currentItem);
        void onComplete(boolean success, String errorMessage);
    }

    /** Mengembalikan daftar opsi storage (Internal dan SD Card jika terpasang). */
    public static List<StorageOption> getAvailableStorages(Context context) {
        List<StorageOption> options = new ArrayList<>();
        if (context == null) return options;

        File[] dirs = ContextCompat.getExternalFilesDirs(context, null);
        File internalDir = (dirs != null && dirs.length > 0 && dirs[0] != null)
                ? dirs[0] : context.getFilesDir();

        long[] intSpace = querySpace(internalDir);
        options.add(new StorageOption(AppSettings.STORAGE_INTERNAL, internalDir, intSpace[0], intSpace[1], true));

        File sdDir = findWritableSdCardDir(dirs);
        if (sdDir != null) {
            long[] sdSpace = querySpace(sdDir);
            options.add(new StorageOption(AppSettings.STORAGE_SDCARD, sdDir, sdSpace[0], sdSpace[1], true));
        } else {
            options.add(new StorageOption(AppSettings.STORAGE_SDCARD, null, 0L, 0L, false));
        }
        return options;
    }

    public static boolean isSdCardAvailable(Context context) {
        if (context == null) return false;
        File[] dirs = ContextCompat.getExternalFilesDirs(context, null);
        return findWritableSdCardDir(dirs) != null;
    }

    private static File findWritableSdCardDir(File[] dirs) {
        if (dirs == null || dirs.length < 2) return null;
        for (int i = 1; i < dirs.length; i++) {
            File candidate = dirs[i];
            if (candidate == null) continue;
            try {
                String state = EnvironmentCompat.getStorageState(candidate);
                if (Environment.MEDIA_MOUNTED.equals(state)) {
                    if (!candidate.exists()) {
                        //noinspection ResultOfMethodCallIgnored
                        candidate.mkdirs();
                    }
                    if (candidate.canWrite()) {
                        return candidate;
                    }
                }
            } catch (Throwable ignored) {}
        }
        return null;
    }

    public static File getBaseDirForType(Context context, String storageType) {
        File[] dirs = ContextCompat.getExternalFilesDirs(context, null);
        if (AppSettings.STORAGE_SDCARD.equals(storageType)) {
            File sdDir = findWritableSdCardDir(dirs);
            if (sdDir != null) return sdDir;
        }
        if (dirs != null && dirs.length > 0 && dirs[0] != null) {
            return dirs[0];
        }
        return context.getFilesDir();
    }

    public static String getEffectiveStorageType(Context context) {
        String pref = AppSettings.getDownloadStorageType(context);
        if (AppSettings.STORAGE_SDCARD.equals(pref) && !isSdCardAvailable(context)) {
            return AppSettings.STORAGE_INTERNAL;
        }
        return pref;
    }

    public static File getActiveRootDir(Context context) {
        File base = getBaseDirForType(context, getEffectiveStorageType(context));
        File root = new File(base, ROOT_FOLDER_NAME);
        if (!root.exists()) {
            //noinspection ResultOfMethodCallIgnored
            root.mkdirs();
        }
        return root;
    }

    public static File getRootDirForType(Context context, String storageType) {
        File base = getBaseDirForType(context, storageType);
        File root = new File(base, ROOT_FOLDER_NAME);
        if (!root.exists()) {
            //noinspection ResultOfMethodCallIgnored
            root.mkdirs();
        }
        return root;
    }

    public static File getMediaCacheDir(Context context) {
        File dir = new File(getActiveRootDir(context), MEDIA_CACHE_DIR);
        if (!dir.exists()) {
            //noinspection ResultOfMethodCallIgnored
            dir.mkdirs();
        }
        return dir;
    }

    public static File getSubtitlesDir(Context context) {
        File dir = new File(getActiveRootDir(context), SUBS_DIR);
        if (!dir.exists()) {
            //noinspection ResultOfMethodCallIgnored
            dir.mkdirs();
        }
        return dir;
    }

    public static long getUsedDownloadBytes(Context context) {
        return computeDirSize(getActiveRootDir(context));
    }

    public static long getAvailableFreeBytes(Context context) {
        return querySpace(getActiveRootDir(context))[0];
    }

    private static long[] querySpace(File dir) {
        if (dir == null) return new long[]{0L, 0L};
        try {
            if (!dir.exists()) {
                //noinspection ResultOfMethodCallIgnored
                dir.mkdirs();
            }
            StatFs stat = new StatFs(dir.getAbsolutePath());
            return new long[]{stat.getAvailableBytes(), stat.getTotalBytes()};
        } catch (Throwable e) {
            return new long[]{0L, 0L};
        }
    }

    public static long computeDirSize(File dir) {
        if (dir == null || !dir.exists()) return 0L;
        if (dir.isFile()) return dir.length();
        long sum = 0L;
        File[] children = dir.listFiles();
        if (children != null) {
            for (File c : children) {
                sum += computeDirSize(c);
            }
        }
        return sum;
    }

    /**
     * Memindahkan seluruh folder unduhan (media_cache + subs) dari storage lama ke target baru.
     * Pemanggil wajib memastikan DownloadManager & SimpleCache sudah di-release sebelum memanggil ini.
     */
    public static boolean migrateDownloads(Context context, String fromType, String toType, MigrationCallback cb) {
        if (context == null || fromType == null || toType == null || fromType.equals(toType)) {
            if (cb != null) cb.onComplete(true, null);
            return true;
        }
        File srcRoot = new File(getBaseDirForType(context, fromType), ROOT_FOLDER_NAME);
        File dstRoot = new File(getBaseDirForType(context, toType), ROOT_FOLDER_NAME);

        if (!srcRoot.exists() || srcRoot.getAbsolutePath().equals(dstRoot.getAbsolutePath())) {
            AppSettings.setDownloadStorageType(context, toType);
            if (cb != null) cb.onComplete(true, null);
            return true;
        }

        long needed = computeDirSize(srcRoot);
        long free = querySpace(dstRoot)[0];
        if (needed > 0 && free < needed + (32L * 1024 * 1024)) {
            if (cb != null) cb.onComplete(false, "Ruang penyimpanan tujuan tidak mencukupi.");
            return false;
        }

        List<File> files = new ArrayList<>();
        collectFiles(srcRoot, files);
        int total = Math.max(1, files.size());

        try {
            String srcBasePath = srcRoot.getAbsolutePath();
            for (int i = 0; i < files.size(); i++) {
                File srcFile = files.get(i);
                String rel = srcFile.getAbsolutePath().substring(srcBasePath.length());
                File dstFile = new File(dstRoot, rel);
                File parent = dstFile.getParentFile();
                if (parent != null && !parent.exists()) {
                    //noinspection ResultOfMethodCallIgnored
                    parent.mkdirs();
                }
                copyFile(srcFile, dstFile);
                if (cb != null) {
                    int pct = (int) (((i + 1) * 100L) / total);
                    cb.onProgress(pct, srcFile.getName());
                }
            }
            deleteRecursive(srcRoot);
            AppSettings.setDownloadStorageType(context, toType);
            if (cb != null) cb.onComplete(true, null);
            return true;
        } catch (Throwable e) {
            Log.e(TAG, "Migrasi storage gagal: " + e.getMessage(), e);
            if (cb != null) cb.onComplete(false, e.getMessage());
            return false;
        }
    }

    private static void collectFiles(File dir, List<File> out) {
        File[] list = dir.listFiles();
        if (list == null) return;
        for (File f : list) {
            if (f.isDirectory()) {
                collectFiles(f, out);
            } else {
                out.add(f);
            }
        }
    }

    private static void copyFile(File src, File dst) throws IOException {
        try (InputStream in = new FileInputStream(src);
             OutputStream out = new FileOutputStream(dst)) {
            byte[] buf = new byte[64 * 1024];
            int len;
            while ((len = in.read(buf)) > 0) {
                out.write(buf, 0, len);
            }
        }
    }

    public static void deleteRecursive(File target) {
        if (target == null || !target.exists()) return;
        if (target.isDirectory()) {
            File[] children = target.listFiles();
            if (children != null) {
                for (File c : children) {
                    deleteRecursive(c);
                }
            }
        }
        //noinspection ResultOfMethodCallIgnored
        target.delete();
    }

    public static String formatBytes(long bytes) {
        if (bytes < 1024) return bytes + " B";
        double kb = bytes / 1024.0;
        if (kb < 1024) return String.format(Locale.US, "%.1f KB", kb);
        double mb = kb / 1024.0;
        if (mb < 1024) return String.format(Locale.US, "%.1f MB", mb);
        double gb = mb / 1024.0;
        return String.format(Locale.US, "%.2f GB", gb);
    }
}
