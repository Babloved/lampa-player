# Lampa Player

Форк [JustPlayer](https://github.com/moneytoo/Player) (GPL-3.0), подготовленный для работы на
Xiaomi Mini LED TV 2025 (MTK MT5896) в связке с [Lampa](https://github.com/lampa-app/LAMPA).

Пакет: `com.lampaua.player` · Название: **Lampa Player**

## Что изменено относительно апстрима

### Звук: принудительный PCM
На этом ТВ вендорный аудио-HAL «залипает» на сжатом passthrough (E-AC-3/DTS):
потоки подсистемы уходят в `Blocked in write: yes`, в логе десятки тысяч
`utils_out_write_data: timeout`, звук пропадает, а вслед за ним встаёт часы ExoPlayer.
Единственный способ вернуть звук — перезагрузка ТВ.

Поэтому `PlayerActivity.buildAudioSink()` оборачивает аудиосинк и сообщает
сжатые форматы (`audio/eac3`, `audio/ac3`, `audio/eac3-joc`, `audio/vnd.dts*`,
`audio/true-hd`, `audio/dts`) как неподдерживаемые — плеер всегда декодирует в PCM,
звук идёт через обычный `AUDIO_FORMAT_PCM_16_BIT`.

Декодирование Dolby выполняет FFmpeg-рендерер (`decoderPriority = PREFER`), потому что
платформенный `c2.mtk.ac3.decoder` не умеет 6 каналов («Format exceeds selected codec's
capabilities»).

### Видео: обход бага PQ (пропуск кадров)
MTK PQ иногда «залипает» на понижении частоты: `PqLink frameRateControl: Drop input index N
by factor (1/3)` → ~10 fps до перезапуска видео. В форке:
- `Surface.setFrameRate()` отключён (`changeFrameRateStrategy = OFF`);
- при перемотке больше 30 с пересоздаётся видеоповерхность (`recreateVideoSurface()`),
  что сбрасывает состояние PQ.

### Интеграция с Lampa (Just+ Player Playlist API)
Приложение принимает `playlist` Bundle от Lampa:
- разбор `items`, `start_index`, `title`, `headers`, `result_callback`;
- учёт `position_sec` — продолжение с места, где остановились, с автостартом;
- отправка отчёта `end_by=user` (позиция/длительность) на паузе и при выходе;
- автопоиск серий, когда Lampa присылает один элемент: HEAD-запросы к стриминговому серверу,
  имя файла декодируется из `ETag` (`.../Severance.S01E03....mkv`);
- русское название текущей серии берётся из item (`episode_title`) и показывается в шапке.

### Интерфейс
- компактная нижняя панель: кнопка play/pause, таймер слева, тонкий таймлайн;
- маркер позиции на таймлайне: маленький прямоугольник по умолчанию, круг при выборе;
- «зонная» навигация с пульта: пауза → таймлайн → аудиодорожки;
  на таймлайне `←/→` перематывают (в т.ч. удержанием), на дорожках — выбор, «ОК» применяет;
- аудиодорожки — белый текст без фонов, активная с подчёркиванием;
- интерфейс и затенение появляются/исчезают синхронно, автоскрытие через 5 с без действий.

### Сенсорный экран
Плеер рассчитан и на тач-панели/телефоны:
- тап по видео — показать/скрыть интерфейс;
- тап по кнопке play/pause — пауза/воспроизведение;
- **тап по таймлайну** — перемотка в точку касания (раньше требовалось попасть по ползунку);
- перетаскивание по таймлайну — скраббинг, как раньше;
- **тап по таймеру** («05:03 / 57:15») — открыть/закрыть список аудиодорожек,
  тап по дорожке — выбрать её;
- любое касание сбрасывает таймер автоскрытия (5 с без действий — интерфейс уходит).
### Устойчивость стриминга
При сетевой ошибке (`ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT`) плеер не встаёт намертво
с `00:00`, а переподключается с той же позиции (до 5 попыток), показывая «Переподключение…».
HTTP-таймауты уменьшены (connect 4 с), чтобы сбой замечался быстрее.

## Сборка

Нужны JDK 17, Android SDK (platform 37, build-tools 37.0.0).

```powershell
$env:JAVA_HOME = "C:\Program Files\Eclipse Adoptium\jdk-17.0.21.10002-hotspot"
.\gradlew.bat --no-daemon --console=plain assembleLatestUniversalDebug
```

APK: `app/build/outputs/apk/latestUniversal/debug/...apk`

Установка на ТВ по ADB:

```powershell
adb install -r <apk>
```

## Документация

- [docs/diagnosis-freezes.md](docs/diagnosis-freezes.md) — разбор зависаний ТВ (аудио-HAL и PQ)
- [docs/tv-cleanup.md](docs/tv-cleanup.md) — что отключено на телевизоре и как вернуть
- [docs/restore-bloat.ps1](docs/restore-bloat.ps1) — скрипт возврата отключённых пакетов

## Лицензия

GPL-3.0, как и апстрим JustPlayer. См. [LICENSE](LICENSE).
