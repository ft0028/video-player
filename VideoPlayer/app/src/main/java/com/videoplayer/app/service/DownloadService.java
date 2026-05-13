package com.videoplayer.app.service;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Intent;
import android.os.Build;
import android.os.IBinder;
import android.util.Log;

import androidx.annotation.Nullable;
import androidx.core.app.NotificationCompat;

import com.videoplayer.app.DownloadActivity;
import com.videoplayer.app.R;
import com.videoplayer.app.download.SegmentDownloader;
import com.videoplayer.app.model.DownloadTask;
import com.videoplayer.app.repository.DownloadRepository;
import com.videoplayer.app.util.TimeUtil;

import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import okhttp3.OkHttpClient;

/**
 * Foreground service managing all active downloads.
 */
public class DownloadService extends Service {

    private static final String TAG = "DownloadService";
    public static final String CHANNEL_ID = "download_channel";
    private static final int NOTIFICATION_ID = 2001;

    public static final String ACTION_START = "ACTION_START";
    public static final String ACTION_PAUSE = "ACTION_PAUSE";
    public static final String ACTION_CANCEL = "ACTION_CANCEL";

    public static final String EXTRA_TASK_ID = "task_id";
    public static final String EXTRA_URL = "url";
    public static final String EXTRA_DEST = "dest";
    public static final String EXTRA_TITLE = "title";

    private final ExecutorService executor = Executors.newFixedThreadPool(3);
    private final Map<String, SegmentDownloader> activeDownloaders = new HashMap<>();
    private final DownloadRepository repository = DownloadRepository.getInstance();
    private OkHttpClient httpClient;
    private NotificationManager notificationManager;

    @Override
    public void onCreate() {
        super.onCreate();
        httpClient = new OkHttpClient();
        notificationManager = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
        createNotificationChannel();
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent == null || intent.getAction() == null) return START_NOT_STICKY;

        String taskId = intent.getStringExtra(EXTRA_TASK_ID);
        String action = intent.getAction();

        switch (action) {
            case ACTION_START:
                String url = intent.getStringExtra(EXTRA_URL);
                String dest = intent.getStringExtra(EXTRA_DEST);
                String title = intent.getStringExtra(EXTRA_TITLE);
                startForeground(NOTIFICATION_ID, buildNotification("Starting…", 0));
                startDownload(taskId, url, dest, title);
                break;

            case ACTION_PAUSE:
                SegmentDownloader downloader = activeDownloaders.get(taskId);
                if (downloader != null) {
                    downloader.pause();
                    DownloadTask task = repository.getTask(taskId);
                    if (task != null) task.setStatus(DownloadTask.Status.PAUSED);
                }
                break;

            case ACTION_CANCEL:
                SegmentDownloader toCancel = activeDownloaders.remove(taskId);
                if (toCancel != null) toCancel.cancel();
                repository.removeTask(taskId);
                if (!repository.hasActiveDownloads()) stopSelf();
                break;
        }
        return START_NOT_STICKY;
    }

    private void startDownload(String taskId, String url, String dest, String title) {
        DownloadTask task = repository.getTask(taskId);
        if (task == null) return;
        task.setStatus(DownloadTask.Status.DOWNLOADING);

        SegmentDownloader downloader = new SegmentDownloader(httpClient);
        activeDownloaders.put(taskId, downloader);

        executor.execute(() -> {
            SegmentDownloader.ProgressCallback cb = new SegmentDownloader.ProgressCallback() {
                @Override
                public void onProgress(long downloaded, long total, long speedBps) {
                    task.setDownloadedBytes(downloaded);
                    task.setTotalBytes(total);
                    task.setSpeedBps(speedBps);
                    repository.updateTask(task);
                    String text = title + " – " + TimeUtil.formatSize(downloaded)
                            + (total > 0 ? "/" + TimeUtil.formatSize(total) : "")
                            + " " + TimeUtil.formatSpeed(speedBps);
                    notificationManager.notify(NOTIFICATION_ID,
                            buildNotification(text, task.getProgressPercent()));
                }

                @Override
                public void onComplete() {
                    task.setStatus(DownloadTask.Status.COMPLETED);
                    repository.updateTask(task);
                    activeDownloaders.remove(taskId);
                    notificationManager.notify(taskId.hashCode(),
                            buildCompletedNotification(title));
                    if (!repository.hasActiveDownloads()) stopSelf();
                }

                @Override
                public void onError(String message) {
                    if ("Cancelled".equals(message)) {
                        repository.removeTask(taskId);
                    } else {
                        task.setStatus(DownloadTask.Status.FAILED);
                        task.setErrorMessage(message);
                        repository.updateTask(task);
                    }
                    activeDownloaders.remove(taskId);
                    if (!repository.hasActiveDownloads()) stopSelf();
                }
            };

            if (url.contains(".m3u8")) {
                downloader.downloadHls(url, dest, cb);
            } else {
                downloader.downloadDirect(url, dest, cb);
            }
        });
    }

    private void createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel channel = new NotificationChannel(
                    CHANNEL_ID,
                    getString(R.string.channel_download_name),
                    NotificationManager.IMPORTANCE_LOW);
            channel.setDescription(getString(R.string.channel_download_desc));
            notificationManager.createNotificationChannel(channel);
        }
    }

    private Notification buildNotification(String text, int progress) {
        Intent intent = new Intent(this, DownloadActivity.class);
        PendingIntent pi = PendingIntent.getActivity(this, 0, intent,
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);

        return new NotificationCompat.Builder(this, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_download)
                .setContentTitle(getString(R.string.downloading))
                .setContentText(text)
                .setProgress(100, progress, progress == 0)
                .setOngoing(true)
                .setContentIntent(pi)
                .build();
    }

    private Notification buildCompletedNotification(String title) {
        return new NotificationCompat.Builder(this, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_download)
                .setContentTitle(getString(R.string.completed))
                .setContentText(title)
                .setAutoCancel(true)
                .build();
    }

    @Nullable
    @Override
    public IBinder onBind(Intent intent) { return null; }

    @Override
    public void onDestroy() {
        super.onDestroy();
        for (SegmentDownloader d : activeDownloaders.values()) d.cancel();
        executor.shutdown();
    }
}
