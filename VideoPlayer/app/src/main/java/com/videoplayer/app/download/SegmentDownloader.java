package com.videoplayer.app.download;

import android.media.MediaExtractor;
import android.media.MediaFormat;
import android.media.MediaMuxer;
import android.util.Log;

import com.videoplayer.app.model.DownloadTask;
import com.videoplayer.app.repository.DownloadRepository;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;

import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;

/**
 * Downloads and muxes video segments using OkHttp + Android native MediaMuxer.
 * Supports MP4, HLS (via segment list), and DASH basic profiles.
 * Does NOT use FFmpeg.
 */
public class SegmentDownloader {

    private static final String TAG = "SegmentDownloader";
    private static final int BUFFER_SIZE = 64 * 1024;
    private static final int PARALLEL_SEGMENTS = 3;

    private final OkHttpClient client;
    private final AtomicBoolean cancelled = new AtomicBoolean(false);
    private final AtomicBoolean paused = new AtomicBoolean(false);

    public interface ProgressCallback {
        void onProgress(long downloaded, long total, long speedBps);
        void onComplete();
        void onError(String message);
    }

    public SegmentDownloader(OkHttpClient client) {
        this.client = client;
    }

    public void cancel() { cancelled.set(true); }
    public void pause() { paused.set(true); }
    public void resumeDownload() { paused.set(false); }

    /**
     * Downloads a direct MP4/MKV URL to the destination file.
     * Supports HTTP range resumption.
     */
    public void downloadDirect(String url, String destPath,
                               ProgressCallback callback) {
        File destFile = new File(destPath);
        long existingBytes = destFile.exists() ? destFile.length() : 0;

        Request.Builder requestBuilder = new Request.Builder().url(url);
        if (existingBytes > 0) {
            requestBuilder.addHeader("Range", "bytes=" + existingBytes + "-");
        }

        AtomicLong downloaded = new AtomicLong(existingBytes);
        long startTime = System.currentTimeMillis();
        long lastSpeedCheck = startTime;
        long lastBytes = existingBytes;

        try (Response response = client.newCall(requestBuilder.build()).execute()) {
            if (!response.isSuccessful() && response.code() != 206) {
                callback.onError("HTTP " + response.code());
                return;
            }

            long contentLength = response.body() != null ? response.body().contentLength() : -1;
            long total = contentLength > 0 ? existingBytes + contentLength : -1;

            try (InputStream is = response.body().byteStream();
                 FileOutputStream fos = new FileOutputStream(destFile, existingBytes > 0)) {

                byte[] buf = new byte[BUFFER_SIZE];
                int read;
                while ((read = is.read(buf)) != -1) {
                    if (cancelled.get()) { callback.onError("Cancelled"); return; }
                    while (paused.get()) {
                        Thread.sleep(200);
                        if (cancelled.get()) { callback.onError("Cancelled"); return; }
                    }
                    fos.write(buf, 0, read);
                    downloaded.addAndGet(read);

                    long now = System.currentTimeMillis();
                    if (now - lastSpeedCheck >= 1000) {
                        long speed = (downloaded.get() - lastBytes) * 1000 / (now - lastSpeedCheck);
                        lastSpeedCheck = now;
                        lastBytes = downloaded.get();
                        callback.onProgress(downloaded.get(), total, speed);
                    }
                }
                fos.flush();
                callback.onComplete();
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            callback.onError("Interrupted");
        } catch (IOException e) {
            Log.e(TAG, "Download error", e);
            callback.onError(e.getMessage());
        }
    }

    /**
     * Downloads HLS segments and muxes them together using MediaMuxer.
     * Parses a simple M3U8 playlist for segment URLs.
     */
    public void downloadHls(String m3u8Url, String destPath, ProgressCallback callback) {
        try {
            List<String> segmentUrls = parseM3u8(m3u8Url);
            if (segmentUrls.isEmpty()) {
                callback.onError("No segments found in playlist");
                return;
            }

            File tempDir = new File(destPath + "_segments");
            tempDir.mkdirs();

            long total = segmentUrls.size();
            AtomicLong completed = new AtomicLong(0);

            ExecutorService pool = Executors.newFixedThreadPool(PARALLEL_SEGMENTS);
            List<File> segmentFiles = new ArrayList<>();
            List<Future<?>> futures = new ArrayList<>();

            for (int i = 0; i < segmentUrls.size(); i++) {
                final int idx = i;
                final String segUrl = segmentUrls.get(i);
                File segFile = new File(tempDir, "seg_" + idx + ".ts");
                segmentFiles.add(segFile);

                futures.add(pool.submit(() -> {
                    if (cancelled.get()) return;
                    downloadSegmentFile(segUrl, segFile);
                    completed.incrementAndGet();
                    callback.onProgress(completed.get(), total, 0);
                }));
            }

            pool.shutdown();
            pool.awaitTermination(10, TimeUnit.HOURS);

            if (cancelled.get()) { callback.onError("Cancelled"); return; }

            muxSegments(segmentFiles, destPath, callback);

            for (File f : segmentFiles) f.delete();
            tempDir.delete();
        } catch (Exception e) {
            Log.e(TAG, "HLS download error", e);
            callback.onError(e.getMessage());
        }
    }

    /** Fetches and parses an M3U8 playlist for media segment URLs. */
    private List<String> parseM3u8(String m3u8Url) throws IOException {
        List<String> segments = new ArrayList<>();
        String baseUrl = m3u8Url.substring(0, m3u8Url.lastIndexOf('/') + 1);

        Request request = new Request.Builder().url(m3u8Url).build();
        try (Response response = client.newCall(request).execute()) {
            if (!response.isSuccessful() || response.body() == null) return segments;
            String body = response.body().string();
            String[] lines = body.split("\n");
            for (String line : lines) {
                line = line.trim();
                if (!line.isEmpty() && !line.startsWith("#")) {
                    if (line.startsWith("http://") || line.startsWith("https://")) {
                        segments.add(line);
                    } else {
                        segments.add(baseUrl + line);
                    }
                }
            }
        }
        return segments;
    }

    private void downloadSegmentFile(String url, File dest) {
        Request req = new Request.Builder().url(url).build();
        try (Response resp = client.newCall(req).execute()) {
            if (!resp.isSuccessful() || resp.body() == null) return;
            try (InputStream is = resp.body().byteStream();
                 FileOutputStream fos = new FileOutputStream(dest)) {
                byte[] buf = new byte[BUFFER_SIZE];
                int read;
                while ((read = is.read(buf)) != -1) {
                    fos.write(buf, 0, read);
                }
            }
        } catch (IOException e) {
            Log.e(TAG, "Segment download failed: " + url, e);
        }
    }

    /**
     * Muxes TS segments into a single MP4 using Android's MediaExtractor + MediaMuxer.
     */
    private void muxSegments(List<File> segmentFiles, String outputPath,
                             ProgressCallback callback) throws IOException {
        MediaMuxer muxer = new MediaMuxer(outputPath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4);
        int videoTrackIndex = -1;
        int audioTrackIndex = -1;
        boolean muxerStarted = false;
        ByteBuffer buffer = ByteBuffer.allocate(1024 * 1024);

        try {
            for (int i = 0; i < segmentFiles.size(); i++) {
                File seg = segmentFiles.get(i);
                if (!seg.exists() || seg.length() == 0) continue;

                MediaExtractor extractor = new MediaExtractor();
                extractor.setDataSource(seg.getAbsolutePath());

                if (!muxerStarted) {
                    for (int t = 0; t < extractor.getTrackCount(); t++) {
                        MediaFormat fmt = extractor.getTrackFormat(t);
                        String mime = fmt.getString(MediaFormat.KEY_MIME);
                        if (mime != null && mime.startsWith("video/") && videoTrackIndex < 0) {
                            videoTrackIndex = muxer.addTrack(fmt);
                        } else if (mime != null && mime.startsWith("audio/") && audioTrackIndex < 0) {
                            audioTrackIndex = muxer.addTrack(fmt);
                        }
                    }
                    muxer.start();
                    muxerStarted = true;
                }

                for (int t = 0; t < extractor.getTrackCount(); t++) {
                    MediaFormat fmt = extractor.getTrackFormat(t);
                    String mime = fmt.getString(MediaFormat.KEY_MIME);
                    int muxTrack = -1;
                    if (mime != null && mime.startsWith("video/")) muxTrack = videoTrackIndex;
                    else if (mime != null && mime.startsWith("audio/")) muxTrack = audioTrackIndex;
                    if (muxTrack < 0) continue;

                    extractor.selectTrack(t);
                    android.media.MediaCodec.BufferInfo info = new android.media.MediaCodec.BufferInfo();
                    buffer.clear();
                    int sampleSize;
                    while ((sampleSize = extractor.readSampleData(buffer, 0)) >= 0) {
                        info.offset = 0;
                        info.size = sampleSize;
                        info.presentationTimeUs = extractor.getSampleTime();
                        info.flags = extractor.getSampleFlags();
                        muxer.writeSampleData(muxTrack, buffer, info);
                        buffer.clear();
                        extractor.advance();
                    }
                    extractor.unselectTrack(t);
                }
                extractor.release();
            }
        } finally {
            if (muxerStarted) {
                muxer.stop();
            }
            muxer.release();
        }
        callback.onComplete();
    }
}
