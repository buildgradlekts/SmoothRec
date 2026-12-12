package com.smoothrec.app.ui.liquidglass

/**
 * Variantes oficiales de superficies Liquid Glass. Cada pantalla y componente
 * elige una variante; el motor traduce la variante a un [LiquidGlassStyle]
 * concreto con colores ya resueltos del tema activo.
 */
enum class LiquidGlassVariant {
    /** Superficie base translúcida (tarjetas de ajustes, filas, monitor). */
    SURFACE,

    /** Tarjeta elevada con más profundidad (perfil, información, créditos). */
    CARD,

    /** Botón de acción con realce (botón principal, instalar). */
    BUTTON,

    /** Chip seleccionable de una sola fila. */
    CHIP,

    /** Chip en estado seleccionado. */
    CHIP_SELECTED,

    /** Barra de navegación inferior translúcida. */
    NAV,

    /** Lente indicadora deslizante dentro de la barra de navegación. */
    NAV_INDICATOR,

    /** Hoja de diálogo (OTA, asistente). */
    DIALOG,

    /** Campo de texto / botón de barra de herramientas. */
    FIELD,

    /** Píldora pequeña (estado, contador). */
    PILL,

    /** Botón circular de icono sobre el fondo. */
    ICON_BUTTON,

    /** HUD flotante sobre otras aplicaciones (siempre cristal oscuro). */
    OVERLAY,

    /** Botón dentro del HUD flotante. */
    OVERLAY_BUTTON,
}

/**
 * Estilo resuelto: todos los parámetros visuales de una superficie de
 * cristal listos para construir un drawable o una vista.
 */
data class LiquidGlassStyle(
    val variant: LiquidGlassVariant,
    val cornerRadiusDp: Float,
    /** Radio de las esquinas inferiores (0 en hojas ancladas abajo). */
    val bottomCornerRadiusDp: Float = cornerRadiusDp,
    val borderWidthDp: Float,
    val elevationDp: Float,
    val surfaceColor: Int,
    val surfaceTopColor: Int,
    val borderColor: Int,
    val highlightColor: Int,
    val sheenColor: Int,
    val innerBorderColor: Int,
    val specularColor: Int,
    val rippleColor: Int,
    /** Radio de desenfoque detrás de la superficie; 0 = desactivado. */
    val blurBehindDp: Float,
    val oval: Boolean,
) {
    companion object {
        /**
         * Traduce una variante a un estilo concreto usando la paleta activa.
         * Aquí vive toda la "receta" del cristal: los componentes no
         * duplican degradados, bordes ni reflejos.
         */
        fun forVariant(
            variant: LiquidGlassVariant,
            palette: LiquidGlassTheme.Palette,
        ): LiquidGlassStyle {
            val sheen = palette.glassSheen
            val inner = palette.glassInnerBorder
            return when (variant) {
                LiquidGlassVariant.SURFACE -> LiquidGlassStyle(
                    variant = variant,
                    cornerRadiusDp = 22f,
                    borderWidthDp = 1f,
                    elevationDp = 0f,
                    surfaceColor = palette.glassSurface,
                    surfaceTopColor = LiquidGlassTheme.mix(palette.glassSurface, sheen, 0.55f),
                    borderColor = palette.glassBorder,
                    highlightColor = palette.glassHighlight,
                    sheenColor = sheen,
                    innerBorderColor = inner,
                    specularColor = LiquidGlassTheme.withAlpha(0xFFFFFFFF.toInt(), if (palette.dark) 0x0C else 0x14),
                    rippleColor = palette.glassHighlight,
                    blurBehindDp = 0f,
                    oval = false,
                )
                LiquidGlassVariant.CARD -> LiquidGlassStyle(
                    variant = variant,
                    cornerRadiusDp = 24f,
                    borderWidthDp = 1f,
                    elevationDp = 6f,
                    surfaceColor = palette.glassSurface,
                    surfaceTopColor = LiquidGlassTheme.mix(palette.glassSurface, palette.glassSurfaceStrong, 0.6f),
                    borderColor = palette.glassBorder,
                    highlightColor = palette.glassHighlight,
                    sheenColor = sheen,
                    innerBorderColor = inner,
                    specularColor = LiquidGlassTheme.withAlpha(0xFFFFFFFF.toInt(), if (palette.dark) 0x0C else 0x14),
                    rippleColor = palette.glassHighlight,
                    blurBehindDp = 0f,
                    oval = false,
                )
                LiquidGlassVariant.BUTTON -> LiquidGlassStyle(
                    variant = variant,
                    cornerRadiusDp = 24f,
                    borderWidthDp = 1f,
                    elevationDp = 8f,
                    surfaceColor = palette.accent,
                    surfaceTopColor = LiquidGlassTheme.shade(palette.accent, 0.18f),
                    borderColor = palette.glassEdge,
                    highlightColor = LiquidGlassTheme.withAlpha(0xFFFFFFFF.toInt(), 0x33),
                    sheenColor = LiquidGlassTheme.withAlpha(0xFFFFFFFF.toInt(), 0x2E),
                    innerBorderColor = LiquidGlassTheme.withAlpha(0xFFFFFFFF.toInt(), 0x22),
                    specularColor = LiquidGlassTheme.withAlpha(0xFFFFFFFF.toInt(), 0x10),
                    rippleColor = LiquidGlassTheme.withAlpha(0xFFFFFFFF.toInt(), 0x33),
                    blurBehindDp = 0f,
                    oval = true,
                )
                LiquidGlassVariant.CHIP -> LiquidGlassStyle(
                    variant = variant,
                    cornerRadiusDp = 14f,
                    borderWidthDp = 1f,
                    elevationDp = 0f,
                    surfaceColor = palette.chipBg,
                    surfaceTopColor = LiquidGlassTheme.mix(palette.glassSurface, palette.chipBg, 0.5f),
                    borderColor = palette.glassBorder,
                    highlightColor = palette.glassHighlight,
                    sheenColor = sheen,
                    innerBorderColor = inner,
                    specularColor = LiquidGlassTheme.withAlpha(0xFFFFFFFF.toInt(), if (palette.dark) 0x08 else 0x10),
                    rippleColor = palette.glassHighlight,
                    blurBehindDp = 0f,
                    oval = false,
                )
                LiquidGlassVariant.CHIP_SELECTED -> LiquidGlassStyle(
                    variant = variant,
                    cornerRadiusDp = 14f,
                    borderWidthDp = 1f,
                    elevationDp = 2f,
                    surfaceColor = palette.chipSelectedBg,
                    surfaceTopColor = LiquidGlassTheme.shade(palette.chipSelectedBg, 0.16f),
                    borderColor = palette.glassEdge,
                    highlightColor = LiquidGlassTheme.withAlpha(0xFFFFFFFF.toInt(), 0x26),
                    sheenColor = LiquidGlassTheme.withAlpha(0xFFFFFFFF.toInt(), 0x30),
                    innerBorderColor = LiquidGlassTheme.withAlpha(0xFFFFFFFF.toInt(), 0x22),
                    specularColor = LiquidGlassTheme.withAlpha(0xFFFFFFFF.toInt(), 0x0C),
                    rippleColor = LiquidGlassTheme.withAlpha(0xFFFFFFFF.toInt(), 0x33),
                    blurBehindDp = 0f,
                    oval = false,
                )
                LiquidGlassVariant.NAV -> LiquidGlassStyle(
                    variant = variant,
                    cornerRadiusDp = 28f,
                    borderWidthDp = 1f,
                    elevationDp = 12f,
                    surfaceColor = palette.glassNav,
                    surfaceTopColor = LiquidGlassTheme.mix(palette.glassNav, sheen, 0.4f),
                    borderColor = palette.glassBorder,
                    highlightColor = palette.glassHighlight,
                    sheenColor = sheen,
                    innerBorderColor = inner,
                    specularColor = LiquidGlassTheme.withAlpha(0xFFFFFFFF.toInt(), if (palette.dark) 0x0A else 0x12),
                    rippleColor = palette.glassHighlight,
                    blurBehindDp = 24f,
                    oval = false,
                )
                LiquidGlassVariant.NAV_INDICATOR -> LiquidGlassStyle(
                    variant = variant,
                    cornerRadiusDp = 24f,
                    borderWidthDp = 1f,
                    elevationDp = 2f,
                    surfaceColor = LiquidGlassTheme.mix(palette.glassSurface, palette.accentSoft, 0.55f),
                    surfaceTopColor = LiquidGlassTheme.mix(palette.accentSoft, sheen, 0.5f),
                    borderColor = palette.glassBorder,
                    highlightColor = palette.glassHighlight,
                    sheenColor = LiquidGlassTheme.withAlpha(0xFFFFFFFF.toInt(), 0x3D),
                    innerBorderColor = LiquidGlassTheme.withAlpha(0xFFFFFFFF.toInt(), 0x22),
                    specularColor = LiquidGlassTheme.withAlpha(0xFFFFFFFF.toInt(), 0x12),
                    rippleColor = palette.glassHighlight,
                    blurBehindDp = 0f,
                    oval = false,
                )
                LiquidGlassVariant.DIALOG -> LiquidGlassStyle(
                    variant = variant,
                    cornerRadiusDp = 28f,
                    bottomCornerRadiusDp = 0f,
                    borderWidthDp = 1f,
                    elevationDp = 16f,
                    surfaceColor = palette.glassSurfaceStrong,
                    surfaceTopColor = LiquidGlassTheme.mix(palette.glassSurfaceStrong, sheen, 0.5f),
                    borderColor = palette.glassBorder,
                    highlightColor = palette.glassHighlight,
                    sheenColor = LiquidGlassTheme.withAlpha(0xFFFFFFFF.toInt(), if (palette.dark) 0x34 else 0x66),
                    innerBorderColor = inner,
                    specularColor = LiquidGlassTheme.withAlpha(0xFFFFFFFF.toInt(), if (palette.dark) 0x0C else 0x16),
                    rippleColor = palette.glassHighlight,
                    blurBehindDp = 0f,
                    oval = false,
                )
                LiquidGlassVariant.FIELD -> LiquidGlassStyle(
                    variant = variant,
                    cornerRadiusDp = 16f,
                    borderWidthDp = 1f,
                    elevationDp = 0f,
                    surfaceColor = palette.chipBg,
                    surfaceTopColor = LiquidGlassTheme.mix(palette.glassSurface, palette.chipBg, 0.5f),
                    borderColor = palette.glassBorder,
                    highlightColor = palette.glassHighlight,
                    sheenColor = sheen,
                    innerBorderColor = inner,
                    specularColor = LiquidGlassTheme.withAlpha(0xFFFFFFFF.toInt(), if (palette.dark) 0x08 else 0x10),
                    rippleColor = palette.glassHighlight,
                    blurBehindDp = 0f,
                    oval = false,
                )
                LiquidGlassVariant.PILL -> LiquidGlassStyle(
                    variant = variant,
                    cornerRadiusDp = 24f,
                    borderWidthDp = 1f,
                    elevationDp = 4f,
                    surfaceColor = palette.glassSurface,
                    surfaceTopColor = LiquidGlassTheme.mix(palette.glassSurface, sheen, 0.55f),
                    borderColor = palette.glassBorder,
                    highlightColor = palette.glassHighlight,
                    sheenColor = sheen,
                    innerBorderColor = inner,
                    specularColor = LiquidGlassTheme.withAlpha(0xFFFFFFFF.toInt(), if (palette.dark) 0x0A else 0x12),
                    rippleColor = palette.glassHighlight,
                    blurBehindDp = 0f,
                    oval = false,
                )
                LiquidGlassVariant.ICON_BUTTON -> LiquidGlassStyle(
                    variant = variant,
                    cornerRadiusDp = 21f,
                    borderWidthDp = 1f,
                    elevationDp = 4f,
                    surfaceColor = palette.glassSurface,
                    surfaceTopColor = LiquidGlassTheme.mix(palette.glassSurface, sheen, 0.55f),
                    borderColor = palette.glassBorder,
                    highlightColor = palette.glassHighlight,
                    sheenColor = sheen,
                    innerBorderColor = inner,
                    specularColor = LiquidGlassTheme.withAlpha(0xFFFFFFFF.toInt(), if (palette.dark) 0x0A else 0x12),
                    rippleColor = palette.glassHighlight,
                    blurBehindDp = 0f,
                    oval = true,
                )
                LiquidGlassVariant.OVERLAY -> LiquidGlassStyle(
                    variant = variant,
                    cornerRadiusDp = 24f,
                    borderWidthDp = 1f,
                    elevationDp = 8f,
                    surfaceColor = 0xF2161822.toInt(),
                    surfaceTopColor = 0xF22A2E45.toInt(),
                    borderColor = 0x40FFFFFF,
                    highlightColor = 0x26FFFFFF,
                    sheenColor = 0x33FFFFFF,
                    innerBorderColor = 0x1AFFFFFF,
                    specularColor = 0x0CFFFFFF,
                    rippleColor = 0x26FFFFFF,
                    blurBehindDp = 0f,
                    oval = false,
                )
                LiquidGlassVariant.OVERLAY_BUTTON -> LiquidGlassStyle(
                    variant = variant,
                    cornerRadiusDp = 17f,
                    borderWidthDp = 0f,
                    elevationDp = 0f,
                    surfaceColor = 0x1AFFFFFF,
                    surfaceTopColor = 0x24FFFFFF,
                    borderColor = 0x00FFFFFF,
                    highlightColor = 0x33FFFFFF,
                    sheenColor = 0x00FFFFFF,
                    innerBorderColor = 0x00FFFFFF,
                    specularColor = 0x00FFFFFF,
                    rippleColor = 0x33FFFFFF,
                    blurBehindDp = 0f,
                    oval = true,
                )
            }
        }
    }
}
