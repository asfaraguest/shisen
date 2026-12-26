package id.shisen.app.util;

import android.content.ComponentCallbacks2;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.os.Handler;
import android.os.Looper;
import android.util.LruCache;
import android.widget.ImageView;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.security.MessageDigest;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import id.shisen.app.data.service.HttpClientProvider;
import okhttp3.Request;
import okhttp3.Response;

public class ImageLoader {
    private static LruCache<String, Bitmap> memoryCache;
    private static File diskCacheDir;
    private static final ExecutorService executor = Executors.newFixedThreadPool(4);
    private static final Handler mainHandler = new Handler(Looper.getMainLooper());

    public static void init(Context context) {
        if (memoryCache == null && context != null) {
            // 1/8 dari memoryClass (heap aplikasi, bukan heap perluasan largeHeap) agar
            // kebijakan memori ikut技术应用 nyata perangkat
            android.app.ActivityManager am = (android.app.ActivityManager)
                    context.getSystemService(Context.ACTIVITY_SERVICE);
            int memoryClassKb = am != null ? am.getMemoryClass() * 1024 : 65536;
            int cacheSize = Math.max(4096, memoryClassKb / 8); // minimum 4 MB
            memoryCache = new LruCache<String, Bitmap>(cacheSize) {
                @Override
                protected int sizeOf(String key, Bitmap bitmap) {
                    return bitmap.getByteCount() / 1024;
                }
            };
        }
        if (diskCacheDir == null && context != null) {
            diskCacheDir = new File(context.getCacheDir(), "menatap_img_cache");
            if (!diskCacheDir.exists()) diskCacheDir.mkdirs();
        }
    }

    public static void clearMemoryCache() {
        if (memoryCache != null) {
            memoryCache.evictAll();
        }
    }

    public static void trimMemory(int level) {
        if (memoryCache == null) return;
        try {
            if (level >= ComponentCallbacks2.TRIM_MEMORY_MODERATE) {
                memoryCache.evictAll();
            } else if (level >= ComponentCallbacks2.TRIM_MEMORY_BACKGROUND) {
                memoryCache.trimToSize(memoryCache.size() / 2);
            }
        } catch (Throwable ignored) {}
    }

    public static void load(String url, ImageView imageView) {
        load(url, imageView, 600, 900);
    }

    /** Memuat thumbnail kartu grid/horizontal berukuran ringan (320x480) agar memori & tekstur scroll jauh lebih hemat. */
    public static void loadThumb(String url, ImageView imageView) {
        load(url, imageView, 320, 480);
    }

    private static String normalizeHttpUrl(String url) {
        if (url == null) return null;
        String clean = url.trim();
        if (clean.startsWith("//")) {
            clean = "https:" + clean;
        }
        if (clean.startsWith("http://") || clean.startsWith("https://")) {
            return clean;
        }
        return null;
    }

    public static void load(String url, ImageView imageView, int reqWidth, int reqHeight) {
        if (imageView == null) return;
        final String cleanUrl = normalizeHttpUrl(url);
        if (cleanUrl == null) {
            imageView.setTag(null);
            imageView.setImageDrawable(null);
            return;
        }

        imageView.setTag(cleanUrl);

        // 1. Check memory cache
        if (memoryCache != null) {
            Bitmap memBmp = memoryCache.get(cleanUrl);
            if (memBmp != null && !memBmp.isRecycled()) {
                imageView.setImageBitmap(memBmp);
                return;
            }
        }

        // Bersihkan drawable lama saat async load baru agar ViewHolder recycle tidak menampilkan gambar usang
        imageView.setImageDrawable(null);

        final int targetW = reqWidth > 0 ? reqWidth : 600;
        final int targetH = reqHeight > 0 ? reqHeight : 900;

        // 2. Load from disk or network asynchronously
        executor.execute(() -> {
            Bitmap bmp = loadFromDisk(cleanUrl, targetW, targetH);
            if (bmp == null) {
                boolean downloaded = downloadToDisk(cleanUrl);
                if (downloaded) {
                    bmp = loadFromDisk(cleanUrl, targetW, targetH);
                }
            }

            if (bmp != null) {
                if (memoryCache != null) {
                    memoryCache.put(cleanUrl, bmp);
                }
                final Bitmap finalBmp = bmp;
                mainHandler.post(() -> {
                    if (cleanUrl.equals(imageView.getTag())) {
                        imageView.setImageBitmap(finalBmp);
                    }
                });
            }
        });
    }

    private static Bitmap loadFromDisk(String url, int reqWidth, int reqHeight) {
        if (diskCacheDir == null) return null;
        try {
            File f = new File(diskCacheDir, md5(url));
            if (f.exists() && f.length() > 0) {
                BitmapFactory.Options opts = new BitmapFactory.Options();
                opts.inJustDecodeBounds = true;
                BitmapFactory.decodeFile(f.getAbsolutePath(), opts);

                if (opts.outWidth <= 0 || opts.outHeight <= 0) {
                    // File korup atau truncated, hapus agar bisa didownload ulang
                    f.delete();
                    return null;
                }

                opts.inSampleSize = calculateInSampleSize(opts, reqWidth, reqHeight);
                opts.inJustDecodeBounds = false;
                opts.inPreferredConfig = Bitmap.Config.RGB_565; // High performance, 50% RAM savings
                Bitmap bmp = BitmapFactory.decodeFile(f.getAbsolutePath(), opts);
                if (bmp == null) {
                    f.delete();
                }
                return bmp;
            }
        } catch (Throwable ignored) {}
        return null;
    }

    private static boolean downloadToDisk(String urlStr) {
        if (diskCacheDir == null) return false;
        String cleanUrl = normalizeHttpUrl(urlStr);
        if (cleanUrl == null) return false;
        File tmp = null;
        try {
            Request req = new Request.Builder()
                    .url(cleanUrl)
                    .header("User-Agent", HttpClientProvider.USER_AGENT)
                    .build();
            try (Response resp = HttpClientProvider.getClient().newCall(req).execute()) {
                if (resp.isSuccessful() && resp.body() != null) {
                    String hash = md5(cleanUrl);
                    File target = new File(diskCacheDir, hash);
                    tmp = new File(diskCacheDir, hash + "_" + System.currentTimeMillis() + ".tmp");

                    try (InputStream is = resp.body().byteStream();
                         FileOutputStream fos = new FileOutputStream(tmp)) {
                        byte[] buffer = new byte[8192];
                        int len;
                        while ((len = is.read(buffer)) != -1) {
                            fos.write(buffer, 0, len);
                        }
                        fos.flush();
                    }

                    if (tmp.exists() && tmp.length() > 0) {
                        if (target.exists()) {
                            target.delete();
                        }
                        return tmp.renameTo(target);
                    }
                }
            }
        } catch (Throwable ignored) {
        } finally {
            if (tmp != null && tmp.exists()) {
                tmp.delete();
            }
        }
        return false;
    }

    private static int calculateInSampleSize(BitmapFactory.Options options, int reqWidth, int reqHeight) {
        final int height = options.outHeight;
        final int width = options.outWidth;
        int inSampleSize = 1;

        if (height > reqHeight || width > reqWidth) {
            final int halfHeight = height / 2;
            final int halfWidth = width / 2;

            while ((halfHeight / inSampleSize) >= reqHeight && (halfWidth / inSampleSize) >= reqWidth) {
                inSampleSize *= 2;
            }
        }
        return Math.max(1, inSampleSize);
    }

    private static String md5(String s) {
        try {
            MessageDigest digest = MessageDigest.getInstance("MD5");
            byte[] bytes = digest.digest(s.getBytes());
            StringBuilder sb = new StringBuilder();
            for (byte b : bytes) {
                sb.append(String.format("%02x", b));
            }
            return sb.toString();
        } catch (Exception e) {
            return String.valueOf(s.hashCode());
        }
    }
}
