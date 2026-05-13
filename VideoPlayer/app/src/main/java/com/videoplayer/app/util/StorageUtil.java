package com.videoplayer.app.util;

import android.content.ContentResolver;
import android.content.ContentUris;
import android.content.Context;
import android.database.Cursor;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;
import android.provider.MediaStore;

import com.videoplayer.app.model.VideoItem;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

/**
 * Queries MediaStore for local video files using Scoped Storage APIs.
 */
public final class StorageUtil {

    private StorageUtil() {}

    private static final String[] PROJECTION = {
            MediaStore.Video.Media._ID,
            MediaStore.Video.Media.DISPLAY_NAME,
            MediaStore.Video.Media.DURATION,
            MediaStore.Video.Media.SIZE,
            MediaStore.Video.Media.DATE_MODIFIED,
    };

    /** Returns all local video files visible via MediaStore. */
    public static List<VideoItem> queryLocalVideos(Context context) {
        List<VideoItem> videos = new ArrayList<>();
        Uri collection;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            collection = MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL);
        } else {
            collection = MediaStore.Video.Media.EXTERNAL_CONTENT_URI;
        }

        ContentResolver resolver = context.getContentResolver();
        String sortOrder = MediaStore.Video.Media.DATE_MODIFIED + " DESC";

        try (Cursor cursor = resolver.query(collection, PROJECTION, null, null, sortOrder)) {
            if (cursor == null) return videos;
            int idCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media._ID);
            int nameCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DISPLAY_NAME);
            int durCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DURATION);
            int sizeCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.SIZE);
            int dateCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DATE_MODIFIED);

            while (cursor.moveToNext()) {
                long id = cursor.getLong(idCol);
                String name = cursor.getString(nameCol);
                long duration = cursor.getLong(durCol);
                long size = cursor.getLong(sizeCol);
                long date = cursor.getLong(dateCol);
                Uri uri = ContentUris.withAppendedId(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, id);
                videos.add(new VideoItem(
                        String.valueOf(id), stripExtension(name), uri,
                        VideoItem.Type.LOCAL, duration, size, date));
            }
        }
        return videos;
    }

    /** Returns the total bytes used by the download folder. */
    public static long getDownloadFolderSize(Context context) {
        File dir = getDefaultDownloadDir(context);
        return folderSize(dir);
    }

    public static File getDefaultDownloadDir(Context context) {
        File dir = new File(Environment.getExternalStoragePublicDirectory(
                Environment.DIRECTORY_MOVIES), "VideoPlayer");
        if (!dir.exists()) dir.mkdirs();
        return dir;
    }

    private static long folderSize(File dir) {
        if (dir == null || !dir.exists()) return 0;
        long size = 0;
        File[] files = dir.listFiles();
        if (files == null) return 0;
        for (File f : files) {
            size += f.isDirectory() ? folderSize(f) : f.length();
        }
        return size;
    }

    private static String stripExtension(String name) {
        if (name == null) return "";
        int dot = name.lastIndexOf('.');
        return dot > 0 ? name.substring(0, dot) : name;
    }
}
