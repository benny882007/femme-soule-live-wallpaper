package com.benny882007.femmesoule

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Shader
import android.os.SystemClock
import android.util.Log
import android.view.Choreographer
import android.service.wallpaper.WallpaperService
import android.view.SurfaceHolder
import kotlin.math.sin
import kotlin.random.Random

private data class Particle(
    val x: Float, val y: Float, val speed: Float, val radius: Float, val phase: Float
)

private const val FRAME_INTERVAL_MS = 33L
private const val LOG_TAG = "FemmeSouleWallpaper"

class FemmeSouleWallpaperService : WallpaperService() {
    override fun onCreateEngine(): Engine = FemmeSouleEngine()

    private inner class FemmeSouleEngine : Engine() {
        private val choreographer = Choreographer.getInstance()
        private val renderLoopState = RenderLoopState()
        private val animationTimeline = AnimationTimeline()
        private var width = 1f
        private var height = 1f
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        private var backgroundShader: LinearGradient? = null
        private var ambientGlowShader: RadialGradient? = null
        private var faceShader: LinearGradient? = null
        private val hairPath = Path().apply {
            moveTo(-112f, -125f); quadTo(-150f, -205f, -83f, -226f)
            quadTo(-68f, -276f, -28f, -240f); quadTo(12f, -286f, 48f, -234f)
            quadTo(105f, -260f, 119f, -180f); quadTo(145f, -88f, 112f, 36f)
            quadTo(82f, 115f, 62f, 132f); lineTo(-68f, 132f)
            quadTo(-126f, 60f, -112f, -125f); close()
        }
        private val hornsPath = Path().apply {
            moveTo(-72f, -205f); quadTo(-111f, -270f, -52f, -246f); lineTo(-34f, -198f); close()
            moveTo(55f, -207f); quadTo(98f, -276f, 108f, -220f); lineTo(76f, -185f); close()
        }
        private val dressPath = Path().apply {
            moveTo(-42f, -22f); quadTo(-82f, 12f, -92f, 100f)
            lineTo(-128f, 255f); quadTo(0f, 292f, 128f, 255f)
            lineTo(92f, 100f); quadTo(82f, 12f, 42f, -22f); close()
        }
        private val particles = List(34) {
            Particle(Random.nextFloat(), Random.nextFloat(), 0.15f + Random.nextFloat() * 0.65f,
                1.0f + Random.nextFloat() * 2.2f, Random.nextFloat() * 6.28f)
        }

        private val frameCallback: Choreographer.FrameCallback = Choreographer.FrameCallback {
            if (!renderLoopState.shouldRender) return@FrameCallback
            if (drawScene()) {
                choreographer.postFrameCallbackDelayed(frameCallback, FRAME_INTERVAL_MS)
            } else {
                Log.w(LOG_TAG, "Frame loop paused after Canvas rendering failure")
            }
        }

        override fun onCreate(surfaceHolder: SurfaceHolder) {
            super.onCreate(surfaceHolder)
            // Launcher-page parallax is not implemented.
            setOffsetNotificationsEnabled(false)
        }

        override fun onSurfaceCreated(holder: SurfaceHolder) {
            super.onSurfaceCreated(holder)
            renderLoopState.onSurfaceCreated()
            syncAnimationTimeline()
            updateRenderLoop()
        }

        override fun onSurfaceChanged(holder: SurfaceHolder, format: Int, w: Int, h: Int) {
            super.onSurfaceChanged(holder, format, w, h)
            width = w.toFloat().coerceAtLeast(1f)
            height = h.toFloat().coerceAtLeast(1f)
            rebuildShaders()
            drawScene()
        }

        override fun onSurfaceDestroyed(holder: SurfaceHolder) {
            animationTimeline.pause(SystemClock.elapsedRealtimeNanos())
            renderLoopState.onSurfaceDestroyed()
            stopRenderLoop()
            super.onSurfaceDestroyed(holder)
        }

        override fun onVisibilityChanged(isVisible: Boolean) {
            super.onVisibilityChanged(isVisible)
            renderLoopState.onVisibilityChanged(isVisible)
            syncAnimationTimeline()
            updateRenderLoop()
        }

        override fun onDestroy() {
            animationTimeline.pause(SystemClock.elapsedRealtimeNanos())
            renderLoopState.onEngineDestroyed()
            stopRenderLoop()
            super.onDestroy()
        }

        private fun syncAnimationTimeline() {
            val now = SystemClock.elapsedRealtimeNanos()
            if (renderLoopState.shouldRender) {
                animationTimeline.resume(now)
            } else {
                animationTimeline.pause(now)
            }
        }

        private fun updateRenderLoop() {
            if (renderLoopState.shouldRender) {
                choreographer.removeFrameCallback(frameCallback)
                choreographer.postFrameCallback(frameCallback)
            } else {
                stopRenderLoop()
            }
        }

        private fun stopRenderLoop() {
            choreographer.removeFrameCallback(frameCallback)
        }

        private fun rebuildShaders() {
            backgroundShader = LinearGradient(
                0f, 0f, width, height,
                intArrayOf(0xFF160D20.toInt(), 0xFF40213D.toInt(), 0xFF100B18.toInt()),
                null, Shader.TileMode.CLAMP
            )
            ambientGlowShader = RadialGradient(
                width * 0.52f, height * 0.37f, width * 0.72f,
                intArrayOf(0x667F3B70, 0x223A1C42, Color.TRANSPARENT),
                null, Shader.TileMode.CLAMP
            )
            faceShader = LinearGradient(
                -65f, -175f, 65f, 5f,
                0xFFFFD5E6.toInt(), 0xFFE79BBC.toInt(), Shader.TileMode.CLAMP
            )
        }

        private fun drawScene(): Boolean {
            val holder = surfaceHolder
            val hardwareCanvas = try {
                holder.lockHardwareCanvas()
            } catch (error: Exception) {
                Log.w(LOG_TAG, "Hardware Canvas unavailable; trying software Canvas", error)
                null
            }
            val canvas = hardwareCanvas ?: try {
                holder.lockCanvas()
            } catch (error: Exception) {
                Log.e(LOG_TAG, "Unable to lock software Canvas", error)
                null
            } ?: return false

            var rendered = false
            var posted = false
            try {
                if (backgroundShader == null || ambientGlowShader == null || faceShader == null) {
                    rebuildShaders()
                }
                val t = animationTimeline.elapsedSeconds(SystemClock.elapsedRealtimeNanos())
                renderBackground(canvas, t)
                renderAmbient(canvas, t)
                renderCharacter(canvas, t)
                renderForeground(canvas, t)
                rendered = true
            } catch (error: Exception) {
                Log.e(LOG_TAG, "Scene rendering failed", error)
            } finally {
                try {
                    holder.unlockCanvasAndPost(canvas)
                    posted = true
                } catch (error: Exception) {
                    Log.e(LOG_TAG, "Unable to post rendered Canvas", error)
                }
            }
            return rendered && posted
        }

        private fun renderBackground(c: Canvas, t: Float) {
            paint.shader = backgroundShader
            c.drawRect(0f, 0f, width, height, paint)
            paint.shader = null

            paint.shader = ambientGlowShader
            c.drawRect(0f, 0f, width, height, paint)
            paint.shader = null

            paint.color = 0x553C1E3A
            val barY = height * 0.19f
            c.drawRect(0f, barY, width, barY + height * 0.012f, paint)
            for (i in 0..4) {
                val x = width * (0.08f + i * 0.21f)
                paint.color = 0x223F182F
                c.drawRoundRect(x, height * 0.09f, x + width * 0.13f, height * 0.48f, 12f, 12f, paint)
                paint.color = 0x33F2A5CA
                c.drawCircle(x + width * 0.065f, height * 0.25f, width * 0.025f, paint)
            }
        }

        private fun renderAmbient(c: Canvas, t: Float) {
            particles.forEach { p ->
                val x = (p.x * width + sin(t * p.speed + p.phase) * width * 0.012f + width) % width
                val y = (p.y * height - (t * p.speed * 5f) % height + height) % height
                val pulse = (0.35f + 0.65f * sin(t * 1.4f + p.phase).toFloat().let { (it + 1f) / 2f })
                paint.color = Color.argb((90 * pulse).toInt(), 255, 190, 220)
                c.drawCircle(x, y, p.radius, paint)
            }
        }

        private fun renderCharacter(c: Canvas, t: Float) {
            val scale = minOf(width / 420f, height / 760f)
            val cx = width * 0.5f
            val bob = sin(t * 1.15f).toFloat() * height * 0.006f
            c.save()
            c.translate(cx, height * 0.53f + bob)
            c.scale(scale, scale)

            // Hair silhouette and horn shapes — temporary original placeholder art.
            paint.color = 0xFF9B477F.toInt()
            c.drawPath(hairPath, paint)

            paint.color = 0xFFE9A7C9.toInt()
            c.drawPath(hornsPath, paint)

            paint.shader = faceShader
            c.drawOval(-69f, -190f, 69f, -20f, paint)
            paint.shader = null

            // Eyes and a subtle blink.
            val blink = if (sin(t * 0.7f) > 0.992f) 0.12f else 1f
            paint.color = 0xFF542342.toInt()
            c.drawOval(-42f, -105f, -10f, -105f + 18f * blink, paint)
            c.drawOval(10f, -105f, 42f, -105f + 18f * blink, paint)
            paint.color = 0xFF17101D.toInt()
            if (blink > 0.5f) {
                c.drawCircle(-26f, -98f, 5f, paint)
                c.drawCircle(26f, -98f, 5f, paint)
            }

            // Dark dress silhouette.
            paint.color = 0xFF211522.toInt()
            c.drawPath(dressPath, paint)
            paint.color = 0xFFB85D91.toInt()
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = 2.5f
            c.drawLine(-42f, -18f, 0f, 56f, paint)
            c.drawLine(42f, -18f, 0f, 56f, paint)

            // Soft rim light.
            paint.strokeWidth = 3f
            paint.color = 0x668F4D83
            c.drawPath(hairPath, paint)
            paint.style = Paint.Style.FILL
            c.restore()
        }

        private fun renderForeground(c: Canvas, t: Float) {
            paint.color = 0x55F0B0D0
            c.drawRect(0f, height * 0.91f, width, height * 0.913f, paint)
            paint.color = 0xFFECC7DC.toInt()
            paint.textAlign = Paint.Align.CENTER
            paint.textSize = width * 0.045f
            paint.letterSpacing = 0.18f
            c.drawText("PANDEMONIUM", width * 0.5f, height * 0.925f, paint)
            paint.textSize = width * 0.022f
            paint.color = 0xFFB88BAE.toInt()
            c.drawText("A QUIET NIGHT WITH FEMME SOULE", width * 0.5f, height * 0.948f, paint)
            paint.letterSpacing = 0f
        }

    }
}
