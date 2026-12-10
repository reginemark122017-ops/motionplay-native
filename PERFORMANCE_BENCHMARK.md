# Performance benchmark

## Huawei P30 Pro baseline

The preceding build's screen recording showed render rates around 58–61 FPS and 25 analyzed frames per second in the sampled HUD frames. That recording predates this edition and was not a controlled benchmark. No P30 Pro performance figures are available for Phase 1 yet.

## Collect a run

1. Boot the phone normally and note ambient lighting, Android version and whether TV mirroring is on.
2. In Parent Zone, start the 30-second benchmark. Return home and play a game, then reopen Parent Zone to export the report. Repeat for Ultra Fast, Balanced and Quality, with the same movement in the same room.
3. Repeat with TV mirroring on and after ten minutes of play. Compare analyzer, tracked, render and AI rates, inference time, recent pose visibility, and thermal status.
4. For motion-to-display latency, film the physical hand and phone/TV together with an external high-frame-rate camera.

Analyzer FPS counts delivered callbacks; it is not camera sensor FPS. Tracked FPS counts frames with an accepted hand. Estimated gaps depend on recent sensor timestamp cadence and can include a change of sensor frame rate. Pose visibility comes from MediaPipe, not an independent optical flow confidence score. Source age, inference time, and frame age are app-internal measures. Heap is Java heap used; native and graphics allocations are excluded. Thermal status is available starting at Android 10, using system numeric levels.
