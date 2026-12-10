# MotionPlay AI v2.0 Alpha
Native Android prototype, separate application ID com.motionplay.alpha. CPU-first MediaPipe Pose Lite, CameraX RGBA analysis, sparse patch optical flow with forward/backward checks and short frame history, native Canvas, cached glove, SoundPool pop effect, 30-second solo Balloon Pop, touch or 800ms hand dwell to start/replay, Kids Mode toggle by tapping upper right. No runtime network permission.

## Build
Create a new GitHub repository, extract this ZIP, push all files including .github, open Actions > Build native alpha APK > Run workflow. The workflow installs Gradle 8.9 and SDK 35, downloads the pinned model, builds and checks the debug APK and uploads it with a checksum. Model is not bundled in the source ZIP; internet is required at build time. No Gradle wrapper is included; local build requires Gradle 8.9, JDK 17 and SDK 35.

## Test
Install APK on Huawei P30 Pro, allow camera, test without TV mirroring first. Stand in even light with whole upper body visible. Hold hand over Play or tap. Tap upper right to toggle Kids Mode. Compare render FPS, AI FPS, Flow FPS, inference time, frame age and AI age. Frame age measures time since analyzer callback, not physical camera-to-display latency. Flow FPS is hand-bearing analyzer cadence, not independent validated motion accuracy. CPU is the only delegate in this alpha. Camera preview alignment assumes matching center-cropped 4:3 streams; verify on device. Optical flow can lose fast or low-texture hands; it rejects uncertain matches rather than scoring stale points.

## Scope and verification
Solo only; other games, multiplayer, GPU comparison, hands-free settings and background music deferred to beta. No full Android compilation or physical benchmark performed during packaging. GitHub Actions is the first compilation gate. Report build logs and video of diagnostics if problems occur. Targets are not guarantees.
