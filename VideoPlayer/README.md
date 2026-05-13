# VideoPlayer — Lightweight Android Video Player

A modern, production-ready Android video player built entirely in Java.
Designed to be lightweight like MX Player (old) and polished like VLC/Nova Player.

---

## Features

### Playback
- Local files (MP4, MKV) and network streams (HLS, DASH, progressive HTTP/HTTPS)
- Hardware-accelerated decoding via ExoPlayer (Media3)
- Resume playback from last position
- Gesture controls: brightness (left swipe), volume (right swipe), seek (horizontal swipe)
- Double-tap left/right for ±10s seek
- Picture-in-Picture (PiP) support
- Background playback via foreground service + MediaSession

### UI
- Home screen: Recent, Local, and URL sections
- Immersive fullscreen player with auto-hiding controls
- Lock controls button
- Playback speed selector (0.25x – 2.0x)
- Subtitle track selector
- Audio track selector
- Buffer indicator

### Downloads
- Built-in downloader — no FFmpeg binary
- MP4/MKV: OkHttp with HTTP Range resumption
- HLS: Segment download + MediaMuxer remux to MP4
- Foreground service with progress notifications
- Pause, resume, cancel support
- Parallel segment downloading (3 threads)

### Settings
- Background playback toggle
- Decoder preference (Auto/Hardware/Software)
- Download folder picker (SAF)
- Storage usage display

### Intent Support
Registered for:
- `video/*` MIME via `file://` and `content://`
- HTTP/HTTPS with `video/*` MIME
- `.m3u8` URLs from browser share

---

## Architecture

```
com.videoplayer.app/
├── model/          VideoItem, DownloadTask
├── viewmodel/      HomeViewModel, PlayerViewModel, DownloadViewModel
├── repository/     VideoRepository, DownloadRepository
├── adapter/        VideoAdapter, DownloadAdapter
├── player/         PlayerManager, GestureController
├── download/       DownloadManager, SegmentDownloader
├── service/        PlaybackService (Media3), DownloadService
└── util/           TimeUtil, PreferenceUtil, StorageUtil
```

- **Pattern**: MVVM + Repository
- **Thread model**: Worker threads via ExecutorService; UI updates via LiveData/Handler
- **No memory leaks**: Player released in `onDestroy`, service stops when queue is empty

---

## Dependencies

| Library | Version | Purpose |
|---|---|---|
| AndroidX AppCompat | 1.7.0 | Base activity/toolbar |
| Material Components | 1.12.0 | UI components |
| Media3 ExoPlayer | 1.3.1 | Video playback |
| Media3 HLS | 1.3.1 | HLS stream support |
| Media3 DASH | 1.3.1 | DASH stream support |
| Media3 Session | 1.3.1 | Background playback / media session |
| OkHttp | 4.12.0 | Network downloads |
| WorkManager | 2.9.0 | Background work lifecycle |

---

## Build Requirements

- **Android Studio**: Hedgehog (2023.1.1) or newer
- **JDK**: 17
- **Gradle**: 8.4
- **Android Gradle Plugin**: 8.3.0
- **Min SDK**: 24 (Android 7.0)
- **Target SDK**: 34 (Android 14)

## Build Instructions

```bash
# Clone the project and open in Android Studio, or build from CLI:
./gradlew assembleDebug

# Release build (requires signing config):
./gradlew assembleRelease
```

### Add Signing Config (Release)
In `app/build.gradle`, add to `android { }`:
```groovy
signingConfigs {
    release {
        storeFile file("your_keystore.jks")
        storePassword "..."
        keyAlias "..."
        keyPassword "..."
    }
}
buildTypes {
    release {
        signingConfig signingConfigs.release
    }
}
```

---

## Permissions

| Permission | Reason |
|---|---|
| `READ_MEDIA_VIDEO` (API 33+) | Browse local video files |
| `READ_EXTERNAL_STORAGE` (API ≤ 32) | Browse local video files |
| `INTERNET` | Network streams and downloads |
| `FOREGROUND_SERVICE` | Background playback and downloads |
| `PICTURE_IN_PICTURE` | PiP mode |
| `POST_NOTIFICATIONS` | Download and playback notifications |
| `WAKE_LOCK` | Keep screen on during playback |

---

## Performance Notes

- `RecyclerView` uses `ListAdapter` + `DiffUtil` — no full redraws
- Player resources released immediately in `onDestroy`
- OkHttp client is a singleton — connection pool reused
- No Bitmap loading in adapters (no thumbnail memory pressure)
- ProGuard + resource shrinking enabled for release builds
- APK size target: < 8 MB release

---

## License

MIT
