package com.videoplayer.app.viewmodel;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.videoplayer.app.model.VideoItem;
import com.videoplayer.app.util.PreferenceUtil;

/**
 * Manages player UI state across configuration changes.
 */
public class PlayerViewModel extends AndroidViewModel {

    private final MutableLiveData<Boolean> controlsVisible = new MutableLiveData<>(true);
    private final MutableLiveData<Boolean> locked = new MutableLiveData<>(false);
    private final MutableLiveData<Float> playbackSpeed = new MutableLiveData<>(1.0f);
    private VideoItem currentVideo;

    public PlayerViewModel(@NonNull Application application) {
        super(application);
    }

    public LiveData<Boolean> areControlsVisible() { return controlsVisible; }
    public LiveData<Boolean> isLocked() { return locked; }
    public LiveData<Float> getPlaybackSpeed() { return playbackSpeed; }

    public void setControlsVisible(boolean visible) {
        controlsVisible.setValue(visible);
    }

    public void toggleLock() {
        Boolean current = locked.getValue();
        locked.setValue(current == null || !current);
    }

    public void setPlaybackSpeed(float speed) {
        playbackSpeed.setValue(speed);
    }

    public void setCurrentVideo(VideoItem item) {
        this.currentVideo = item;
    }

    public VideoItem getCurrentVideo() {
        return currentVideo;
    }

    public void saveResumePosition(long posMs) {
        if (currentVideo != null) {
            PreferenceUtil.saveResumePosition(getApplication(), currentVideo.getId(), posMs);
        }
    }

    public long getResumePosition() {
        if (currentVideo == null) return 0;
        return PreferenceUtil.getResumePosition(getApplication(), currentVideo.getId());
    }
}
