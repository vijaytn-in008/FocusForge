package com.focusforge.app.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.core.content.ContextCompat
import com.focusforge.app.R

object NotificationIconHelper {
    @Volatile
    private var cachedBitmap: Bitmap? = null

    fun launcherBitmap(context: Context): Bitmap? {
        cachedBitmap?.let { return it }
        return try {
            val size = 128
            val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)
            ContextCompat.getDrawable(context, R.drawable.ic_launcher_background)?.apply {
                setBounds(0, 0, size, size)
                draw(canvas)
            }
            ContextCompat.getDrawable(context, R.drawable.ic_launcher_foreground)?.apply {
                setBounds(0, 0, size, size)
                draw(canvas)
            }
            cachedBitmap = bitmap
            bitmap
        } catch (_: Exception) {
            null
        }
    }
}
