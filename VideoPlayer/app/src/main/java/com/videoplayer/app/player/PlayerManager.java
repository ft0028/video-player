package com.videoplayer.app.player;

import android.content.Context;
import android.net.Uri;

import androidx.annotation.OptIn;
import androidx.media3.common.AudioAttributes;
import androidx.media3.common.C;
import androidx.media3.common.MediaItem;
import androidx.media3.common.MimeTypes;
import androidx.media3.common.PlaybackParameters;
import androidx.media3.common.util.UnstableApi;
import androidx.media3.datasource.DefaultDataSource;
import androidx.media3.datasource.DefaultHttpDataSource;
import androidx.media3.datasource.okhttp.OkHttpDataSource;
import androidx.media3.exoplayer.DefaultLoadControl;
import androidx.media3.exoplayer.DefaultRenderersFactory;
import androidx.media3.exoplayer.ExoPlayer;
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory;
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector;
import androidx.media3.extractor.DefaultExtractorsFactory;
import androidx.media3.extractor.ts.DefaultTsPayloadReaderFactory;

import com.videoplayer.app.util.PreferenceUtil;

import okhttp3.OkHttpClient;

/**
 * Builds and owns the ExoPlayer instance with:
 *  - DefaultRenderersFactory + EXTENSION_RENDERER_MODE_PREFER + decoder fallback
 *    → plays MKV, WebM, FLV, TS, MP4, MOV, AVI, WMV, OPUS, FLAC, …
 *  - DefaultExtractorsFactory with all TS flags for broadest container support
 *  - OkHttp data source for resilient network streams
 *  - Automatic MIME detection for HLS (.m3u8), DASH (.mpd) and progressive URLs
 */
@OptIn(markerClass = UnstableApi.class)
public class PlayerManager {

    private ExoPlayer player;
    private final Context context;
    private static OkHttpClient httpClient;

    public PlayerManager(Context context) {
        this.context = context.getApplicationContext();
    }

    public ExoPlayer buildPlayer() {
        if (player != null) releasePlayer();

        // ── Renderers ─────────────────────────────────────────────────────────
        DefaultRenderersFactory renderersFactory =
                new DefaultRenderersFactory(context)
                        .setExtensionRendererMode(DefaultRenderersFactory.EXTENSION_RENDERER_MODE_PREFER)
                        .setEnableDecoderFallback(true);   // fall back to SW decoder on HW failure

        // ── Extractors (broadest format support) ──────────────────────────────
        DefaultExtractorsFactory extractorsFactory = new DefaultExtractorsFactory()
                .setTsExtractorFlags(
                        DefaultTsPayloadReaderFactory.FLAG_ALLOW_NON_IDR_KEYFRAMES
                      | DefaultTsPayloadReaderFactory.FLAG_DETECT_ACCESS_UNITS
                      | DefaultTsPayloadReaderFactory.FLAG_ENABLE_HDMV_DTS_AUDIO_STREAMS)
                .setConstantBitrateSeekingEnabled(true);

        // ── Network ───────────────────────────────────────────────────────────
        OkHttpDataSource.Factory okHttpFactory =
                new OkHttpDataSource.Factory(getHttpClient())
                        .setDefaultRequestProperties(
                                new java.util.HashMap<String, String>() {{
                                    put("User-Agent", "NovaPlex/1.0 (ExoPlayer)");
                                }});

        DefaultDataSource.Factory dataSourceFactory =
                new DefaultDataSource.Factory(context, okHttpFactory);

        DefaultMediaSourceFactory mediaSourceFactory =
                new DefaultMediaSourceFactory(dataSourceFactory, extractorsFactory);

        // ── Load control ──────────────────────────────────────────────────────
        int bufMinMs = PreferenceUtil.getBufferMinMs(context);
        int bufMaxMs = PreferenceUtil.getBufferMaxMs(context);
        DefaultLoadControl loadControl = new DefaultLoadControl.Builder()
                .setBufferDurationsMs(bufMinMs, bufMaxMs, 2500, 5000)
                .build();

        // ── Track selector ────────────────────────────────────────────────────
        DefaultTrackSelector trackSelector = new DefaultTrackSelector(context);
        trackSelector.setParameters(trackSelector.buildUponParameters()
                .setPreferredAudioLanguage("und")
                .build());

        // ── Build ──────────────────────────────────────────────────────────────
        player = new ExoPlayer.Builder(context)
                .setRenderersFactory(renderersFactory)
                .setMediaSourceFactory(mediaSourceFactory)
                .setLoadControl(loadControl)
                .setTrackSelector(trackSelector)
                .build();

        AudioAttributes audioAttributes = new AudioAttributes.Builder()
                .setUsage(C.USAGE_MEDIA)
                .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
                .build();
        player.setAudioAttributes(audioAttributes, /* handleAudioFocus= */ true);
        player.setHandleAudioBecomingNoisy(true);
        player.setWakeMode(C.WAKE_MODE_LOCAL);

        return player;
    }

    /**
     * Prepares the player for the given URI, auto-detecting HLS (.m3u8) and DASH (.mpd).
     */
    public void prepareMedia(Uri uri, long resumePositionMs) {
        if (player == null) return;

        String uriStr = uri.toString().toLowerCase();
        MediaItem.Builder builder = new MediaItem.Builder().setUri(uri);

        if (uriStr.contains(".m3u8")) {
            builder.setMimeType(MimeTypes.APPLICATION_M3U8);
        } else if (uriStr.contains(".mpd")) {
            builder.setMimeType(MimeTypes.APPLICATION_MPD);
        }

        player.setMediaItem(builder.build());
        if (resumePositionMs > 0) player.seekTo(resumePositionMs);
        player.prepare();
        player.setPlayWhenReady(true);
    }

    public void setPlaybackSpeed(float speed) {
        if (player != null) player.setPlaybackParameters(new PlaybackParameters(speed));
    }

    public ExoPlayer getPlayer() { return player; }

    public void releasePlayer() {
        if (player != null) {
            player.release();
            player = null;
        }
    }

    private static OkHttpClient getHttpClient() {
        if (httpClient == null) {
            httpClient = new OkHttpClient.Builder()
                    .connectTimeout(15, java.util.concurrent.TimeUnit.SECONDS)
                    .readTimeout(30, java.util.concurrent.TimeUnit.SECONDS)
                    .build();
        }
        return httpClient;
    }
}
