package com.photo.on2display

import android.app.PictureInPictureParams
import android.content.res.Configuration
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.util.Log
import android.util.Rational
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import com.photo.on2display.ui.PhotoApp

class MainActivity : ComponentActivity() {

    private val mediaVersion = mutableIntStateOf(0)
    private val mediaCount = mutableStateOf(0)
    private val fitMode = mutableStateOf(false)
    private val intervalSeconds = mutableIntStateOf(MediaLibrary.DEFAULT_INTERVAL)
    private val keepOnCover = mutableStateOf(true)
    private val soundEnabled = mutableStateOf(true)
    private val inPip = mutableStateOf(false)

    private lateinit var dualScreen: DualScreenController

    private val pickMedia = registerForActivityResult(
        ActivityResultContracts.PickMultipleVisualMedia()
    ) { uris: List<Uri> ->
        if (uris.isEmpty()) return@registerForActivityResult
        Thread {
            val added = MediaLibrary.import(this, uris)
            runOnUiThread {
                if (added > 0) {
                    mediaVersion.intValue++
                    mediaCount.value = MediaLibrary.items(this).size
                    refreshShows()
                }
            }
        }.start()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        fitMode.value = MediaLibrary.isFit(this)
        intervalSeconds.intValue = MediaLibrary.intervalSeconds(this)
        keepOnCover.value = MediaLibrary.keepOnCover(this)
        soundEnabled.value = MediaLibrary.soundEnabled(this)
        mediaCount.value = MediaLibrary.items(this).size

        dualScreen = DualScreenController(this).also { it.observe() }

        setContent {
            val dualStatus by dualScreen.status.collectAsState()
            LaunchedEffect(dualStatus, keepOnCover.value, mediaCount.value) {
                updatePipAutoEnter(
                    dualStatus == DualScreenStatus.ACTIVE && keepOnCover.value && mediaCount.value > 0
                )
            }

            PhotoApp(
                inPip = inPip.value,
                mediaCount = mediaCount.value,
                mediaVersion = mediaVersion.intValue,
                fitMode = fitMode.value,
                intervalSeconds = intervalSeconds.intValue,
                dualScreenStatus = dualStatus,
                keepOnCover = keepOnCover.value,
                soundEnabled = soundEnabled.value,
                onPickMedia = {
                    pickMedia.launch(
                        PickVisualMediaRequest(
                            ActivityResultContracts.PickVisualMedia.ImageAndVideo
                        )
                    )
                },
                onClearMedia = {
                    MediaLibrary.clear(this)
                    mediaVersion.intValue++
                    mediaCount.value = 0
                    refreshShows()
                },
                onFitChange = { fit ->
                    fitMode.value = fit
                    MediaLibrary.setFit(this, fit)
                    refreshShows()
                },
                onIntervalChange = { seconds ->
                    intervalSeconds.intValue = seconds
                    MediaLibrary.setIntervalSeconds(this, seconds)
                },
                onToggleDualScreen = { dualScreen.toggle() },
                onKeepOnCoverChange = { keep ->
                    keepOnCover.value = keep
                    MediaLibrary.setKeepOnCover(this, keep)
                },
                onSoundChange = { enabled ->
                    soundEnabled.value = enabled
                    MediaLibrary.setSoundEnabled(this, enabled)
                    refreshShows()
                }
            )
        }
    }

    /** Пересобирает показ на второй панели после изменений. */
    private fun refreshShows() {
        dualScreen.refreshContent()
    }

    /**
     * Уход из приложения закрывает сессию dual screen mode и внешняя панель гаснет.
     * Маленькое окно (PiP) остаётся видимым, поэтому сессия продолжает жить.
     */
    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        if (!keepOnCover.value) return
        if (mediaCount.value == 0) return
        if (dualScreen.status.value != DualScreenStatus.ACTIVE) return
        if (isInPictureInPictureMode) return
        try {
            enterPictureInPictureMode(
                PictureInPictureParams.Builder()
                    .setAspectRatio(Rational(1, 1))
                    .build()
            )
        } catch (t: Throwable) {
            Log.w("MainActivity", "Не удалось перейти в маленькое окно", t)
        }
    }

    override fun onPictureInPictureModeChanged(
        isInPictureInPictureMode: Boolean,
        newConfig: Configuration
    ) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        inPip.value = isInPictureInPictureMode
    }

    /** Пока сессия dual screen активна, система сама свернёт приложение в окошко. */
    private fun updatePipAutoEnter(enabled: Boolean) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return
        try {
            setPictureInPictureParams(
                PictureInPictureParams.Builder()
                    .setAspectRatio(Rational(1, 1))
                    .setAutoEnterEnabled(enabled)
                    .build()
            )
        } catch (t: Throwable) {
            Log.w("MainActivity", "Не удалось настроить авто-переход в окошко", t)
        }
    }

    override fun onResume() {
        super.onResume()
        fitMode.value = MediaLibrary.isFit(this)
        intervalSeconds.intValue = MediaLibrary.intervalSeconds(this)
        keepOnCover.value = MediaLibrary.keepOnCover(this)
        soundEnabled.value = MediaLibrary.soundEnabled(this)
        mediaCount.value = MediaLibrary.items(this).size
    }

    override fun onDestroy() {
        dualScreen.dispose()
        super.onDestroy()
    }
}
