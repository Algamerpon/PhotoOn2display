package com.photo.on2display

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.util.Log
import java.io.File

data class MediaItem(val file: File, val isVideo: Boolean)

/**
 * Список выбранных фото и видео хранится файлами в приватном каталоге приложения,
 * чтобы его читали и экран приложения, и фоновый сервис без доступа к галерее.
 */
object MediaLibrary {

    private const val TAG = "MediaLibrary"
    private const val PREFS = "photo_on_2display"
    private const val KEY_FIT = "fit_mode"
    private const val KEY_INTERVAL = "interval_sec"
    private const val KEY_KEEP_ON_COVER = "keep_on_cover"
    private const val KEY_SOUND = "video_sound"

    const val DEFAULT_INTERVAL = 8
    const val MIN_INTERVAL = 2
    const val MAX_INTERVAL = 60

    private val videoExtensions = setOf("mp4", "webm", "mkv", "3gp", "mov", "m4v", "avi")

    fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    private fun dir(context: Context) = File(context.filesDir, "media").apply { mkdirs() }

    fun items(context: Context): List<MediaItem> =
        dir(context).listFiles()
            ?.filter { it.isFile && it.length() > 0L }
            ?.sortedBy { it.name }
            ?.map { MediaItem(it, it.extension.lowercase() in videoExtensions) }
            ?: emptyList()

    /** Копирует выбранные из галереи файлы в приватный каталог. Возвращает число добавленных. */
    fun import(context: Context, uris: List<Uri>): Int {
        var added = 0
        uris.forEachIndexed { index, uri ->
            runCatching {
                val mime = context.contentResolver.getType(uri).orEmpty()
                val extension = when {
                    mime.startsWith("video/") -> normalize(mime.substringAfter("video/"))
                    mime.startsWith("image/") -> normalize(mime.substringAfter("image/"))
                    else -> "bin"
                }
                val name = "item_${System.currentTimeMillis()}_${index}.$extension"
                val input = context.contentResolver.openInputStream(uri)
                    ?: throw IllegalStateException("Нет доступа к $uri")
                input.use { source ->
                    File(dir(context), name).outputStream().use { target -> source.copyTo(target) }
                }
                added++
            }.onFailure { Log.e(TAG, "Не удалось добавить $uri", it) }
        }
        return added
    }

    private fun normalize(subtype: String): String = when (subtype) {
        "quicktime" -> "mov"
        "x-matroska" -> "mkv"
        "3gpp" -> "3gp"
        "jpeg" -> "jpg"
        else -> subtype.replace(Regex("[^a-z0-9]"), "").ifEmpty { "bin" }
    }

    fun clear(context: Context) {
        dir(context).listFiles()?.forEach { it.delete() }
    }

    fun loadBitmap(context: Context, item: MediaItem, maxSide: Int = 2560): Bitmap? =
        if (item.isVideo) videoFrame(item) else decodeImage(item.file, maxSide)

    private fun decodeImage(file: File, maxSide: Int): Bitmap? = try {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, bounds)
        val width = bounds.outWidth
        val height = bounds.outHeight
        if (width <= 0 || height <= 0) {
            null
        } else {
            var sample = 1
            while (width / (sample * 2) >= maxSide || height / (sample * 2) >= maxSide) {
                sample *= 2
            }
            BitmapFactory.decodeFile(
                file.absolutePath,
                BitmapFactory.Options().apply { inSampleSize = sample }
            )
        }
    } catch (t: Throwable) {
        Log.e(TAG, "Не удалось прочитать ${file.name}", t)
        null
    }

    fun videoFrame(item: MediaItem): Bitmap? = runCatching {
        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(item.file.absolutePath)
            retriever.getScaledFrameAtTime(
                0,
                MediaMetadataRetriever.OPTION_CLOSEST_SYNC,
                1080,
                1920
            )
        } finally {
            retriever.release()
        }
    }.getOrNull()

    fun isFit(context: Context): Boolean = prefs(context).getBoolean(KEY_FIT, false)

    fun setFit(context: Context, fit: Boolean) {
        prefs(context).edit().putBoolean(KEY_FIT, fit).apply()
    }

    fun intervalSeconds(context: Context): Int =
        prefs(context).getInt(KEY_INTERVAL, DEFAULT_INTERVAL).coerceIn(MIN_INTERVAL, MAX_INTERVAL)

    fun setIntervalSeconds(context: Context, seconds: Int) {
        prefs(context).edit()
            .putInt(KEY_INTERVAL, seconds.coerceIn(MIN_INTERVAL, MAX_INTERVAL))
            .apply()
    }

    fun soundEnabled(context: Context): Boolean = prefs(context).getBoolean(KEY_SOUND, true)

    fun setSoundEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_SOUND, enabled).apply()
    }

    fun keepOnCover(context: Context): Boolean = prefs(context).getBoolean(KEY_KEEP_ON_COVER, true)

    fun setKeepOnCover(context: Context, keep: Boolean) {
        prefs(context).edit().putBoolean(KEY_KEEP_ON_COVER, keep).apply()
    }

}
