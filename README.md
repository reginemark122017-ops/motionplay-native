# MotionPlay AI v2.0 Alpha
Native Android prototype, separate application ID com.motionplay.alpha. CPU-first MediaPipe Pose Lite, CameraX YUV analysis, sparse patch optical flow with forward/backward checks and short frame history, native Canvas, cached glove, SoundPool pop effect, 30-second solo Balloon Pop, touch or 800ms hand dwell to start/replay, Kids Mode toggle by tapping upper right. No runtime network permission.

## Build
GitHub Actions builds on pushes to main, pull requests, and manual runs of **Build MotionPlay Native Alpha APK**. It runs unit tests, checks the signed debug APK and its embedded model, and uploads the APK with a SHA-256 checksum.

For a local build, install JDK 17, Gradle 8.9, Android SDK Platform 35, and Build Tools 35.0.0. Set `ANDROID_HOME` to the SDK directory or set `sdk.dir` in your local `local.properties`. From the project root in PowerShell:

```powershell
New-Item -ItemType Directory -Force app/src/main/assets | Out-Null
curl.exe --fail --location https://storage.googleapis.com/mediapipe-models/pose_landmarker/pose_landmarker_lite/float16/1/pose_landmarker_lite.task -o app/src/main/assets/pose_landmarker_lite.task
if ($LASTEXITCODE -ne 0) { throw 'Pose Lite download failed' }
gradle --no-daemon :app:testDebugUnitTest :app:assembleDebug
```

Gradle writes the APK to `app/build/outputs/apk/debug/app-debug.apk`. The model is required at build time and inference works offline. Prefer a Git checkout on Windows so ZIP extraction does not attach download metadata to project files. For a trusted downloaded archive, use its Windows **Unblock** property before extraction. Git ignores materialized Zone.Identifier sidecars and CI rejects any that enter source control.

## Test
Install APK on Huawei P30 Pro, allow camera, test without TV mirroring first. Stand in even light with whole upper body visible. Hold hand over Play or tap. Tap upper right to toggle Kids Mode. Compare the one-second Render, Analyzer, Tracked and AI rates. Tracked counts analysis frames with at least one accepted hand. Infer is the duration of the AI task call and landmark processing. Analyzer age starts at the latest analyzer callback. AI source age starts at the callback for the frame used by the latest pose result. Measuring physical camera-to-display latency requires an external reference. CPU is the only delegate in this alpha. CameraX gives preview and analysis a shared viewport. On-device, check that the mirrored cursors line up at the center and edges, then test replay, Kids Mode, sound, and backgrounding and reopening the app. Optical flow can lose fast or low-texture hands; it rejects uncertain matches rather than scoring stale points.

To play with one hand, tap **Hand lock** at the top center before starting. Keep both shoulders visible and hover the hand you want to use over Play. A tap on Play chooses the visible hand nearest the button. The lock lasts for the round. If the app loses the pose, return to the same position or wait for replay to select again. The lock uses pose geometry and can be confused by overlapping people in the same position.

## Scope and verification
Solo only; other games, multiplayer, GPU comparison, hands-free settings and background music deferred to beta. See the changelog for build and device verification status.
