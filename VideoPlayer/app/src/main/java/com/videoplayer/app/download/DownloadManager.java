package com.videoplayer.app.download;

import android.content.Context;
import android.content.Intent;

import com.videoplayer.app.model.DownloadTask;
import com.videoplayer.app.repository.DownloadRepository;
import com.videoplayer.app.service.DownloadService;

import java.util.UUID;

/**
 * Entry point for starting, pausing, resuming and cancelling downloads.
 * Delegates actual work to DownloadService running in the background.
 */
public class DownloadManager {

    private static DownloadManager instance;
    private final Context context;
    private final DownloadRepository repository = DownloadRepository.getInstance();

    private DownloadManager(Context context) {
        this.context = context.getApplicationContext();
    }

    public static synchronized DownloadManager getInstance(Context context) {
        if (instance == null) instance = new DownloadManager(context);
        return instance;
    }

    /** Queue a new download and start the service. */
    public DownloadTask enqueue(String url, String title, String destinationPath) {
        String id = UUID.randomUUID().toString();
        DownloadTask task = new DownloadTask(id, title, url, destinationPath);
        repository.addTask(task);

        Intent intent = new Intent(context, DownloadService.class);
        intent.setAction(DownloadService.ACTION_START);
        intent.putExtra(DownloadService.EXTRA_TASK_ID, id);
        intent.putExtra(DownloadService.EXTRA_URL, url);
        intent.putExtra(DownloadService.EXTRA_DEST, destinationPath);
        intent.putExtra(DownloadService.EXTRA_TITLE, title);
        context.startForegroundService(intent);

        return task;
    }

    /** Pause an active download. */
    public void pause(String taskId) {
        Intent intent = new Intent(context, DownloadService.class);
        intent.setAction(DownloadService.ACTION_PAUSE);
        intent.putExtra(DownloadService.EXTRA_TASK_ID, taskId);
        context.startService(intent);
    }

    /** Resume a paused download. */
    public void resume(String taskId) {
        DownloadTask task = repository.getTask(taskId);
        if (task == null) return;
        Intent intent = new Intent(context, DownloadService.class);
        intent.setAction(DownloadService.ACTION_START);
        intent.putExtra(DownloadService.EXTRA_TASK_ID, taskId);
        intent.putExtra(DownloadService.EXTRA_URL, task.getUrl());
        intent.putExtra(DownloadService.EXTRA_DEST, task.getDestinationPath());
        intent.putExtra(DownloadService.EXTRA_TITLE, task.getTitle());
        context.startForegroundService(intent);
    }

    /** Cancel a download and remove its task entry. */
    public void cancel(String taskId) {
        Intent intent = new Intent(context, DownloadService.class);
        intent.setAction(DownloadService.ACTION_CANCEL);
        intent.putExtra(DownloadService.EXTRA_TASK_ID, taskId);
        context.startService(intent);
        repository.removeTask(taskId);
    }
}
