# Architecture

CameraX binds a mirrored front preview and YUV analyzer to the same viewport. CameraFrame samples the upright crop at 160 px for optical flow. Latest-frame backpressure and a single in-flight CPU Pose Landmarker prevent inference queues. Inference input is 320, 384, or 448 px wide, with a 320 px cap when Android reports severe thermal pressure. Older Android versions keep the selected preset.

MainActivity publishes immutable tracking snapshots with hand side, pose anchor, and timing. The UI maps these points to the visible viewport. CursorMotion applies speed-dependent easing and bounded visual prediction. Scoring and dwell operate on accepted raw tracking data. Frame lookback and forward/backward patch agreement are shared across games.

ArcadeRound owns elapsed time, targets, difficulty, collisions, and score. It has no Android dependencies. FiestaArcade owns screen and round state, dwell, settings, scores, audio, benchmark capture, and user-initiated sharing. FiestaCanvas draws original scenery and targets. Classic Balloon Pop retains its existing controller and per-round hand-lock behavior. All games share one camera and one Lite model.

Preferences hold local settings and high scores. Shareable cards are generated in an app-private cache folder and exposed through a narrowly scoped FileProvider after the adult gate. The app has no Internet permission. The benchmark stores in-memory counters only.

Pabitin multiplayer runs a two-pose configuration of the same bundled Lite model during its countdown and round. Pose shoulders assign a screen lane, mirrored into preview coordinates. A pose centered on the dividing line is unassigned; multiple poses in one lane suppress that lane. Each lane and anatomical hand have a unique flow key. Tracked hands crossing the divider are filtered before scoring. This is lane-based tracking, not persistent person re-identification.
