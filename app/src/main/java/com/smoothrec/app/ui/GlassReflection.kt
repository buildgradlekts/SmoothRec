package com.smoothrec.app.ui

import android.view.View
import com.smoothrec.app.ui.liquidglass.LiquidGlassAnimations

/**
 * Reflejo dinámico que recorre una superficie de vidrio.
 *
 * Delegado sobre [LiquidGlassAnimations.Reflection]: la instancia se guarda
 * en el tag de la vista (no se acumulan listeners al readjuntar) y se libera
 * sola cuando la vista se desengancha de la ventana.
 */
class GlassReflection private constructor(
    private val delegate: LiquidGlassAnimations.Reflection,
) {

    /** Lanza un barrido suave. [delay] permite encadenarlo con una transición. */
    fun sweep(delay: Long = 0L) {
        delegate.sweep(delay)
    }

    companion object {
        fun attach(host: View, cornerRadiusDp: Float): GlassReflection {
            return GlassReflection(LiquidGlassAnimations.attachReflection(host, cornerRadiusDp))
        }
    }
}
