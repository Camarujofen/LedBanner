package com.example.ledbanner

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Shader
import android.graphics.Typeface
import android.util.AttributeSet
import android.view.View
import kotlin.math.ceil
import kotlin.math.max

/**
 * A view that draws scrolling text, either as smooth text or as an
 * LED dot-matrix display.
 */
class LedBannerView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
) : View(context, attrs) {

    // ---- Public configuration ------------------------------------------------

    var text: String = "HELLO"
        set(value) { field = value; maskDirty = true; invalidate() }

    var textColor: Int = Color.RED
        set(value) { field = value; gridDirty = true; invalidate() }

    var backgroundColorValue: Int = Color.BLACK
        set(value) { field = value; gridDirty = true; invalidate() }

    /** Text cycles through the colours of the rainbow. */
    var rainbow: Boolean = false
        set(value) { field = value; gridDirty = true; invalidate() }

    /** Speed level, 0 (stopped) .. [BannerSettings.MAX_SPEED]. */
    var speed: Int = 5
        set(value) { field = value.coerceIn(0, BannerSettings.MAX_SPEED); invalidate() }

    /** Text height as a fraction of the view height (0.2 .. 1.0). */
    var textScale: Float = 0.8f
        set(value) { field = value.coerceIn(0.2f, 1f); maskDirty = true; invalidate() }

    /** Draw as an LED dot matrix instead of smooth text. */
    var ledMode: Boolean = true
        set(value) { field = value; invalidate() }

    /** Number of LED rows across the height of the view. */
    var ledRows: Int = 24
        set(value) { field = value.coerceIn(8, 64); maskDirty = true; gridDirty = true; invalidate() }

    /** true = text moves right-to-left (the usual direction). */
    var scrollLeft: Boolean = true
        set(value) { field = value; invalidate() }

    var blink: Boolean = false
        set(value) { field = value; invalidate() }

    var paused: Boolean = false
        set(value) { field = value; lastFrameNanos = 0L; invalidate() }

    fun apply(s: BannerSettings) {
        text = s.text
        textColor = s.textColor
        backgroundColorValue = s.backgroundColor
        rainbow = s.rainbow
        speed = s.speed
        textScale = s.textSizePercent / 100f
        ledMode = s.ledMode
        ledRows = s.ledRows
        scrollLeft = s.scrollLeft
        blink = s.blink
    }

    // ---- Internal state ------------------------------------------------------

    /** Distance scrolled, in pixels. */
    private var offset = 0f
    private var lastFrameNanos = 0L
    private val startNanos = System.nanoTime()

    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = Typeface.DEFAULT_BOLD
    }
    private val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val hsv = floatArrayOf(0f, 1f, 1f)

    // Text rendered at LED resolution: true = dot lit.
    private var mask = BooleanArray(0)
    private var maskWidth = 0
    private var maskRows = 0
    private var maskDirty = true

    // Pre-rendered background grid of unlit dots.
    private var gridBitmap: Bitmap? = null
    private var gridDirty = true

    private val rainbowShaderMatrix = Matrix()
    private var rainbowShader: LinearGradient? = null
    private var rainbowShaderWidth = 0f

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        maskDirty = true
        gridDirty = true
    }

    override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()
        gridBitmap?.recycle()
        gridBitmap = null
        gridDirty = true
    }

    // ---- Drawing -------------------------------------------------------------

    override fun onDraw(canvas: Canvas) {
        val w = width
        val h = height
        if (w == 0 || h == 0) return

        advance(h)

        val elapsedMs = (System.nanoTime() - startNanos) / 1_000_000
        val visible = !blink || (elapsedMs % 1000) < 600

        if (ledMode) {
            drawLed(canvas, w, h, visible, elapsedMs)
        } else {
            canvas.drawColor(backgroundColorValue)
            if (visible) drawSmooth(canvas, w, h, elapsedMs)
        }

        // Keep animating while on screen.
        postInvalidateOnAnimation()
    }

    /** Moves the text according to the time since the last frame. */
    private fun advance(h: Int) {
        val now = System.nanoTime()
        if (lastFrameNanos != 0L && !paused) {
            val dt = ((now - lastFrameNanos) / 1e9f).coerceAtMost(0.1f)
            offset += pixelsPerSecond(h) * dt
        }
        lastFrameNanos = now
    }

    /**
     * Speed levels map to a fraction of the view height per second, so the
     * text moves at the same visual speed in the preview and in full screen.
     * Level 1 is about a fifth of the height per second; level 20 is about four heights.
     */
    private fun pixelsPerSecond(h: Int): Float = speed * 0.2f * h

    private fun drawSmooth(canvas: Canvas, w: Int, h: Int, elapsedMs: Long) {
        val content = text.ifEmpty { " " }
        // Bold sans text: cap height ~ 0.72 em. Size so the glyphs fill textScale of the height.
        textPaint.textSize = h * textScale / 0.95f
        val fm = textPaint.fontMetrics
        val textWidth = textPaint.measureText(content)
        val cycle = w + textWidth
        val pos = offset % cycle
        val x = if (scrollLeft) w - pos else -textWidth + pos
        val baseline = h / 2f - (fm.ascent + fm.descent) / 2f

        if (rainbow) {
            val shaderWidth = max(h.toFloat() * 3f, 1f)
            if (rainbowShader == null || rainbowShaderWidth != shaderWidth) {
                rainbowShader = LinearGradient(
                    0f, 0f, shaderWidth, 0f,
                    RAINBOW, null, Shader.TileMode.MIRROR,
                )
                rainbowShaderWidth = shaderWidth
            }
            rainbowShaderMatrix.setTranslate(x - elapsedMs * shaderWidth / 2000f, 0f)
            rainbowShader!!.setLocalMatrix(rainbowShaderMatrix)
            textPaint.shader = rainbowShader
        } else {
            textPaint.shader = null
            textPaint.color = textColor
        }
        canvas.drawText(content, x, baseline, textPaint)
    }

    private fun drawLed(canvas: Canvas, w: Int, h: Int, visible: Boolean, elapsedMs: Long) {
        val rows = ledRows
        val dot = h.toFloat() / rows
        val cols = ceil(w / dot).toInt()
        // Centre the grid horizontally.
        val xStart = (w - cols * dot) / 2f

        if (maskDirty) buildMask(rows)
        if (gridDirty || gridBitmap == null) buildGrid(w, h, rows, cols, dot, xStart)

        canvas.drawBitmap(gridBitmap!!, 0f, 0f, null)
        if (!visible || maskWidth == 0) return

        // Scroll in whole dots, like a real LED sign.
        val cycle = cols + maskWidth
        val shift = ((offset / dot).toLong() % cycle).toInt()
        // Column in the mask that is drawn at screen column 0.
        val firstMaskCol = if (scrollLeft) shift - cols else maskWidth - shift

        val radius = dot * 0.42f
        dotPaint.color = textColor
        for (c in 0 until cols) {
            val mc = firstMaskCol + c
            if (mc < 0 || mc >= maskWidth) continue
            if (rainbow) {
                hsv[0] = ((mc * 8f + elapsedMs * 0.15f) % 360f)
                dotPaint.color = Color.HSVToColor(hsv)
            }
            val cx = xStart + c * dot + dot / 2f
            for (r in 0 until rows) {
                if (mask[r * maskWidth + mc]) {
                    canvas.drawCircle(cx, r * dot + dot / 2f, radius, dotPaint)
                }
            }
        }
    }

    /** Renders the text at LED resolution and thresholds it into [mask]. */
    private fun buildMask(rows: Int) {
        maskDirty = false
        maskRows = rows
        val content = text.ifEmpty { " " }
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.DEFAULT_BOLD
            color = Color.WHITE
            textSize = rows * textScale / 0.95f
        }
        val fm = p.fontMetrics
        // One empty column of spacing at the end so repeats don't touch.
        val mw = ceil(p.measureText(content)).toInt() + 1
        val bmp = Bitmap.createBitmap(mw, rows, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val baseline = rows / 2f - (fm.ascent + fm.descent) / 2f
        c.drawText(content, 0f, baseline, p)

        val pixels = IntArray(mw * rows)
        bmp.getPixels(pixels, 0, mw, 0, 0, mw, rows)
        bmp.recycle()
        mask = BooleanArray(pixels.size) { Color.alpha(pixels[it]) > 110 }
        maskWidth = mw
    }

    /** Pre-renders the background colour and the dim unlit dots. */
    private fun buildGrid(w: Int, h: Int, rows: Int, cols: Int, dot: Float, xStart: Float) {
        gridDirty = false
        var bmp = gridBitmap
        if (bmp == null || bmp.width != w || bmp.height != h) {
            bmp?.recycle()
            bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            gridBitmap = bmp
        }
        val c = Canvas(bmp!!)
        c.drawColor(backgroundColorValue)
        val unlit = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            val base = if (rainbow) Color.WHITE else textColor
            // A faint version of the lit colour, like an unlit LED.
            color = Color.argb(38, Color.red(base), Color.green(base), Color.blue(base))
        }
        val radius = dot * 0.42f
        for (col in 0 until cols) {
            val cx = xStart + col * dot + dot / 2f
            for (r in 0 until rows) {
                c.drawCircle(cx, r * dot + dot / 2f, radius, unlit)
            }
        }
    }

    companion object {
        private val RAINBOW = intArrayOf(
            Color.RED, 0xFFFF8800.toInt(), Color.YELLOW, Color.GREEN,
            Color.CYAN, Color.BLUE, Color.MAGENTA,
        )
    }
}
