package com.smoothrec.app.ui

import android.app.Activity
import android.graphics.Color
import android.view.View
import android.view.ViewGroup

/**
 * Coloca el fondo de cristal detrás del contenido de una Activity sin tocar
 * los layouts existentes. El layout de la Activity se vuelve transparente y el
 * fondo (con desenfoque real en Android 12+) queda debajo de todo.
 */
object GlassBackdrop {

    private const val TAG = "smoothrec_glass_backdrop"

    fun install(activity: Activity) {
        val content = activity.findViewById<ViewGroup>(android.R.id.content) ?: return
        if (content.findViewWithTag<View>(TAG) != null) return
        val root = content.getChildAt(0) ?: return
        root.setBackgroundColor(Color.TRANSPARENT)
        val backdrop = GlassBackdropView(activity).apply { tag = TAG }
        content.addView(
            backdrop,
            0,
            ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT,
            ),
        )
    }
}
