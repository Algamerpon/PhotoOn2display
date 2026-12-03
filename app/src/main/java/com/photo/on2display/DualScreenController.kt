package com.photo.on2display

import android.app.Activity
import android.util.Log
import androidx.window.area.WindowAreaCapability
import androidx.window.area.WindowAreaController
import androidx.window.area.WindowAreaInfo
import androidx.window.area.WindowAreaPresentationSessionCallback
import androidx.window.area.WindowAreaSessionPresenter
import androidx.window.core.ExperimentalWindowApi
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch

enum class DualScreenStatus {
    /** Прошивка не умеет показывать контент на второй панели. */
    UNSUPPORTED,

    /** Умеет, но сейчас нельзя (например, вторая панель выключена). */
    UNAVAILABLE,

    AVAILABLE,
    ACTIVE,
    UNKNOWN
}

/**
 * Dual screen mode: приложение остаётся на внутреннем экране, а фото и видео
 * выводятся на внешнюю панель через WindowAreaController.
 */
@OptIn(ExperimentalWindowApi::class)
class DualScreenController(private val activity: Activity) :
    WindowAreaPresentationSessionCallback {

    private val controller = WindowAreaController.getOrCreate()
    private val operation = WindowAreaCapability.Operation.OPERATION_PRESENT_ON_AREA
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val _status = MutableStateFlow(DualScreenStatus.UNKNOWN)
    val status: StateFlow<DualScreenStatus> = _status.asStateFlow()

    private var areaInfo: WindowAreaInfo? = null
    private var session: WindowAreaSessionPresenter? = null
    private var presenter: MediaPresenter? = null

    fun observe() {
        scope.launch {
            controller.windowAreaInfos
                .catch { error ->
                    Log.w(TAG, "Список областей недоступен", error)
                    _status.value = DualScreenStatus.UNSUPPORTED
                }
                .collect { areas -> publish(areas) }
        }
    }

    private fun publish(areas: List<WindowAreaInfo>) {
        val rear = areas.firstOrNull { it.type == WindowAreaInfo.Type.TYPE_REAR_FACING }
        areaInfo = rear
        val capability = rear?.getCapability(operation)
        _status.value = when (capability?.status) {
            WindowAreaCapability.Status.WINDOW_AREA_STATUS_AVAILABLE -> DualScreenStatus.AVAILABLE
            WindowAreaCapability.Status.WINDOW_AREA_STATUS_ACTIVE -> DualScreenStatus.ACTIVE
            WindowAreaCapability.Status.WINDOW_AREA_STATUS_UNAVAILABLE -> DualScreenStatus.UNAVAILABLE
            WindowAreaCapability.Status.WINDOW_AREA_STATUS_UNSUPPORTED -> DualScreenStatus.UNSUPPORTED
            else -> DualScreenStatus.UNKNOWN
        }
        Log.i(
            TAG,
            "Областей: ${areas.size}, тип: ${rear?.type}, статус: ${capability?.status}"
        )
    }

    fun toggle() {
        if (session != null) {
            close()
            return
        }
        val info = areaInfo ?: run {
            Log.w(TAG, "Нет области для показа")
            return
        }
        try {
            controller.presentContentOnWindowArea(
                info.token,
                activity,
                activity.mainExecutor,
                this
            )
        } catch (t: Throwable) {
            Log.e(TAG, "Не удалось запустить dual screen mode", t)
        }
    }

    override fun onSessionStarted(session: WindowAreaSessionPresenter) {
        this.session = session
        val media = MediaPresenter(session.context)
        presenter = media
        session.setContentView(media.createView())
        _status.value = DualScreenStatus.ACTIVE
        Log.i(TAG, "Сессия запущена")
    }

    override fun onSessionEnded(t: Throwable?) {
        session = null
        presenter?.release()
        presenter = null
        if (t != null) Log.e(TAG, "Сессия завершилась с ошибкой", t)
        if (_status.value == DualScreenStatus.ACTIVE) {
            _status.value = DualScreenStatus.AVAILABLE
        }
    }

    override fun onContainerVisibilityChanged(isVisible: Boolean) {
        Log.i(TAG, "Видимость контейнера: $isVisible")
    }

    /** Пересобирает показ: новый список файлов, интервал или масштаб. */
    fun refreshContent() {
        val current = session ?: return
        presenter?.release()
        val media = MediaPresenter(current.context)
        presenter = media
        current.setContentView(media.createView())
    }

    fun close() {
        val current = session ?: return
        session = null
        presenter?.release()
        presenter = null
        runCatching { current.close() }
            .onFailure { Log.e(TAG, "Не удалось закрыть сессию", it) }
    }

    fun dispose() {
        close()
        scope.cancel()
    }

    private companion object {
        const val TAG = "DualScreen"
    }
}
