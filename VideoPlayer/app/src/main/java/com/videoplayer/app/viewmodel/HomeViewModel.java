package com.videoplayer.app.viewmodel;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MediatorLiveData;
import androidx.lifecycle.MutableLiveData;

import com.videoplayer.app.model.VideoItem;
import com.videoplayer.app.repository.VideoRepository;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

/**
 * ViewModel for HomeFragment. Manages raw + filtered/sorted video lists,
 * search query, sort mode, and filter chip state.
 */
public class HomeViewModel extends AndroidViewModel {

    public static final String FILTER_ALL    = "all";
    public static final String FILTER_4K     = "4k";
    public static final String FILTER_LARGE  = "large";
    public static final String FILTER_RECENT = "recent";

    // Sort modes (0-7 matching popup menu item IDs)
    public static final int SORT_NAME_ASC      = 0;
    public static final int SORT_NAME_DESC     = 1;
    public static final int SORT_DURATION_ASC  = 2;
    public static final int SORT_DURATION_DESC = 3;
    public static final int SORT_SIZE_ASC      = 4;
    public static final int SORT_SIZE_DESC     = 5;
    public static final int SORT_DATE_ASC      = 6;
    public static final int SORT_DATE_DESC     = 7;

    private final VideoRepository repository = VideoRepository.getInstance();

    private final MutableLiveData<List<VideoItem>> rawLocalVideos  = new MutableLiveData<>(new ArrayList<>());
    private final MutableLiveData<List<VideoItem>> recentVideos    = new MutableLiveData<>(new ArrayList<>());
    private final MutableLiveData<Boolean>         loading         = new MutableLiveData<>(false);
    private final MutableLiveData<String>          searchQuery     = new MutableLiveData<>("");
    private final MutableLiveData<String>          filter          = new MutableLiveData<>(FILTER_ALL);
    private final MutableLiveData<Integer>         sortMode        = new MutableLiveData<>(SORT_DATE_DESC);

    /** Derived list — re-computed whenever rawLocalVideos / search / filter / sort changes */
    private final MediatorLiveData<List<VideoItem>> filteredVideos = new MediatorLiveData<>();

    public HomeViewModel(@NonNull Application application) {
        super(application);
        filteredVideos.addSource(rawLocalVideos, v -> recompute());
        filteredVideos.addSource(searchQuery,    v -> recompute());
        filteredVideos.addSource(filter,         v -> recompute());
        filteredVideos.addSource(sortMode,       v -> recompute());
    }

    // ── Public getters ────────────────────────────────────────────────────────

    public LiveData<List<VideoItem>> getFilteredVideos() { return filteredVideos; }
    public LiveData<List<VideoItem>> getRecentVideos()   { return recentVideos; }
    public LiveData<Boolean>         isLoading()         { return loading; }
    public LiveData<String>          getFilter()         { return filter; }
    public LiveData<Integer>         getSortMode()       { return sortMode; }

    // ── Setters (called from UI) ──────────────────────────────────────────────

    public void setSearchQuery(String q) { searchQuery.setValue(q == null ? "" : q); }
    public void setFilter(String f)      { filter.setValue(f); }
    public void setSortMode(int mode)    { sortMode.setValue(mode); }

    // ── Data loading ──────────────────────────────────────────────────────────

    public void loadVideos() {
        loading.setValue(true);
        recentVideos.setValue(repository.getRecentVideos());
        repository.loadLocalVideos(getApplication(), videos -> {
            rawLocalVideos.postValue(videos != null ? videos : new ArrayList<>());
            loading.postValue(false);
        });
    }

    public void refreshRecents() {
        recentVideos.setValue(repository.getRecentVideos());
    }

    // ── Internal ──────────────────────────────────────────────────────────────

    private void recompute() {
        List<VideoItem> raw = rawLocalVideos.getValue();
        if (raw == null) { filteredVideos.setValue(new ArrayList<>()); return; }

        String q = searchQuery.getValue() != null ? searchQuery.getValue().toLowerCase(Locale.ROOT) : "";
        String f = filter.getValue() != null ? filter.getValue() : FILTER_ALL;
        int    s = sortMode.getValue() != null ? sortMode.getValue() : SORT_DATE_DESC;

        List<VideoItem> result = raw.stream()
                // Search filter
                .filter(v -> q.isEmpty() || v.getTitle().toLowerCase(Locale.ROOT).contains(q))
                // Chip filter
                .filter(v -> {
                    switch (f) {
                        case FILTER_4K:
                            // 4K = files >= 3840 wide; we approximate by size > 2GB or title contains 4k/2160
                            return v.getTitle().toLowerCase(Locale.ROOT).matches(".*(?:4k|2160p|uhd).*")
                                    || v.getFileSizeBytes() > 2L * 1024 * 1024 * 1024;
                        case FILTER_LARGE:
                            return v.getFileSizeBytes() > 1024L * 1024 * 1024; // >1 GB
                        case FILTER_RECENT:
                            long oneWeekMs = 7L * 24 * 60 * 60 * 1000;
                            return (System.currentTimeMillis() - v.getLastModified()) < oneWeekMs;
                        default:
                            return true;
                    }
                })
                .collect(Collectors.toList());

        // Sort
        switch (s) {
            case SORT_NAME_ASC:      Collections.sort(result, (a, b) -> a.getTitle().compareToIgnoreCase(b.getTitle())); break;
            case SORT_NAME_DESC:     Collections.sort(result, (a, b) -> b.getTitle().compareToIgnoreCase(a.getTitle())); break;
            case SORT_DURATION_ASC:  Collections.sort(result, (a, b) -> Long.compare(a.getDurationMs(), b.getDurationMs())); break;
            case SORT_DURATION_DESC: Collections.sort(result, (a, b) -> Long.compare(b.getDurationMs(), a.getDurationMs())); break;
            case SORT_SIZE_ASC:      Collections.sort(result, (a, b) -> Long.compare(a.getFileSizeBytes(), b.getFileSizeBytes())); break;
            case SORT_SIZE_DESC:     Collections.sort(result, (a, b) -> Long.compare(b.getFileSizeBytes(), a.getFileSizeBytes())); break;
            case SORT_DATE_ASC:      Collections.sort(result, (a, b) -> Long.compare(a.getLastModified(), b.getLastModified())); break;
            default:                 Collections.sort(result, (a, b) -> Long.compare(b.getLastModified(), a.getLastModified())); break;
        }

        filteredVideos.setValue(result);
    }
}
