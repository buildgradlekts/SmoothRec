package com.smoothrec.app.ui.liquidglass

import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.CompoundButton
import android.widget.ImageButton
import android.widget.SeekBar
import android.widget.TextView

/**
 * Botones Liquid Glass.
 *
 * Unifica la superficie, el estado seleccionado, el color del texto y la
 * respuesta táctil de todos los botones de la app. Sustituye al feedback
 * táctil recursivo antiguo: aquí el listener se registra una sola vez por
 * vista (con tag), se cancela antes de relanzarse y se libera con
 * [LiquidGlassEngine.release] al destruir la pantalla.
 */
object LiquidGlassButton {

    /**
     * Aplica el estado visual de un chip/botón de opción.
     * Devuelve true si el botón acaba de pasar a seleccionado (para lanzar
     * el pop de selección una sola vez).
     */
    fun styleChip(
        button: Button,
        selected: Boolean,
        palette: LiquidGlassTheme.Palette,
    ): Boolean {
        val density = button.resources.displayMetrics.density
        val variant = if (selected) {
            LiquidGlassVariant.CHIP_SELECTED
        } else {
            LiquidGlassVariant.CHIP
        }
        val style = LiquidGlassStyle.forVariant(variant, palette)
        button.background = LiquidGlassEngine.rippleDrawable(style, density)
        button.setTextColor(
            if (selected) palette.chipSelectedText else palette.textPrimary,
        )
        val changedToSelected = selected && !button.isSelected
        button.isSelected = selected
        return changedToSelected
    }

    /** Botón de acción sólida (acentuada) con superficie de cristal. */
    fun styleActionButton(
        button: Button,
        palette: LiquidGlassTheme.Palette,
    ) {
        val density = button.resources.displayMetrics.density
        val style = LiquidGlassStyle.forVariant(LiquidGlassVariant.CHIP_SELECTED, palette)
        button.background = LiquidGlassEngine.rippleDrawable(style, density)
        button.setTextColor(palette.chipSelectedText)
        LiquidGlassEngine.attachPressFeedback(button)
    }

    /**
     * Instala la respuesta táctil de presión en todos los botones de una
     * jerarquía. No toca Switch ni SeekBar: son controles compuestos con su
     * propio gesto y añadirles un listener extra podía interferir con el
     * scroll rápido (causa raíz del cierre en Ajustes).
     */
    fun installPressFeedback(root: View) {
        if (shouldAttach(root)) {
            LiquidGlassEngine.attachPressFeedback(root)
        }
        if (root is ViewGroup) {
            for (i in 0 until root.childCount) {
                installPressFeedback(root.getChildAt(i))
            }
        }
    }

    private fun shouldAttach(view: View): Boolean {
        if (view is CompoundButton || view is SeekBar) return false
        if (view is Button || view is ImageButton) return true
        return view.isClickable
    }

    /** Texto pulsable con superficie de píldora secundaria (diálogos). */
    fun styleTextButton(
        view: TextView,
        palette: LiquidGlassTheme.Palette,
    ) {
        val density = view.resources.displayMetrics.density
        val style = LiquidGlassStyle.forVariant(LiquidGlassVariant.FIELD, palette)
        view.background = LiquidGlassEngine.rippleDrawable(style, density)
        view.setTextColor(palette.textPrimary)
        LiquidGlassEngine.attachPressFeedback(view)
    }
}
