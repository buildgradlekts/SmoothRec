package com.smoothrec.app.ui.liquidglass

import android.animation.Animator
import android.animation.ValueAnimator
import android.app.Activity
import android.graphics.Color
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.LayerDrawable
import android.graphics.drawable.RippleDrawable
import android.content.res.ColorStateList
import android.os.Build
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.animation.DecelerateInterpolator
import android.view.animation.OvershootInterpolator
import com.smoothrec.app.R
import kotlin.math.roundToInt

/**
 * Motor central de Liquid Glass.
 *
 * Centraliza TODO el comportamiento visual del sistema: instalación del
 * fondo de cristal, construcción de superficies (degradado translúcido +
 * brillo superior + reflejo diagonal + borde luminoso + línea interior),
 * desenfoque trasero opcional (solo Android 12+, con radio limitado y
 * protegido con try/catch), respuesta táctil de presión y liberación
 * ordenada de recursos.
 *
 * Reglas de oro del motor:
 * - Ningún componente duplica lógica visual; todo pasa por aquí.
 * - El blur nunca se aplica a pantalla completa en cada frame: solo se usa
 *   en el fondo estático y, como mucho, en superficies puntuales.
 * - Toda animación controlable se cancela antes de relanzarse y se libera
 *   con [release] cuando la pantalla se destruye.
 */
object LiquidGlassEngine {

    private const val TAG_BACKDROP = "smoothrec_liquid_glass_backdrop"

    // ------------------------------------------------------------------
    // Tokens
    // ------------------------------------------------------------------

    fun dp(context: android.content.Context, value: Float): Float =
        value * context.resources.displayMetrics.density

    fun dpInt(context: android.content.Context, value: Float): Int =
        (value * context.resources.displayMetrics.density).roundToInt()

    // ------------------------------------------------------------------
    // Fondo de ventana
    // ------------------------------------------------------------------

    /**
     * Instala el fondo de cristal detrás del contenido de la Activity.
     * Idempotente: si ya está instalado no hace nada (evita vistas duplicadas
     * al recrear la pantalla).
     */
    fun installBackdrop(activity: Activity) {
        val content = activity.findViewById<ViewGroup>(android.R.id.content) ?: return
        if (content.findViewWithTag<View>(TAG_BACKDROP) != null) return
        val root = content.getChildAt(0) ?: return
        root.setBackgroundColor(Color.TRANSPARENT)
        val backdrop = LiquidGlassSurface(activity).apply {
            tag = TAG_BACKDROP
            setBackdropMode(true)
        }
        content.addView(
            backdrop,
            0,
            ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT,
            ),
        )
    }

    // ------------------------------------------------------------------
    // Construcción de superficies
    // ------------------------------------------------------------------

    /**
     * Construye el drawable de una superficie de cristal a partir del estilo:
     * cuerpo en degradado translúcido, brillo cenital, reflejo diagonal,
     * borde fino semitransparente y línea interior.
     */
    fun surfaceDrawable(style: LiquidGlassStyle, density: Float): Drawable {
        if (!LiquidGlassFallback.supportsRenderEffect() && style.blurBehindDp > 0f) {
            // Sin RenderEffect la superficie se vuelve algo más opaca.
            return LiquidGlassFallback.fallbackSurfaceDrawable(style, density)
        }
        val radius = style.cornerRadiusDp * density
        val bottomRadius = style.bottomCornerRadiusDp * density
        val innerRadius = (radius - density).coerceAtLeast(0f)
        val innerBottomRadius = (bottomRadius - density).coerceAtLeast(0f)
        val borderPx = (style.borderWidthDp * density).coerceAtLeast(1f)

        fun GradientDrawable.applyCorners(top: Float, bottom: Float) {
            if (top == bottom) {
                cornerRadius = top
            } else {
                // Orden de cornerRadii: TL, TR, BR, BL (x,y por esquina).
                cornerRadii = floatArrayOf(
                    top, top, top, top,
                    bottom, bottom, bottom, bottom,
                )
            }
        }

        val base = GradientDrawable(
            GradientDrawable.Orientation.TOP_BOTTOM,
            intArrayOf(style.surfaceTopColor, style.surfaceColor),
        ).apply {
            if (style.oval) {
                shape = GradientDrawable.OVAL
            } else {
                applyCorners(radius, bottomRadius)
            }
            setStroke(borderPx.toInt().coerceAtLeast(1), style.borderColor)
        }

        val layers = mutableListOf<Drawable>(base)

        if (!style.oval) {
            // Brillo cenital: el borde superior del cristal siempre iluminado.
            layers.add(
                GradientDrawable(
                    GradientDrawable.Orientation.TOP_BOTTOM,
                    intArrayOf(style.sheenColor, 0x00FFFFFF),
                ).apply { applyCorners(innerRadius, innerBottomRadius) },
            )
            // Reflejo diagonal suave (especular difuso).
            layers.add(
                GradientDrawable(
                    GradientDrawable.Orientation.TL_BR,
                    intArrayOf(style.specularColor, 0x00FFFFFF, 0x00FFFFFF),
                ).apply { applyCorners(innerRadius, innerBottomRadius) },
            )
            // Línea interior muy fina.
            if (style.innerBorderColor != 0) {
                layers.add(
                    GradientDrawable().apply {
                        shape = GradientDrawable.RECTANGLE
                        applyCorners(innerRadius, innerBottomRadius)
                        setStroke(
                            (0.5f * density).toInt().coerceAtLeast(1),
                            style.innerBorderColor,
                        )
                    },
                )
            }
        }
        return LayerDrawable(layers.toTypedArray())
    }

    /** Superficie de cristal con ripple para controles pulsables. */
    fun rippleDrawable(style: LiquidGlassStyle, density: Float): Drawable {
        val mask = GradientDrawable().apply {
            setColor(Color.WHITE)
            if (style.oval) shape = GradientDrawable.OVAL else cornerRadius = style.cornerRadiusDp * density
        }
        return RippleDrawable(
            ColorStateList.valueOf(style.rippleColor),
            surfaceDrawable(style, density),
            mask,
        )
    }

    /** Aplica una variante de cristal a cualquier vista existente. */
    fun apply(
        view: View,
        variant: LiquidGlassVariant,
        palette: LiquidGlassTheme.Palette,
        pressable: Boolean = false,
    ) {
        val style = LiquidGlassStyle.forVariant(variant, palette)
        val density = view.resources.displayMetrics.density
        view.background = if (pressable) {
            rippleDrawable(style, density)
        } else {
            surfaceDrawable(style, density)
        }
        if (style.elevationDp > 0f) {
            view.elevation = dp(view.context, style.elevationDp)
        }
    }

    // ------------------------------------------------------------------
    // Desenfoque trasero (solo Android 12+)
    // ------------------------------------------------------------------

    /**
     * Aplica un desenfoque real detrás de la vista. Solo en API 31+, con el
     * radio limitado por [LiquidGlassFallback.MAX_BLUR_PX] y protegido con
     * try/catch: un driver que no lo soporte nunca rompe la app.
     */
    fun applyBlurBehind(view: View, radiusDp: Float) {
        if (!LiquidGlassFallback.supportsRenderEffect()) return
        val radius = LiquidGlassFallback.blurRadiusPx(radiusDp, view.resources.displayMetrics.density)
        if (radius <= 0f) return
        try {
            view.setRenderEffect(
                android.graphics.RenderEffect.createBlurEffect(
                    radius,
                    radius,
                    android.graphics.Shader.TileMode.CLAMP,
                ),
            )
        } catch (_: Throwable) {
            // Driver incompatible: se mantiene la superficie sin blur.
        }
    }

    fun clearBlur(view: View) {
        if (Build.VERSION.SDK_INT >= LiquidGlassFallback.RENDER_EFFECT_API) {
            try {
                view.setRenderEffect(null)
            } catch (_: Throwable) {
                // Ignorado: la vista ya no existe o el driver falló.
            }
        }
    }

    // ------------------------------------------------------------------
    // Respuesta táctil centralizada
    // ------------------------------------------------------------------

    /**
     * Instala la respuesta de presión de cristal en una vista pulsable.
     * - Idempotente: nunca registra dos listeners sobre la misma vista.
     * - Cancela la animación anterior antes de lanzar una nueva.
     * - No toca controles compuestos (Switch/SeekBar): ellos ya tienen su
     *   propio gesto y duplicar el listener podía interferir con el scroll.
     */
    fun attachPressFeedback(view: View) {
        if (view.getTag(R.id.lg_press_listener) != null) return
        val listener = View.OnTouchListener { touched, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    if (!touched.isEnabled) return@OnTouchListener false
                    pressIn(touched)
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    pressOut(touched)
                }
            }
            false
        }
        view.setTag(R.id.lg_press_listener, listener)
        view.setOnTouchListener(listener)
    }

    fun detachPressFeedback(view: View) {
        if (view.getTag(R.id.lg_press_listener) != null) {
            view.setOnTouchListener(null)
            view.setTag(R.id.lg_press_listener, null)
        }
        cancelViewAnimations(view)
    }

    /** Compresión elástica al tocar. */
    fun pressIn(view: View) {
        if (!LiquidGlassAnimations.canAnimate(view)) return
        cancelViewAnimations(view)
        val animator = view.animate()
            .scaleX(0.955f)
            .scaleY(0.955f)
            .translationZ(dp(view.context, 5f))
            .alpha(0.88f)
            .setDuration(95L)
            .setInterpolator(DecelerateInterpolator())
        view.setTag(R.id.lg_press_animator, animator)
        animator.start()
    }

    /** Retorno con rebote suave al soltar. */
    fun pressOut(view: View) {
        cancelViewAnimations(view)
        if (!view.isAttachedToWindow) return
        if (!LiquidGlassAnimations.canAnimate(view)) {
            view.scaleX = 1f
            view.scaleY = 1f
            view.translationZ = 0f
            view.alpha = 1f
            return
        }
        val animator = view.animate()
            .scaleX(1f)
            .scaleY(1f)
            .translationZ(0f)
            .alpha(1f)
            .setDuration(260L)
            .setInterpolator(OvershootInterpolator(0.85f))
        view.setTag(R.id.lg_press_animator, animator)
        animator.start()
    }

    /** Cancela cualquier animación de propiedades sobre la vista. */
    fun cancelViewAnimations(view: View) {
        view.animate().cancel()
        view.setTag(R.id.lg_press_animator, null)
    }

    // ------------------------------------------------------------------
    // Liberación de recursos (ciclo de vida)
    // ------------------------------------------------------------------

    /**
     * Libera TODO lo que el motor haya registrado bajo [root]: animaciones
     * en curso, listeners de presión y reflejos. Llamar desde onDestroy de
     * cada pantalla para que ningún callback se ejecute tras destruir la
     * vista (fix del cierre inesperado al reabrir Ajustes).
     */
    fun release(root: View?) {
        if (root == null) return
        cancelViewAnimations(root)
        detachPressFeedback(root)
        LiquidGlassAnimations.detachReflection(root)
        if (root is ViewGroup) {
            for (i in 0 until root.childCount) {
                release(root.getChildAt(i))
            }
        }
    }

    fun release(activity: Activity) {
        release(activity.findViewById<View>(android.R.id.content))
    }
}
