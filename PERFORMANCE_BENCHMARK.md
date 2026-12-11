# Performance benchmark

## Huawei P30 Pro baseline

The preceding build's screen recording showed render rates around 58–61 FPS and 25 analyzed frames per second in the sampled HUD frames. That recording predates this edition and was not a controlled benchmark. A 3:13 Phase 1 P30 Pro recording sampled across all four games showed 55–61 render FPS, 24–25 analyzer FPS and 8–12 AI FPS at the 384 px preset. Sampled inference was 49–90 ms, analyzer callback age 4–51 ms, and AI source age 86–249 ms. The HUD reported thermal status 0 throughout the sampled frames. These are sampled app metrics from before the review fixes, not camera-to-display latency.

The 6:36 retest sampled 58–61 render FPS, 25 analyzer FPS, 8–13 AI FPS, 41–84 ms inference, and 97–277 ms AI source age on the same 384 px preset. The HUD reported thermal status 0 in sampled frames. Palayok briefly showed 17 tracked FPS during a sequence near 1:43. Lighting, movement and game mix varied between recordings.

## Collect a run

1. Boot the phone normally and note ambient lighting, Android version and whether TV mirroring is on.
2. In Parent Zone, start the 30-second benchmark. Return home and play a game, then reopen Parent Zone to export the report. Repeat for Ultra Fast, Balanced and Quality, with the same movement in the same room.
3. Repeat with TV mirroring on and after ten minutes of play. Compare analyzer, tracked, render and AI rates, inference time, recent pose visibility, and thermal status.
4. For motion-to-display latency, film the physical hand and phone/TV together with an external high-frame-rate camera.

Analyzer FPS counts delivered callbacks; it is not camera sensor FPS. Tracked FPS counts frames with an accepted hand. Estimated gaps depend on recent sensor timestamp cadence and can include a change of sensor frame rate. Pose visibility comes from MediaPipe, not an independent optical flow confidence score. Source age, inference time, and frame age are app-internal measures. Heap is Java heap used; native and graphics allocations are excluded. Thermal status is available starting at Android 10, using system numeric levels.

## Pabitin two-player baseline

Use the same preset and camera position for Solo, VS and Team. Compare analyzer, tracked, and AI FPS, backlight dropouts and thermal behavior over repeated rounds. The two-pose path has no P30 Pro measurement yet.
