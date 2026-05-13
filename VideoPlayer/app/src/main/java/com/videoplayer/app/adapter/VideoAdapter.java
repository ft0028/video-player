package com.videoplayer.app.adapter;

import android.graphics.Bitmap;
import android.media.ThumbnailUtils;
import android.os.Handler;
import android.os.Looper;
import android.provider.MediaStore;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.ListAdapter;
import androidx.recyclerview.widget.RecyclerView;

import com.videoplayer.app.R;
import com.videoplayer.app.model.VideoItem;
import com.videoplayer.app.util.TimeUtil;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Single adapter supporting both list and grid view modes.
 * Grid mode inflates item_video_grid.xml; list mode inflates item_video_list.xml.
 */
public class VideoAdapter extends ListAdapter<VideoItem, VideoAdapter.VideoViewHolder> {

    public interface OnVideoClickListener {
        void onVideoClick(VideoItem item);
        void onVideoLongClick(VideoItem item);
    }

    private static final int VIEW_LIST = 0;
    private static final int VIEW_GRID = 1;

    private final OnVideoClickListener listener;
    private boolean isGrid = false;

    private static final ExecutorService thumbExecutor = Executors.newFixedThreadPool(3);
    private static final Handler mainHandler = new Handler(Looper.getMainLooper());

    private static final DiffUtil.ItemCallback<VideoItem> DIFF_CALLBACK =
            new DiffUtil.ItemCallback<VideoItem>() {
                @Override
                public boolean areItemsTheSame(@NonNull VideoItem a, @NonNull VideoItem b) {
                    return a.getId().equals(b.getId());
                }
                @Override
                public boolean areContentsTheSame(@NonNull VideoItem a, @NonNull VideoItem b) {
                    return a.getId().equals(b.getId())
                            && a.getResumePositionMs() == b.getResumePositionMs();
                }
            };

    public VideoAdapter(OnVideoClickListener listener) {
        super(DIFF_CALLBACK);
        this.listener = listener;
        setHasStableIds(true);
    }

    public void setGridMode(boolean grid) {
        if (this.isGrid != grid) {
            this.isGrid = grid;
            notifyDataSetChanged();
        }
    }

    @Override
    public int getItemViewType(int position) {
        return isGrid ? VIEW_GRID : VIEW_LIST;
    }

    @Override
    public long getItemId(int position) {
        return getItem(position).getId().hashCode();
    }

    @NonNull
    @Override
    public VideoViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        int layout = viewType == VIEW_GRID ? R.layout.item_video_grid : R.layout.item_video_list;
        View view = LayoutInflater.from(parent.getContext()).inflate(layout, parent, false);
        return new VideoViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull VideoViewHolder holder, int position) {
        holder.bind(getItem(position), listener, isGrid);
    }

    static class VideoViewHolder extends RecyclerView.ViewHolder {
        private final TextView  tvTitle;
        private final TextView  tvDuration;
        private final TextView  tvSize;
        private final TextView  tvDurationBadge;
        private final ImageView ivThumbnail;
        private final ImageView ivPlaceholder;
        private final View      resumeIndicator;

        VideoViewHolder(View v) {
            super(v);
            tvTitle          = v.findViewById(R.id.tv_title);
            tvDuration       = v.findViewById(R.id.tv_duration);
            tvSize           = v.findViewById(R.id.tv_size);
            tvDurationBadge  = v.findViewById(R.id.tv_duration_badge);
            ivThumbnail      = v.findViewById(R.id.iv_thumbnail);
            ivPlaceholder    = v.findViewById(R.id.iv_thumb_placeholder);
            resumeIndicator  = v.findViewById(R.id.view_resume_indicator);
        }

        void bind(VideoItem item, OnVideoClickListener listener, boolean grid) {
            tvTitle.setText(item.getTitle());

            String dur = item.getDurationMs() > 0 ? TimeUtil.formatDuration(item.getDurationMs()) : "";
            String sz  = item.getFileSizeBytes() > 0 ? TimeUtil.formatSize(item.getFileSizeBytes()) : "";

            if (tvDuration != null) tvDuration.setText(dur);
            if (tvSize != null)     tvSize.setText(sz);
            if (tvDurationBadge != null) {
                tvDurationBadge.setText(dur);
                tvDurationBadge.setVisibility(dur.isEmpty() ? View.GONE : View.VISIBLE);
            }

            if (resumeIndicator != null) {
                resumeIndicator.setVisibility(item.getResumePositionMs() > 0 ? View.VISIBLE : View.GONE);
            }

            // Async thumbnail for LOCAL videos
            if (ivThumbnail != null) {
                ivThumbnail.setImageBitmap(null);
                if (ivPlaceholder != null) ivPlaceholder.setVisibility(View.VISIBLE);

                if (!item.isNetwork()) {
                    String uriStr = item.getUri().toString();
                    thumbExecutor.execute(() -> {
                        Bitmap bmp = null;
                        try {
                            bmp = ThumbnailUtils.createVideoThumbnail(
                                    uriStr.startsWith("file://") ? uriStr.substring(7) : uriStr,
                                    MediaStore.Images.Thumbnails.MINI_KIND);
                        } catch (Exception ignored) {}
                        final Bitmap finalBmp = bmp;
                        mainHandler.post(() -> {
                            if (finalBmp != null) {
                                ivThumbnail.setImageBitmap(finalBmp);
                                if (ivPlaceholder != null) ivPlaceholder.setVisibility(View.GONE);
                            }
                        });
                    });
                }
            }

            itemView.setOnClickListener(v -> listener.onVideoClick(item));
            itemView.setOnLongClickListener(v -> { listener.onVideoLongClick(item); return true; });
        }
    }
}
