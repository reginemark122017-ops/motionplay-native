# MotionPlay AI — Filipino Games Edition

Native, offline motion arcade for Android. Play Pabitin Fiesta, Pukpok Palayok, Abakada Pop and Classic Balloon Pop with the front camera. Includes Filipino/English menus, a rotating local Family Challenge, local high scores and a Parent Zone. Camera frames stay on the phone.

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

## Play and retest

In **Pabitin Fiesta**, choose **Solo**, **VS**, or **Team** before Play. For two-player games, stand side by side, one player in each half of the mirrored preview. Show both shoulders and at least one hand per player. Blue plays on screen-left and Coral on screen-right. VS compares individual scores. Team adds both scores and gives two bonus points when each player catches a prize within one second.

1. Install the verified debug APK on the Huawei P30 Pro and allow the camera. Test the handset alone before trying the phone's supported TV mirroring.
2. Hover on a card or tap it. Read the play-area reminder, then start each game. Reach into Pabitin prizes, make short controlled Palayok swipes and pop the matching Abakada answer. No jumping or real props are required.
3. Test Abakada wrong answers, voice on and off, Filipino and English, picture matching in Toddler Mode, and countdown and replay. Background and resume the app halfway through a round.
4. In Classic Balloon Pop, test both gloves, Kids Mode and the optional **Hand lock**. Enable it before Play and hover with the hand you want to lock.
5. Compare Ultra Fast, Balanced and Quality with the Parent Zone benchmark. Full device testing instructions and status are in QA_REPORT.md and PERFORMANCE_BENCHMARK.md.

The APK and file checksum should be verified before installing. The feature edition is a test build. See DEVELOPMENT_ROADMAP.md, PRIVACY_POLICY.md and KNOWN_ISSUES.md for distribution and hardware scope.
