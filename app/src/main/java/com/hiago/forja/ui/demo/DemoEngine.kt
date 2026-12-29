package com.hiago.forja.ui.demo

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Matrix
import android.graphics.SurfaceTexture
import android.opengl.EGL14
import android.opengl.EGLConfig
import android.opengl.EGLContext
import android.opengl.EGLDisplay
import android.opengl.EGLExt
import android.opengl.EGLSurface
import android.opengl.GLES30
import android.os.Handler
import android.os.HandlerThread
import android.os.Process
import android.util.Log
import android.util.LruCache
import android.view.Choreographer
import android.view.TextureView
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.android.asCoroutineDispatcher
import kotlinx.coroutines.withContext
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.sin

/**
 * Desenha as demonstrações numa thread própria, com um único contexto OpenGL para o app inteiro:
 * a malha é carregada uma vez e serve tanto para a animação ([DemoView]) quanto para as miniaturas ([thumb]).
 * Se o aparelho não conseguir, [broken] fica verdadeiro e o app segue funcionando sem o desenho.
 */
object DemoEngine {
    private const val TAG = "DemoEngine"

    /** estado do Compose: a tela troca o desenho por um aviso */
    var broken by mutableStateOf(false)
        private set

    private val handler by lazy { Handler(HandlerThread("demonstracao", Process.THREAD_PRIORITY_DISPLAY).apply { start() }.looper) }
    private val dispatcher by lazy { handler.asCoroutineDispatcher() }
    private val thumbs = object : LruCache<String, Bitmap>(12 * 1024 * 1024) {
        override fun sizeOf(key: String, value: Bitmap) = value.byteCount
    }

    @Volatile private lateinit var app: Context

    // ----- daqui para baixo, só a thread do desenho mexe -----
    private var gl: Gl? = null
    private var mesh: BodyMesh? = null
    private val live = ArrayList<Live>()
    private var scheduled = false

    /** Tela do OpenGL + desenhista. */
    internal class Gl(val display: EGLDisplay, val config: EGLConfig, val context: EGLContext, val idle: EGLSurface) {
        lateinit var renderer: BodyRenderer
        var target: ThumbTarget? = null
    }

    internal class ThumbTarget(val size: Int, val ids: IntArray, val pixels: ByteBuffer)

    /** Uma animação na tela. */
    class Live internal constructor(private val texture: SurfaceTexture, private val width: Int, private val height: Int, private val demo: Demo) {
        private val frame by lazy { demo.frame() }
        private val start = System.nanoTime()
        private var last = 0L
        internal var surface: EGLSurface? = null

        @Volatile var drag = 0f
        @Volatile var running = true

        internal fun draw(gl: Gl, now: Long) {
            if (now - last < MIN_FRAME_NS) return
            last = now
            val s = surface ?: EGL14.eglCreateWindowSurface(gl.display, gl.config, texture, intArrayOf(EGL14.EGL_NONE), 0).also {
                check(it != null && it != EGL14.EGL_NO_SURFACE) { "superfície: ${EGL14.eglGetError()}" }
                surface = it
            }
            check(EGL14.eglMakeCurrent(gl.display, s, s, gl.context)) { "makeCurrent: ${EGL14.eglGetError()}" }
            val ms = (now - start) / 1_000_000L
            val t = (ms % demo.periodMs) / demo.periodMs.toFloat()
            val rig = demo.poseAt(t)
            // enche o peito antes da força e solta o ar durante ela
            val body = solve(rig).also { it.breathe(0.03f * (1f - demo.effortAt(t))) }
            val sway = SWAY * sin(2 * PI * (ms % SWAY_MS) / SWAY_MS).toFloat()
            gl.renderer.draw(demo, body, buildScene(demo, body), frame, demo.yaw + sway + drag, width, height, open = rig.opensHands(), effort = demo.effortAt(t))
            check(EGL14.eglSwapBuffers(gl.display, s)) { "swap: ${EGL14.eglGetError()}" }
        }

        internal fun release(gl: Gl?) {
            val s = surface ?: return
            surface = null
            if (gl == null) return
            EGL14.eglMakeCurrent(gl.display, gl.idle, gl.idle, gl.context)
            EGL14.eglDestroySurface(gl.display, s)
        }

        internal fun releaseTexture() = texture.release()
    }

    /** Começa a animar em [texture]. Chamar [stop] quando a superfície for destruída. */
    fun start(context: Context, texture: SurfaceTexture, width: Int, height: Int, demo: Demo, drag: Float): Live {
        app = context.applicationContext
        val l = Live(texture, width, height, demo)
        l.drag = drag
        handler.post {
            live += l
            guarded { setup() }
            schedule()
        }
        return l
    }

    /** Para de vez; com [releaseTexture], libera também a superfície que a tela já abandonou. */
    fun stop(l: Live, releaseTexture: Boolean) {
        handler.post {
            live -= l
            guarded { l.release(gl) }
            if (releaseTexture) l.releaseTexture()
        }
    }

    fun setRunning(l: Live, on: Boolean) {
        l.running = on
        if (on) handler.post { schedule() }
    }

    private val tick = Choreographer.FrameCallback { now ->
        scheduled = false
        guarded {
            setup()
            val g = gl
            if (g != null) for (l in live) if (l.running) l.draw(g, now)
        }
        schedule()
    }

    private fun schedule() {
        if (scheduled || broken || live.none { it.running }) return
        scheduled = true
        Choreographer.getInstance().postFrameCallback(tick)
    }

    fun cachedThumb(name: String, group: String, px: Int): Bitmap? = thumbs.get("$name|$group|$px")

    /** Miniatura parada de [px] pixels, com fundo transparente; null se o aparelho não conseguir desenhar. */
    suspend fun thumb(context: Context, name: String, group: String, px: Int): Bitmap? {
        cachedThumb(name, group, px)?.let { return it }
        if (broken) return null
        app = context.applicationContext
        return withContext(dispatcher) {
            var out: Bitmap? = null
            guarded {
                setup()
                val demo = DemoLibrary.forExercise(name, group)
                val shared = "#${demo.id}|$px"
                out = thumbs.get(shared) ?: gl?.let { drawThumb(it, demo, px) }?.also { thumbs.put(shared, it) }
                out?.let { thumbs.put("$name|$group|$px", it) }
            }
            out
        }
    }

    private fun drawThumb(gl: Gl, demo: Demo, px: Int): Bitmap {
        EGL14.eglMakeCurrent(gl.display, gl.idle, gl.idle, gl.context)
        val size = px * 2 // desenha no dobro e reduz, para suavizar as bordas
        val target = gl.target?.takeIf { it.size == size } ?: thumbTarget(gl, size)
        val rig = demo.thumbPose()
        val body = solve(rig)
        gl.renderer.draw(demo, body, buildScene(demo, body), demo.thumbFrame(), demo.yaw, size, size, target.ids[0], rig.opensHands(), floor = false)
        target.pixels.position(0)
        GLES30.glReadPixels(0, 0, size, size, GLES30.GL_RGBA, GLES30.GL_UNSIGNED_BYTE, target.pixels)
        val error = GLES30.glGetError()
        check(error == GLES30.GL_NO_ERROR) { "miniatura: erro $error" }
        target.pixels.position(0)
        val big = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        big.copyPixelsFromBuffer(target.pixels)
        // o OpenGL guarda a imagem de baixo para cima
        val small = Bitmap.createBitmap(big, 0, 0, size, size, Matrix().apply { setScale(0.5f, -0.5f) }, true)
        big.recycle()
        return small
    }

    private fun thumbTarget(gl: Gl, size: Int): ThumbTarget {
        gl.target?.let {
            GLES30.glDeleteFramebuffers(1, it.ids, 0)
            GLES30.glDeleteRenderbuffers(2, it.ids, 1)
        }
        gl.target = null
        val id = IntArray(3)
        GLES30.glGenFramebuffers(1, id, 0)
        GLES30.glGenRenderbuffers(2, id, 1)
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, id[0])
        for ((i, f) in listOf(1 to GLES30.GL_RGBA8, 2 to GLES30.GL_DEPTH_COMPONENT24)) {
            GLES30.glBindRenderbuffer(GLES30.GL_RENDERBUFFER, id[i])
            GLES30.glRenderbufferStorage(GLES30.GL_RENDERBUFFER, f, size, size)
            val at = if (i == 1) GLES30.GL_COLOR_ATTACHMENT0 else GLES30.GL_DEPTH_ATTACHMENT
            GLES30.glFramebufferRenderbuffer(GLES30.GL_FRAMEBUFFER, at, GLES30.GL_RENDERBUFFER, id[i])
        }
        check(GLES30.glCheckFramebufferStatus(GLES30.GL_FRAMEBUFFER) == GLES30.GL_FRAMEBUFFER_COMPLETE) { "framebuffer da miniatura" }
        return ThumbTarget(size, id, ByteBuffer.allocateDirect(size * size * 4).order(ByteOrder.nativeOrder())).also { gl.target = it }
    }

    private fun setup() {
        if (gl != null || broken) return
        val display = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY)
        val version = IntArray(2)
        check(EGL14.eglInitialize(display, version, 0, version, 1)) { "eglInitialize" }
        // bordas suavizadas em 4x quando o aparelho tiver
        val config = listOf(4, 0).firstNotNullOfOrNull { choose(display, it) } ?: error("sem configuração OpenGL ES 3")
        val context3 = EGL14.eglCreateContext(display, config, EGL14.EGL_NO_CONTEXT, intArrayOf(EGL14.EGL_CONTEXT_CLIENT_VERSION, 3, EGL14.EGL_NONE), 0)
        check(context3 != null && context3 != EGL14.EGL_NO_CONTEXT) { "eglCreateContext" }
        val idle = EGL14.eglCreatePbufferSurface(display, config, intArrayOf(EGL14.EGL_WIDTH, 1, EGL14.EGL_HEIGHT, 1, EGL14.EGL_NONE), 0)
        check(EGL14.eglMakeCurrent(display, idle, idle, context3)) { "eglMakeCurrent" }
        val m = mesh ?: BodyMesh(app.assets.open("boneco.bin")).also { mesh = it }
        gl = Gl(display, config, context3, idle).also { it.renderer = BodyRenderer(m) }
    }

    private fun choose(display: EGLDisplay, samples: Int): EGLConfig? {
        val out = arrayOfNulls<EGLConfig>(1)
        val n = IntArray(1)
        val want = intArrayOf(
            EGL14.EGL_RED_SIZE, 8, EGL14.EGL_GREEN_SIZE, 8, EGL14.EGL_BLUE_SIZE, 8, EGL14.EGL_ALPHA_SIZE, 8,
            EGL14.EGL_DEPTH_SIZE, 16, EGL14.EGL_SAMPLES, samples,
            EGL14.EGL_SURFACE_TYPE, EGL14.EGL_WINDOW_BIT or EGL14.EGL_PBUFFER_BIT,
            EGL14.EGL_RENDERABLE_TYPE, EGLExt.EGL_OPENGL_ES3_BIT_KHR, EGL14.EGL_NONE,
        )
        return if (EGL14.eglChooseConfig(display, want, 0, out, 0, 1, n, 0) && n[0] > 0) out[0] else null
    }

    private var failures = 0

    /**
     * Um erro do OpenGL (superfície que sumiu, contexto perdido) recomeça do zero;
     * se continuar dando errado, desiste para não gastar bateria.
     */
    private inline fun guarded(work: () -> Unit) {
        if (broken) return
        try {
            work()
            failures = 0
        } catch (e: Exception) {
            Log.w(TAG, "falha ao desenhar", e)
            reset()
            if (++failures >= 5) broken = true
        } catch (e: LinkageError) {
            Log.w(TAG, "OpenGL indisponível", e)
            gl = null
            broken = true
        }
    }

    private fun reset() {
        val g = gl ?: return
        gl = null
        for (l in live) l.surface = null
        EGL14.eglMakeCurrent(g.display, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_CONTEXT)
        EGL14.eglDestroyContext(g.display, g.context)
        EGL14.eglDestroySurface(g.display, g.idle)
    }

    private const val MIN_FRAME_NS = 14_000_000L
    private const val SWAY = 16f
    private const val SWAY_MS = 9000L
}

/** As mãos ficam abertas (apoiadas) em vez de fechadas em volta de uma barra. */
private fun Rig.opensHands() = palmL.len() > 0.3f

/** Janela transparente onde o [DemoEngine] desenha a animação. Para sozinha quando sai da tela. */
class DemoView(context: Context) : TextureView(context), TextureView.SurfaceTextureListener {
    private var live: DemoEngine.Live? = null
    private var shown = true
    private var drag = 0f
    var demo: Demo? = null
        set(value) {
            if (field === value) return
            field = value
            surfaceTexture?.let { restart(it, width, height) }
        }

    init {
        isOpaque = false
        surfaceTextureListener = this
    }

    /** Gira a câmera [deg] graus. */
    fun turn(deg: Float) {
        drag += deg
        live?.drag = drag
    }

    private fun restart(texture: SurfaceTexture, width: Int, height: Int) {
        end(releaseTexture = false)
        val d = demo ?: return
        if (width <= 0 || height <= 0) return
        // mais que isso só gasta bateria
        val k = minOf(1f, MAX_PIXELS / maxOf(width, height).toFloat())
        val w = (width * k).toInt().coerceAtLeast(1)
        val h = (height * k).toInt().coerceAtLeast(1)
        texture.setDefaultBufferSize(w, h)
        live = DemoEngine.start(context, texture, w, h, d, drag).also { it.running = shown }
    }

    private fun end(releaseTexture: Boolean): Boolean {
        val l = live ?: return false
        live = null
        DemoEngine.stop(l, releaseTexture)
        return true
    }

    override fun onSurfaceTextureAvailable(surface: SurfaceTexture, width: Int, height: Int) = restart(surface, width, height)

    override fun onSurfaceTextureSizeChanged(surface: SurfaceTexture, width: Int, height: Int) = restart(surface, width, height)

    /** Quem libera a superfície é a thread do desenho, depois de parar de usá-la. */
    override fun onSurfaceTextureDestroyed(surface: SurfaceTexture): Boolean = !end(releaseTexture = true)

    override fun onSurfaceTextureUpdated(surface: SurfaceTexture) = Unit

    override fun onWindowVisibilityChanged(visibility: Int) {
        super.onWindowVisibilityChanged(visibility)
        shown = visibility == VISIBLE
        live?.let { DemoEngine.setRunning(it, shown) }
    }

    private companion object {
        const val MAX_PIXELS = 1080
    }
}
