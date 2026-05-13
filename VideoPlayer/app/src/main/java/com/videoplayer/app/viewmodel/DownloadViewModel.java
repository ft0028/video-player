package com.videoplayer.app.viewmodel;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.videoplayer.app.model.DownloadTask;
import com.videoplayer.app.repository.DownloadRepository;

import java.util.List;

/**
 * ViewModel for DownloadActivity. Observes download state.
 */
public class DownloadViewModel extends AndroidViewModel {

    private final DownloadRepository repository = DownloadRepository.getInstance();
    private final MutableLiveData<List<DownloadTask>> tasks = new MutableLiveData<>();
    private final MutableLiveData<Long> storageUsed = new MutableLiveData<>(0L);

    public DownloadViewModel(@NonNull Application application) {
        super(application);
    }

    public LiveData<List<DownloadTask>> getTasks() { return tasks; }
    public LiveData<Long> getStorageUsed() { return storageUsed; }

    public void refresh() {
        tasks.setValue(repository.getAllTasks());
    }

    public void postRefresh() {
        tasks.postValue(repository.getAllTasks());
    }
}
