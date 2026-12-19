# Smart Gallery (`com.amitbharat.gallery`)

A modern, fast, and 100% offline Android gallery, media organizer, secure vault, and storage analyzer built with **Java**, **Material 3 Indigo**, **AndroidX Media3 (ExoPlayer)**, and **CameraX**.

## 📖 Detailed Documentation
For additional feature notes, see [APP_FUNCTIONALITY.md](file:///d:/_test/gallery/APP_FUNCTIONALITY.md).

## ✨ Key Functionality
- **4 Main Tabs**: All Media, Folders (Albums), Device File Explorer, and Private Vault.
- **Collage Maker**: Multi-layout grid photo collage maker with custom borders, background colors, and tap-to-swap.
- **Photo Editor & Viewer**: Crop presets (`1:1`, `4:3`, `16:9`, Free), 90° rotation, wallpaper setter, and EXIF metadata inspector.
- **Video Player**: Full-screen Media3 ExoPlayer with playback speed control (`0.5x`–`2.0x`), aspect ratio toggle, and Picture-in-Picture (PiP).
- **Secure Private Vault**: 4-digit PIN-protected hidden storage (`.vault`) isolated from external apps.
- **Storage Analyzer & Cleaner**: Category breakdown, Duplicate Finder, Large Files cleaner, Empty Folder cleanup, and ZIP/archive utilities.
- **100% On-Device Media AI (`LocalMediaAiAnalyzer` & `DeviceAiEditorHelper`)**:
  - **AI Quality Check**: Evaluates image brightness, contrast, Laplacian sharpness, and scene hints (`Low-Light / Night`, `Document / High-Key`, `Warm Daylight / Portrait`) locally on-device with zero third-party API calls.
  - **Device AI Editor Launcher**: Discovers built-in on-device editors (Xiaomi, Google Photos, Samsung) without uploading user data.
- **Instant Cold Start**: Zero artificial splash delay (`SplashActivity` launches `MainActivity` immediately while pre-warming media cache in background).

## 🎨 Theme & Compatibility
- **Material 3 Indigo Theme**: Reference theme (`#3B50DF` light / `#8C9EFF` dark) unified across all Rooys Soft Tech apps.
- **Android Compatibility**: `minSdk 24` (Android 7.0) to `targetSdk 34` (Android 14), signed with **v1** and **v2** APK schemes.

## 🛠️ Build & Test
```bash
./gradlew assembleDebug testDebugUnitTest
```
- Debug APK: `app/build/outputs/apk/debug/gallary-amit-bharat.apk`

---
Developed by **Amit Bharat** · **Rooys Soft Tech** (`rooyssofttech2020@gmail.com`)
