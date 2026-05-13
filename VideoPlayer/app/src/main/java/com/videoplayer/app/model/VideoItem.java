package com.videoplayer.app.model;

import android.net.Uri;

/**
 * Represents a single video file or stream.
 */
public class VideoItem {

    public enum Type { LOCAL, NETWORK }

    private final String id;
    private final String title;
    private final Uri uri;
    private final Type type;
    private final long durationMs;
    private final long fileSizeBytes;
    private final long lastModified;
    private long resumePositionMs;
    private String thumbnailPath;

    public VideoItem(String id, String title, Uri uri, Type type,
                     long durationMs, long fileSizeBytes, long lastModified) {
        this.id = id;
        this.title = title;
        this.uri = uri;
        this.type = type;
        this.durationMs = durationMs;
        this.fileSizeBytes = fileSizeBytes;
        this.lastModified = lastModified;
        this.resumePositionMs = 0;
    }

    public String getId() { return id; }
    public String getTitle() { return title; }
    public Uri getUri() { return uri; }
    public Type getType() { return type; }
    public long getDurationMs() { return durationMs; }
    public long getFileSizeBytes() { return fileSizeBytes; }
    public long getLastModified() { return lastModified; }
    public long getResumePositionMs() { return resumePositionMs; }
    public void setResumePositionMs(long pos) { this.resumePositionMs = pos; }
    public String getThumbnailPath() { return thumbnailPath; }
    public void setThumbnailPath(String path) { this.thumbnailPath = path; }

    public boolean isNetwork() { return type == Type.NETWORK; }
}
