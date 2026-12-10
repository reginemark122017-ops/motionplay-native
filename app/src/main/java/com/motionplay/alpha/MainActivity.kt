package com.motionplay.alpha

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.*
import android.os.Bundle
import android.os.SystemClock
import android.view.*
import android.widget.FrameLayout
import androidx.activity.ComponentActivity
import androidx.camera.core.*
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.core.content.ContextCompat
import com.google.mediapipe.framework.image.BitmapImageBuilder
import com.google.mediapipe.tasks.core.BaseOptions
import com.google.mediapipe.tasks.vision.core.RunningMode
import com.google.mediapipe.tasks.vision.poselandmarker.PoseLandmarker
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.*

data class Sample(val hands:List<Hand>,val frame:Gray,val stamp:Long)
class MainActivity:ComponentActivity(){
    private val cameraThread=Executors.newSingleThreadExecutor()
    private val aiThread=Executors.newSingleThreadExecutor()
    private val busy=AtomicBoolean(false)
    @Volatile private var pose:PoseLandmarker?=null
    @Volatile private var anchor:Sample?=null
    @Volatile private var inference=0L
    @Volatile private var aiFps=0f
    @Volatile private var error="Loading CPU model"
    @Volatile private var frameW=640
    @Volatile private var frameH=480
    private var prev:Gray?=null
    private val history=java.util.ArrayDeque<Pair<Long,Gray>>()
    private var usedAnchor=0L
    private var hands=emptyList<Hand>()
    private var handStamp=0L
    private var lastAi=0L
    private lateinit var preview:PreviewView
    private lateinit var game:Arena
    private var provider:ProcessCameraProvider?=null
    private val sounds=android.media.SoundPool.Builder().setMaxStreams(2).build()
    private var pop=0
    override fun onCreate(state:Bundle?){
        super.onCreate(state)
        pop=sounds.load(this,R.raw.pop,1)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        immersive()
        preview=PreviewView(this).apply{ implementationMode=PreviewView.ImplementationMode.COMPATIBLE;scaleType=PreviewView.ScaleType.FILL_CENTER }
        game=Arena()
        setContentView(FrameLayout(this).apply{addView(preview);addView(game)})
        aiThread.execute{
            try{
                pose=PoseLandmarker.createFromOptions(this,PoseLandmarker.PoseLandmarkerOptions.builder()
                    .setBaseOptions(BaseOptions.builder().setModelAssetPath("pose_landmarker_lite.task").build())
                    .setRunningMode(RunningMode.VIDEO).setNumPoses(1)
                    .setMinPoseDetectionConfidence(0.4f).setMinTrackingConfidence(0.4f).build())
                error=""
            }catch(e:Exception){error="Model: "+e.message}
        }
        if(ContextCompat.checkSelfPermission(this,Manifest.permission.CAMERA)==PackageManager.PERMISSION_GRANTED) startCamera()
        else requestPermissions(arrayOf(Manifest.permission.CAMERA),7)
    }
    override fun onWindowFocusChanged(f:Boolean){super.onWindowFocusChanged(f);if(f)immersive()}
    private fun immersive(){window.decorView.systemUiVisibility=5894}
    override fun onRequestPermissionsResult(r:Int,p:Array<out String>,g:IntArray){super.onRequestPermissionsResult(r,p,g);if(r==7 && g.firstOrNull()==PackageManager.PERMISSION_GRANTED)startCamera() else error="Camera permission required"}
    private fun startCamera(){
        val f=ProcessCameraProvider.getInstance(this)
        f.addListener({
            try{
                provider=f.get()
                val rotation=preview.display?.rotation?:Surface.ROTATION_0
                val pr=Preview.Builder().setTargetAspectRatio(AspectRatio.RATIO_4_3).setTargetRotation(rotation).build()
                pr.setSurfaceProvider(preview.surfaceProvider)
                val analysis=ImageAnalysis.Builder().setTargetResolution(android.util.Size(640,480)).setTargetRotation(rotation)
                    .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                    .setOutputImageFormat(ImageAnalysis.OUTPUT_IMAGE_FORMAT_RGBA_8888).build()
                analysis.setAnalyzer(cameraThread){img->try{process(img)}catch(e:Exception){error="Frame: "+e.message}finally{img.close()}}
                provider!!.unbindAll()
                provider!!.bindToLifecycle(this,CameraSelector.DEFAULT_FRONT_CAMERA,pr,analysis)
            }catch(e:Exception){error="Camera: "+e.message}
        },ContextCompat.getMainExecutor(this))
    }
    private fun process(img:ImageProxy){
        val now=SystemClock.elapsedRealtime()
        val p=img.planes[0];val buf=p.buffer
        val w=img.width;val h=img.height
        val colors=IntArray(w*h)
        for(y in 0 until h)for(x in 0 until w){
            val i=y*p.rowStride+x*p.pixelStride
            colors[y*w+x]=Color.rgb(buf.get(i+1).toInt() and 255,buf.get(i+2).toInt() and 255,buf.get(i+3).toInt() and 255)
        }
        val raw=Bitmap.createBitmap(colors,w,h,Bitmap.Config.ARGB_8888)
        val rotation=img.imageInfo.rotationDegrees
        val upright=if(rotation==0)raw else Bitmap.createBitmap(raw,0,0,w,h,Matrix().apply{postRotate(rotation.toFloat())},false)
        frameW=upright.width;frameH=upright.height
        val gw=160;val gh=(gw*upright.height/upright.width).coerceAtLeast(1)
        val small=Bitmap.createScaledBitmap(upright,gw,gh,false)
        val px=IntArray(gw*gh);small.getPixels(px,0,gw,0,0,gw,gh)
        val gray=Gray(gw,gh,ByteArray(px.size){i->val c=px[i];((Color.red(c)*77+Color.green(c)*150+Color.blue(c)*29) shr 8).toByte()})
        if(small!==upright)small.recycle()
        history.addLast(Pair(now,gray))
        while(history.size>12)history.removeFirst()
        val a=anchor
        if(a!=null && a.stamp!=usedAnchor){
            hands=if(now-a.stamp<350){
                var old=a.frame
                var corrected=a.hands
                for((stamp,next) in history){if(stamp>a.stamp){corrected=corrected.mapNotNull{Flow.move(old,next,it)};old=next}}
                corrected
            }else emptyList()
            usedAnchor=a.stamp;handStamp=now
        }else if(prev!=null && now-handStamp<350 && a!=null && now-a.stamp<650){
            hands=hands.mapNotNull{Flow.move(prev!!,gray,it)}
            if(hands.isNotEmpty())handStamp=now
        }else hands=emptyList()
        prev=gray
        game.updateHands(hands,now, a?.stamp?:0L)
        val detector=pose
        if(detector!=null && busy.compareAndSet(false,true)){
            val aw=384;val ah=(aw*upright.height/upright.width).coerceAtLeast(1)
            val scaled=Bitmap.createScaledBitmap(upright,aw,ah,true)
            val input=if(scaled===upright)upright.copy(Bitmap.Config.ARGB_8888,false) else scaled
            // Own the bitmap on the AI executor, never queue another inference.
            aiThread.execute{
                try{
                    val begin=SystemClock.elapsedRealtime()
                    val mp=BitmapImageBuilder(input).build()
                    val result=try{detector.detectForVideo(mp,now)}finally{mp.close()}
                    val out=mutableListOf<Hand>()
                    for(l in result.landmarks()){
                        for(ids in listOf(listOf(15,17,19,21),listOf(16,18,20,22))){
                            val good=ids.map{l[it]}.filter{it.visibility().orElse(1f)>0.35f}
                            if(good.isNotEmpty())out.add(Hand(good.map{it.x()}.average().toFloat(),good.map{it.y()}.average().toFloat()))
                        }
                    }
                    anchor=Sample(out,gray,now)
                    val end=SystemClock.elapsedRealtime();inference=end-begin
                    if(lastAi>0)aiFps=1000f/(end-lastAi).coerceAtLeast(1)
                    lastAi=end
                }catch(e:Exception){error="AI: "+e.message}finally{input.recycle();busy.set(false)}
            }
        }
        if(upright!==raw)upright.recycle()
        raw.recycle()
    }
    override fun onDestroy(){
        provider?.unbindAll()
        sounds.release()
        cameraThread.shutdown()
        aiThread.execute{pose?.close()}
        aiThread.shutdown()
        super.onDestroy()
    }
    inner class Arena:View(this@MainActivity){
        private val paint=Paint(3)
        @Volatile private var tracked=emptyList<Hand>()
        @Volatile private var update=0L
        @Volatile private var aiStamp=0L
        @Volatile private var handFps=0f
        private var renderFps=0f
        private var lastDraw=0L
        private var score=0
        private var start=0L
        private var kids=true
        private var dwell=0L
        private var blocked=0L
        private var tx=.5f;private var ty=.45f
        private var previous=emptyList<Pair<Float,Float>>()
        private val glove=Bitmap.createBitmap(96,96,Bitmap.Config.ARGB_8888).apply{
            val c=Canvas(this);val p=Paint(3)
            p.color=Color.rgb(32,190,240);c.drawCircle(48f,48f,44f,p)
            p.color=Color.WHITE
            c.drawRoundRect(27f,35f,72f,77f,12f,12f,p)
            for(i in 0..3)c.drawRoundRect(27f+i*11,13f,36f+i*11,56f,5f,5f,p)
            c.drawCircle(23f,54f,10f,p)
        }
        fun updateHands(h:List<Hand>,t:Long,a:Long){
            if(update>0 && h.isNotEmpty())handFps=1000f/(t-update).coerceAtLeast(1)
            tracked=h;update=t;aiStamp=a
        }
        private fun label(c:Canvas,s:String,x:Float,y:Float,size:Float=24f){
            paint.color=Color.WHITE;paint.textSize=size;paint.setShadowLayer(3f,1f,1f,Color.BLACK);c.drawText(s,x,y,paint);paint.clearShadowLayer()
        }
        private fun position(h:Hand):Pair<Float,Float>{
            val scale=max(width.toFloat()/frameW,height.toFloat()/frameH)
            return Pair((1-h.x)*frameW*scale+(width-frameW*scale)/2,h.y*frameH*scale+(height-frameH*scale)/2)
        }
        private fun hit(x:Float,y:Float,a:Pair<Float,Float>,b:Pair<Float,Float>,r:Float):Boolean{
            val dx=b.first-a.first;val dy=b.second-a.second
            val t=(((x-a.first)*dx+(y-a.second)*dy)/(dx*dx+dy*dy+0.001f)).coerceIn(0f,1f)
            return hypot(x-a.first-t*dx,y-a.second-t*dy)<r
        }
        private fun play(){score=0;start=SystemClock.elapsedRealtime();spawn();previous=emptyList()}
        private fun spawn(){tx=(0.15+Math.random()*.7).toFloat();ty=(0.2+Math.random()*.55).toFloat()}
        override fun onDraw(c:Canvas){
            super.onDraw(c)
            val now=SystemClock.elapsedRealtime()
            if(lastDraw>0)renderFps=renderFps*.9f+100f/(now-lastDraw).coerceAtLeast(1)
            lastDraw=now
            val pts=if(now-update<180)tracked.map{position(it)}else emptyList()
            val active=start>0 && now-start<30000
            if(active){
                val x=tx*width;val y=ty*height;val r=height*.075f
                paint.color=Color.rgb(240,70,100);c.drawOval(x-r,y-r*1.2f,x+r,y+r*1.2f,paint)
                paint.color=Color.WHITE;c.drawLine(x,y+r,x,y+r*1.8f,paint)
                if(pts.withIndex().any{(i,p)->val old=previous.getOrNull(i)?.takeIf{hypot(it.first-p.first,it.second-p.second)<width*.2f}?:p;hit(x,y,old,p,r+height*(if(kids).065f else .025f))}){score++;sounds.play(pop,0.6f,0.6f,1,0,1f);spawn()}
                label(c,"Score $score   Time ${30-(now-start)/1000}",20f,40f)
            }else{
                val bx=width*.5f;val by=height*.48f
                paint.color=Color.argb(220,20,100,170);c.drawRoundRect(bx-150,by-48,bx+150,by+48,18f,18f,paint)
                label(c,if(start==0L)"PLAY BALLOON POP" else "REPLAY • Score $score",bx-135,by+8,23f)
                val over=pts.any{abs(it.first-bx)<150 && abs(it.second-by)<48}
                if(over && now>blocked){if(dwell==0L)dwell=now;if(now-dwell>800){play();blocked=now+1000;dwell=0}}else dwell=0
                label(c,"Hold hand over PLAY or tap. Kids: ${if(kids)"ON" else "OFF"} (tap top right)",20f,75f,20f)
            }
            for(p in pts){val s=height*.12f;c.drawBitmap(glove,null,RectF(p.first-s/2,p.second-s/2,p.first+s/2,p.second+s/2),paint)}
            previous=pts
            paint.color=Color.argb(180,0,0,0);c.drawRect(0f,height-65f,width.toFloat(),height.toFloat(),paint)
            label(c,"Render ${renderFps.toInt()} FPS | AI ${aiFps.toInt()} FPS | Flow ${if(pts.isEmpty())0 else handFps.toInt()} FPS | inference ${inference}ms",12f,height-38f,19f)
            label(c,"Frame age ${if(update==0L)"--" else (now-update).toString()}ms | AI age ${if(aiStamp==0L)"--" else (now-aiStamp).toString()}ms | CPU $error",12f,height-12f,18f)
            postInvalidateOnAnimation()
        }
        override fun onTouchEvent(e:android.view.MotionEvent):Boolean{
            if(e.action==android.view.MotionEvent.ACTION_UP){
                if(e.x>width*.8f && e.y<height*.25f)kids=!kids
                else if(start==0L || SystemClock.elapsedRealtime()-start>=30000)play()
            }
            return true
        }
    }
}
