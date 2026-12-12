package com.smoothrec.app.ui.liquidglass

import android.app.Dialog
import android.content.Context
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.Window
import android.widget.LinearLayout
import com.smoothrec.app.R

/**
 * Diálogos y menús Liquid Glass.
 *
 * Todos comparten el mismo lenguaje: ventana transparente, oscurecimiento
 * ambiental ([srScrim]), fondo de cristal con borde iluminado, entrada y
 * salida animadas y botones consistentes.
 */
object LiquidGlassDialog {

    /**
     * Decora la ventana de un diálogo: fondo transparente, dim ambiental,
     * animaciones de entrada/salida compartidas y tamaño envolvente.
     */
    fun decorate(
        dialog: Dialog,
        palette: LiquidGlassTheme.Palette,
        gravity: Int = Gravity.BOTTOM,
        dimAmount: Float = 0.42f,
    ) {
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE)
        dialog.window?.apply {
            setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            setGravity(gravity)
            setDimAmount(dimAmount)
            setWindowAnimations(R.style.SmoothRecDialogWindowAnimation)
        }
    }

    /** Contenedor raíz de cristal para el contenido del diálogo. */
    fun glassRoot(
        context: Context,
        palette: LiquidGlassTheme.Palette,
        paddingDp: Int = 20,
    ): LinearLayout {
        val density = context.resources.displayMetrics.density
        val pad = (paddingDp * density).toInt()
        return LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad, (18 * density).toInt(), pad, (16 * density).toInt())
            val style = LiquidGlassStyle.forVariant(LiquidGlassVariant.DIALOG, palette)
            background = LiquidGlassEngine.surfaceDrawable(style, density)
        }
    }

    /** Aplica respuesta táctil a todos los botones del contenido. */
    fun installButtonFeedback(root: View) {
        LiquidGlassButton.installPressFeedback(root)
    }

    /** Libera animaciones y listeners del contenido al cerrar. */
    fun release(root: View?) {
        LiquidGlassEngine.release(root)
    }
}
