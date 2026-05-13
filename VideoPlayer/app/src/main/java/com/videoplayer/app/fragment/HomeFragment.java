package com.videoplayer.app.fragment;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageButton;
import android.widget.PopupMenu;
import android.widget.TextView;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.chip.Chip;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.floatingactionbutton.FloatingActionButton;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;
import com.videoplayer.app.PlayerActivity;
import com.videoplayer.app.R;
import com.videoplayer.app.adapter.VideoAdapter;
import com.videoplayer.app.model.VideoItem;
import com.videoplayer.app.repository.VideoRepository;
import com.videoplayer.app.viewmodel.HomeViewModel;
// Note: HomeViewModel is in viewmodel package, imported correctly above

import java.util.ArrayList;
import java.util.List;

/**
 * Main library tab: NovaPlex-style dark theme, grid/list toggle,
 * sort menu, filter chips, and FAB for network streams.
 */
public class HomeFragment extends Fragment {

    private HomeViewModel viewModel;
    private VideoAdapter listAdapter;
    private VideoAdapter recentAdapter;
    private RecyclerView rvLocal;
    private RecyclerView rvRecent;
    private View sectionRecent;
    private View layoutEmpty;
    private View progressBar;
    private View tvPermissionMessage;
    private View btnGrantPermission;
    private TextView tvVideoCount;
    private ImageButton btnToggleView;
    private ImageButton btnSort;

    private boolean isGrid = false;

    private final ActivityResultLauncher<String[]> permLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestMultiplePermissions(),
                    result -> {
                        boolean granted = Boolean.TRUE.equals(
                                result.get(Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                                        ? Manifest.permission.READ_MEDIA_VIDEO
                                        : Manifest.permission.READ_EXTERNAL_STORAGE));
                        if (granted) {
                            viewModel.loadVideos();
                            tvPermissionMessage.setVisibility(View.GONE);
                            btnGrantPermission.setVisibility(View.GONE);
                        } else {
                            tvPermissionMessage.setVisibility(View.VISIBLE);
                            btnGrantPermission.setVisibility(View.VISIBLE);
                        }
                    });

    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, ViewGroup container,
                             Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_home, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        viewModel = new ViewModelProvider(this,
                ViewModelProvider.AndroidViewModelFactory.getInstance(
                        requireActivity().getApplication()))
                .get(HomeViewModel.class);

        bindViews(view);
        setupRecyclerViews();
        setupSearch(view);
        setupChips(view);
        setupObservers();
        setupFab(view);
        checkPermissions();

        btnGrantPermission.setOnClickListener(v -> requestStoragePermission());
    }

    @Override
    public void onResume() {
        super.onResume();
        viewModel.refreshRecents();
    }

    private void bindViews(View v) {
        rvLocal           = v.findViewById(R.id.rv_local_videos);
        rvRecent          = v.findViewById(R.id.rv_recent_videos);
        sectionRecent     = v.findViewById(R.id.section_recent);
        layoutEmpty       = v.findViewById(R.id.layout_empty);
        progressBar       = v.findViewById(R.id.progress_bar);
        tvPermissionMessage  = v.findViewById(R.id.tv_permission_message);
        btnGrantPermission   = v.findViewById(R.id.btn_grant_permission);
        tvVideoCount      = v.findViewById(R.id.tv_video_count);
        btnToggleView     = v.findViewById(R.id.btn_toggle_view);
        btnSort           = v.findViewById(R.id.btn_sort);

        // Post-layout: measure top bar and set top padding on scroll view
        v.post(() -> {
            View topBar = v.findViewById(R.id.top_bar);
            View scrollContent = v.findViewById(R.id.scroll_content);
            if (topBar != null && scrollContent != null) {
                scrollContent.setPadding(0, topBar.getHeight(), 0, 0);
            }
        });

        btnToggleView.setOnClickListener(b -> toggleViewMode());
        btnSort.setOnClickListener(b -> showSortMenu());
    }

    private void setupRecyclerViews() {
        listAdapter = new VideoAdapter(new VideoAdapter.OnVideoClickListener() {
            @Override public void onVideoClick(VideoItem item) { openPlayer(item); }
            @Override public void onVideoLongClick(VideoItem item) {}
        });

        recentAdapter = new VideoAdapter(new VideoAdapter.OnVideoClickListener() {
            @Override public void onVideoClick(VideoItem item) { openPlayer(item); }
            @Override public void onVideoLongClick(VideoItem item) {}
        });

        applyLayoutManager();

        rvRecent.setLayoutManager(
                new LinearLayoutManager(requireContext(), LinearLayoutManager.HORIZONTAL, false));
        rvRecent.setAdapter(recentAdapter);
        rvRecent.setHasFixedSize(false);
    }

    private void applyLayoutManager() {
        if (isGrid) {
            rvLocal.setLayoutManager(new GridLayoutManager(requireContext(), 2));
        } else {
            rvLocal.setLayoutManager(new LinearLayoutManager(requireContext()));
        }
        listAdapter.setGridMode(isGrid);
        rvLocal.setAdapter(listAdapter);
    }

    private void toggleViewMode() {
        isGrid = !isGrid;
        btnToggleView.setImageResource(isGrid ? R.drawable.ic_list_view : R.drawable.ic_grid_view);
        applyLayoutManager();
        // Re-submit current list
        listAdapter.notifyDataSetChanged();
    }

    private void showSortMenu() {
        PopupMenu popup = new PopupMenu(requireContext(), btnSort);
        popup.getMenu().add(0, 0, 0, getString(R.string.sort_name_asc));
        popup.getMenu().add(0, 1, 1, getString(R.string.sort_name_desc));
        popup.getMenu().add(0, 2, 2, getString(R.string.sort_duration_asc));
        popup.getMenu().add(0, 3, 3, getString(R.string.sort_duration_desc));
        popup.getMenu().add(0, 4, 4, getString(R.string.sort_size_asc));
        popup.getMenu().add(0, 5, 5, getString(R.string.sort_size_desc));
        popup.getMenu().add(0, 6, 6, getString(R.string.sort_date_asc));
        popup.getMenu().add(0, 7, 7, getString(R.string.sort_date_desc));
        popup.setOnMenuItemClickListener(item -> {
            viewModel.setSortMode(item.getItemId());
            return true;
        });
        popup.show();
    }

    private void setupSearch(View v) {
        TextInputEditText etSearch = v.findViewById(R.id.et_search);
        etSearch.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int st, int c, int a) {}
            @Override public void onTextChanged(CharSequence s, int st, int b, int c) {
                viewModel.setSearchQuery(s.toString());
            }
            @Override public void afterTextChanged(Editable s) {}
        });
    }

    private void setupChips(View v) {
        Chip chipAll    = v.findViewById(R.id.chip_all);
        Chip chip4k     = v.findViewById(R.id.chip_4k);
        Chip chipLarge  = v.findViewById(R.id.chip_large);
        Chip chipRecent = v.findViewById(R.id.chip_recent);

        chipAll.setOnClickListener(c    -> viewModel.setFilter(HomeViewModel.FILTER_ALL));
        chip4k.setOnClickListener(c     -> viewModel.setFilter(HomeViewModel.FILTER_4K));
        chipLarge.setOnClickListener(c  -> viewModel.setFilter(HomeViewModel.FILTER_LARGE));
        chipRecent.setOnClickListener(c -> viewModel.setFilter(HomeViewModel.FILTER_RECENT));

        // Keep chips in sync with viewModel
        viewModel.getFilter().observe(getViewLifecycleOwner(), filter -> {
            chipAll.setChecked(HomeViewModel.FILTER_ALL.equals(filter));
            chip4k.setChecked(HomeViewModel.FILTER_4K.equals(filter));
            chipLarge.setChecked(HomeViewModel.FILTER_LARGE.equals(filter));
            chipRecent.setChecked(HomeViewModel.FILTER_RECENT.equals(filter));
        });
    }

    private void setupObservers() {
        viewModel.getFilteredVideos().observe(getViewLifecycleOwner(), videos -> {
            List<VideoItem> list = videos != null ? videos : new ArrayList<>();
            listAdapter.submitList(new ArrayList<>(list));
            layoutEmpty.setVisibility(list.isEmpty() ? View.VISIBLE : View.GONE);
            String countLabel = getString(R.string.local_videos) + " (" + list.size() + ")";
            tvVideoCount.setText(countLabel);
        });

        viewModel.getRecentVideos().observe(getViewLifecycleOwner(), videos -> {
            recentAdapter.submitList(videos);
            sectionRecent.setVisibility(
                    videos != null && !videos.isEmpty() ? View.VISIBLE : View.GONE);
        });

        viewModel.isLoading().observe(getViewLifecycleOwner(), loading ->
                progressBar.setVisibility(loading ? View.VISIBLE : View.GONE));
    }

    private void setupFab(View v) {
        FloatingActionButton fab = v.findViewById(R.id.fab_stream);
        fab.setOnClickListener(b -> showNetworkStreamDialog());
    }

    private void showNetworkStreamDialog() {
        View dialogView = LayoutInflater.from(requireContext())
                .inflate(R.layout.dialog_network_stream, null);
        TextInputEditText etUrl = dialogView.findViewById(R.id.et_stream_url);

        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(getString(R.string.open_network_stream))
                .setView(dialogView)
                .setPositiveButton(getString(R.string.play_stream), (d, w) -> {
                    String url = etUrl.getText() != null ? etUrl.getText().toString().trim() : "";
                    if (TextUtils.isEmpty(url) ||
                            (!url.startsWith("http://") && !url.startsWith("https://"))) {
                        etUrl.setError(getString(R.string.invalid_url));
                        return;
                    }
                    VideoItem item = VideoRepository.getInstance().buildNetworkVideo(url);
                    openPlayer(item);
                })
                .setNegativeButton(getString(R.string.cancel), null)
                .show();
    }

    private void openPlayer(VideoItem item) {
        VideoRepository.getInstance().addToRecent(item);
        Intent intent = new Intent(requireContext(), PlayerActivity.class);
        intent.putExtra(PlayerActivity.EXTRA_VIDEO_URI,   item.getUri().toString());
        intent.putExtra(PlayerActivity.EXTRA_VIDEO_TITLE, item.getTitle());
        intent.putExtra(PlayerActivity.EXTRA_VIDEO_ID,    item.getId());
        intent.putExtra(PlayerActivity.EXTRA_RESUME_MS,   item.getResumePositionMs());
        startActivity(intent);
    }

    private void checkPermissions() {
        if (hasStoragePermission()) {
            viewModel.loadVideos();
        } else {
            requestStoragePermission();
        }
    }

    private void requestStoragePermission() {
        String[] perms = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                ? new String[]{Manifest.permission.READ_MEDIA_VIDEO}
                : new String[]{Manifest.permission.READ_EXTERNAL_STORAGE};
        permLauncher.launch(perms);
    }

    private boolean hasStoragePermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            return ContextCompat.checkSelfPermission(requireContext(),
                    Manifest.permission.READ_MEDIA_VIDEO) == PackageManager.PERMISSION_GRANTED;
        }
        return ContextCompat.checkSelfPermission(requireContext(),
                Manifest.permission.READ_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED;
    }
}
