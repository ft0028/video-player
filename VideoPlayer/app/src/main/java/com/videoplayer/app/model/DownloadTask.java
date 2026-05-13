package com.videoplayer.app.model;

/**
 * Represents a single download task with progress state.
 */
public class DownloadTask {

    public enum Status { QUEUED, DOWNLOADING, PAUSED, COMPLETED, FAILED, CANCELLED }

    private final String id;
    private final String title;
    private final String url;
    private final String destinationPath;
    private Status status;
    private long totalBytes;
    private long downloadedBytes;
    private long speedBps;
    private String errorMessage;

    public DownloadTask(String id, String title, String url, String destinationPath) {
        this.id = id;
        this.title = title;
        this.url = url;
        this.destinationPath = destinationPath;
        this.status = Status.QUEUED;
        this.totalBytes = -1;
        this.downloadedBytes = 0;
        this.speedBps = 0;
    }

    public String getId() { return id; }
    public String getTitle() { return title; }
    public String getUrl() { return url; }
    public String getDestinationPath() { return destinationPath; }
    public Status getStatus() { return status; }
    public void setStatus(Status status) { this.status = status; }
    public long getTotalBytes() { return totalBytes; }
    public void setTotalBytes(long totalBytes) { this.totalBytes = totalBytes; }
    public long getDownloadedBytes() { return downloadedBytes; }
    public void setDownloadedBytes(long downloadedBytes) { this.downloadedBytes = downloadedBytes; }
    public long getSpeedBps() { return speedBps; }
    public void setSpeedBps(long speedBps) { this.speedBps = speedBps; }
    public String getErrorMessage() { return errorMessage; }
    public void setErrorMessage(String errorMessage) { this.errorMessage = errorMessage; }

    public int getProgressPercent() {
        if (totalBytes <= 0) return 0;
        return (int) ((downloadedBytes * 100L) / totalBytes);
    }

    public boolean isActive() {
        return status == Status.DOWNLOADING || status == Status.QUEUED;
    }
}
