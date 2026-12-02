package com.smoothrec.app.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.PointF
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.os.Build
import android.util.AttributeSet
import android.view.View
import com.smoothrec.app.R

/**
 * Fondo ambiental de cristal líquido.
 *
 * Dibuja una base en degradado y varias manchas de color muy difusas (nunca
 * círculos de luz grandes y visibles). En Android 12+ el propio fondo se
 * difumina con [android.graphics.RenderEffect], de modo que el vidrio de las
 * tarjetas muestra un desenfoque real. Por debajo de API 31 los degradados ya
 * son suaves y no hace falta ningún coste extra.
 *
 * Es un fondo estático: no se anima ni se redibuja, así que no afecta a los
 * FPS mientras se graba la pantalla.
 */
class GlassBackdropView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
) : View(context, attrs) {

    private val density = resources.displayMetrics.density
    private val dark = ThemeHelper.isDarkActive(context)

    private val background = ThemeHelper.resolveColor(context, R.attr.srBackground)
    private val accent = ThemeHelper.resolveColor(context, R.attr.srAccent)
    private val accentSoft = ThemeHelper.resolveColor(context, R.attr.srAccentSoft)

    private val basePaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val bloomPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val rect = RectF()

    private val bloomCenters = Array(3) { PointF() }
    private val bloomRadii = FloatArray(3)
    private val bloomWidth = FloatArray(3) { 1f }
    private var bloomShaders = arrayOfNulls<Shader>(3)

    private val bloomColors = if (dark) {
        intArrayOf(
            withAlpha(mix(accent, COOL_BLUE, 0.32f), 0x1A),
            withAlpha(TEAL, 0x12),
            withAlpha(accent, 0x10),
        )
    } else {
        intArrayOf(
            withAlpha(mix(accent, COOL_BLUE, 0.38f), 0x14),
            withAlpha(TEAL, 0x0C),
            withAlpha(accent, 0x0A),
        )
    }

    private val baseTop = if (dark) mix(background, 0xFF1C2030.toInt(), 0.42f) else mix(background, 0xFFFFFFFF.toInt(), 0.7f)
    private val baseBottom = if (dark) mix(background, 0xFF05060B.toInt(), 0.55f) else mix(background, 0xFFE3E7F2.toInt(), 0.45f)
    private val topSheen = if (dark) 0x12FFFFFF else 0x30FFFFFF

    init {
        isClickable = false
        isFocusable = false
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            // Desenfoque real del fondo. El radio es moderado porque las manchas
            // ya son difusas y así el coste en GPU es mínimo.
            val radius = 46f * density
            setRenderEffect(
                android.graphics.RenderEffect.createBlurEffect(
                    radius,
                    radius,
                    Shader.TileMode.CLAMP,
                ),
            )
        }
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        if (w <= 0 || h <= 0) return
        basePaint.shader = LinearGradient(
            0f,
            0f,
            w * 0.18f,
            h.toFloat(),
            intArrayOf(baseTop, background, baseBottom),
            floatArrayOf(0f, 0.52f, 1f),
            Shader.TileMode.CLAMP,
        )

        // Manchas elípticas descentradas: dan profundidad sin convertirse en
        // los típicos círculos gigantes de resplandor.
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
                intArrayOf(bloomColors[i], withAlpha(bloomColors[i], 0)),
                floatArrayOf(0f, 1f),
                Shader.TileMode.CLAMP,
            )
        }
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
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

        // Luz cenital: el borde superior del cristal siempre queda iluminado.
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

    private fun withAlpha(color: Int, alpha: Int): Int =
        (color and 0x00FFFFFF) or ((alpha.coerceIn(0, 255)) shl 24)

    private fun mix(from: Int, to: Int, amount: Float): Int {
        val t = amount.coerceIn(0f, 1f)
        val a = ((from ushr 24) and 0xFF) * (1f - t) + ((to ushr 24) and 0xFF) * t
        val r = ((from shr 16) and 0xFF) * (1f - t) + ((to shr 16) and 0xFF) * t
        val g = ((from shr 8) and 0xFF) * (1f - t) + ((to shr 8) and 0xFF) * t
        val b = (from and 0xFF) * (1f - t) + (to and 0xFF) * t
        return (a.toInt() shl 24) or (r.toInt() shl 16) or (g.toInt() shl 8) or b.toInt()
    }

    private companion object {
        val COOL_BLUE = 0xFF4E8CFF.toInt()
        val TEAL = 0xFF35C8C0.toInt()
    }
}
