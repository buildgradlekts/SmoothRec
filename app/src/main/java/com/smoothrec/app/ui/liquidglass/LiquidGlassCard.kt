package com.smoothrec.app.ui.liquidglass

import android.view.View

/**
 * Tarjetas Liquid Glass: superficie elevada reutilizable para ajustes,
 * información de grabación, calidad, resolución, FPS, audio, marca de agua,
 * dispositivo, estadísticas y créditos.
 */
object LiquidGlassCard {

    /** Aplica la superficie de tarjeta (con ripple opcional) a una vista. */
    fun apply(
        view: View,
        palette: LiquidGlassTheme.Palette,
        variant: LiquidGlassVariant = LiquidGlassVariant.CARD,
        pressable: Boolean = false,
    ) {
        LiquidGlassEngine.apply(view, variant, palette, pressable)
    }

    /**
     * Adjunta el reflejo dinámico a una tarjeta. La instancia se guarda en
     * el tag de la vista: llamarlo dos veces no duplica listeners y el
     * reflejo se libera solo al destruir la vista.
     */
    fun attachReflection(
        view: View,
        cornerRadiusDp: Float = 24f,
    ): LiquidGlassAnimations.Reflection =
        LiquidGlassAnimations.attachReflection(view, cornerRadiusDp)

    /** Lanza un barrido de reflejo sobre la tarjeta (una vez, cancelable). */
    fun sweep(view: View, cornerRadiusDp: Float = 24f, delay: Long = 0L) {
        attachReflection(view, cornerRadiusDp).sweep(delay)
    }
}
