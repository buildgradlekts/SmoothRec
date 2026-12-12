package com.smoothrec.app.ui

import android.app.Activity
import com.smoothrec.app.ui.liquidglass.LiquidGlassEngine

/**
 * Coloca el fondo de cristal detrás del contenido de una Activity sin tocar
 * los layouts existentes. Delegado fino sobre [LiquidGlassEngine], que es la
 * única fuente de verdad del sistema Liquid Glass.
 */
object GlassBackdrop {

    fun install(activity: Activity) {
        LiquidGlassEngine.installBackdrop(activity)
    }
}
