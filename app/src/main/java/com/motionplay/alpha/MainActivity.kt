package com.motionplay.alpha

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.*
import android.os.Bundle
import android.os.Build
import android.os.PowerManager
import android.os.SystemClock
import android.view.*
import android.widget.FrameLayout
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.*
import androidx.camera.core.resolutionselector.AspectRatioStrategy
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.core.content.ContextCompat
import androidx.core.view.doOnLayout
import com.google.mediapipe.framework.image.BitmapImageBuilder
import com.google.mediapipe.tasks.core.BaseOptions
import com.google.mediapipe.tasks.vision.core.RunningMode
import com.google.mediapipe.tasks.vision.poselandmarker.PoseLandmarker
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.*

private data class Sample(
    val hands: List<Hand>, val frame: Gray, val stamp: Long, val shoulders: Shoulders?, val multiplayer: Boolean
)
private data class TrackingFrame(
    val hands: List<Hand> = emptyList(),
    val stamp: Long = 0,
    val aiStamp: Long = 0,
    val width: Int = 640,
    val height: Int = 480,
    val analyzerFps: Int = 0,
    val trackedFps: Int = 0,
    val shoulders: Shoulders? = null
)
// Pose supplies wrist, pinky, index and thumb landmarks for each hand.
private val handLandmarks = listOf(intArrayOf(15, 17, 19, 21), intArrayOf(16, 18, 20, 22))
class MainActivity:ComponentActivity(){
    private val cameraThread=Executors.newSingleThreadExecutor()
    private val aiThread=Executors.newSingleThreadExecutor()
    private val busy=AtomicBoolean(false)
    @Volatile private var pose:PoseLandmarker?=null
    private var multiplayerPose: PoseLandmarker? = null
    @Volatile private var anchor:Sample?=null
    @Volatile private var handLock: HandLock? = null
    private data class AiDiagnostics(
        val inferenceMs: Long, val fps: Int, val completedAt: Long, val poses: Int, val handConfidence: Int?
    )
    @Volatile private var aiDiagnostics: AiDiagnostics? = null
    private val aiRate = EventRate()
    private val cameraCadence = CameraCadence()
    @Volatile private var estimatedGaps = 0
    @Volatile private var modelStatus = "Loading CPU model"
    @Volatile private var cameraStatus = ""
    @Volatile private var destroyed = false
    private var analysis: ImageAnalysis? = null
    private var boundPreview: Preview? = null
    private var videoTimestamp = -1L
    private val liveFlow = LiveHandFlow()
    private var trackingMultiplayer = false
    private val history=java.util.ArrayDeque<Pair<Long,Gray>>()
    private var usedAnchor=0L
    private lateinit var preview:PreviewView
    private lateinit var game:Arena
    private lateinit var arcade: FiestaArcade
    private val rgbScratch = IntArray(448 * 448)
    @Volatile private var frameThermal = PowerManager.THERMAL_STATUS_NONE
    private var lastThermalCheck = 0L
    @Volatile private var inferenceWidth = 384
    private var provider:ProcessCameraProvider?=null
    private val sounds=android.media.SoundPool.Builder().setMaxStreams(2).build()
    private var pop=0
    private val requestCameraPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (granted) preview.doOnLayout { startCamera() }
            else cameraStatus = "Camera permission required"
        }

    override fun onCreate(state:Bundle?){
        super.onCreate(state)
        pop=sounds.load(this,R.raw.pop,1)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        immersive()
        preview=PreviewView(this).apply{ implementationMode=PreviewView.ImplementationMode.PERFORMANCE;scaleType=PreviewView.ScaleType.FILL_CENTER }
        game = Arena()
        arcade = FiestaArcade(this, { volume, rate ->
            sounds.play(pop, volume, volume, 1, 0, rate)
        }, game::openClassic)
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (!game.returnToHome()) finish()
            }
        })
        setContentView(FrameLayout(this).apply{addView(preview);addView(game)})
        aiThread.execute{
            try{
                pose = createDetector(1)
                modelStatus = ""
            } catch (e: Exception) {
                modelStatus = "Model: " + e.message
            } catch (e: LinkageError) {
                modelStatus = "Model library: " + e.message
            }
        }
        if(ContextCompat.checkSelfPermission(this,Manifest.permission.CAMERA)==PackageManager.PERMISSION_GRANTED) preview.doOnLayout { startCamera() }
        else android.app.AlertDialog.Builder(this)
            .setTitle("MotionPlay camera / Kamera")
            .setMessage("The camera turns your movement into game controls on this phone. Frames are never uploaded.\n\nGinagamit ang kamera para sa kontrol ng laro sa teleponong ito. Walang ina-upload na larawan.")
            .setPositiveButton("Continue / Ituloy") { _, _ ->
                requestCameraPermission.launch(Manifest.permission.CAMERA)
            }
            .setNegativeButton("Later / Mamaya") { _, _ ->
                cameraStatus = "Camera permission required"
            }
            .show()
    }
    override fun onWindowFocusChanged(f:Boolean){super.onWindowFocusChanged(f);if(f)immersive()}
    private fun immersive(){window.decorView.systemUiVisibility=5894}
    private fun startCamera(){
        if (destroyed || analysis != null) return
        val future = ProcessCameraProvider.getInstance(this)
        future.addListener({
            if (destroyed || analysis != null) return@addListener
            try {
                val cameraProvider = future.get().also { provider = it }
                val rotation = preview.display?.rotation ?: Surface.ROTATION_0
                val previewUseCase = Preview.Builder().setTargetRotation(rotation).build()
                previewUseCase.setSurfaceProvider(preview.surfaceProvider)
                val resolution = ResolutionSelector.Builder()
                    .setAspectRatioStrategy(AspectRatioStrategy.RATIO_4_3_FALLBACK_AUTO_STRATEGY)
                    .setResolutionStrategy(ResolutionStrategy(
                        android.util.Size(640, 480),
                        ResolutionStrategy.FALLBACK_RULE_CLOSEST_LOWER_THEN_HIGHER
                    )).build()
                val analysisUseCase = ImageAnalysis.Builder().setResolutionSelector(resolution)
                    .setTargetRotation(rotation)
                    .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                    .setOutputImageFormat(ImageAnalysis.OUTPUT_IMAGE_FORMAT_YUV_420_888).build()
                val group = UseCaseGroup.Builder()
                    .setViewPort(checkNotNull(preview.viewPort) { "Preview layout unavailable" })
                    .addUseCase(previewUseCase).addUseCase(analysisUseCase).build()
                cameraProvider.bindToLifecycle(this, CameraSelector.DEFAULT_FRONT_CAMERA, group)
                cameraStatus = ""
                boundPreview = previewUseCase
                analysis = analysisUseCase
                analysisUseCase.setAnalyzer(cameraThread) { image ->
                    try {
                        if (!destroyed) {
                            process(image)
                            cameraStatus = ""
                        }
                    } catch (e: Exception) {
                        cameraStatus = "Frame: " + e.message
                    } finally {
                        image.close()
                    }
                }
            } catch (e: Exception) {
                cameraStatus = "Camera: " + e.message
            }
        }, ContextCompat.getMainExecutor(this))
    }

    private fun createDetector(count: Int): PoseLandmarker = PoseLandmarker.createFromOptions(this,PoseLandmarker.PoseLandmarkerOptions.builder()
                    .setBaseOptions(BaseOptions.builder().setModelAssetPath("pose_landmarker_lite.task").build())
                    .setRunningMode(RunningMode.VIDEO).setNumPoses(count)
                    .setMinPoseDetectionConfidence(0.4f).setMinTrackingConfidence(0.4f).build())

    private fun process(img: ImageProxy) {
        val now = SystemClock.elapsedRealtime()
        estimatedGaps = cameraCadence.observe(img.imageInfo.timestamp)
        val frame = CameraFrame(img)
        val gray = frame.gray(160)
        history.addLast(Pair(now,gray))
        while(history.size>12)history.removeFirst()
        val multiplayer = arcade.multiplayerTracking
        if (multiplayer != trackingMultiplayer) {
            trackingMultiplayer = multiplayer
            liveFlow.clear()
            usedAnchor = 0
        }
        val a = anchor?.takeIf { it.multiplayer == multiplayer }
        val lock = handLock
        val seeds = if (lock != null && !lock.accepts(a?.shoulders)) emptyList()
            else a?.hands.orEmpty().filter { lock == null || it.side == lock.side }
        val hands = when {
            a == null || seeds.isEmpty() || now - a.stamp >= 650 -> {
                liveFlow.clear()
                usedAnchor = a?.stamp ?: 0L
                emptyList()
            }
            a.stamp != usedAnchor -> {
                usedAnchor = a.stamp
                if (now - a.stamp >= 350 || (history.peekFirst()?.first ?: now) > a.stamp) {
                    liveFlow.clear()
                    emptyList()
                } else {
                    var old = a.frame
                    var corrected = seeds
                    for ((stamp, next) in history) {
                        if (corrected.isEmpty()) break
                        if (stamp > a.stamp) {
                            corrected = corrected.mapNotNull { Flow.move(old, next, it, allowFast = now - stamp <= 80) }
                            old = next
                        }
                    }
                    val recovered = seeds.filter { seed -> corrected.none { it.side == seed.side } }
                        .mapNotNull { seed ->
                            liveFlow.follow(seed.side, gray, now)?.takeIf {
                                hypot(it.x - seed.x, it.y - seed.y) < .3f
                            } ?: if (now - a.stamp <= 170) Flow.move(a.frame, gray, seed) else null
                        }
                    corrected + recovered
                }
            }
            else -> seeds.mapNotNull { liveFlow.follow(it.side, gray, now) }
        }
        val accepted = when {
            multiplayer -> hands.filter { pabitinLane(1f - it.x) == it.side / 2 }
            arcade.palayokTracking -> distinctSwipeHands(hands, seeds, frame.width.toFloat() / frame.height)
            else -> hands
        }
        liveFlow.remember(accepted, seeds, gray, now)
        game.updateHands(accepted, now, a?.stamp ?: 0L, frame.width, frame.height, a?.shoulders)
        val detector = pose ?: return
        if (!busy.compareAndSet(false, true)) return
        if (Build.VERSION.SDK_INT >= 29 && now - lastThermalCheck >= 2_000) {
            lastThermalCheck = now
            frameThermal = getSystemService(PowerManager::class.java).currentThermalStatus
        }
        val selectedWidth = arcade.performance.resolution
        val width = if (frameThermal >= PowerManager.THERMAL_STATUS_SEVERE) min(selectedWidth, 320) else selectedWidth
        val input = try {
            frame.bitmap(width, rgbScratch)
        } catch (e: Exception) {
            busy.set(false)
            throw e
        }
        videoTimestamp = max(now, videoTimestamp + 1)
        val timestamp = videoTimestamp
        aiThread.execute {
            try {
                val begin = SystemClock.elapsedRealtime()
                val activeDetector = if (multiplayer) multiplayerPose ?: createDetector(2).also {
                    multiplayerPose = it
                } else detector
                val mp = BitmapImageBuilder(input).build()
                val result = try { activeDetector.detectForVideo(mp, timestamp) } finally { mp.close() }
                var visibilitySum = 0f
                var visibilityCount = 0
                val candidates = result.landmarks().map { detected ->
                    fun evidence(id: Int, side: Int): PalmEvidence? = detected.getOrNull(id)?.let {
                        PalmEvidence(Hand(it.x(), it.y(), side), it.visibility().orElse(0f),
                            it.presence().orElse(-1f).takeIf { value -> value >= 0f })
                    }
                    fun point(id: Int, side: Int): Hand? = detected.getOrNull(id)?.takeIf {
                        it.visibility().orElse(1f) > 0.35f && it.x().isFinite() && it.y().isFinite()
                    }?.let { Hand(it.x(), it.y(), side) }
                    val left = point(11, 0)
                    val right = point(12, 1)
                    val shoulders = if (left != null && right != null) {
                        Shoulders.from(left, right, frame.width.toFloat() / frame.height)
                    } else null
                    val palms = handLandmarks.mapIndexedNotNull { side, ids ->
                        confirmedPalm(ids.map { evidence(it, side) }, evidence(11 + side, side), evidence(13 + side, side))
                    }
                    for (hand in palms) for (id in handLandmarks[hand.side]) {
                        val visibility = detected.getOrNull(id)?.visibility()?.orElse(-1f) ?: -1f
                        if (visibility in 0f..1f) {
                            visibilitySum += visibility
                            visibilityCount++
                        }
                    }
                    shoulders to palms
                }
                val output = if (multiplayer) {
                    candidates.mapNotNull { (shoulders, palms) ->
                        shoulders?.let(::playerLane)?.let { it to palms }
                    }.groupBy { it.first }.flatMap { (lane, candidatesInLane) ->
                        candidatesInLane.singleOrNull()?.let { laneHands(lane, it.second) }.orEmpty()
                    }
                } else candidates.firstOrNull()?.second.orEmpty()
                anchor = Sample(output, gray, now, candidates.firstOrNull()?.first, multiplayer)
                val end = SystemClock.elapsedRealtime()
                inferenceWidth = width
                val confidence = if (visibilityCount == 0) null
                    else (visibilitySum * 100 / visibilityCount).roundToInt()
                aiDiagnostics = AiDiagnostics(
                    end - begin, aiRate.update(end, true), end, result.landmarks().size, confidence
                )
                modelStatus = ""
            } catch (e: Exception) {
                modelStatus = "AI: " + e.message
            } finally {
                input.recycle()
                busy.set(false)
            }
        }
    }

    override fun onPause() {
        arcade.pause()
        game.pause()
        super.onPause()
    }

    override fun onResume() {
        super.onResume()
        arcade.resume()
        game.resume()
    }

    override fun onDestroy() {
        destroyed = true
        analysis?.clearAnalyzer()
        val useCases = listOfNotNull(boundPreview, analysis).toTypedArray()
        if (useCases.isNotEmpty()) provider?.unbind(*useCases)
        arcade.close()
        sounds.release()
        // Close the detector after the final camera callback and any inference it submitted.
        cameraThread.execute {
            aiThread.execute {
                multiplayerPose?.close()
                pose?.close()
            }
            aiThread.shutdown()
        }
        cameraThread.shutdown()
        super.onDestroy()
    }
    inner class Arena:View(this@MainActivity){
        private val paint=Paint(3)
        private var classic = false
        private var pausedAt = 0L
        private var classicRecorded = false
        private val cursorMotion = CursorMotion()
        private val gloveRect = RectF()

        fun openClassic() {
            classic = true
            start = 0L
            handLock = null
            dwell = 0L
            dwellSide = null
        }

        fun returnToHome(): Boolean {
            val wasClassic = classic
            classic = false
            handLock = null
            previous = emptyMap()
            if (wasClassic) arcade.home()
            return wasClassic || arcade.back()
        }

        fun pause() { pausedAt = SystemClock.elapsedRealtime() }
        fun resume() {
            if (pausedAt > 0 && start > 0L) start += SystemClock.elapsedRealtime() - pausedAt
            pausedAt = 0L
            cursorMotion.clear()
        }

        private fun drawGloves(canvas: Canvas, points: Map<Int, Cursor>) {
            val half = height * .06f
            paint.alpha = 255
            for ((side, point) in points) {
                val x = point.x * width
                val y = point.y * height
                if (arcade.multiplayerTracking) {
                    paint.color = if (side / 2 == 0) 0xff2474d2.toInt() else 0xffff595e.toInt()
                    canvas.drawCircle(x, y, half * 1.08f, paint)
                }
                gloveRect.set(x - half, y - half, x + half, y + half)
                canvas.drawBitmap(glove, null, gloveRect, paint)
            }
        }

        @Volatile private var tracking = TrackingFrame()
        private val renderRate = EventRate()
        private val analyzerRate = EventRate()
        private val trackedRate = EventRate()
        private var score=0
        private var start=0L
        private var kids=true
        private var dwell=0L
        private var dwellSide: Int? = null
        private var lockEnabled = false
        private var lockMessage = ""
        private var blocked=0L
        private var tx=.5f;private var ty=.45f
        private var previous = emptyMap<Int, Pair<Float, Float>>()
        private var scoredFrame = 0L
        private val glove=Bitmap.createBitmap(96,96,Bitmap.Config.ARGB_8888).apply{
            val c=Canvas(this);val p=Paint(3)
            p.color=Color.rgb(32,190,240);c.drawCircle(48f,48f,44f,p)
            p.color=Color.WHITE
            c.drawRoundRect(27f,35f,72f,77f,12f,12f,p)
            for(i in 0..3)c.drawRoundRect(27f+i*11,13f,36f+i*11,56f,5f,5f,p)
            c.drawCircle(23f,54f,10f,p)
        }
        internal fun updateHands(hands: List<Hand>, stamp: Long, aiStamp: Long, width: Int, height: Int, shoulders: Shoulders?) {
            tracking = TrackingFrame(
                hands, stamp, aiStamp, width, height,
                analyzerRate.update(stamp, true), trackedRate.update(stamp, hands.isNotEmpty()), shoulders
            )
        }
        private fun label(c:Canvas,s:String,x:Float,y:Float,size:Float=24f){
            paint.color=Color.WHITE;paint.textSize=size;paint.setShadowLayer(3f,1f,1f,Color.BLACK);c.drawText(s,x,y,paint);paint.clearShadowLayer()
        }
        private fun position(h: Hand, frame: TrackingFrame): Pair<Float, Float> {
            val frameW = frame.width
            val frameH = frame.height
            val scale=max(width.toFloat()/frameW,height.toFloat()/frameH)
            return Pair((1-h.x)*frameW*scale+(width-frameW*scale)/2,h.y*frameH*scale+(height-frameH*scale)/2)
        }
        private fun hit(x:Float,y:Float,a:Pair<Float,Float>,b:Pair<Float,Float>,r:Float):Boolean{
            val dx=b.first-a.first;val dy=b.second-a.second
            val t=(((x-a.first)*dx+(y-a.second)*dy)/(dx*dx+dy*dy+0.001f)).coerceIn(0f,1f)
            return hypot(x-a.first-t*dx,y-a.second-t*dy)<r
        }
        private fun play(side: Int? = null) {
            val frame = tracking
            val now = SystemClock.elapsedRealtime()
            if (lockEnabled) {
                val shoulders = frame.shoulders
                val selected = if (side != null) frame.hands.find { it.side == side }
                    else frame.hands.minByOrNull { hypot(it.x - .5f, it.y - .48f) }
                if (shoulders == null || selected == null || now - frame.stamp >= 180 ||
                    now - frame.aiStamp >= 350) {
                    lockMessage = "Show your shoulders and playing hand"
                    return
                }
                handLock = HandLock(selected.side, shoulders)
            }
            lockMessage = ""
            score = 0
            classicRecorded = false
            start = now
            spawn()
            previous = emptyMap()
            scoredFrame = frame.stamp
        }
        private fun spawn(){tx=(0.15+Math.random()*.7).toFloat();ty=(0.2+Math.random()*.55).toFloat()}
        override fun onDraw(c:Canvas){
            super.onDraw(c)
            val frame = tracking
            val ai = aiDiagnostics
            val now=SystemClock.elapsedRealtime()
            val renderFps = renderRate.update(now, true)
            val active=classic && start>0 && now-start<30000
            if (!active) handLock = null
            val lock = handLock
            val pts = if (now - frame.stamp < 180 && (lock == null || lock.accepts(frame.shoulders))) {
                frame.hands.filter { lock == null || it.side == lock.side }
                    .associate { it.side to position(it, frame) }
            } else emptyMap()
            val rawCursors = pts.mapValues { (_, value) ->
                Cursor(value.first / width.coerceAtLeast(1), value.second / height.coerceAtLeast(1))
            }
            val displayCursors = cursorMotion.update(rawCursors, frame.stamp, now)
            val currentAi = ai?.takeIf { now - it.completedAt < 1_000 }
            val analysisCurrent = now - frame.stamp < 1_000
            val analyzerFps = if (analysisCurrent) frame.analyzerFps else 0
            val trackedFps = if (analysisCurrent) frame.trackedFps else 0
            val aiFps = currentAi?.fps ?: 0
            val frameAge = if (frame.stamp == 0L) "--" else "${now - frame.stamp}ms"
            val aiAge = if (frame.aiStamp == 0L) "--" else "${now - frame.aiStamp}ms"
            val inferenceLabel = currentAi?.let { "${it.inferenceMs}ms" } ?: "--"
            val diagnostics = "Render $renderFps | Analyzer $analyzerFps | Tracked $trackedFps | AI $aiFps | Infer $inferenceLabel"
            val runtime = Runtime.getRuntime()
            val heap = (runtime.totalMemory() - runtime.freeMemory()) / (1024 * 1024)
            val details = "Hands ${pts.size} | Analyzer age $frameAge | AI source $aiAge | CPU $inferenceWidth px"
            val confidence = currentAi?.handConfidence?.let { "$it%" } ?: "--"
            val thermal = if (Build.VERSION.SDK_INT >= 29) frameThermal.toString() else "--"
            val health = "Pose ${currentAi?.poses ?: 0} | Visibility $confidence | Est. gaps $estimatedGaps | Heap ${heap}MB | Thermal $thermal"
            arcade.benchmark(now, "$diagnostics | $details | $health")
            if (!classic) {
                val links = if (arcade.palayokTracking) frame.hands.mapNotNull { hand ->
                    hand.linkedFrom?.let { hand.side to it }
                }.toMap() else emptyMap()
                arcade.draw(c, width, height, rawCursors, displayCursors, frame.stamp, now, links)
                drawGloves(c, displayCursors)
                drawDiagnostics(c, diagnostics, details, health)
                postInvalidateOnAnimation()
                return
            }
            if(active){
                val x=tx*width;val y=ty*height;val r=height*.075f
                paint.color=Color.rgb(240,70,100);c.drawOval(x-r,y-r*1.2f,x+r,y+r*1.2f,paint)
                paint.color=Color.WHITE;c.drawLine(x,y+r,x,y+r*1.8f,paint)
                if (scoredFrame != frame.stamp) {
                    scoredFrame = frame.stamp
                    if (pts.any { (side, point) ->
                            val old = previous[side]?.takeIf {
                                hypot(it.first - point.first, it.second - point.second) < width * .2f
                            } ?: point
                            hit(x, y, old, point, r + height * (if (kids) .065f else .025f))
                        }) {
                        score++
                        val volume = arcade.effectsVolume / 3f
                        if (volume > 0) sounds.play(pop, volume, volume, 1, 0, 1f)
                        spawn()
                    }
                }
                label(c,"Score $score   Time ${30-(now-start)/1000}",20f,40f)
            }else{
                if (start > 0 && !classicRecorded) {
                    arcade.record(ArcadeGame.CLASSIC, score)
                    classicRecorded = true
                }
                val bx=width*.5f;val by=height*.48f
                paint.color=Color.argb(220,20,100,170);c.drawRoundRect(bx-150,by-48,bx+150,by+48,18f,18f,paint)
                label(c,if(start==0L)"PLAY BALLOON POP" else "REPLAY â€¢ Score $score",bx-135,by+8,23f)
                val over = pts.entries.filter {
                    abs(it.value.first - bx) < 150 && abs(it.value.second - by) < 48
                }
                val hovering = over.find { it.key == dwellSide } ?: over.firstOrNull()
                if (hovering != null && now > blocked) {
                    if (dwellSide != hovering.key || dwell == 0L) {
                        dwellSide = hovering.key
                        dwell = now
                    }
                    if (now - dwell >= 800) {
                        play(hovering.key)
                        blocked = now + 1_000
                        dwell = 0
                    }
                } else {
                    dwell = 0
                    dwellSide = null
                }
                label(c,"Hold hand over PLAY or tap. Kids: ${if(kids)"ON" else "OFF"} (tap top right)",20f,75f,20f)
                if (lockMessage.isNotEmpty()) label(c, lockMessage, 20f, 104f, 20f)
            }
            val lockLabel = when {
                lock != null -> if (pts.isEmpty()) "Locked hand lost" else "One hand locked"
                lockEnabled -> "Hand lock: ON"
                else -> "Hand lock: OFF"
            }
            label(c, lockLabel, width * .42f, 40f, 22f)
            drawGloves(c, displayCursors)
            previous = pts
            label(c, "Home", width * .87f, 40f, 22f)
            drawDiagnostics(c, diagnostics, details, health)
            postInvalidateOnAnimation()
        }

        private fun drawDiagnostics(c: Canvas, rates: String, details: String, health: String) {
            val status = cameraStatus.ifEmpty { modelStatus }
            if (!arcade.diagnostics && status.isEmpty()) return
            paint.color = Color.argb(190, 0, 0, 0)
            c.drawRect(0f, height - 72f, width.toFloat(), height.toFloat(), paint)
            if (arcade.diagnostics) {
                label(c, rates, 12f, height - 50f, 18f)
                label(c, details, 12f, height - 29f, 17f)
                label(c, "$health $status", 12f, height - 9f, 17f)
            } else label(c, status, 12f, height - 12f, 18f)
        }
        override fun onTouchEvent(e:android.view.MotionEvent):Boolean{
            if(e.action==android.view.MotionEvent.ACTION_UP){
                if (!classic) {
                    arcade.touch(e.x, e.y, width, height, SystemClock.elapsedRealtime())
                    return true
                }
                if (e.x > width * .84f && e.y < 62f) return returnToHome()
                if(e.x>width*.8f && e.y<height*.25f)kids=!kids
                else if ((start == 0L || SystemClock.elapsedRealtime() - start >= 30_000) &&
                    e.x > width * .4f && e.x < width * .65f && e.y < 64f) {
                    lockEnabled = !lockEnabled
                    lockMessage = ""
                    dwell = 0
                }
                else if(start==0L || SystemClock.elapsedRealtime()-start>=30000)play()
            }
            return true
        }
    }
}
