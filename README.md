# Фото на второй экран

Приложение для складных телефонов: показывает плейлист фото и видео на внешней (задней) панели, пока на внутреннем экране можно пользоваться телефоном.

## Возможности

- **Плейлист фото и видео** — мультивыбор из галереи, файлы хранятся внутри приложения.
- **Смена по таймеру** — от 2 до 60 секунд; видео проигрывается до конца, со звуком.
- **Dual screen mode** — содержимое выводится на внешнюю панель раскрытого телефона (Android 14+, проверено на Galaxy Z Fold7).
- **Оба экрана одновременно** — при выходе из приложения показ сворачивается в маленькое окно (PiP), поэтому внешняя панель не гаснет, а внутренний экран свободен.
- **Масштаб** — «заполнить экран» или «вписать целиком», без искажения пропорций фото и видео.

## Требования

- Android 12 (API 31) и выше.
- Для показа на второй панели устройство должно поддерживать dual screen mode: Pixel Fold на Android 14+, Galaxy Z Fold7 и другие совместимые модели. На остальных устройствах приложение работает как плеер плейлиста.

## Установка

Готовый APK — в разделе [Releases](../../releases).

```
adb install -r photo-on-2display.apk
```

## Сборка

Нужны JDK 17 и Android SDK (platform 37, build-tools 36).

1. Скопируйте `local.properties.example` в `local.properties` и укажите путь к SDK:

   ```
   sdk.dir=C:\\Users\\you\\AppData\\Local\\Android\\Sdk
   ```

2. Соберите:

   ```
   ./gradlew assembleDebug
   ```

APK появится в `app/build/outputs/apk/debug/`.

Release-сборка подписывается ключом из `keystore.properties` (в репозиторий не входит):

```
./gradlew assembleRelease
```

## Структура

```
app/src/main/java/com/photo/on2display/
├── MainActivity.kt          — экран приложения, выбор файлов, PiP
├── DualScreenController.kt  — dual screen mode (Jetpack WindowManager)
├── MediaPresenter.kt        — показ плейлиста на второй панели
├── MediaLibrary.kt          — хранение файлов и настройки
└── ui/PhotoApp.kt           — интерфейс на Jetpack Compose
```

## Сообщество

Discord: https://discord.gg/GN8enyEG2D
