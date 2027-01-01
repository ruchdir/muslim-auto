package com.ruchdir.muslimauto.home

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import androidx.core.content.res.ResourcesCompat
import com.ruchdir.muslimauto.R

/** The cover shown on the media card: the Surah's Arabic name in gold on black. */
internal object MediaCover {

    private const val SIZE = 512
    private const val GOLD = 0xFFF2C75C.toInt()
    private val numbered = Regex("^(\\d{1,3})\\. ")
    private val verseKey = Regex("(\\d{1,3}):\\d{1,3}$")
    private val cache = mutableMapOf<Int, Bitmap>()

    /** The Surah a playback title speaks of, "36. Ya-Sin" or "Ya-Sin 36:9", or 0 for none. */
    fun surahIn(title: String): Int {
        val found = numbered.find(title) ?: verseKey.find(title)
        return found?.groupValues?.get(1)?.toIntOrNull()?.takeIf { it in 1..114 } ?: 0
    }

    @Synchronized
    fun forTitle(context: Context, title: String): Bitmap {
        val surah = surahIn(title)
        return cache.getOrPut(surah) { draw(context.applicationContext, surah) }
    }

    private fun draw(context: Context, surah: Int): Bitmap {
        val bitmap = Bitmap.createBitmap(SIZE, SIZE, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(Color.BLACK)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = GOLD
            textAlign = Paint.Align.CENTER
            typeface = runCatching { ResourcesCompat.getFont(context, R.font.amiri_quran_regular) }.getOrNull()
        }
        val name = QuranSurahUiState.BUILTIN_SURAHS.getOrNull(surah - 1)?.nameArabic ?: "ٱلْقُرْآن"
        paint.textSize = 150f
        // Long names shrink to stay inside the cover.
        val width = paint.measureText(name)
        if (width > SIZE - 64) paint.textSize *= (SIZE - 64) / width
        canvas.drawText(name, SIZE / 2f, SIZE / 2f + paint.textSize / 4f, paint)
        paint.typeface = null
        paint.color = 0xFFC9C9CF.toInt()
        paint.textSize = 40f
        canvas.drawText("Muslim Auto", SIZE / 2f, SIZE - 44f, paint)
        return bitmap
    }
}
