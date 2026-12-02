package com.smoothrec.app.ui

import android.animation.ValueAnimator
import android.graphics.Canvas
import android.graphics.ColorFilter
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.drawable.Drawable
import android.view.View
import android.view.animation.DecelerateInterpolator

/**
 * Reflejo dinámico que recorre una superficie de vidrio cuando aparece o
 * cambia de estado. Se dibuja en la capa overlay del propio View para no
 * modificar su jerarquía ni su fondo.
 */
class GlassReflection private constructor(private val host: View, cornerRadiusPx: Float) {

    private val sheen = SheenDrawable(cornerRadiusPx)
    private var animator: ValueAnimator? = null

    init {
        host.overlay.add(sheen)
        host.addOnLayoutChangeListener { _, _, _, right, bottom, _, _, _, _ ->
            sheen.setBounds(0, 0, right, bottom)
        }
    }

    /** Lanza un barrido suave. [delay] permite encadenarlo con una transición. */
    fun sweep(delay: Long = 0L) {
        if (host.width <= 0 || host.height <= 0) return
        if (host.alpha < 0.1f || host.visibility != View.VISIBLE) return
        animator?.cancel()
        animator = ValueAnimator.ofFloat(-0.32f, 1.38f).apply {
            duration = 1020L
            startDelay = delay
            interpolator = DecelerateInterpolator(1.35f)
            addUpdateListener {
                sheen.progress = it.animatedValue as Float
                sheen.invalidateSelf()
            }
            start()
        }
    }

    companion object {
        fun attach(host: View, cornerRadiusDp: Float): GlassReflection {
            val radiusPx = cornerRadiusDp * host.resources.displayMetrics.density
            return GlassReflection(host, radiusPx)
        }
    }
}

private class SheenDrawable(private val corner: Float) : Drawable() {

    var progress = -2f

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val path = Path()
    private val rect = RectF()

    override fun draw(canvas: Canvas) {
        val b = bounds
        if (b.isEmpty || progress < -1f) return
        val band = b.width() * 0.20f
        val x = b.left + b.width() * progress
        paint.shader = LinearGradient(
            x - band,
            b.top.toFloat(),
            x + band,
            b.bottom.toFloat(),
            intArrayOf(0x00FFFFFF, 0x28FFFFFF, 0x00FFFFFF),
            floatArrayOf(0f, 0.45f, 1f),
            Shader.TileMode.CLAMP,
        )
        rect.set(b)
        path.reset()
        path.addRoundRect(rect, corner, corner, Path.Direction.CW)
        val save = canvas.save()
        canvas.clipPath(path)
        canvas.drawRect(rect, paint)
        canvas.restoreToCount(save)
    }

    override fun setAlpha(alpha: Int) {
        paint.alpha = alpha
        invalidateSelf()
    }

    override fun setColorFilter(colorFilter: ColorFilter?) {
        paint.colorFilter = colorFilter
        invalidateSelf()
    }

    @Deprecated("Deprecated in Java")
    override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
}
