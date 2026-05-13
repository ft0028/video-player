package com.videoplayer.app.repository;

import com.videoplayer.app.model.DownloadTask;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * In-memory store for all download tasks. Thread-safe.
 */
public class DownloadRepository {

    private static DownloadRepository instance;
    private final Map<String, DownloadTask> tasks = new LinkedHashMap<>();

    private DownloadRepository() {}

    public static synchronized DownloadRepository getInstance() {
        if (instance == null) instance = new DownloadRepository();
        return instance;
    }

    public synchronized void addTask(DownloadTask task) {
        tasks.put(task.getId(), task);
    }

    public synchronized DownloadTask getTask(String id) {
        return tasks.get(id);
    }

    public synchronized List<DownloadTask> getAllTasks() {
        return new ArrayList<>(tasks.values());
    }

    public synchronized void removeTask(String id) {
        tasks.remove(id);
    }

    public synchronized void updateTask(DownloadTask updated) {
        tasks.put(updated.getId(), updated);
    }

    public synchronized boolean hasActiveDownloads() {
        for (DownloadTask t : tasks.values()) {
            if (t.isActive()) return true;
        }
        return false;
    }
}
