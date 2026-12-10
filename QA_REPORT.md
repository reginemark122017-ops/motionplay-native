# Phase 1 QA report

## Verified baseline

**PASS** — Existing commit 8532f5e built and passed unit tests, APK integrity, signature, model, and checksum checks in [GitHub Actions run 48505459265](https://github.com/reginemark122017-ops/motionplay-native/actions/runs/48505459265).

## Phase 1

| Check | Status | Evidence or procedure |
| --- | --- | --- |
| Kotlin, Gradle and dependency compatibility | PASS | Local JDK 17, Gradle 8.9 and SDK 35 completed Kotlin compilation and assembled the debug APK. |
| Collision, scoring, timer, lesson selections, prediction and legacy tracking | PASS | 13 JUnit tests passed in four suites. |
| Android resources, APK integrity and signature | PASS | Parsed source XML and WAVs, verified APK ZIP and v2 signature, and matched the packaged model and WAVs byte-for-byte. ARM64 JNI is present. The packaged manifest requests no Internet or network-state permission. |
| Camera permission and lifecycle | NOT_TESTED | Deny and grant camera on the P30 Pro. Verify preview and tracking after background/foreground. |
| Offline gameplay and voice | NOT_TESTED | Use airplane mode. Play every game. Verify visual prompts with and without an installed offline voice. |
| Camera coordinate mapping and hand reacquisition | NOT_TESTED | Move a hand across the center and edges. Test slow reaches and quick swipes with partial occlusion. |
| Touch, dwell, pause, replay, and locale rendering | NOT_TESTED | Navigate each screen by touch and dwell. Verify the parent touch gate. Background and resume a live round. Test both languages. |
| Accessibility and small-space play | NOT_TESTED | Test large targets and visual prompts in Toddler Mode. Check assistive navigation and text clipping. |
| Phone and TV performance, memory stability | NOT_TESTED | Follow PERFORMANCE_BENCHMARK.md. Repeat after extended play, with TV mirroring off and on. |
| Family Challenge and multiplayer identity | NOT_TESTED | Test two sequential rounds. Simultaneous multiplayer is outside Phase 1. |
| Local scores, scorecard privacy, and benchmark export | NOT_TESTED | Restart and check saved scores. Inspect exported scorecard and report in the Android share sheet. |
| Asset provenance for store distribution | REVIEW_REQUIRED | Original new assets are registered. Verify legacy pop and model redistribution terms before publication. |

Local build output is in dist/. SHA-256: `537bb5cda0ba81e85e693588b1f01e2fa468ad761e021f2c1134a2162572b92d`. ADB reported no connected devices. The Phase 1 GitHub workflow was edited and checked locally. A hosted Phase 1 run and physical performance measurements are pending.
