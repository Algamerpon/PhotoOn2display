package com.photo.on2display.ui

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.photo.on2display.DualScreenStatus
import com.photo.on2display.MediaItem
import com.photo.on2display.MediaLibrary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

private val AppColors = darkColorScheme(
    primary = Color(0xFFB9C7FF),
    onPrimary = Color(0xFF0B1533),
    primaryContainer = Color(0xFF26325C),
    onPrimaryContainer = Color(0xFFDCE4FF),
    background = Color(0xFF0B0B0F),
    onBackground = Color(0xFFF2F2F7),
    surface = Color(0xFF15151C),
    onSurface = Color(0xFFF2F2F7),
    surfaceVariant = Color(0xFF1D1D26),
    onSurfaceVariant = Color(0xFFB4B4C2),
    outline = Color(0xFF3A3A48),
    outlineVariant = Color(0xFF2A2A36)
)

@Composable
fun PhotoApp(
    inPip: Boolean,
    mediaCount: Int,
    mediaVersion: Int,
    fitMode: Boolean,
    intervalSeconds: Int,
    dualScreenStatus: DualScreenStatus,
    keepOnCover: Boolean,
    soundEnabled: Boolean,
    onPickMedia: () -> Unit,
    onClearMedia: () -> Unit,
    onFitChange: (Boolean) -> Unit,
    onIntervalChange: (Int) -> Unit,
    onToggleDualScreen: () -> Unit,
    onKeepOnCoverChange: (Boolean) -> Unit,
    onSoundChange: (Boolean) -> Unit
) {
    if (inPip) {
        MaterialTheme(colorScheme = AppColors) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Фото на заднем экране",
                    fontSize = 11.sp,
                    color = Color(0xFFB4B4C2)
                )
            }
        }
        return
    }

    MaterialTheme(colorScheme = AppColors) {
        Surface(color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .systemBarsPadding()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 16.dp)
            ) {
                Text(
                    text = "Фото на второй экран",
                    fontSize = 28.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Плейлист фото и видео для внешнего экрана раскрытого " +
                        "телефона или для показа поверх других приложений.",
                    fontSize = 14.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Spacer(Modifier.height(20.dp))

                Preview(
                    mediaVersion = mediaVersion,
                    mediaCount = mediaCount,
                    intervalSeconds = intervalSeconds,
                    fitMode = fitMode
                )

                Spacer(Modifier.height(16.dp))

                Button(
                    onClick = onPickMedia,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp)
                ) {
                    Text("Добавить фото или видео", fontWeight = FontWeight.Medium)
                }

                Spacer(Modifier.height(10.dp))

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    FitButton(
                        text = "Заполнить экран",
                        selected = !fitMode,
                        onClick = { onFitChange(false) },
                        modifier = Modifier.weight(1f)
                    )
                    FitButton(
                        text = "Вписать целиком",
                        selected = fitMode,
                        onClick = { onFitChange(true) },
                        modifier = Modifier.weight(1f)
                    )
                }

                if (mediaCount > 0) {
                    Spacer(Modifier.height(10.dp))
                    OutlinedButton(
                        onClick = onClearMedia,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Text(
                            "Очистить плейлист",
                            fontSize = 13.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                if (mediaCount > 1) {
                    Spacer(Modifier.height(22.dp))
                    SectionCard {
                        Text(
                            text = "Смена каждые $intervalSeconds сек",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = "Фото листаются по таймеру, видео проигрывается до конца.",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Slider(
                            value = intervalSeconds.toFloat(),
                            onValueChange = { onIntervalChange(it.roundToInt()) },
                            valueRange = MediaLibrary.MIN_INTERVAL.toFloat()..
                                MediaLibrary.MAX_INTERVAL.toFloat()
                        )
                    }
                }

                Spacer(Modifier.height(14.dp))

                SoundSection(soundEnabled = soundEnabled, onSoundChange = onSoundChange)

                Spacer(Modifier.height(14.dp))

                DualScreenSection(
                    status = dualScreenStatus,
                    hasMedia = mediaCount > 0,
                    keepOnCover = keepOnCover,
                    onToggle = onToggleDualScreen,
                    onKeepOnCoverChange = onKeepOnCoverChange
                )

                Spacer(Modifier.height(18.dp))

                Text(
                    text = "Показ на задней панели включается и выключается переключателем выше.",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(24.dp))
            }
        }
    }
}

@Composable
private fun Preview(
    mediaVersion: Int,
    mediaCount: Int,
    intervalSeconds: Int,
    fitMode: Boolean
) {
    val context = LocalContext.current
    val items = remember(mediaVersion) { MediaLibrary.items(context) }
    var index by remember(mediaVersion) { mutableIntStateOf(0) }

    LaunchedEffect(mediaVersion, intervalSeconds, items.size) {
        if (items.size <= 1) return@LaunchedEffect
        while (true) {
            delay(intervalSeconds * 1000L)
            index = (index + 1) % items.size
        }
    }

    val current: MediaItem? = if (items.isEmpty()) null else items[index % items.size]
    val bitmap by produceState<Bitmap?>(initialValue = null, current) {
        value = withContext(Dispatchers.IO) {
            current?.let { MediaLibrary.loadBitmap(context, it, 1200) }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(3f / 4f)
            .clip(RoundedCornerShape(28.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant),
        contentAlignment = Alignment.Center
    ) {
        val preview = bitmap
        if (preview != null) {
            Image(
                bitmap = preview.asImageBitmap(),
                contentDescription = "Текущий файл плейлиста",
                modifier = Modifier.fillMaxSize(),
                contentScale = if (fitMode) ContentScale.Fit else ContentScale.Crop
            )
        } else {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Box(
                    modifier = Modifier
                        .size(54.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surface),
                    contentAlignment = Alignment.Center
                ) {
                    Text("+", fontSize = 26.sp, color = MaterialTheme.colorScheme.primary)
                }
                Spacer(Modifier.height(12.dp))
                Text(
                    text = "Плейлист пуст",
                    fontSize = 14.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        if (current?.isVideo == true) {
            Badge(
                text = "видео",
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(12.dp)
            )
        }
        if (mediaCount > 1) {
            Badge(
                text = "${index + 1} / $mediaCount",
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(12.dp)
            )
        }
    }
}

@Composable
private fun Badge(text: String, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(Color(0x99000000))
            .padding(horizontal = 10.dp, vertical = 5.dp)
    ) {
        Text(text = text, fontSize = 11.sp, color = Color.White)
    }
}

@Composable
private fun FitButton(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (selected) {
        Button(onClick = onClick, modifier = modifier, shape = RoundedCornerShape(16.dp)) {
            Text(text, fontSize = 13.sp)
        }
    } else {
        OutlinedButton(onClick = onClick, modifier = modifier, shape = RoundedCornerShape(16.dp)) {
            Text(text, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun DualScreenSection(
    status: DualScreenStatus,
    hasMedia: Boolean,
    keepOnCover: Boolean,
    onToggle: () -> Unit,
    onKeepOnCoverChange: (Boolean) -> Unit
) {
    val (title, description) = when (status) {
        DualScreenStatus.ACTIVE -> "Включено" to
            "Плейлист на задней панели. Там же управление: тап — следующий файл, двойной тап — пауза и продолжение."

        DualScreenStatus.AVAILABLE -> "Доступно" to
            "Телефон умеет показывать контент на задней панели. Система попросит подтверждение."

        DualScreenStatus.UNAVAILABLE -> "Сейчас недоступно" to
            "Задняя панель выключена или занята. Раскройте телефон и попробуйте снова."

        DualScreenStatus.UNSUPPORTED -> "Не поддерживается" to
            "Эта прошивка не умеет выводить контент на заднюю панель. Используйте показ поверх других приложений."

        DualScreenStatus.UNKNOWN -> "Проверяем…" to
            "Определяем, поддерживает ли телефон dual screen mode."
    }

    SectionCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    text = "Dual screen mode",
                    fontSize = 17.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = title,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    color = if (status == DualScreenStatus.ACTIVE) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    }
                )
            }
            Switch(
                checked = status == DualScreenStatus.ACTIVE,
                onCheckedChange = { onToggle() },
                enabled = hasMedia &&
                    (status == DualScreenStatus.AVAILABLE || status == DualScreenStatus.ACTIVE)
            )
        }
        Spacer(Modifier.height(10.dp))
        Text(
            text = description,
            fontSize = 13.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(Modifier.height(14.dp))

        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    text = "Оба экрана одновременно",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(Modifier.height(3.dp))
                Text(
                    text = "При выходе приложение свернётся в окошко, чтобы задняя панель не гасла.",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(Modifier.width(12.dp))
            Switch(
                checked = keepOnCover,
                onCheckedChange = onKeepOnCoverChange
            )
        }
    }
}

@Composable
private fun SoundSection(soundEnabled: Boolean, onSoundChange: (Boolean) -> Unit) {
    SectionCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    text = "Звук видео",
                    fontSize = 17.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = if (soundEnabled) "Видео играет со звуком" else "Видео играет без звука",
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Switch(checked = soundEnabled, onCheckedChange = onSoundChange)
        }
    }
}

@Composable
private fun SectionCard(content: @Composable () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(MaterialTheme.colorScheme.surface)
            .padding(18.dp)
    ) {
        content()
    }
}
