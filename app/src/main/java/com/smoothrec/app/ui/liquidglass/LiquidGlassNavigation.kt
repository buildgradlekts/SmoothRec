package com.smoothrec.app.ui.liquidglass

import android.view.View
import android.view.animation.DecelerateInterpolator
import android.view.animation.OvershootInterpolator
import android.widget.FrameLayout

/**
 * Navegación inferior Liquid Glass.
 *
 * Encapsula la barra translúcida con su lente indicadora deslizante y su
 * reflejo móvil. Toda la lógica que antes vivía suelta en MainActivity pasa
 * por aquí, con tres protecciones de ciclo de vida:
 * - [release] cancela animadores y marca el componente como liberado.
 * - Los posts pendientes comprueban que la vista siga enganchada.
 * - Nunca se relanza una animación si ya hay una equivalente activa.
 */
class LiquidGlassNavigation(
    private val bottomNav: FrameLayout,
    private val indicator: FrameLayout,
    private val shimmer: View,
) {
    enum class Tab { HOME, RECORDINGS }

    private var released = false

    /**
     * Mueve la lente de cristal a la pestaña indicada, con rebote y un
     * reflejo que la recorre. Con [animate] = false coloca la lente sin
     * movimiento (arranque de la pantalla).
     */
    fun select(tab: Tab, animate: Boolean) {
        if (released) return
        if (!bottomNav.isAttachedToWindow || bottomNav.width <= 0) {
            // La barra aún no tiene tamaño: se reintenta una vez enganchada.
            bottomNav.post {
                if (!released && bottomNav.isAttachedToWindow) select(tab, animate)
            }
            return
        }
        val density = bottomNav.resources.displayMetrics.density
        val margin = (5 * density).toInt()
        val params = indicator.layoutParams as FrameLayout.LayoutParams
        params.width = (bottomNav.width / 2 - (10 * density).toInt()).coerceAtLeast((60 * density).toInt())
        params.height = (bottomNav.height - (10 * density).toInt()).coerceAtLeast((48 * density).toInt())
        indicator.layoutParams = params
        val targetX = (if (tab == Tab.HOME) margin else bottomNav.width / 2 + margin).toFloat()
        if (!animate || !LiquidGlassAnimations.canAnimate(indicator)) {
            indicator.animate().cancel()
            indicator.translationX = targetX
            indicator.scaleX = 1f
            indicator.scaleY = 1f
            shimmer.alpha = 0f
            return
        }

        indicator.animate().cancel()
        indicator.animate()
            .translationX(targetX)
            .scaleX(1.035f)
            .scaleY(1.045f)
            .setDuration(430L)
            .setInterpolator(OvershootInterpolator(0.72f))
            .withEndAction {
                if (released || !indicator.isAttachedToWindow) return@withEndAction
                indicator.animate().scaleX(1f).scaleY(1f)
                    .setDuration(180L)
                    .setInterpolator(DecelerateInterpolator())
                    .start()
            }
            .start()

        shimmer.animate().cancel()
        shimmer.translationX = -(48 * density)
        shimmer.alpha = 0f
        shimmer.animate()
            .translationX(indicator.width + 48 * density)
            .alpha(0.85f)
            .setDuration(560L)
            .setInterpolator(DecelerateInterpolator())
            .withEndAction {
                if (released || !shimmer.isAttachedToWindow) return@withEndAction
                shimmer.alpha = 0f
            }
            .start()
    }

    /** Libera animadores y marca el componente como destruido. */
    fun release() {
        released = true
        indicator.animate().cancel()
        shimmer.animate().cancel()
    }
}
