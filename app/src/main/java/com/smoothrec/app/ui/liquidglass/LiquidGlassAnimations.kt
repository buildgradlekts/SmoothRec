package com.smoothrec.app.ui.liquidglass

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
import android.os.Build
import android.provider.Settings
import android.view.View
import android.view.animation.DecelerateInterpolator
import android.view.animation.OvershootInterpolator
import com.smoothrec.app.R
import java.lang.ref.WeakReference

/**
 * Sistema unificado de animaciones Liquid Glass.
 *
 * Todas las animaciones son ligeras, de corta duración y seguras frente al
 * ciclo de vida:
 * - Se cancelan antes de relanzarse (nunca hay dos animaciones equivalentes
 *   activas sobre la misma vista).
 * - Se desactivan si el sistema pide reducir movimiento.
 * - Se anulan solas cuando la vista se desengancha de la ventana, así que
 *   nunca continúan ejecutándose con la pantalla destruida.
 */
object LiquidGlassAnimations {

    /** ¿El sistema pide reducir animaciones? (ajuste de accesibilidad). */
    fun reduceMotion(view: View): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.JELLY_BEAN_MR1) return false
        val scale = runCatching {
            Settings.Global.getFloat(
                view.context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f,
            )
        }.getOrDefault(1f)
        return scale == 0f
    }

    /** ¿La vista puede animarse ahora mismo? */
    fun canAnimate(view: View): Boolean =
        view.isAttachedToWindow && !reduceMotion(view)

    // ------------------------------------------------------------------
    // Entradas / salidas de tarjetas y secciones
    // ------------------------------------------------------------------

    fun fadeIn(view: View, duration: Long = 180L, delay: Long = 0L) {
        view.animate().cancel()
        if (!canAnimate(view)) {
            view.alpha = 1f
            view.visibility = View.VISIBLE
            return
        }
        view.alpha = 0f
        view.visibility = View.VISIBLE
        view.animate()
            .alpha(1f)
            .setDuration(duration)
            .setStartDelay(delay)
            .setInterpolator(DecelerateInterpolator(1.4f))
            .start()
    }

    fun fadeOut(view: View, duration: Long = 140L, endVisibility: Int = View.GONE) {
        view.animate().cancel()
        if (!canAnimate(view)) {
            view.alpha = 0f
            view.visibility = endVisibility
            return
        }
        view.animate()
            .alpha(0f)
            .setDuration(duration)
            .setInterpolator(DecelerateInterpolator())
            .withEndAction {
                if (view.isAttachedToWindow) view.visibility = endVisibility
            }
            .start()
    }

    /** Entrada con deslizamiento vertical suave (tarjetas, secciones). */
    fun slideUpIn(view: View, distanceDp: Float = 10f, duration: Long = 220L, delay: Long = 0L) {
        view.animate().cancel()
        if (!canAnimate(view)) {
            view.alpha = 1f
            view.translationY = 0f
            view.visibility = View.VISIBLE
            return
        }
        view.alpha = 0f
        view.translationY = LiquidGlassEngine.dp(view.context, distanceDp)
        view.visibility = View.VISIBLE
        view.animate()
            .alpha(1f)
            .translationY(0f)
            .setDuration(duration)
            .setStartDelay(delay)
            .setInterpolator(DecelerateInterpolator(1.4f))
            .start()
    }

    // ------------------------------------------------------------------
    // Selección y botones
    // ------------------------------------------------------------------

    /** Pop elástico cuando un chip pasa a seleccionado. */
    fun selectionPop(view: View) {
        view.animate().cancel()
        if (!canAnimate(view)) return
        view.scaleX = 0.97f
        view.scaleY = 0.97f
        view.translationZ = LiquidGlassEngine.dp(view.context, 3f)
        view.animate()
            .scaleX(1.035f)
            .scaleY(1.035f)
            .setDuration(135L)
            .setInterpolator(OvershootInterpolator(0.9f))
            .withEndAction {
                if (!view.isAttachedToWindow) return@withEndAction
                view.animate()
                    .scaleX(1f)
                    .scaleY(1f)
                    .translationZ(0f)
                    .setDuration(190L)
                    .setInterpolator(DecelerateInterpolator(1.5f))
                    .start()
            }
            .start()
    }

    // ------------------------------------------------------------------
    // Reflejo líquido (sheen)
    // ------------------------------------------------------------------

    /**
     * Obtiene (o crea) el reflejo dinámico de una vista. Al adjuntarlo de
     * nuevo se reutiliza la misma instancia: nunca se acumulan listeners ni
     * animadores sobre la vista.
     */
    fun attachReflection(host: View, cornerRadiusDp: Float): Reflection {
        (host.getTag(R.id.lg_reflection) as? Reflection)?.let { return it }
        return Reflection(host, cornerRadiusDp).also {
            host.setTag(R.id.lg_reflection, it)
        }
    }

    fun detachReflection(host: View) {
        (host.getTag(R.id.lg_reflection) as? Reflection)?.release()
        host.setTag(R.id.lg_reflection, null)
    }

    /**
     * Reflejo que barre una superficie de vidrio una sola vez. Se autodestruye
     * al desenganchar la vista: cancela el animador, quita el listener de
     * layout y retira el drawable del overlay.
     */
    class Reflection internal constructor(
        host: View,
        private val cornerRadiusDp: Float,
    ) {
        private val hostRef = WeakReference(host)
        private val sheen = SheenDrawable()
        private var animator: ValueAnimator? = null

        private val layoutListener = View.OnLayoutChangeListener { _, _, _, right, bottom, _, _, _, _ ->
            sheen.setBounds(0, 0, right, bottom)
        }

        private val attachListener = object : View.OnAttachStateChangeListener {
            override fun onViewAttachedToWindow(v: View) = Unit
            override fun onViewDetachedFromWindow(v: View) = release()
        }

        init {
            host.overlay.add(sheen)
            host.addOnLayoutChangeListener(layoutListener)
            host.addOnAttachStateChangeListener(attachListener)
            sheen.setBounds(0, 0, host.width, host.height)
        }

        /** Lanza un barrido suave una única vez; relanzarlo cancela el anterior. */
        fun sweep(delay: Long = 0L) {
            val host = hostRef.get() ?: return
            if (!host.isAttachedToWindow) return
            if (host.visibility != View.VISIBLE || host.alpha < 0.1f) return
            if (host.width <= 0 || host.height <= 0) return
            if (reduceMotion(host)) return
            animator?.cancel()
            val radiusPx = LiquidGlassEngine.dp(host.context, cornerRadiusDp)
            sheen.corner = radiusPx
            animator = ValueAnimator.ofFloat(-0.32f, 1.38f).apply {
                duration = 1020L
                startDelay = delay
                interpolator = DecelerateInterpolator(1.35f)
                addUpdateListener {
                    val h = hostRef.get() ?: return@addUpdateListener
                    if (!h.isAttachedToWindow) {
                        cancel()
                        return@addUpdateListener
                    }
                    sheen.progress = it.animatedValue as Float
                    sheen.invalidateSelf()
                }
                addListener(object : android.animation.AnimatorListenerAdapter() {
                    override fun onAnimationEnd(animation: android.animation.Animator) {
                        sheen.progress = -2f
                        sheen.invalidateSelf()
                    }
                })
                start()
            }
        }

        /** Cancela el barrido y retira el reflejo de la vista. */
        fun release() {
            animator?.cancel()
            animator = null
            val host = hostRef.get() ?: return
            host.removeOnLayoutChangeListener(layoutListener)
            host.removeOnAttachStateChangeListener(attachListener)
            host.overlay.remove(sheen)
            if (host.getTag(R.id.lg_reflection) === this) {
                host.setTag(R.id.lg_reflection, null)
            }
        }
    }

    /** Banda luminosa que recorre el cristal. */
    private class SheenDrawable : Drawable() {
        var progress = -2f
        var corner = 0f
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
            if (corner > 0f) {
                path.addRoundRect(rect, corner, corner, Path.Direction.CW)
            } else {
                path.addRect(rect, Path.Direction.CW)
            }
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
}
