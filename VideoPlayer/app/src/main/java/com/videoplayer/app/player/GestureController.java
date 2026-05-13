package com.videoplayer.app.player;

import android.content.Context;
import android.media.AudioManager;
import android.os.Build;
import android.provider.Settings;
import android.view.GestureDetector;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;

import androidx.media3.exoplayer.ExoPlayer;

/**
 * Handles swipe gestures for brightness, volume, and seeking on the player screen.
 * Left half of screen controls brightness; right half controls volume.
 * Horizontal swipe seeks.
 */
public class GestureController implements View.OnTouchListener {

    public interface GestureListener {
        void onShowControls();
        void onHideControls();
        void onSeekDelta(long deltaMs);
        void onBrightnessChange(float fraction);
        void onVolumeChange(float fraction);
        void onDoubleTapLeft();
        void onDoubleTapRight();
    }

    private final GestureDetector gestureDetector;
    private final AudioManager audioManager;
    private final WindowManager.LayoutParams layoutParams;
    private final View rootView;
    private final GestureListener listener;

    private float startY;
    private float startX;
    private int screenWidth;
    private boolean isSeekGesture;
    private boolean isBrightnessGesture;
    private boolean isVolumeGesture;

    private static final int SEEK_SENSITIVITY_MS_PER_PX = 300;
    private static final float GESTURE_THRESHOLD_PX = 30f;

    public GestureController(Context context, View rootView,
                             WindowManager.LayoutParams layoutParams,
                             GestureListener listener) {
        this.rootView = rootView;
        this.layoutParams = layoutParams;
        this.listener = listener;
        this.audioManager = (AudioManager) context.getSystemService(Context.AUDIO_SERVICE);
        this.screenWidth = rootView.getWidth();

        this.gestureDetector = new GestureDetector(context, new GestureDetector.SimpleOnGestureListener() {
            @Override
            public boolean onSingleTapConfirmed(MotionEvent e) {
                listener.onShowControls();
                return true;
            }

            @Override
            public boolean onDoubleTap(MotionEvent e) {
                if (screenWidth == 0) screenWidth = rootView.getWidth();
                if (e.getX() < screenWidth / 2f) {
                    listener.onDoubleTapLeft();
                } else {
                    listener.onDoubleTapRight();
                }
                return true;
            }
        });
    }

    @Override
    public boolean onTouch(View v, MotionEvent event) {
        if (screenWidth == 0) screenWidth = v.getWidth();
        gestureDetector.onTouchEvent(event);

        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                startX = event.getX();
                startY = event.getY();
                isSeekGesture = false;
                isBrightnessGesture = false;
                isVolumeGesture = false;
                break;

            case MotionEvent.ACTION_MOVE:
                float dx = event.getX() - startX;
                float dy = event.getY() - startY;

                if (!isSeekGesture && !isBrightnessGesture && !isVolumeGesture) {
                    if (Math.abs(dx) > Math.abs(dy) && Math.abs(dx) > GESTURE_THRESHOLD_PX) {
                        isSeekGesture = true;
                    } else if (Math.abs(dy) > GESTURE_THRESHOLD_PX) {
                        if (startX < screenWidth / 2f) {
                            isBrightnessGesture = true;
                        } else {
                            isVolumeGesture = true;
                        }
                    }
                }

                if (isSeekGesture) {
                    long deltaMs = (long) (dx * SEEK_SENSITIVITY_MS_PER_PX);
                    listener.onSeekDelta(deltaMs);
                    startX = event.getX();
                } else if (isBrightnessGesture) {
                    float fraction = -dy / v.getHeight();
                    listener.onBrightnessChange(fraction);
                    startY = event.getY();
                } else if (isVolumeGesture) {
                    float fraction = -dy / v.getHeight();
                    listener.onVolumeChange(fraction);
                    startY = event.getY();
                }
                break;
        }
        return true;
    }

    public void setBrightness(float fraction, WindowManager windowManager) {
        if (layoutParams == null || windowManager == null) return;
        float current = layoutParams.screenBrightness;
        if (current < 0) current = 0.5f;
        float newBrightness = Math.max(0.01f, Math.min(1.0f, current + fraction));
        layoutParams.screenBrightness = newBrightness;
        windowManager.updateViewLayout(rootView.getRootView(), layoutParams);
    }

    public void setVolume(float fraction, AudioManager audioManager) {
        int maxVolume = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC);
        int current = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC);
        int delta = (int) (fraction * maxVolume);
        int newVolume = Math.max(0, Math.min(maxVolume, current + delta));
        audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, newVolume, 0);
    }

    public AudioManager getAudioManager() {
        return audioManager;
    }
}
