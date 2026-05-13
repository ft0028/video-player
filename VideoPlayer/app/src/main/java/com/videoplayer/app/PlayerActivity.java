package com.videoplayer.app;

import android.app.PictureInPictureParams;
import android.content.Intent;
import android.content.res.Configuration;
import android.media.AudioManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.Rational;
import android.view.View;
import android.view.WindowManager;
import android.widget.ImageButton;
import android.widget.PopupMenu;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.OptIn;
import androidx.appcompat.app.AppCompatActivity;
import androidx.lifecycle.ViewModelProvider;
import androidx.media3.common.Player;
import androidx.media3.common.Tracks;
import androidx.media3.common.util.UnstableApi;
import androidx.media3.exoplayer.ExoPlayer;
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector;
import androidx.media3.ui.AspectRatioFrameLayout;
import androidx.media3.ui.PlayerView;

import com.videoplayer.app.download.DownloadManager;
import com.videoplayer.app.model.VideoItem;
import com.videoplayer.app.player.GestureController;
import com.videoplayer.app.player.PlayerManager;
import com.videoplayer.app.util.PreferenceUtil;
import com.videoplayer.app.util.TimeUtil;
import com.videoplayer.app.viewmodel.PlayerViewModel;

/**
 * Pro-level full-screen video player:
 *  - All containers: MKV, MP4, WebM, AVI, FLV, TS, MOV, HLS, DASH
 *  - Software decoder fallback via DefaultRenderersFactory
 *  - NovaPlex-themed controls (orange accent, gradient scrims)
 *  - Gesture controls: swipe-seek, brightness, volume; double-tap ±10s
 *  - PiP, background playback, subtitle/audio track selection
 *  - Aspect ratio cycling, playback speed menu
 */
@OptIn(markerClass = UnstableApi.class)
public class PlayerActivity extends AppCompatActivity {

    public static final String EXTRA_VIDEO_URI   = "video_uri";
    public static final String EXTRA_VIDEO_TITLE = "video_title";
    public static final String EXTRA_VIDEO_ID    = "video_id";
    public static final String EXTRA_RESUME_MS   = "resume_ms";

    private PlayerViewModel  viewModel;
    private PlayerManager    playerManager;
    private ExoPlayer        player;
    private GestureController gestureController;

    private PlayerView   playerView;
    private View         controlsContainer;
    private View         lockOverlay;
    private View         gestureOverlay;
    private View         bufferIndicator;
    private ImageButton  btnPlayPause;
    private ImageButton  btnReplay10;
    private ImageButton  btnForward10;
    private ImageButton  btnLock;
    private ImageButton  btnUnlock;
    private ImageButton  btnSpeed;
    private ImageButton  btnSubtitles;
    private ImageButton  btnAudio;
    private ImageButton  btnPip;
    private ImageButton  btnDownload;
    private ImageButton  btnBack;
    private ImageButton  btnAspect;
    private SeekBar      seekBar;
    private TextView     tvCurrentTime;
    private TextView     tvTotalTime;
    private TextView     tvTitle;
    private TextView     tvGestureHint;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private static final long CONTROLS_HIDE_DELAY_MS    = 3500;
    private static final long PROGRESS_UPDATE_INTERVAL  = 500;

    private String  videoId;
    private String  videoUri;
    private boolean isUserSeeking = false;
    private int     aspectMode    = AspectRatioFrameLayout.RESIZE_MODE_FIT;

    private final Runnable hideControlsRunnable = () -> {
        if (!Boolean.TRUE.equals(viewModel.isLocked().getValue())) {
            viewModel.setControlsVisible(false);
        }
    };

    private final Runnable progressRunnable = new Runnable() {
        @Override public void run() {
            if (player != null && !isUserSeeking) {
                long pos = player.getCurrentPosition();
                long dur = player.getDuration();
                if (dur > 0) {
                    seekBar.setMax((int) dur);
                    seekBar.setProgress((int) pos);
                    seekBar.setSecondaryProgress((int) player.getBufferedPosition());
                    tvCurrentTime.setText(TimeUtil.formatDuration(pos));
                    tvTotalTime.setText(TimeUtil.formatDuration(dur));
                }
            }
            handler.postDelayed(this, PROGRESS_UPDATE_INTERVAL);
        }
    };

    // ─────────────────────────────────────────────────────────────────────────

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        hideSystemUI();
        setContentView(R.layout.activity_player);

        viewModel = new ViewModelProvider(this,
                ViewModelProvider.AndroidViewModelFactory.getInstance(getApplication()))
                .get(PlayerViewModel.class);

        extractIntentData();
        bindViews();
        setupPlayer();
        setupControls();
        setupGestures();
        setupObservers();
        scheduleHideControls();
        handler.post(progressRunnable);
    }

    // ── Intent ────────────────────────────────────────────────────────────────

    private void extractIntentData() {
        Intent intent = getIntent();
        videoUri = intent.getStringExtra(EXTRA_VIDEO_URI);
        videoId  = intent.getStringExtra(EXTRA_VIDEO_ID);
        String title = intent.getStringExtra(EXTRA_VIDEO_TITLE);

        if (videoUri == null && intent.getData() != null) {
            videoUri = intent.getData().toString();
            videoId  = videoUri;
            title    = intent.getData().getLastPathSegment();
        }

        viewModel.setCurrentVideo(new VideoItem(
                videoId != null ? videoId : "",
                title != null ? title : "",
                Uri.parse(videoUri != null ? videoUri : ""),
                VideoItem.Type.LOCAL, 0, 0, 0));
    }

    // ── Views ─────────────────────────────────────────────────────────────────

    private void bindViews() {
        playerView        = findViewById(R.id.player_view);
        controlsContainer = findViewById(R.id.controls_container);
        lockOverlay       = findViewById(R.id.lock_overlay);
        gestureOverlay    = findViewById(R.id.gesture_overlay);
        bufferIndicator   = findViewById(R.id.buffer_indicator);
        btnPlayPause      = findViewById(R.id.btn_play_pause);
        btnReplay10       = findViewById(R.id.btn_replay10);
        btnForward10      = findViewById(R.id.btn_forward10);
        btnLock           = findViewById(R.id.btn_lock);
        btnUnlock         = findViewById(R.id.btn_unlock);
        btnSpeed          = findViewById(R.id.btn_speed);
        btnSubtitles      = findViewById(R.id.btn_subtitles);
        btnAudio          = findViewById(R.id.btn_audio);
        btnPip            = findViewById(R.id.btn_pip);
        btnDownload       = findViewById(R.id.btn_download);
        btnBack           = findViewById(R.id.btn_back);
        btnAspect         = findViewById(R.id.btn_aspect);
        seekBar           = findViewById(R.id.seek_bar);
        tvCurrentTime     = findViewById(R.id.tv_current_time);
        tvTotalTime       = findViewById(R.id.tv_total_time);
        tvTitle           = findViewById(R.id.tv_title);
        tvGestureHint     = findViewById(R.id.tv_gesture_hint);

        playerView.setResizeMode(aspectMode);
        playerView.setUseController(false);

        if (tvTitle != null && viewModel.getCurrentVideo() != null) {
            tvTitle.setText(viewModel.getCurrentVideo().getTitle());
        }
    }

    // ── Player ────────────────────────────────────────────────────────────────

    private void setupPlayer() {
        playerManager = new PlayerManager(this);
        player = playerManager.buildPlayer();
        playerView.setPlayer(player);

        long resumeMs = PreferenceUtil.getResumePosition(this, videoId != null ? videoId : "");
        if (videoUri != null) playerManager.prepareMedia(Uri.parse(videoUri), resumeMs);

        player.addListener(new Player.Listener() {
            @Override
            public void onPlaybackStateChanged(int state) {
                boolean buffering = state == Player.STATE_BUFFERING;
                bufferIndicator.setVisibility(buffering ? View.VISIBLE : View.GONE);
                if (state == Player.STATE_ENDED) {
                    viewModel.saveResumePosition(0);
                    showControls();
                }
            }

            @Override
            public void onIsPlayingChanged(boolean isPlaying) {
                btnPlayPause.setImageResource(isPlaying ? R.drawable.ic_pause : R.drawable.ic_play);
                if (isPlaying) scheduleHideControls();
            }

            @Override
            public void onTracksChanged(@NonNull Tracks tracks) {
                boolean hasSub   = tracks.isTypeSupported(androidx.media3.common.C.TRACK_TYPE_TEXT);
                boolean hasAudio = tracks.isTypeSupported(androidx.media3.common.C.TRACK_TYPE_AUDIO);
                btnSubtitles.setAlpha(hasSub ? 1f : 0.4f);
                btnAudio.setAlpha(hasAudio && hasMultipleAudioTracks(tracks) ? 1f : 0.4f);
            }
        });
    }

    private boolean hasMultipleAudioTracks(Tracks tracks) {
        int count = 0;
        for (int i = 0; i < tracks.getGroups().size(); i++) {
            if (tracks.getGroups().get(i).getType() == androidx.media3.common.C.TRACK_TYPE_AUDIO) count++;
        }
        return count > 1;
    }

    // ── Controls ──────────────────────────────────────────────────────────────

    private void setupControls() {
        btnBack.setOnClickListener(v -> onBackPressed());

        btnPlayPause.setOnClickListener(v -> {
            if (player.isPlaying()) player.pause(); else player.play();
            scheduleHideControls();
        });

        btnReplay10.setOnClickListener(v -> {
            player.seekTo(Math.max(0, player.getCurrentPosition() - 10_000));
            showGestureHint("−10s");
            scheduleHideControls();
        });

        btnForward10.setOnClickListener(v -> {
            player.seekTo(Math.min(player.getDuration(), player.getCurrentPosition() + 10_000));
            showGestureHint("+10s");
            scheduleHideControls();
        });

        btnLock.setOnClickListener(v -> viewModel.toggleLock());
        if (btnUnlock != null) btnUnlock.setOnClickListener(v -> viewModel.toggleLock());

        btnSpeed.setOnClickListener(v -> showSpeedMenu());
        btnSubtitles.setOnClickListener(v -> showSubtitleMenu());
        btnAudio.setOnClickListener(v -> showAudioMenu());
        btnPip.setOnClickListener(v -> enterPip());

        btnAspect.setOnClickListener(v -> cycleAspectRatio());

        btnDownload.setOnClickListener(v -> {
            if (videoUri == null) return;
            VideoItem cur = viewModel.getCurrentVideo();
            String title = cur != null ? cur.getTitle() : "video";
            String dest = com.videoplayer.app.util.StorageUtil.getDefaultDownloadDir(this)
                    .getAbsolutePath() + "/" + title + ".mp4";
            DownloadManager.getInstance(this).enqueue(videoUri, title, dest);
            Toast.makeText(this, R.string.downloading, Toast.LENGTH_SHORT).show();
        });

        seekBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar b, int p, boolean user) {
                if (user) tvCurrentTime.setText(TimeUtil.formatDuration(p));
            }
            @Override public void onStartTrackingTouch(SeekBar b) {
                isUserSeeking = true;
                handler.removeCallbacks(hideControlsRunnable);
            }
            @Override public void onStopTrackingTouch(SeekBar b) {
                isUserSeeking = false;
                player.seekTo(b.getProgress());
                scheduleHideControls();
            }
        });
    }

    private void cycleAspectRatio() {
        int[] modes = {
                AspectRatioFrameLayout.RESIZE_MODE_FIT,
                AspectRatioFrameLayout.RESIZE_MODE_ZOOM,
                AspectRatioFrameLayout.RESIZE_MODE_FILL
        };
        String[] labels = { getString(R.string.aspect_fit), getString(R.string.aspect_crop), getString(R.string.aspect_stretch) };
        int next = 0;
        for (int i = 0; i < modes.length; i++) {
            if (modes[i] == aspectMode) { next = (i + 1) % modes.length; break; }
        }
        aspectMode = modes[next];
        playerView.setResizeMode(aspectMode);
        showGestureHint(labels[next]);
    }

    // ── Gestures ──────────────────────────────────────────────────────────────

    private void setupGestures() {
        WindowManager.LayoutParams lp =
                (WindowManager.LayoutParams) getWindow().getDecorView().getLayoutParams();
        AudioManager audio = (AudioManager) getSystemService(AUDIO_SERVICE);

        gestureController = new GestureController(this, gestureOverlay, lp,
                new GestureController.GestureListener() {
                    @Override public void onShowControls()  { toggleControls(); }
                    @Override public void onHideControls()  { hideControls(); }

                    @Override public void onSeekDelta(long deltaMs) {
                        if (Boolean.TRUE.equals(viewModel.isLocked().getValue())) return;
                        long np = Math.max(0, Math.min(player.getDuration(),
                                player.getCurrentPosition() + deltaMs));
                        player.seekTo(np);
                        showGestureHint((deltaMs >= 0 ? "+" : "") + deltaMs / 1000 + "s");
                    }

                    @Override public void onBrightnessChange(float fraction) {
                        if (Boolean.TRUE.equals(viewModel.isLocked().getValue())) return;
                        gestureController.setBrightness(fraction, getWindowManager());
                        float b = getWindow().getAttributes().screenBrightness;
                        showGestureHint("☀ " + Math.round(Math.max(0, b) * 100) + "%");
                    }

                    @Override public void onVolumeChange(float fraction) {
                        if (Boolean.TRUE.equals(viewModel.isLocked().getValue())) return;
                        gestureController.setVolume(fraction, audio);
                        int v   = audio.getStreamVolume(AudioManager.STREAM_MUSIC);
                        int max = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC);
                        showGestureHint("🔊 " + (max > 0 ? v * 100 / max : 0) + "%");
                    }

                    @Override public void onDoubleTapLeft() {
                        if (Boolean.TRUE.equals(viewModel.isLocked().getValue())) return;
                        player.seekTo(Math.max(0, player.getCurrentPosition() - 10_000));
                        showGestureHint("−10s");
                    }

                    @Override public void onDoubleTapRight() {
                        if (Boolean.TRUE.equals(viewModel.isLocked().getValue())) return;
                        player.seekTo(Math.min(player.getDuration(), player.getCurrentPosition() + 10_000));
                        showGestureHint("+10s");
                    }
                });
        gestureOverlay.setOnTouchListener(gestureController);
    }

    // ── Observers ─────────────────────────────────────────────────────────────

    private void setupObservers() {
        viewModel.areControlsVisible().observe(this, visible -> {
            controlsContainer.setVisibility(visible ? View.VISIBLE : View.GONE);
        });

        viewModel.isLocked().observe(this, locked -> {
            btnLock.setImageResource(locked ? R.drawable.ic_lock : R.drawable.ic_lock_open);
            lockOverlay.setVisibility(locked ? View.VISIBLE : View.GONE);
            // When locked, hide the main controls
            if (locked) controlsContainer.setVisibility(View.GONE);
        });

        viewModel.getPlaybackSpeed().observe(this, speed -> {
            if (player != null) playerManager.setPlaybackSpeed(speed);
        });
    }

    // ── Speed / Subtitle / Audio menus ───────────────────────────────────────

    private void showSpeedMenu() {
        PopupMenu popup = new PopupMenu(this, btnSpeed);
        float[] speeds = {0.25f, 0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 1.75f, 2.0f, 3.0f};
        Float cur = viewModel.getPlaybackSpeed().getValue();
        for (float s : speeds) {
            String label = s + "x" + (cur != null && cur == s ? " ✓" : "");
            popup.getMenu().add(label);
        }
        popup.setOnMenuItemClickListener(item -> {
            String t = item.getTitle().toString().replace(" ✓", "").replace("x", "").trim();
            try { viewModel.setPlaybackSpeed(Float.parseFloat(t)); } catch (NumberFormatException ignored) {}
            return true;
        });
        popup.show();
    }

    private void showSubtitleMenu() {
        if (player == null) return;
        PopupMenu popup = new PopupMenu(this, btnSubtitles);
        popup.getMenu().add(0, -1, 0, getString(R.string.off));
        Tracks tracks = player.getCurrentTracks();
        int idx = 1;
        for (int g = 0; g < tracks.getGroups().size(); g++) {
            Tracks.Group group = tracks.getGroups().get(g);
            if (group.getType() == androidx.media3.common.C.TRACK_TYPE_TEXT) {
                for (int t = 0; t < group.length; t++) {
                    androidx.media3.common.Format fmt = group.getTrackFormat(t);
                    String label = fmt.language != null ? fmt.language : "Track " + idx;
                    popup.getMenu().add(0, idx++, idx, label);
                }
            }
        }
        popup.setOnMenuItemClickListener(item -> {
            DefaultTrackSelector sel = (DefaultTrackSelector)
                    ((ExoPlayer) player).getTrackSelector();
            if (sel == null) return true;
            if (item.getItemId() == -1) {
                sel.setParameters(sel.buildUponParameters()
                        .setTrackTypeDisabled(androidx.media3.common.C.TRACK_TYPE_TEXT, true).build());
            } else {
                sel.setParameters(sel.buildUponParameters()
                        .setTrackTypeDisabled(androidx.media3.common.C.TRACK_TYPE_TEXT, false)
                        .setPreferredTextLanguage(item.getTitle().toString()).build());
            }
            return true;
        });
        popup.show();
    }

    private void showAudioMenu() {
        if (player == null) return;
        PopupMenu popup = new PopupMenu(this, btnAudio);
        Tracks tracks = player.getCurrentTracks();
        int idx = 0;
        for (int g = 0; g < tracks.getGroups().size(); g++) {
            Tracks.Group group = tracks.getGroups().get(g);
            if (group.getType() == androidx.media3.common.C.TRACK_TYPE_AUDIO) {
                for (int t = 0; t < group.length; t++) {
                    androidx.media3.common.Format fmt = group.getTrackFormat(t);
                    String label = (fmt.language != null ? fmt.language : "Audio " + idx)
                            + (fmt.channelCount > 0 ? " (" + fmt.channelCount + "ch)" : "");
                    popup.getMenu().add(label);
                    idx++;
                }
            }
        }
        if (idx == 0) { Toast.makeText(this, "Single audio track", Toast.LENGTH_SHORT).show(); return; }
        popup.setOnMenuItemClickListener(item -> {
            DefaultTrackSelector sel = (DefaultTrackSelector)
                    ((ExoPlayer) player).getTrackSelector();
            if (sel != null) sel.setParameters(sel.buildUponParameters()
                    .setPreferredAudioLanguage(item.getTitle().toString().split(" \\(")[0]).build());
            return true;
        });
        popup.show();
    }

    // ── PiP ──────────────────────────────────────────────────────────────────

    private void enterPip() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            enterPictureInPictureMode(new PictureInPictureParams.Builder()
                    .setAspectRatio(new Rational(16, 9)).build());
        }
    }

    @Override
    public void onPictureInPictureModeChanged(boolean inPip, @NonNull Configuration config) {
        super.onPictureInPictureModeChanged(inPip, config);
        controlsContainer.setVisibility(inPip ? View.GONE : View.VISIBLE);
        gestureOverlay.setVisibility(inPip ? View.GONE : View.VISIBLE);
        lockOverlay.setVisibility(View.GONE);
    }

    @Override
    protected void onUserLeaveHint() {
        super.onUserLeaveHint();
        if (PreferenceUtil.isBackgroundPlaybackEnabled(this) && player != null && player.isPlaying()) {
            enterPip();
        }
    }

    // ── Control visibility helpers ────────────────────────────────────────────

    private void toggleControls() {
        boolean locked = Boolean.TRUE.equals(viewModel.isLocked().getValue());
        if (locked) {
            // Only flash the lock icon briefly
            lockOverlay.setVisibility(View.VISIBLE);
            handler.postDelayed(() -> {
                if (Boolean.TRUE.equals(viewModel.isLocked().getValue())) {
                    lockOverlay.setVisibility(View.VISIBLE);
                }
            }, 2000);
            return;
        }
        if (Boolean.TRUE.equals(viewModel.areControlsVisible().getValue())) hideControls();
        else showControls();
    }

    private void showControls() {
        viewModel.setControlsVisible(true);
        scheduleHideControls();
    }

    private void hideControls() {
        if (!Boolean.TRUE.equals(viewModel.isLocked().getValue()))
            viewModel.setControlsVisible(false);
    }

    private void scheduleHideControls() {
        handler.removeCallbacks(hideControlsRunnable);
        handler.postDelayed(hideControlsRunnable, CONTROLS_HIDE_DELAY_MS);
    }

    private void showGestureHint(String text) {
        tvGestureHint.setText(text);
        tvGestureHint.setVisibility(View.VISIBLE);
        handler.removeCallbacksAndMessages(tvGestureHint);
        handler.postDelayed(() -> tvGestureHint.setVisibility(View.GONE), 800);
    }

    // ── System UI ─────────────────────────────────────────────────────────────

    @SuppressWarnings("deprecation")
    private void hideSystemUI() {
        getWindow().getDecorView().setSystemUiVisibility(
                View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
              | View.SYSTEM_UI_FLAG_LAYOUT_STABLE
              | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
              | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
              | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
              | View.SYSTEM_UI_FLAG_FULLSCREEN);
    }

    // ── Lifecycle ─────────────────────────────────────────────────────────────

    @Override
    protected void onPause() {
        super.onPause();
        if (player != null) {
            viewModel.saveResumePosition(player.getCurrentPosition());
            if (!isInPictureInPictureMode()) player.pause();
        }
    }

    @Override
    protected void onStop() {
        super.onStop();
        handler.removeCallbacks(progressRunnable);
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        handler.removeCallbacksAndMessages(null);
        if (player != null) {
            viewModel.saveResumePosition(player.getCurrentPosition());
            playerManager.releasePlayer();
        }
    }
}
