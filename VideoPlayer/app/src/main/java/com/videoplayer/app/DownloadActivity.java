package com.videoplayer.app;

import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.videoplayer.app.adapter.DownloadAdapter;
import com.videoplayer.app.download.DownloadManager;
import com.videoplayer.app.model.DownloadTask;
import com.videoplayer.app.util.StorageUtil;
import com.videoplayer.app.util.TimeUtil;
import com.videoplayer.app.viewmodel.DownloadViewModel;

/**
 * Shows all active and completed download tasks.
 */
public class DownloadActivity extends AppCompatActivity {

    private DownloadViewModel viewModel;
    private DownloadAdapter adapter;
    private TextView tvStorageUsed;
    private TextView tvEmpty;
    private final Handler handler = new Handler(Looper.getMainLooper());

    private final Runnable refreshRunnable = new Runnable() {
        @Override
        public void run() {
            viewModel.postRefresh();
            handler.postDelayed(this, 1000);
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_download);

        if (getSupportActionBar() != null) {
            getSupportActionBar().setTitle(R.string.downloads);
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
        }

        viewModel = new ViewModelProvider(this,
                ViewModelProvider.AndroidViewModelFactory.getInstance(getApplication()))
                .get(DownloadViewModel.class);

        tvStorageUsed = findViewById(R.id.tv_storage_used);
        tvEmpty = findViewById(R.id.tv_no_downloads);
        RecyclerView recyclerView = findViewById(R.id.rv_downloads);

        DownloadManager downloadManager = DownloadManager.getInstance(this);

        adapter = new DownloadAdapter(new DownloadAdapter.DownloadActionListener() {
            @Override public void onPause(DownloadTask task) { downloadManager.pause(task.getId()); }
            @Override public void onResume(DownloadTask task) { downloadManager.resume(task.getId()); }
            @Override public void onCancel(DownloadTask task) {
                downloadManager.cancel(task.getId());
                viewModel.refresh();
            }
        });

        recyclerView.setLayoutManager(new LinearLayoutManager(this));
        recyclerView.setAdapter(adapter);
        recyclerView.setHasFixedSize(false);

        viewModel.getTasks().observe(this, tasks -> {
            adapter.submitList(tasks);
            tvEmpty.setVisibility(tasks == null || tasks.isEmpty() ? View.VISIBLE : View.GONE);
        });

        long storageBytes = StorageUtil.getDownloadFolderSize(this);
        tvStorageUsed.setText(getString(R.string.storage_usage) + ": " + TimeUtil.formatSize(storageBytes));

        viewModel.refresh();
    }

    @Override
    protected void onResume() {
        super.onResume();
        handler.post(refreshRunnable);
    }

    @Override
    protected void onPause() {
        super.onPause();
        handler.removeCallbacks(refreshRunnable);
    }

    @Override
    public boolean onSupportNavigateUp() {
        onBackPressed();
        return true;
    }
}
