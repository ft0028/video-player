package com.videoplayer.app.repository;

import android.content.Context;
import android.net.Uri;

import com.videoplayer.app.model.VideoItem;
import com.videoplayer.app.util.PreferenceUtil;
import com.videoplayer.app.util.StorageUtil;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Single source of truth for video data (local + recents).
 */
public class VideoRepository {

    private static VideoRepository instance;
    private final ExecutorService executor = Executors.newSingleThreadExecutor();

    private final List<VideoItem> recentVideos = new ArrayList<>();
    private static final int MAX_RECENTS = 20;

    private VideoRepository() {}

    public static synchronized VideoRepository getInstance() {
        if (instance == null) instance = new VideoRepository();
        return instance;
    }

    public interface Callback<T> {
        void onResult(T result);
    }

    /** Load all local videos from MediaStore in background. */
    public void loadLocalVideos(Context context, Callback<List<VideoItem>> callback) {
        executor.execute(() -> {
            List<VideoItem> videos = StorageUtil.queryLocalVideos(context);
            for (VideoItem v : videos) {
                long resume = PreferenceUtil.getResumePosition(context, v.getId());
                v.setResumePositionMs(resume);
            }
            callback.onResult(videos);
        });
    }

    /** Add a video to the recents list (most-recent-first). */
    public void addToRecent(VideoItem item) {
        synchronized (recentVideos) {
            recentVideos.removeIf(v -> v.getId().equals(item.getId()));
            recentVideos.add(0, item);
            if (recentVideos.size() > MAX_RECENTS) {
                recentVideos.remove(recentVideos.size() - 1);
            }
        }
    }

    public List<VideoItem> getRecentVideos() {
        synchronized (recentVideos) {
            return new ArrayList<>(recentVideos);
        }
    }

    /** Build a VideoItem from a bare network URL. */
    public VideoItem buildNetworkVideo(String url) {
        String title = url.contains("/")
                ? url.substring(url.lastIndexOf('/') + 1)
                : url;
        if (title.isEmpty()) title = url;
        return new VideoItem(url, title, Uri.parse(url),
                VideoItem.Type.NETWORK, 0, 0, System.currentTimeMillis());
    }
}
