package id.shisen.app.data.db;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

import id.shisen.app.data.model.Anime;

/** Database SQLite untuk Menatap (100% Pure Native Java). */
public class MenatapDatabase extends SQLiteOpenHelper {
    private static final String TAG = "ShisenDatabase";
    private static final String DATABASE_NAME = "menatap.db";
    private static final int DATABASE_VERSION = 4; // Dinaikkan untuk tabel downloads

    private static volatile MenatapDatabase instance;

    public static MenatapDatabase getInstance(Context context) {
        if (instance == null) {
            synchronized (MenatapDatabase.class) {
                if (instance == null) {
                    instance = new MenatapDatabase(context.getApplicationContext());
                }
            }
        }
        return instance;
    }

    private MenatapDatabase(Context context) {
        super(context, DATABASE_NAME, null, DATABASE_VERSION);
    }

    @Override
    public void onCreate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE IF NOT EXISTS history (" +
                "slug TEXT PRIMARY KEY, " +
                "title TEXT, " +
                "poster TEXT, " +
                "last_ep INTEGER, " +
                "progress_ms INTEGER, " +
                "duration_ms INTEGER, " +
                "updated_at INTEGER)");

        db.execSQL("CREATE TABLE IF NOT EXISTS bookmarks (" +
                "slug TEXT PRIMARY KEY, " +
                "title TEXT, " +
                "poster TEXT, " +
                "score REAL, " +
                "format TEXT, " +
                "eps_counter TEXT, " +
                "created_at INTEGER, " +
                "anilist_id INTEGER DEFAULT 0, " +   // BARU: ID AniList
                "mal_id INTEGER DEFAULT 0)");        // BARU: MAL ID

        db.execSQL("CREATE TABLE IF NOT EXISTS cache_kv (" +
                "key TEXT PRIMARY KEY, " +
                "value TEXT, " +
                "expires_at INTEGER)");

        db.execSQL("CREATE TABLE IF NOT EXISTS watched_eps (" +
                "slug TEXT, " +
                "ep INTEGER, " +
                "PRIMARY KEY(slug, ep))");

        // Tabel watch_progress: simpan progres tontonan per episode (paritas backend Tatap)
        db.execSQL("CREATE TABLE IF NOT EXISTS watch_progress (" +
                "slug TEXT, " +
                "ep INTEGER, " +
                "progress_ms INTEGER, " +
                "duration_ms INTEGER, " +
                "updated_at INTEGER, " +
                "PRIMARY KEY(slug, ep))");

        // Tabel downloads: daftar unduhan episode offline
        db.execSQL("CREATE TABLE IF NOT EXISTS downloads (" +
                "id TEXT PRIMARY KEY, " +
                "slug TEXT, " +
                "anime_title TEXT, " +
                "poster TEXT, " +
                "ep_number INTEGER, " +
                "ep_title TEXT, " +
                "stream_url TEXT, " +
                "headers_json TEXT, " +
                "is_hls INTEGER DEFAULT 1, " +
                "subtitle_path TEXT, " +
                "status INTEGER DEFAULT 0, " +
                "progress INTEGER DEFAULT 0, " +
                "bytes_downloaded INTEGER DEFAULT 0, " +
                "total_bytes INTEGER DEFAULT 0, " +
                "storage_type TEXT, " +
                "created_at INTEGER, " +
                "updated_at INTEGER)");

        // Optimal Indexes untuk lookup cepat
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_history_slug ON history (slug)");
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_bookmarks_slug ON bookmarks (slug)");
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_bookmarks_anilist_id ON bookmarks (anilist_id)");
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_bookmarks_mal_id ON bookmarks (mal_id)");
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_watched_eps_slug ON watched_eps (slug)");
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_watch_progress_slug ON watch_progress (slug)");
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_downloads_slug ON downloads (slug)");
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        db.beginTransaction();
        try {
            if (oldVersion < 2) {
                try {
                    db.execSQL("ALTER TABLE bookmarks ADD COLUMN anilist_id INTEGER DEFAULT 0");
                } catch (Exception e) {
                    android.util.Log.w(TAG, "Gagal menambahkan kolom anilist_id: " + e.getMessage());
                }
                try {
                    db.execSQL("ALTER TABLE bookmarks ADD COLUMN mal_id INTEGER DEFAULT 0");
                } catch (Exception e) {
                    android.util.Log.w(TAG, "Gagal menambahkan kolom mal_id: " + e.getMessage());
                }
                try {
                    db.execSQL("CREATE INDEX IF NOT EXISTS idx_bookmarks_anilist_id ON bookmarks (anilist_id)");
                    db.execSQL("CREATE INDEX IF NOT EXISTS idx_bookmarks_mal_id ON bookmarks (mal_id)");
                } catch (Exception ignored) {}
            }
            if (oldVersion < 3) {
                try {
                    db.execSQL("CREATE TABLE IF NOT EXISTS watch_progress (" +
                            "slug TEXT, " +
                            "ep INTEGER, " +
                            "progress_ms INTEGER, " +
                            "duration_ms INTEGER, " +
                            "updated_at INTEGER, " +
                            "PRIMARY KEY(slug, ep))");
                } catch (Exception e) {
                    android.util.Log.w(TAG, "Gagal membuat tabel watch_progress: " + e.getMessage());
                }
                try {
                    db.execSQL("CREATE INDEX IF NOT EXISTS idx_watch_progress_slug ON watch_progress (slug)");
                } catch (Exception e) {
                    android.util.Log.w(TAG, "Gagal membuat index idx_watch_progress_slug: " + e.getMessage());
                }
            }
            if (oldVersion < 4) {
                try {
                    db.execSQL("CREATE TABLE IF NOT EXISTS downloads (" +
                            "id TEXT PRIMARY KEY, " +
                            "slug TEXT, " +
                            "anime_title TEXT, " +
                            "poster TEXT, " +
                            "ep_number INTEGER, " +
                            "ep_title TEXT, " +
                            "stream_url TEXT, " +
                            "headers_json TEXT, " +
                            "is_hls INTEGER DEFAULT 1, " +
                            "subtitle_path TEXT, " +
                            "status INTEGER DEFAULT 0, " +
                            "progress INTEGER DEFAULT 0, " +
                            "bytes_downloaded INTEGER DEFAULT 0, " +
                            "total_bytes INTEGER DEFAULT 0, " +
                            "storage_type TEXT, " +
                            "created_at INTEGER, " +
                            "updated_at INTEGER)");
                    db.execSQL("CREATE INDEX IF NOT EXISTS idx_downloads_slug ON downloads (slug)");
                } catch (Exception e) {
                    android.util.Log.w(TAG, "Gagal membuat tabel downloads: " + e.getMessage());
                }
            }
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
    }

    @Override
    public void onDowngrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        // Safe downgrade: Pertahankan data pengguna (bookmarks/history/watch_progress)
        android.util.Log.w(TAG, "Permintaan downgrade database dari v" + oldVersion + " ke v" + newVersion + ". Mempertahankan tabel data pengguna.");
        try {
            onCreate(db);
        } catch (Exception e) {
            android.util.Log.e(TAG, "Error pada onDowngrade aman: " + e.getMessage());
        }
    }

    // --- History & Watch Progress Methods ---

    public static class PlaybackProgress {
        public final long progressMs;
        public final long durationMs;

        public PlaybackProgress(long progressMs, long durationMs) {
            this.progressMs = progressMs;
            this.durationMs = durationMs;
        }

        public boolean shouldResume() {
            // Paritas Tatap: minimal 15 detik, dan belum mendekati 30 detik sebelum video selesai
            boolean minThreshold = progressMs >= 15_000;
            boolean notNearEnd = durationMs <= 30_000 || progressMs < (durationMs - 30_000);
            return minThreshold && notNearEnd;
        }

        public String getFormattedTime() {
            long totalSec = Math.max(0, progressMs / 1000);
            long m = totalSec / 60;
            long s = totalSec % 60;
            return String.format(java.util.Locale.US, "%02d:%02d", m, s);
        }
    }

    public void saveHistory(String slug, String title, String poster, int ep, long progressMs, long durationMs) {
        SQLiteDatabase db = getWritableDatabase();
        ContentValues cv = new ContentValues();
        cv.put("slug", slug);
        cv.put("title", title);
        cv.put("poster", poster);
        cv.put("last_ep", ep);
        cv.put("progress_ms", progressMs);
        cv.put("duration_ms", durationMs);
        cv.put("updated_at", System.currentTimeMillis());
        db.insertWithOnConflict("history", null, cv, SQLiteDatabase.CONFLICT_REPLACE);

        saveWatchProgress(slug, ep, progressMs, durationMs);
        markEpisodeWatched(slug, ep);
    }

    public void saveWatchProgress(String slug, int ep, long progressMs, long durationMs) {
        if (slug == null || slug.isEmpty()) return;
        SQLiteDatabase db = getWritableDatabase();
        ContentValues cv = new ContentValues();
        cv.put("slug", slug);
        cv.put("ep", ep);
        cv.put("progress_ms", progressMs);
        cv.put("duration_ms", durationMs);
        cv.put("updated_at", System.currentTimeMillis());
        db.insertWithOnConflict("watch_progress", null, cv, SQLiteDatabase.CONFLICT_REPLACE);
    }

    public PlaybackProgress getEpisodeProgress(String slug, int ep) {
        if (slug == null || slug.isEmpty()) return new PlaybackProgress(0, 0);
        SQLiteDatabase db = getReadableDatabase();
        Cursor c = db.rawQuery("SELECT progress_ms, duration_ms FROM watch_progress WHERE slug = ? AND ep = ?",
                new String[]{slug, String.valueOf(ep)});
        if (c != null) {
            if (c.moveToFirst()) {
                long prog = c.getLong(0);
                long dur = c.getLong(1);
                c.close();
                return new PlaybackProgress(prog, dur);
            }
            c.close();
        }

        // Fallback ke history jika slug dan last_ep cocok
        Cursor cHist = db.rawQuery("SELECT progress_ms, duration_ms FROM history WHERE slug = ? AND last_ep = ?",
                new String[]{slug, String.valueOf(ep)});
        if (cHist != null) {
            if (cHist.moveToFirst()) {
                long prog = cHist.getLong(0);
                long dur = cHist.getLong(1);
                cHist.close();
                return new PlaybackProgress(prog, dur);
            }
            cHist.close();
        }

        return new PlaybackProgress(0, 0);
    }

    public java.util.Map<Integer, PlaybackProgress> getEpisodeProgressMap(String slug) {
        java.util.Map<Integer, PlaybackProgress> map = new java.util.HashMap<>();
        if (slug == null || slug.isEmpty()) return map;
        Cursor c = getReadableDatabase().rawQuery(
                "SELECT ep, progress_ms, duration_ms FROM watch_progress WHERE slug = ?",
                new String[]{slug});
        if (c != null) {
            try {
                while (c.moveToNext()) {
                    map.put(c.getInt(0), new PlaybackProgress(c.getLong(1), c.getLong(2)));
                }
            } finally {
                c.close();
            }
        }
        return map;
    }

    public void clearEpisodeProgress(String slug, int ep) {
        if (slug == null || slug.isEmpty()) return;
        SQLiteDatabase db = getWritableDatabase();
        db.delete("watch_progress", "slug = ? AND ep = ?", new String[]{slug, String.valueOf(ep)});
        ContentValues cv = new ContentValues();
        cv.put("progress_ms", 0);
        db.update("history", cv, "slug = ? AND last_ep = ?", new String[]{slug, String.valueOf(ep)});
    }

    public void clearAllHistory() {
        SQLiteDatabase db = getWritableDatabase();
        db.delete("history", null, null);
        db.delete("watch_progress", null, null);
        db.delete("watched_eps", null, null);
    }

    public void markEpisodeWatched(String slug, int ep) {
        SQLiteDatabase db = getWritableDatabase();
        ContentValues cv = new ContentValues();
        cv.put("slug", slug);
        cv.put("ep", ep);
        db.insertWithOnConflict("watched_eps", null, cv, SQLiteDatabase.CONFLICT_IGNORE);
    }

    public List<Anime> getHistoryList() {
        List<Anime> list = new ArrayList<>();
        SQLiteDatabase db = getReadableDatabase();
        Cursor c = db.rawQuery("SELECT slug, title, poster, last_ep, progress_ms, duration_ms, updated_at FROM history ORDER BY updated_at DESC LIMIT 50", null);
        if (c != null) {
            while (c.moveToNext()) {
                Anime a = new Anime();
                a.slug = c.getString(0);
                a.title = c.getString(1);
                a.poster = c.getString(2);
                a.lastPlayedEp = c.getInt(3);
                a.lastPlayedProgressMs = c.getLong(4);
                a.epsCounter = "Ep " + c.getInt(3);
                list.add(a);
            }
            c.close();
        }
        return list;
    }

    // --- Watched Episode Methods ---

    public int getLastWatchedEpisode(String slug) {
        SQLiteDatabase db = getReadableDatabase();
        Cursor c = db.rawQuery("SELECT last_ep FROM history WHERE slug = ?", new String[]{slug});
        int ep = 0;
        if (c != null) {
            if (c.moveToFirst()) {
                ep = c.getInt(0);
            }
            c.close();
        }
        return ep;
    }

    public boolean isEpisodeWatched(String slug, int ep) {
        SQLiteDatabase db = getReadableDatabase();
        Cursor c = db.rawQuery("SELECT 1 FROM watched_eps WHERE slug = ? AND ep = ?", new String[]{slug, String.valueOf(ep)});
        boolean watched = (c != null && c.moveToFirst());
        if (c != null) c.close();
        return watched;
    }

    public java.util.Set<Integer> getWatchedEpisodeNumbers(String slug) {
        java.util.Set<Integer> watched = new java.util.HashSet<>();
        if (slug == null || slug.isEmpty()) return watched;
        SQLiteDatabase db = getReadableDatabase();
        try (Cursor c = db.rawQuery("SELECT ep FROM watched_eps WHERE slug = ?", new String[]{slug})) {
            while (c != null && c.moveToNext()) {
                watched.add(c.getInt(0));
            }
        } catch (Exception ignored) {}
        return watched;
    }

    // --- Bookmarks Methods ---

    public void toggleBookmark(Anime anime) {
        if (isBookmarked(anime.slug)) {
            removeBookmark(anime.slug);
        } else {
            addBookmark(anime);
        }
    }

    public void addBookmark(Anime anime) {
        if (anime == null || anime.slug == null) return;
        int existingAid = getAniListId(anime.slug);
        int existingMal = getMalId(anime.slug);
        SQLiteDatabase db = getWritableDatabase();
        ContentValues cv = new ContentValues();
        cv.put("slug", anime.slug);
        String safeTitle = anime.getDisplayTitle(anime.slug);
        cv.put("title", safeTitle);
        cv.put("poster", anime.poster != null ? anime.poster : "");
        cv.put("score", anime.score);
        cv.put("format", anime.format != null ? anime.format : "TV");
        cv.put("eps_counter", anime.epsCounter != null ? anime.epsCounter : "-");
        cv.put("created_at", System.currentTimeMillis());
        int aid = anime.anilistId > 0 ? anime.anilistId : (anime.id > 0 ? anime.id : existingAid);
        int mid = anime.idMal > 0 ? anime.idMal : existingMal;
        if (aid > 0) cv.put("anilist_id", aid);
        if (mid > 0) cv.put("mal_id", mid);
        db.insertWithOnConflict("bookmarks", null, cv, SQLiteDatabase.CONFLICT_REPLACE);
    }

    public void removeBookmark(String slug) {
        SQLiteDatabase db = getWritableDatabase();
        db.delete("bookmarks", "slug = ?", new String[]{slug});
    }

    public boolean isBookmarked(String slug) {
        if (slug == null || slug.isEmpty()) return false;
        SQLiteDatabase db = getReadableDatabase();
        Cursor c = db.rawQuery("SELECT 1 FROM bookmarks WHERE slug = ? AND title IS NOT NULL AND title != ''", new String[]{slug});
        boolean exists = (c != null && c.moveToFirst());
        if (c != null) c.close();
        return exists;
    }

    public List<Anime> getBookmarkList() {
        List<Anime> list = new ArrayList<>();
        SQLiteDatabase db = getReadableDatabase();
        Cursor c = db.rawQuery("SELECT slug, title, poster, score, format, eps_counter, anilist_id, mal_id FROM bookmarks WHERE title IS NOT NULL AND title != '' ORDER BY created_at DESC", null);
        if (c != null) {
            while (c.moveToNext()) {
                Anime a = new Anime();
                a.slug = c.getString(0);
                a.title = c.getString(1);
                a.poster = c.getString(2);
                a.score = c.getDouble(3);
                a.format = c.getString(4);
                a.epsCounter = c.getString(5);
                a.anilistId = c.getInt(6);
                a.id = c.getInt(6);
                a.idMal = c.getInt(7);
                a.isFavorite = true;
                list.add(a);
            }
            c.close();
        }
        return list;
    }

    // --- Key-Value Cache with TTL ---

    public void setCache(String key, String value, long ttlMs) {
        SQLiteDatabase db = getWritableDatabase();
        ContentValues cv = new ContentValues();
        cv.put("key", key);
        cv.put("value", value);
        cv.put("expires_at", System.currentTimeMillis() + ttlMs);
        db.insertWithOnConflict("cache_kv", null, cv, SQLiteDatabase.CONFLICT_REPLACE);
    }

    public String getCache(String key) {
        SQLiteDatabase db = getReadableDatabase();
        Cursor c = db.rawQuery("SELECT value, expires_at FROM cache_kv WHERE key = ?", new String[]{key});
        if (c != null && c.moveToFirst()) {
            long expiresAt = c.getLong(1);
            if (expiresAt > System.currentTimeMillis()) {
                String val = c.getString(0);
                c.close();
                return val;
            }
            c.close();
        }
        return null;
    }

    public String getCacheStale(String key) {
        SQLiteDatabase db = getReadableDatabase();
        Cursor c = db.rawQuery("SELECT value FROM cache_kv WHERE key = ?", new String[]{key});
        if (c != null && c.moveToFirst()) {
            String val = c.getString(0);
            c.close();
            return val;
        }
        if (c != null) c.close();
        return null;
    }

    public void cleanupOldCache(long cutoffMs) {
        try {
            getWritableDatabase().delete("cache_kv", "expires_at < ?", new String[]{String.valueOf(cutoffMs)});
        } catch (Exception ignored) {}
    }

    public void clearCacheTable() {
        try {
            getWritableDatabase().delete("cache_kv", null, null);
        } catch (Exception ignored) {}
    }

    // --- AniList Mapping Methods ---

    /** Simpan mapping slug -> anilist_id dan mal_id (saat pertama berhasil dari AniList) */
    public void saveAniListMapping(String slug, int anilistId, int malId) {
        SQLiteDatabase db = getWritableDatabase();
        ContentValues cv = new ContentValues();
        cv.put("anilist_id", anilistId);
        cv.put("mal_id", malId);
        // Update jika sudah ada, atau insert jika belum
        int rows = db.update("bookmarks", cv, "slug = ?", new String[]{slug});
        if (rows == 0) {
            // Insert baru karena slug belum ada
            ContentValues insertCv = new ContentValues();
            insertCv.put("slug", slug);
            insertCv.put("title", ""); // placeholder title
            insertCv.put("poster", "");
            insertCv.put("score", 0.0);
            insertCv.put("format", "TV");
            insertCv.put("eps_counter", "-");
            insertCv.put("created_at", System.currentTimeMillis());
            insertCv.put("anilist_id", anilistId);
            insertCv.put("mal_id", malId);
            db.insertWithOnConflict("bookmarks", null, insertCv, SQLiteDatabase.CONFLICT_REPLACE);
        }
    }

    /** Dapatkan anilist_id dari slug */
    public int getAniListId(String slug) {
        SQLiteDatabase db = getReadableDatabase();
        Cursor c = db.rawQuery("SELECT anilist_id FROM bookmarks WHERE slug = ?", new String[]{slug});
        int id = 0;
        if (c != null) {
            if (c.moveToFirst()) {
                id = c.getInt(0);
            }
            c.close();
        }
        return id;
    }

    /** Dapatkan mal_id dari slug */
    public int getMalId(String slug) {
        SQLiteDatabase db = getReadableDatabase();
        Cursor c = db.rawQuery("SELECT mal_id FROM bookmarks WHERE slug = ?", new String[]{slug});
        int id = 0;
        if (c != null) {
            if (c.moveToFirst()) {
                id = c.getInt(0);
            }
            c.close();
        }
        return id;
    }

    /** Cek apakah ada mapping AniList untuk slug */
    public boolean hasAniListMapping(String slug) {
        return getAniListId(slug) > 0;
    }

    // --- Offline Episode Downloads Methods ---

    public static class DownloadRecord {
        public static final int STATUS_QUEUED = 0;
        public static final int STATUS_DOWNLOADING = 1;
        public static final int STATUS_PAUSED = 2;
        public static final int STATUS_COMPLETED = 3;
        public static final int STATUS_FAILED = 4;

        public String id;
        public String slug;
        public String animeTitle;
        public String poster;
        public int epNumber;
        public String epTitle;
        public String streamUrl;
        public String headersJson;
        public boolean isHls;
        public String subtitlePath;
        public int status;
        public int progress;
        public long bytesDownloaded;
        public long totalBytes;
        public String storageType;
        public long createdAt;
        public long updatedAt;
    }

    public static String buildDownloadId(String slug, int epNumber) {
        return (slug != null ? slug : "unknown") + "_ep_" + epNumber;
    }

    public void upsertDownload(DownloadRecord rec) {
        if (rec == null || rec.id == null) return;
        SQLiteDatabase db = getWritableDatabase();
        ContentValues cv = new ContentValues();
        cv.put("id", rec.id);
        cv.put("slug", rec.slug != null ? rec.slug : "");
        cv.put("anime_title", rec.animeTitle != null ? rec.animeTitle : "");
        cv.put("poster", rec.poster != null ? rec.poster : "");
        cv.put("ep_number", rec.epNumber);
        cv.put("ep_title", rec.epTitle != null ? rec.epTitle : "");
        cv.put("stream_url", rec.streamUrl != null ? rec.streamUrl : "");
        cv.put("headers_json", rec.headersJson != null ? rec.headersJson : "{}");
        cv.put("is_hls", rec.isHls ? 1 : 0);
        cv.put("subtitle_path", rec.subtitlePath != null ? rec.subtitlePath : "");
        cv.put("status", rec.status);
        cv.put("progress", rec.progress);
        cv.put("bytes_downloaded", rec.bytesDownloaded);
        cv.put("total_bytes", rec.totalBytes);
        cv.put("storage_type", rec.storageType != null ? rec.storageType : "internal");
        long now = System.currentTimeMillis();
        cv.put("created_at", rec.createdAt > 0 ? rec.createdAt : now);
        cv.put("updated_at", now);
        db.insertWithOnConflict("downloads", null, cv, SQLiteDatabase.CONFLICT_REPLACE);
    }

    public void updateDownloadState(String id, int status, int progress, long bytesDownloaded, long totalBytes) {
        if (id == null) return;
        SQLiteDatabase db = getWritableDatabase();
        ContentValues cv = new ContentValues();
        cv.put("status", status);
        cv.put("progress", Math.max(0, Math.min(100, progress)));
        cv.put("bytes_downloaded", Math.max(0L, bytesDownloaded));
        cv.put("total_bytes", Math.max(0L, totalBytes));
        cv.put("updated_at", System.currentTimeMillis());
        db.update("downloads", cv, "id = ?", new String[]{id});
    }

    public void updateDownloadSubtitlePath(String id, String subtitlePath) {
        if (id == null) return;
        SQLiteDatabase db = getWritableDatabase();
        ContentValues cv = new ContentValues();
        cv.put("subtitle_path", subtitlePath != null ? subtitlePath : "");
        cv.put("updated_at", System.currentTimeMillis());
        db.update("downloads", cv, "id = ?", new String[]{id});
    }

    public void updateAllDownloadsStorageType(String newStorageType) {
        if (newStorageType == null) return;
        SQLiteDatabase db = getWritableDatabase();
        ContentValues cv = new ContentValues();
        cv.put("storage_type", newStorageType);
        cv.put("updated_at", System.currentTimeMillis());
        db.update("downloads", cv, null, null);
    }

    public DownloadRecord getDownload(String slug, int epNumber) {
        return getDownloadById(buildDownloadId(slug, epNumber));
    }

    public DownloadRecord getDownloadById(String id) {
        if (id == null) return null;
        SQLiteDatabase db = getReadableDatabase();
        Cursor c = db.rawQuery("SELECT * FROM downloads WHERE id = ? LIMIT 1", new String[]{id});
        DownloadRecord rec = null;
        if (c != null) {
            if (c.moveToFirst()) {
                rec = readDownloadCursor(c);
            }
            c.close();
        }
        return rec;
    }

    public List<DownloadRecord> getAllDownloads() {
        List<DownloadRecord> list = new ArrayList<>();
        SQLiteDatabase db = getReadableDatabase();
        Cursor c = db.rawQuery("SELECT * FROM downloads ORDER BY updated_at DESC", null);
        if (c != null) {
            while (c.moveToNext()) {
                list.add(readDownloadCursor(c));
            }
            c.close();
        }
        return list;
    }

    public List<DownloadRecord> getDownloadsByAnime(String slug) {
        List<DownloadRecord> list = new ArrayList<>();
        if (slug == null) return list;
        SQLiteDatabase db = getReadableDatabase();
        Cursor c = db.rawQuery("SELECT * FROM downloads WHERE slug = ? ORDER BY ep_number ASC", new String[]{slug});
        if (c != null) {
            while (c.moveToNext()) {
                list.add(readDownloadCursor(c));
            }
            c.close();
        }
        return list;
    }

    public void deleteDownload(String id) {
        if (id == null) return;
        SQLiteDatabase db = getWritableDatabase();
        db.delete("downloads", "id = ?", new String[]{id});
    }

    /** Menjalankan operasi tulis berulang dalam satu transaksi SQLite untuk menghindari overhead fsync per baris. */
    public void runInTransaction(Runnable work) {
        if (work == null) return;
        SQLiteDatabase db = getWritableDatabase();
        db.beginTransaction();
        try {
            work.run();
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
    }

    private DownloadRecord readDownloadCursor(Cursor c) {
        DownloadRecord rec = new DownloadRecord();
        rec.id = c.getString(c.getColumnIndexOrThrow("id"));
        rec.slug = c.getString(c.getColumnIndexOrThrow("slug"));
        rec.animeTitle = c.getString(c.getColumnIndexOrThrow("anime_title"));
        rec.poster = c.getString(c.getColumnIndexOrThrow("poster"));
        rec.epNumber = c.getInt(c.getColumnIndexOrThrow("ep_number"));
        rec.epTitle = c.getString(c.getColumnIndexOrThrow("ep_title"));
        rec.streamUrl = c.getString(c.getColumnIndexOrThrow("stream_url"));
        rec.headersJson = c.getString(c.getColumnIndexOrThrow("headers_json"));
        rec.isHls = c.getInt(c.getColumnIndexOrThrow("is_hls")) == 1;
        rec.subtitlePath = c.getString(c.getColumnIndexOrThrow("subtitle_path"));
        rec.status = c.getInt(c.getColumnIndexOrThrow("status"));
        rec.progress = c.getInt(c.getColumnIndexOrThrow("progress"));
        rec.bytesDownloaded = c.getLong(c.getColumnIndexOrThrow("bytes_downloaded"));
        rec.totalBytes = c.getLong(c.getColumnIndexOrThrow("total_bytes"));
        rec.storageType = c.getString(c.getColumnIndexOrThrow("storage_type"));
        rec.createdAt = c.getLong(c.getColumnIndexOrThrow("created_at"));
        rec.updatedAt = c.getLong(c.getColumnIndexOrThrow("updated_at"));
        return rec;
    }
}
