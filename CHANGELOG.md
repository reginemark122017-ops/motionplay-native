# Changelog

## Unreleased — Filipino Games Edition Phase 1

- Improved Palayok recovery after a blurred swipe by accepting a short scoring segment only when optical flow links it to the last confirmed sample. Suppressed two cursors collapsing onto the same hand when the pose anchors show separate hands.
- Added a 450 ms tracking-loss grace period for the Pabitin VS and Team countdown. The timer pauses during a brief loss and resets after sustained loss. Draw the score and timer above the moving bamboo and effects.

- Filtered ghost gloves from low-confidence pose landmarks. A hand now needs two reliable on-screen hand landmarks and a reliable shoulder or elbow on the same side before optical flow can follow it.

- Added side-by-side VS and Team to Pabitin Fiesta. Both use the same camera and Pose Lite model. VS tracks individual lane scores and Team adds a shared score and a paired-catch bonus. Stand on opposite sides with one hand each visible to start the countdown.

- Tightened the Phase 1 retest fixes. Prize contact rearms when the glove clears the scored target and a margin. Menu activation survives brief tracking gaps without rearming. Per-hand optical flow can recover from the last confirmed patch within 95 ms, and never draws or scores an unvalidated sample.

- Reviewed the Phase 1 P30 Pro recording. Menu dwell now tracks the visible glove, tolerates small movement around a control, and requires leaving a control between activations. Results ignore buttons already beneath the gloves.
- Held hands cannot repeatedly collect respawned Pabitin or Abakada targets. An incorrect Abakada answer resets the combo without removing points. Palayok tries a short window of consecutive valid samples for controlled swipes.
- Added a bounded, validated optical-flow retry when a short AI replay loses a hand. Reuse the selected offline speech voice for lesson prompts to avoid querying the speech engine on each answer.

- Added a native bilingual game lobby with original Canvas illustrations, hover progress and touch navigation. Added Phase 1 Pabitin Fiesta, Pukpok Palayok, and Abakada Pop, preserving Classic Balloon Pop and its optional hand lock.
- Added a reusable Android-free round and collision engine, countdown, scoring, local records, weekly turn-taking Family Challenge, adaptive target sizes, and a low-movement Toddler picture mode.
- Added original background music, audio controls, installed offline speech, an adult-facing privacy and benchmark area, and adult-confirmed image score sharing containing no camera footage.
- Added bounded visual cursor prediction, inference presets, thermal resolution cap, reusable RGB conversion storage and optional diagnostics for pose visibility, approximate frame gaps and runtime health.
- Added resource validation and APK byte verification for the bundled music. Removed network permissions inherited from dependencies and added a check against the packaged manifest. Ignored the generated Kotlin compiler cache. Documented architecture, game design, quality checks, benchmark procedure, privacy, asset provenance, and remaining phases.

- Built and verified the Phase 1 debug APK locally and passed 13 unit tests. Device and TV testing remain pending.

## Earlier updates — MotionPlay AI v2.0 Alpha

- Reviewed the third P30 Pro recording. Added a wider optical-flow recovery search for missed or fast movements, requiring three agreeing forward/backward patches and limiting wider searches during historical replay.
- Added an optional per-round one-hand lock selected by the hand that starts a dwell, or by the hand nearest Play when starting by touch. The lock requires a matching shoulder position and span, pauses if the match is lost, and clears for replay. The same hand now has to complete the dwell. Added regression tests for fast translation and pose lock rejection.

- Compared the follow-up P30 Pro recording and addressed a tracking dead zone near the frame edges. Optical flow now clips its search to valid candidate centers, retains forward/backward consistency checks, and computes the same matching cost with integer arithmetic.
- Ignore off-screen pose anchors and show the current number of visible hands separately from the rolling Tracked FPS. Added regression coverage for movement into the edge search margin.

- Reviewed the Huawei P30 Pro screen recording and adjusted the pose-derived glove anchor toward the palm. Delayed AI replay can retain a live hand track when it passes forward/backward flow validation and remains near the fresh landmark.
- Replaced per-frame FPS estimates with one-second counts for rendering, analysis, visible tracking output and successful AI results. Renamed both age readings to identify their source and clear stale rate and inference readings. Added tests for palm placement, intermittent tracking and stalled rates.
- Compiled the pure Kotlin tracking and diagnostics code with Kotlin 2.1.21 and passed all five JUnit tests. The revised Android APK and on-device behavior await verification.

- Migrated camera permission handling to the AndroidX Activity Result API, removing the legacy callback override with its array signature mismatch against Kotlin-based ComponentActivity versions.
- Added a GitHub Actions failure summary that surfaces Kotlin compiler diagnostics from the last build attempt while retaining the complete logs as an artifact.

- CameraX now uses a shared preview and analysis viewport with 640×480 preferred analysis and a lower-resolution fallback. PreviewView uses its performance mode, which can select a SurfaceView on supported devices.
- Optical flow now samples the Y plane directly, honoring crop, rotation and plane strides. The analyzer converts a downsampled YUV frame to RGB only for a free MediaPipe worker. Patch matching reuses pixel differences within each search while retaining the original texture, cost and forward/backward checks.
- MediaPipe keeps one inference in flight and submits strictly increasing video timestamps. Shutdown drains camera submissions before closing the detector. Camera and model errors appear independently in diagnostics.
- Tracking diagnostics and hand positions are published together. Landmarks retain hand identity through optical flow and Balloon Pop evaluates each tracking frame once. Anchors older than retained frame history are dropped.
- Aligned Kotlin 2.1.21, AGP 8.7.2, Gradle 8.9, JDK 17 and Android SDK 35. Set Build Tools 35.0.0 explicitly and migrated to the typed Kotlin JVM target. Added JUnit coverage for hand identity, translation and rejection of textureless input.
- Removed Windows Zone.Identifier streams from all 11 imported tracked files. Expanded the Git ignore rule and added a CI check that rejects sidecars.
- GitHub Actions now validates pull requests, executes unit tests with the APK build, validates the cached model archive, compares the embedded model byte-for-byte, and checks the ARM64 MediaPipe library before APK signature and checksum validation.
- Updated the README with local build instructions, Windows import guidance and a Huawei P30 Pro smoke-test checklist.

### Verification

Validated Bash syntax for all 11 workflow scripts, parsed the Android manifest, opened the WAV resource, checked the Git diff for whitespace errors, and confirmed that the tracked files have zero Zone.Identifier streams. The local Gradle build and unit test command could not start because Gradle is unavailable. Provisioning the missing Android toolchain was declined. A GitHub-hosted build and Huawei P30 Pro latency and alignment remain unverified.
