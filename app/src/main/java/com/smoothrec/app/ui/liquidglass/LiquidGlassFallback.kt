package com.smoothrec.app.ui.liquidglass

import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.LayerDrawable
import android.os.Build

/**
 * Capacidades del dispositivo y superficies de respaldo.
 *
 * minSdk 23: [android.graphics.RenderEffect] solo existe desde Android 12
 * (API 31). Por debajo, el "cristal" se consigue solo con gradientes
 * translúcidos, bordes luminosos y sombras: aquí vive esa rama para que el
 * motor nunca llame a APIs inexistentes y nunca haga un blur costoso en
 * equipos antiguos.
 */
object LiquidGlassFallback {

    /** API mínima con RenderEffect (Android 12). */
    const val RENDER_EFFECT_API = Build.VERSION_CODES.S

    /** ¿Este dispositivo puede aplicar desenfoque real con RenderEffect? */
    fun supportsRenderEffect(): Boolean = Build.VERSION.SDK_INT >= RENDER_EFFECT_API

    /**
     * Radio máximo de blur seguro en píxeles. Algunos drivers de GPU fallan
     * con radios muy grandes; se limita para que el efecto nunca provoque un
     * cierre inesperado.
     */
    const val MAX_BLUR_PX = 80f

    /** Convierte un radio en dp a píxeles y lo limita al máximo seguro. */
    fun blurRadiusPx(radiusDp: Float, density: Float): Float =
        (radiusDp * density).coerceIn(0f, MAX_BLUR_PX)

    /**
     * Superficie de respaldo para dispositivos sin RenderEffect: un degradado
     * algo más opaco que mantiene la legibilidad del texto sin blur.
     */
    fun fallbackSurfaceDrawable(style: LiquidGlassStyle, density: Float): Drawable {
        val radius = style.cornerRadiusDp * density
        val base = GradientDrawable(
            GradientDrawable.Orientation.TOP_BOTTOM,
            intArrayOf(
                LiquidGlassTheme.mix(style.surfaceTopColor, style.sheenColor, 0.35f),
                style.surfaceColor,
            ),
        ).apply {
            cornerRadius = radius
            setStroke((style.borderWidthDp * density).toInt().coerceAtLeast(1), style.borderColor)
        }
        return if (style.oval) {
            base.apply { shape = GradientDrawable.OVAL }
        } else {
            LayerDrawable(arrayOf(base))
        }
    }
}
