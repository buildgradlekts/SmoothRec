package com.smoothrec.app.ui.liquidglass

import android.content.Context
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.PointF
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.util.AttributeSet
import android.view.View
import android.widget.FrameLayout

/**
 * Superficie reutilizable de Liquid Glass.
 *
 * Dos modos:
 * - Modo normal: contenedor con fondo de cristal construido por el motor
 *   ([setVariant]). El contenido que queda detrás se percibe a través de la
 *   superficie translúcida.
 * - Modo [setBackdropMode]: fondo ambiental de toda la ventana con
 *   degradado, manchas de color difusas y luz cenital. En Android 12+ se
 *   añade un desenfoque real acotado y protegido; en versiones anteriores
 *   los propios degradados actúan como alternativa ligera.
 *
 * El fondo es estático: solo se redibuja al cambiar de tamaño, nunca en
 * cada frame, así que no afecta a los FPS durante la grabación.
 */
open class LiquidGlassSurface @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
) : FrameLayout(context, attrs) {

    private var backdropMode = false
    private var variant: LiquidGlassVariant = LiquidGlassVariant.SURFACE

    private val palette = LiquidGlassTheme.palette(context)

    // Pinturas del modo backdrop (se reutilizan; no se crean en onDraw).
    private val basePaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val bloomPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val rect = RectF()
    private val bloomCenters = Array(3) { PointF() }
    private val bloomRadii = FloatArray(3)
    private val bloomWidth = FloatArray(3) { 1f }
    private val bloomShaders = arrayOfNulls<Shader>(3)
    private val bloomColors: IntArray
    private val baseTop: Int
    private val baseBottom: Int
    private val topSheen: Int

    init {
        val dark = palette.dark
        val accent = palette.accent
        bloomColors = if (dark) {
            intArrayOf(
                LiquidGlassTheme.withAlpha(LiquidGlassTheme.mix(accent, COOL_BLUE, 0.32f), 0x1A),
                LiquidGlassTheme.withAlpha(TEAL, 0x12),
                LiquidGlassTheme.withAlpha(accent, 0x10),
            )
        } else {
            intArrayOf(
                LiquidGlassTheme.withAlpha(LiquidGlassTheme.mix(accent, COOL_BLUE, 0.38f), 0x14),
                LiquidGlassTheme.withAlpha(TEAL, 0x0C),
                LiquidGlassTheme.withAlpha(accent, 0x0A),
            )
        }
        baseTop = if (dark) {
            LiquidGlassTheme.mix(palette.background, 0xFF1C2030.toInt(), 0.42f)
        } else {
            LiquidGlassTheme.mix(palette.background, 0xFFFFFFFF.toInt(), 0.7f)
        }
        baseBottom = if (dark) {
            LiquidGlassTheme.mix(palette.background, 0xFF05060B.toInt(), 0.55f)
        } else {
            LiquidGlassTheme.mix(palette.background, 0xFFE3E7F2.toInt(), 0.45f)
        }
        topSheen = if (dark) 0x12FFFFFF else 0x30FFFFFF

        isClickable = false
        isFocusable = false
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
        applyVariant()
    }

    /** Cambia la variante de cristal del modo contenedor. */
    fun setVariant(variant: LiquidGlassVariant) {
        this.variant = variant
        if (!backdropMode) applyVariant()
    }

    private fun applyVariant() {
        if (backdropMode) return
        background = LiquidGlassEngine.surfaceDrawable(
            LiquidGlassStyle.forVariant(variant, palette),
            resources.displayMetrics.density,
        )
    }

    /** Activa el modo de fondo ambiental de ventana completa. */
    fun setBackdropMode(enabled: Boolean) {
        if (backdropMode == enabled) return
        backdropMode = enabled
        if (enabled) {
            background = null
            // Desenfoque real del propio fondo (radio moderado y acotado).
            LiquidGlassEngine.applyBlurBehind(this, 46f)
            setWillNotDraw(false)
            invalidate()
        } else {
            LiquidGlassEngine.clearBlur(this)
            applyVariant()
        }
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        if (!backdropMode || w <= 0 || h <= 0) return
        basePaint.shader = LinearGradient(
            0f,
            0f,
            w * 0.18f,
            h.toFloat(),
            intArrayOf(baseTop, palette.background, baseBottom),
            floatArrayOf(0f, 0.52f, 1f),
            Shader.TileMode.CLAMP,
        )
        bloomCenters[0].set(w * 0.86f, h * 0.10f)
        bloomCenters[1].set(w * 0.04f, h * 0.74f)
        bloomCenters[2].set(w * 0.38f, h * 0.40f)
        bloomRadii[0] = w * 0.62f
        bloomRadii[1] = w * 0.58f
        bloomRadii[2] = w * 0.52f
        bloomWidth[0] = 1.36f
        bloomWidth[1] = 1.42f
        bloomWidth[2] = 1.22f
        for (i in 0..2) {
            bloomShaders[i] = RadialGradient(
                bloomCenters[i].x,
                bloomCenters[i].y,
                bloomRadii[i].coerceAtLeast(1f),
                intArrayOf(bloomColors[i], LiquidGlassTheme.withAlpha(bloomColors[i], 0)),
                floatArrayOf(0f, 1f),
                Shader.TileMode.CLAMP,
            )
        }
        // El fondo es estático: una única invalidación al cambiar de tamaño.
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        if (!backdropMode) {
            super.onDraw(canvas)
            return
        }
        super.onDraw(canvas)
        if (width <= 0 || height <= 0) return
        rect.set(0f, 0f, width.toFloat(), height.toFloat())
        canvas.drawRect(rect, basePaint)
        for (i in 0..2) {
            val shader = bloomShaders[i] ?: continue
            bloomPaint.shader = shader
            val center = bloomCenters[i]
            canvas.save()
            canvas.scale(bloomWidth[i], 1f, center.x, center.y)
            canvas.drawCircle(center.x, center.y, bloomRadii[i], bloomPaint)
            canvas.restore()
        }
        basePaint.shader = LinearGradient(
            0f,
            0f,
            0f,
            height * 0.34f,
            intArrayOf(topSheen, 0x00FFFFFF),
            floatArrayOf(0f, 1f),
            Shader.TileMode.CLAMP,
        )
        canvas.drawRect(0f, 0f, width.toFloat(), height * 0.34f, basePaint)
    }

    override fun onDetachedFromWindow() {
        // Solta el RenderEffect antes de que la vista se destruya.
        if (backdropMode) LiquidGlassEngine.clearBlur(this)
        super.onDetachedFromWindow()
    }

    private companion object {
        val COOL_BLUE = 0xFF4E8CFF.toInt()
        val TEAL = 0xFF35C8C0.toInt()
    }
}
