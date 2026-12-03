package com.photo.on2display

import android.content.Context
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.SurfaceTexture
import android.media.MediaPlayer
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.GestureDetector
import android.view.MotionEvent
import android.view.Surface
import android.view.TextureView
import android.view.View
import android.widget.FrameLayout
import android.widget.ImageView
import kotlin.math.max
import kotlin.math.min

/**
 * Один и тот же показ используется и в dual screen mode, и в оверлее:
 * изображения листаются по таймеру, видео проигрывается до конца.
 */
class MediaPresenter(private val context: Context) {

    private var container: FrameLayout? = null
    private var imageView: ImageView? = null
    private var textureView: TextureView? = null
    private var player: MediaPlayer? = null
    private var pendingVideo: MediaItem? = null

    private val handler = Handler(Looper.getMainLooper())
    private var items: List<MediaItem> = emptyList()
    private var index = 0
    private var released = false
    private var videoWidth = 0
    private var videoHeight = 0

    fun createView(): View {
        val root = FrameLayout(context).apply { setBackgroundColor(Color.BLACK) }

        val image = ImageView(context).apply {
            layoutParams = FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT)
            scaleType = scaleType()
        }
        val texture = TextureView(context).apply {
            layoutParams = FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT)
            visibility = View.GONE
            surfaceTextureListener = object : TextureView.SurfaceTextureListener {
                override fun onSurfaceTextureAvailable(
                    surface: SurfaceTexture,
                    width: Int,
                    height: Int
                ) {
                    pendingVideo?.let { playVideo(it) }
                }

                override fun onSurfaceTextureSizeChanged(
                    surface: SurfaceTexture,
                    width: Int,
                    height: Int
                ) {
                    applyVideoTransform()
                }

                override fun onSurfaceTextureDestroyed(surface: SurfaceTexture): Boolean {
                    stopVideo()
                    return true
                }

                override fun onSurfaceTextureUpdated(surface: SurfaceTexture) = Unit
            }
        }

        root.addView(image)
        root.addView(texture)

        // На задней панели: тап — следующий файл, двойной тап — пауза/продолжить.
        val gestures = GestureDetector(context, object : GestureDetector.SimpleOnGestureListener() {
            override fun onSingleTapConfirmed(e: MotionEvent): Boolean {
                next()
                return true
            }

            override fun onDoubleTap(e: MotionEvent): Boolean {
                togglePause()
                return true
            }
        })
        root.setOnTouchListener { _, event -> gestures.onTouchEvent(event) }

        container = root
        imageView = image
        textureView = texture
        reload()
        return root
    }

    /** Перечитывает список и настройки и начинает показ заново. */
    fun reload() {
        if (released) return
        items = MediaLibrary.items(context)
        index = 0
        showCurrent()
    }

    fun release() {
        released = true
        handler.removeCallbacksAndMessages(null)
        stopVideo()
        imageView?.setImageDrawable(null)
        container = null
        imageView = null
        textureView = null
    }

    private fun showCurrent() {
        handler.removeCallbacksAndMessages(null)
        stopVideo()

        if (items.isEmpty()) {
            imageView?.let {
                it.visibility = View.VISIBLE
                it.setImageDrawable(null)
            }
            textureView?.visibility = View.GONE
            return
        }

        val item = items[index % items.size]
        if (item.isVideo) {
            imageView?.visibility = View.GONE
            textureView?.visibility = View.VISIBLE
            playVideo(item)
        } else {
            textureView?.visibility = View.GONE
            imageView?.let {
                it.visibility = View.VISIBLE
                it.scaleType = scaleType()
                it.setImageBitmap(MediaLibrary.loadBitmap(context, item))
            }
            scheduleNext()
        }
    }

    private fun scheduleNext() {
        if (items.size <= 1) return
        val delayMs = MediaLibrary.intervalSeconds(context) * 1000L
        handler.postDelayed({ next() }, delayMs)
    }

    private fun next() {
        if (released || items.isEmpty()) return
        index = (index + 1) % items.size
        showCurrent()
    }

    private fun playVideo(item: MediaItem) {
        stopVideo()
        val texture = textureView ?: return
        if (!texture.isAvailable) {
            pendingVideo = item
            return
        }
        pendingVideo = null

        val mediaPlayer = MediaPlayer()
        try {
            mediaPlayer.setDataSource(item.file.absolutePath)
            mediaPlayer.setSurface(Surface(texture.surfaceTexture))
            val volume = if (MediaLibrary.soundEnabled(context)) 1f else 0f
            mediaPlayer.setVolume(volume, volume)
            mediaPlayer.isLooping = items.size == 1
            mediaPlayer.setOnVideoSizeChangedListener { _, width, height ->
                videoWidth = width
                videoHeight = height
                applyVideoTransform()
            }
            mediaPlayer.setOnPreparedListener {
                it.start()
                applyVideoTransform()
            }
            mediaPlayer.setOnCompletionListener {
                if (items.size > 1) next()
            }
            mediaPlayer.setOnErrorListener { _, what, extra ->
                Log.e(TAG, "Ошибка видео: $what/$extra")
                handler.post { if (items.size > 1) next() }
                true
            }
            mediaPlayer.prepareAsync()
            player = mediaPlayer
        } catch (t: Throwable) {
            Log.e(TAG, "Не удалось открыть ${item.file.name}", t)
            runCatching { mediaPlayer.release() }
            if (items.size > 1) handler.post { next() }
        }
    }

    private fun togglePause() {
        val mediaPlayer = player ?: return
        runCatching {
            if (mediaPlayer.isPlaying) mediaPlayer.pause() else mediaPlayer.start()
        }.onFailure { Log.w(TAG, "Не удалось изменить воспроизведение", it) }
    }

    /**
     * TextureView сам растягивает кадр по своей площади, поэтому пропорции
     * видео восстанавливаются матрицей: вписать целиком или заполнить экран.
     */
    private fun applyVideoTransform() {
        val texture = textureView ?: return
        if (videoWidth <= 0 || videoHeight <= 0) return
        val viewWidth = texture.width.toFloat()
        val viewHeight = texture.height.toFloat()
        if (viewWidth <= 0f || viewHeight <= 0f) return

        val scaleX = viewWidth / videoWidth
        val scaleY = viewHeight / videoHeight
        val scale = if (MediaLibrary.isFit(context)) min(scaleX, scaleY) else max(scaleX, scaleY)

        val matrix = Matrix().apply {
            setScale(
                videoWidth * scale / viewWidth,
                videoHeight * scale / viewHeight,
                viewWidth / 2f,
                viewHeight / 2f
            )
        }
        texture.setTransform(matrix)
    }

    private fun stopVideo() {
        player?.let {
            runCatching { if (it.isPlaying) it.stop() }
            runCatching { it.release() }
        }
        player = null
        pendingVideo = null
    }

    private fun scaleType(): ImageView.ScaleType =
        if (MediaLibrary.isFit(context)) ImageView.ScaleType.FIT_CENTER
        else ImageView.ScaleType.CENTER_CROP

    private companion object {
        const val TAG = "MediaPresenter"
        const val MATCH_PARENT = FrameLayout.LayoutParams.MATCH_PARENT
    }
}
