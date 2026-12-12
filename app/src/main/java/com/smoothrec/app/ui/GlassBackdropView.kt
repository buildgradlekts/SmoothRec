package com.smoothrec.app.ui

import android.content.Context
import android.util.AttributeSet
import com.smoothrec.app.ui.liquidglass.LiquidGlassSurface

/**
 * Vista de fondo ambiental de cristal líquido.
 *
 * La implementación vive en [LiquidGlassSurface] (modo backdrop del motor
 * Liquid Glass): degradado base, manchas de color difusas, luz cenital y,
 * solo en Android 12+, desenfoque real acotado y protegido con try/catch.
 * Esta clase se mantiene como alias compatible.
 */
class GlassBackdropView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
) : LiquidGlassSurface(context, attrs) {

    init {
        setBackdropMode(true)
    }
}
