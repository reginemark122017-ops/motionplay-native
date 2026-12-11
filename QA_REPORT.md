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

Local build output is in dist/. SHA-256: `537bb5cda0ba81e85e693588b1f01e2fa468ad761e021f2c1134a2162572b92d`. ADB reported no connected devices. The Phase 1 GitHub workflow was edited and checked locally. The original Phase 1 build also passed GitHub Actions run 48542559800. Device measurements from the owner's Phase 1 recording are documented in PERFORMANCE_BENCHMARK.md.

## P30 Pro recording follow-up

**PASS (observed)** — The recording shows all four games starting and running. Pabitin reaches and Abakada correct/incorrect choices register, Palayok scores successful swipes, and Classic Balloon Pop remains playable. Card selection, Play dwell, returning Home, and changing Abakada from Letters to Numbers are visible.

**REVIEW_REQUIRED** — Around 1:57, a glove disappears during the start of a fast Palayok swing and reappears after the hand passes the pot. Around 0:49, Replay begins its dwell while the results screen is appearing. The follow-up after these fixes should check fast swipes, stationary-hand scoring, and exiting then re-entering the lesson/replay buttons.

**NOT_TESTED** — Touch-only navigation, sharing, TV mirroring, and physical motion-to-display latency cannot be verified from this recording.

**PASS (follow-up build)** — Local Gradle assembled the updated debug APK and passed all 16 tests. Verified the APK signature, ZIP integrity, and embedded Pose Lite model. SHA-256: `44205dc0d23b23c236be0fd8b7f84c452770a27f87362738540062aa7d0026d0`. The updated tracking and dwell behavior still need a P30 Pro retest.

## Second P30 Pro recording

**PASS (observed)** — The recorded build increments Pabitin, Palayok and Abakada scores; Palayok rises from 33 to 36 near 1:43 and registers additional swipes immediately after. Family Challenge's Next player action opens a new countdown near 5:57 and retains the two results (7 and 17). Results stays open through the sampled transitions.

**REVIEW_REQUIRED** — A swing passes a pot without a cursor around 1:42 and is followed by successful tracked swipes. The recording does not isolate a stationary-hand scoring test or a dwell dropout while the glove is continuously held on one action. Follow-up fixes address both through regression tests and need a phone retest.

**PASS (second follow-up build)** — Gradle assembled the debug APK and passed all 17 tests. Verified signature, ZIP integrity and the packaged model. SHA-256: `195dc80be0c7a47e97955255c34de63cf04138b59ab32e1884c72a51260678b8`. The revised behavior still needs a P30 Pro retest.

## Pabitin two-player device checklist

**NOT_TESTED** — Start VS and Team on the P30 Pro. Verify the countdown waits for one hand and shoulders on each side. Check that a player crossing the divider cannot collect an opponent's prize, that VS totals stay separate, and that Team awards +2 for a paired catch. Repeat with overlapping players, a player leaving mid-round, replay and returning to a solo game. Compare tracking rates against Solo. Test VS ties and return to Home with both touch and Android Back.

**PASS (Pabitin multiplayer build)** — Gradle assembled the debug APK and passed all 20 tests, including mirrored lane filtering, simultaneous VS scoring and Team bonus pairing. Verified signature, ZIP integrity and packaged model. SHA-256: `5c5e38833b410d194908deccd1b6e9173ee470ebf817bf839e9f3f0e6738211c`.

## Palayok and VS follow-up

**NOT_TESTED (device)** — Retest Palayok around fast cross-body swipes like those at 1:56 in the 4:28 P30 Pro recording. In VS, briefly lower one hand during countdown and verify the number resumes without resetting. Hold the hand out of view longer and verify it returns to waiting. Verify that the bamboo and effects never cover the score or timer at the top of either lane. Repeat the same checks in Team.

**PASS (local build)** — All 25 unit tests passed. Checked APK signature, archive and embedded Pose Lite model. SHA-256: `93da3a058f12b8308ddf4cffb7ad36fbbdf1c151fb56fbac1c7192ae023a0203`. The fixes still need a P30 Pro retest.
