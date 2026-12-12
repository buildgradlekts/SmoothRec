package com.smoothrec.app.ui.liquidglass

import android.content.Context
import android.graphics.Color
import com.smoothrec.app.R
import com.smoothrec.app.ui.ThemeHelper

/**
 * Tema central del sistema Liquid Glass.
 *
 * Resuelve una única [Palette] con todos los colores y tokens visuales a
 * partir de los atributos del tema activo (claro/oscuro). Ningún componente
 * debe leer atributos sueltos: todo pasa por aquí para que el lenguaje visual
 * sea consistente en toda la aplicación.
 */
object LiquidGlassTheme {

    /** Paleta completa de un instante: colores de cristal + modo oscuro. */
    data class Palette(
        val background: Int,
        val surface: Int,
        val surfaceElevated: Int,
        val surfaceBorder: Int,
        val navBg: Int,
        val accent: Int,
        val accentSoft: Int,
        val recordingAccent: Int,
        val pausedAccent: Int,
        val textPrimary: Int,
        val textSecondary: Int,
        val iconMuted: Int,
        val chipBg: Int,
        val chipSelectedBg: Int,
        val chipSelectedText: Int,
        val divider: Int,
        val glassSurface: Int,
        val glassSurfaceStrong: Int,
        val glassBorder: Int,
        val glassHighlight: Int,
        val glassSheen: Int,
        val glassInnerBorder: Int,
        val glassNav: Int,
        val glassTop: Int,
        val glassEdge: Int,
        val glassGlow: Int,
        val scrim: Int,
        val dark: Boolean,
    ) {
        /** Color de texto sobre superficies de acento sólidas. */
        val onAccent: Int get() = chipSelectedText
    }

    fun isDark(context: Context): Boolean = ThemeHelper.isDarkActive(context)

    /** Resuelve la paleta del tema activo. Barato: solo lecturas de atributos. */
    fun palette(context: Context): Palette {
        fun c(attr: Int): Int = ThemeHelper.resolveColor(context, attr)
        return Palette(
            background = c(R.attr.srBackground),
            surface = c(R.attr.srSurface),
            surfaceElevated = c(R.attr.srSurfaceElevated),
            surfaceBorder = c(R.attr.srSurfaceBorder),
            navBg = c(R.attr.srNavBarBackground),
            accent = c(R.attr.srAccent),
            accentSoft = c(R.attr.srAccentSoft),
            recordingAccent = c(R.attr.srRecordingAccent),
            pausedAccent = c(R.attr.srPausedAccent),
            textPrimary = c(R.attr.srTextPrimary),
            textSecondary = c(R.attr.srTextSecondary),
            iconMuted = c(R.attr.srIconMuted),
            chipBg = c(R.attr.srChipBg),
            chipSelectedBg = c(R.attr.srChipSelectedBg),
            chipSelectedText = c(R.attr.srChipSelectedText),
            divider = c(R.attr.srDivider),
            glassSurface = c(R.attr.srGlassSurface),
            glassSurfaceStrong = c(R.attr.srGlassSurfaceStrong),
            glassBorder = c(R.attr.srGlassBorder),
            glassHighlight = c(R.attr.srGlassHighlight),
            glassSheen = c(R.attr.srGlassSheen),
            glassInnerBorder = c(R.attr.srGlassInnerBorder),
            glassNav = c(R.attr.srGlassNav),
            glassTop = c(R.attr.srGlassTop),
            glassEdge = c(R.attr.srGlassEdge),
            glassGlow = c(R.attr.srGlassGlow),
            scrim = c(R.attr.srScrim),
            dark = isDark(context),
        )
    }

    // ---------- Utilidades de color compartidas por todo el motor ----------

    fun withAlpha(color: Int, alpha: Int): Int =
        (color and 0x00FFFFFF) or (alpha.coerceIn(0, 255) shl 24)

    /** Mezcla en espacio ARGB. [amount] = 0 devuelve [from], 1 devuelve [to]. */
    fun mix(from: Int, to: Int, amount: Float): Int {
        val t = amount.coerceIn(0f, 1f)
        val a = ((from ushr 24) and 0xFF) * (1f - t) + ((to ushr 24) and 0xFF) * t
        val r = ((from shr 16) and 0xFF) * (1f - t) + ((to shr 16) and 0xFF) * t
        val g = ((from shr 8) and 0xFF) * (1f - t) + ((to shr 8) and 0xFF) * t
        val b = (from and 0xFF) * (1f - t) + (to and 0xFF) * t
        return (a.toInt() shl 24) or (r.toInt() shl 16) or (g.toInt() shl 8) or b.toInt()
    }

    /** Aclara u oscurece un color opaco hacia blanco o negro. */
    fun shade(color: Int, amount: Float): Int {
        val target = if (amount >= 0f) Color.WHITE else Color.BLACK
        return mix(color, target, kotlin.math.abs(amount).coerceIn(0f, 1f))
    }
}
