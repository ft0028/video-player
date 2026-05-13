package com.videoplayer.app.fragment;

import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.videoplayer.app.R;
import com.videoplayer.app.adapter.DownloadAdapter;
import com.videoplayer.app.download.DownloadManager;
import com.videoplayer.app.model.DownloadTask;
import com.videoplayer.app.util.StorageUtil;
import com.videoplayer.app.util.TimeUtil;
import com.videoplayer.app.viewmodel.DownloadViewModel;

/**
 * Downloads tab — replaces DownloadActivity as a proper Fragment.
 */
public class DownloadsFragment extends Fragment {

    private DownloadViewModel viewModel;
    private DownloadAdapter adapter;
    private TextView tvStorageUsed;
    private View tvEmpty;
    private final Handler handler = new Handler(Looper.getMainLooper());

    private final Runnable refreshRunnable = new Runnable() {
        @Override public void run() {
            viewModel.postRefresh();
            handler.postDelayed(this, 1000);
        }
    };

    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, ViewGroup container,
                             Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_downloads, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        viewModel = new ViewModelProvider(this,
                ViewModelProvider.AndroidViewModelFactory.getInstance(
                        requireActivity().getApplication()))
                .get(DownloadViewModel.class);

        tvStorageUsed = view.findViewById(R.id.tv_storage_used);
        tvEmpty = view.findViewById(R.id.tv_no_downloads);
        RecyclerView rv = view.findViewById(R.id.rv_downloads);

        DownloadManager dm = DownloadManager.getInstance(requireContext());
        adapter = new DownloadAdapter(new DownloadAdapter.DownloadActionListener() {
            @Override public void onPause(DownloadTask t)  { dm.pause(t.getId()); }
            @Override public void onResume(DownloadTask t) { dm.resume(t.getId()); }
            @Override public void onCancel(DownloadTask t) {
                dm.cancel(t.getId());
                viewModel.refresh();
            }
        });

        rv.setLayoutManager(new LinearLayoutManager(requireContext()));
        rv.setAdapter(adapter);
        rv.setHasFixedSize(false);

        viewModel.getTasks().observe(getViewLifecycleOwner(), tasks -> {
            adapter.submitList(tasks);
            tvEmpty.setVisibility(tasks == null || tasks.isEmpty() ? View.VISIBLE : View.GONE);
        });

        long bytes = StorageUtil.getDownloadFolderSize(requireContext());
        tvStorageUsed.setText(getString(R.string.storage_usage) + ": " + TimeUtil.formatSize(bytes));
        viewModel.refresh();
    }

    @Override
    public void onResume() {
        super.onResume();
        handler.post(refreshRunnable);
    }

    @Override
    public void onPause() {
        super.onPause();
        handler.removeCallbacks(refreshRunnable);
    }
}
