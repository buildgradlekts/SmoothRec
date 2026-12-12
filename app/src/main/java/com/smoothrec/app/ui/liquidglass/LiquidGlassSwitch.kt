package com.smoothrec.app.ui.liquidglass

import android.content.res.ColorStateList
import android.widget.SeekBar
import android.widget.Switch
import android.view.View

/**
 * Interruptores y selectores Liquid Glass.
 *
 * Aplica los colores del tema al track y al thumb, con estados seleccionado,
 * desactivado y respuesta animada al conmutar. Las transiciones son las del
 * propio thumb (sin saltos) más un leve realce del control.
 */
object LiquidGlassSwitch {

    /** Aplica la paleta de cristal al interruptor. */
    fun style(switch: Switch, palette: LiquidGlassTheme.Palette) {
        val off = LiquidGlassTheme.mix(palette.chipBg, palette.glassBorder, 0.5f)
        val offThumb = palette.iconMuted
        switch.trackTintList = ColorStateList(
            arrayOf(
                intArrayOf(android.R.attr.state_checked),
                intArrayOf(-android.R.attr.state_enabled),
                intArrayOf(),
            ),
            intArrayOf(
                palette.accent,
                LiquidGlassTheme.withAlpha(off, 0x80),
                off,
            ),
        )
        switch.thumbTintList = ColorStateList(
            arrayOf(
                intArrayOf(android.R.attr.state_checked),
                intArrayOf(-android.R.attr.state_enabled),
                intArrayOf(),
            ),
            intArrayOf(
                palette.chipSelectedText,
                LiquidGlassTheme.withAlpha(offThumb, 0x80),
                palette.textPrimary,
            ),
        )
    }

    /** Realce suave al conmutar (el thumb ya se desliza solo). */
    fun animateToggle(view: View) {
        if (!LiquidGlassAnimations.canAnimate(view)) return
        view.animate().cancel()
        view.scaleX = 1.12f
        view.scaleY = 1.12f
        view.animate()
            .scaleX(1f)
            .scaleY(1f)
            .setDuration(220L)
            .setInterpolator(android.view.animation.OvershootInterpolator(1.6f))
            .start()
    }

    /** Aplica la paleta de cristal a una SeekBar (opacidad de la burbuja). */
    fun styleSeekBar(seekBar: SeekBar, palette: LiquidGlassTheme.Palette) {
        seekBar.progressTintList = ColorStateList.valueOf(palette.accent)
        seekBar.thumbTintList = ColorStateList.valueOf(palette.accent)
    }
}
