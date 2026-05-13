package com.videoplayer.app.adapter;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageButton;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.ListAdapter;
import androidx.recyclerview.widget.RecyclerView;

import com.videoplayer.app.R;
import com.videoplayer.app.model.DownloadTask;
import com.videoplayer.app.util.TimeUtil;

/**
 * RecyclerView adapter for download tasks.
 */
public class DownloadAdapter extends ListAdapter<DownloadTask, DownloadAdapter.DownloadViewHolder> {

    public interface DownloadActionListener {
        void onPause(DownloadTask task);
        void onResume(DownloadTask task);
        void onCancel(DownloadTask task);
    }

    private final DownloadActionListener listener;

    private static final DiffUtil.ItemCallback<DownloadTask> DIFF =
            new DiffUtil.ItemCallback<DownloadTask>() {
                @Override
                public boolean areItemsTheSame(@NonNull DownloadTask a, @NonNull DownloadTask b) {
                    return a.getId().equals(b.getId());
                }

                @Override
                public boolean areContentsTheSame(@NonNull DownloadTask a, @NonNull DownloadTask b) {
                    return a.getStatus() == b.getStatus()
                            && a.getDownloadedBytes() == b.getDownloadedBytes();
                }
            };

    public DownloadAdapter(DownloadActionListener listener) {
        super(DIFF);
        this.listener = listener;
    }

    @NonNull
    @Override
    public DownloadViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_download, parent, false);
        return new DownloadViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull DownloadViewHolder holder, int position) {
        holder.bind(getItem(position), listener);
    }

    static class DownloadViewHolder extends RecyclerView.ViewHolder {
        private final TextView titleView;
        private final TextView statusView;
        private final TextView speedView;
        private final ProgressBar progressBar;
        private final ImageButton btnPauseResume;
        private final ImageButton btnCancel;

        DownloadViewHolder(View itemView) {
            super(itemView);
            titleView = itemView.findViewById(R.id.tv_download_title);
            statusView = itemView.findViewById(R.id.tv_download_status);
            speedView = itemView.findViewById(R.id.tv_download_speed);
            progressBar = itemView.findViewById(R.id.progress_download);
            btnPauseResume = itemView.findViewById(R.id.btn_pause_resume);
            btnCancel = itemView.findViewById(R.id.btn_cancel);
        }

        void bind(DownloadTask task, DownloadActionListener listener) {
            titleView.setText(task.getTitle());

            int progress = task.getProgressPercent();
            progressBar.setProgress(progress);
            progressBar.setIndeterminate(task.getStatus() == DownloadTask.Status.DOWNLOADING
                    && task.getTotalBytes() <= 0);

            String statusText = task.getDownloadedBytes() > 0
                    ? TimeUtil.formatSize(task.getDownloadedBytes())
                    + (task.getTotalBytes() > 0 ? "/" + TimeUtil.formatSize(task.getTotalBytes()) : "")
                    : task.getStatus().name();
            statusView.setText(statusText);

            speedView.setText(task.getStatus() == DownloadTask.Status.DOWNLOADING && task.getSpeedBps() > 0
                    ? TimeUtil.formatSpeed(task.getSpeedBps()) : "");

            boolean canPauseResume = task.getStatus() == DownloadTask.Status.DOWNLOADING
                    || task.getStatus() == DownloadTask.Status.PAUSED;
            btnPauseResume.setVisibility(canPauseResume ? View.VISIBLE : View.GONE);
            btnPauseResume.setImageResource(
                    task.getStatus() == DownloadTask.Status.PAUSED
                            ? R.drawable.ic_play
                            : R.drawable.ic_pause);

            btnPauseResume.setOnClickListener(v -> {
                if (task.getStatus() == DownloadTask.Status.PAUSED) listener.onResume(task);
                else listener.onPause(task);
            });
            btnCancel.setOnClickListener(v -> listener.onCancel(task));
        }
    }
}
