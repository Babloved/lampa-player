# Xiaomi TV S Mini LED 2025 (MiTV-MOEU1): перемотка ломает A/V-пайплайн

Диагностика: 27.11.2026, 21:19–23:40 (Asia/Vladivostok). Доступ по ADB (uid shell, root нет).
Прошивка: UKN1.240806.017.V816.0.25.12.1.UOEMBTV (сборка 01.12.2025), Android 14, MT5896 «merak», 2.4 ГБ RAM.
Плеер: JustPlayer (com.brouken.player) 0.217.
Контент: HTTP 192.168.1.101:8090, H.264 1920×802 (HDR), звук Dolby Digital Plus (E-AC3, `has-atmos=1`).

## Итог одной строкой

**Каждая перемотка заставляет вендорный HAL полностью разобрать и заново собрать
аудио- и видео-пайплайн (DSP-декодер + выход на динамики + аппаратные часы A/V-синка TPC).
После серии перемоток пайплайн остаётся в сломанном состоянии:**

* **вариант A** — звук пропадает, часы воспроизведения встают, картинка выдаёт ~1 кадр в 2 с
  (лечится только перезагрузкой ТВ);
* **вариант B** — картинка проседает до ~10 кадров/с, звук при этом идёт нормально
  (лечится перезапуском видео, т.е. новой сессией плеера).

Пользовательские подтверждения: триггер — перемотка таймлайна; смена звукового режима
«Xiaomi» → «Dolby Atmos» почти убрала вариант A; перебор всех настроек картинки на вариант B
не влияет; перезапуск видео восстанавливает плавность.

## Доказательства

### 1. Перемотка = полный пересоздающий тирдаун DSP-пайплайна

На каждый seek (проверено вручную через `input keyevent`):

```
23:35:00.556  audio_hw_primary: out_pause: stream=0xe3505ce0, handle=261
23:35:00.641  audio_hw_primary: out_flush: stream=0xe3505ce0, handle=261
23:35:00.642  <APAF> offload_pipe_stop: pipeline: Decoder_261
23:35:00.643  <APAF> offload_pipe_stop: pipeline: SrcDecoder_261
23:35:00.643  <APAF> offload_pipe_stop: pipeline: SESpeakerOutput
23:35:00.644  <APAF> offload_pipe_stop: pipeline: SpeakerOutput
```

Дальше всё создаётся заново с новым handle: за вечер сменялись **53 → 77 → 253 → 261**.
Параллельно пересоздаются аппаратные «супервизоры» часов:

```
SharememClock: [SharememClock] ownerN:[UNINIT] Create as supervisor Ok supervisor:[Supervisor:TPC]
SharememClock: [getTime] ownerN:[videoSync_shm_clk_0] clock is not initial
SharememClock: [setUpdateClockCB] TpcAudio_shm_clk_N ... clkStatus != CLOCK_RUNNING clkStatus=0
```

### 2. Вариант A: аудиотракт залипает навсегда (только ребут)

```
Output thread AudioOut_55 (OFFLOAD):  Blocked in write: yes
  Last write occurred (msecs): 4 834 499        <-- 80 минут без записи
  5 Tracks of which 5 are active                <-- треки от уже убитого процесса (Client pid 6325)
E audio_hw_primary: utils_out_write_data: timeout, check!!     x 16 882  (каждые ~10 мс)
W audio_hw_primary: utils_TpcSetDelayTime: cannot get out->lock with timeout (100) ms
```

Аппаратный DSP при этом «не потребляет» звук, а APAF-синхронизатор сравнивает звук с
замороженным STC:

```
_MI_LAPAF_FILTER_SYNC_Update_CurrentPTS: STC=(318700 us)  cPTS=(47093666 us)  TD=(-46743966 us)
```

ExoPlayer использует аудиодорожку как мастер-часы → позиция встаёт
(`state=PLAYING, position=260518` минутами), видео выдаёт кадр раз в пару секунд.
Выключение экрана не помогает, только полная перезагрузка.

### 3. Вариант B: ТВ сам режет кадры (лечится перезапуском видео)

Замеры в сломанном состоянии — PQ-движок телевизора выбрасывает 2/3 кадров:

```
PqLink frameRateControl: PqId[0] Drop input index 6 with frm_idx 5121 by factor (1/3)
PqLink frameRateControl: PqId[0] Drop input index 9 with frm_idx 5122 by factor (2/3)
PqLink frameRateControl: PqId[0] Drop input index 5 with frm_idx 5124 by factor (1/3)
...
```

* вход в PQ: **~24–27 кадров/с**, дропов **~14–16 в секунду** → на экран выходит **~10 кадров/с**;
* плеер при этом кадры не теряет: в его метриках `frames-dropped=0`, `framerate-actual≈30`;
* после перезапуска видео (новая сессия, 23:34) — **0 сообщений о дропе**, картинка плавная;
* перебор всех настроек изображения и «плавности» на дропы не влияет (проверено пользователем).

### 4. Звуковой режим «Dolby Atmos» заметно улучшает ситуацию

При режиме «Xiaomi» в тракт вмешивается собственная обработка Xiaomi (DAP,
`dap_mode` в дампе HAL), и аудио-пайплайн умирает; при «Dolby Atmos» DSP стабильно
декодирует (`ADEC1 play=1`, `cPTS` растёт в реальном времени), звук не пропадает.

## Что делать

1. **Держать звуковой режим ТВ «Dolby Atmos»** (не «Xiaomi») — это убирает самый тяжёлый
   сценарий (полная потеря звука и стоп картинки).
2. **Не перематывать во время Dolby-воспроизведения**, если это возможно; либо после
   серии перемоток перезапускать видео.
3. **Если картинка просела (вариант B)** — выйти из видео и открыть файл заново
   (перезагрузка ТВ не нужна).
4. **Если пропал звук и картинка замерла (вариант A)** — только перезагрузка ТВ.
5. **Снизить вероятность срыва в аудиотракт**: убрать Dolby passthrough из уравнения —
   смотреть Dolby-контент в плеере, который декодирует звук сам (VLC), либо выбрать в файле
   дорожку AAC/стерео. Тогда DSP-декодер Dolby и TPC-часы не участвуют.
6. **Сообщить в поддержку Xiaomi** (дефект прошивки, не плеера). Приложить: модель,
   версию прошивки, шаги (перемотка при воспроизведении E-AC3), ключевые строки лога:
   `utils_out_write_data: timeout`, `offload_pipe_stop ... Decoder_*`,
   `clock is not initial`, `clkStatus != CLOCK_RUNNING`,
   `frameRateControl ... Drop input index ... by factor`.

## Побочно

* `ru.ivi.client` в одной из сессий держал поток `prefetcher Thread` на 96–97 % CPU 15+ минут;
  zram была заполнена под ноль (600/614 МБ), MemFree ~40 МБ. К зависанию не относится,
  но отзывчивость ТВ ухудшает — приложение стоит отключить.
* Видео-слой JustPlayer в дампе SurfaceFlinger композитится через **DEVICE (GPU)**, а не
  через аппаратный DRM-плоскость — при 4K это дополнительная нагрузка на композитор.

## Обходной путь: собран форк JustPlayer с принудительным PCM

Собран из исходников [moneytoo/Player](https://github.com/moneytoo/Player) (Just Player 0.221),
отдельным приложением `com.brouken.player.pcm`, чтобы не трогать штатный плеер.

Изменения в коде:

1. `PlayerActivity` — в `DefaultRenderersFactory.buildAudioSink()` возвращается обёртка
   `ForwardingAudioSink`, которая сообщает `supportsFormat(...) = false` для сжатых
   Dolby/DTS-форматов (`audio/eac3`, `audio/ac3`, `audio/eac3-joc`, `audio/vnd.dts*`,
   `audio/true-hd`). ExoPlayer после этого обязан декодировать их сам и отдавать в TV **PCM**,
   и больше никогда не открывает сжатый «offload»-AudioTrack.
2. `Prefs` — приоритет декодеров `EXTENSION_RENDERER_MODE_PREFER`, чтобы Dolby декодировал
   FFmpeg-рендерер (платформенный `c2.mtk.ac3.decoder` на этой прошивке не тянет 6 каналов:
   `Format exceeds selected codec's capabilities`).
3. `applicationId` → `com.brouken.player.pcm`, версия `0.221-pcm`.

Важное открытие по пути: в media3 1.12 `DefaultAudioSink.Builder.setAudioCapabilities()`
**игнорируется**, если передан `Context` (`context != null ? null : audioCapabilities`),
поэтому «просто запретить passthrough» через capabilities не получается — сработал именно
запрет на уровне `supportsFormat`.

Результат на живом ТВ (тот же файл, тот же сервер):

| Метрика | Штатный плеер (Dolby offload) | Форк (PCM) |
|---|---|---|
| Аудиотрек в AudioFlinger | `AUDIO_FORMAT_E_AC3`, OFFLOAD | `AUDIO_FORMAT_PCM_16_BIT`, 6ch, DIRECT |
| Dolby DSP-пайплайны (`DecoderFormat=Ac3`) | создаются на каждый seek | **0** |
| `utils_out_write_data: timeout` | до 16 882 | **0** |
| Дропы кадров `Drop input index` | ~15/с (сломанное состояние) | **0** после 24 перемоток |
| Состояние после 24 перемоток | залипание / ~10 к/с | PLAYING, аудио пишется, видео на `c2.mtk.avc.decoder` |

Сборка APK:
```
sdkmanager "platforms;android-37.2" "build-tools;37.0.0"
JAVA_HOME=<jdk17> ./gradlew assembleLatestUniversalDebug
adb install -r app/build/outputs/apk/latestUniversal/debug/Just.Player.v0.221-pcm-latest-universal-debug.apk
```
Готовый файл: `JustPlayer-PCM-0.221.apk`.

## Что ещё добавлено в форк (интеграция с Lampa + UI)

**Интеграция.** Lampa (`top.rootu.lampa` 1.13.7) запускает плеер так:

```
action=android.intent.action.VIEW  type=video/*  pkg=com.brouken.player.pcm
data=http://192.168.1.101:8090/stream/....mkv?link=...&index=2&play
extra title = "Полупетля"
extra position = 2241000            (мс — продолжение просмотра)
extra precise_position = 2241
extra headers = [User-Agent, "Mozilla/5.0 (Linux; Android 14; MiTV-MOEU1 ... lampa_client)"]
extra android.intent.extra.TITLE = "Полупетля"
```

Штатный JustPlayer из этого понимал `position` и `title`, а `headers` игнорировал.
В форке добавлена поддержка `headers` (пары ключ/значение применяются к
`DefaultHttpDataSource`), поэтому сервер Lampa видит ожидаемый User-Agent.

**UI.**
* иконка папки/файла убрана из панели;
* добавлена кнопка «Аудиодорожки» (иконка ноты) и горизонтальный список дорожек,
  который появляется над таймлайном по нажатию и скрывается вместе с контроллером;
  выбранная дорожка подсвечивается, выбор ставится через `TrackSelectionOverride`.

**Звук.** Проверено экспериментально: возврат к Dolby-passthrough **воспроизвёл отказ A** —
после нескольких сессий с перемотками в audio HAL снова два OFFLOAD-потока в
`Blocked in write: yes` и 10 339 `utils_out_write_data: timeout`, после чего **не начинается
никакое воспроизведение** (ExoPlayer: `Unexpected runtime error`, `state=ERROR`), пока ТВ не
перезагрузят. Поэтому в форке возвращён принудительный **PCM** (FFmpeg-декодирование Dolby),
и после перезагрузки ТВ воспроизведение снова работает (трек `AUDIO_FORMAT_PCM_16_BIT`, 6 каналов).


## UI и Just+ Playlist API (серии из Lampa)

Пакет переименован в **`com.lampaua.player`** — Lampa включает режим «Just+ Player»
(вложенный плейлист) только для пакетов `com.justplus.player`, `com.lampaua.player`,
`com.syntex.player` (см. `JustPlusPlayer.kt` в репозитории LAMPA).

Низ экрана (внутри контроллера, который штатно автоскрывается):

1. строка времени слева (`exo_position / exo_duration`);
2. таймлайн (`exo_progress`);
3. ряд переключения серий `episode_row` (только в режиме плейлиста);
4. список аудиодорожек `audio_tracks_row` — **скрыт**, появляется по нажатию «вниз»
   с пульта при видимом контроллере, «вверх» — закрыть.

Приложение называется **«Lampa Player»**. Важно: Lampa включает playlist-режим только
если **выбранный в её настройках плеер** имеет пакет, совпадающий с
`com.justplus.player` / `com.lampaua.player` / `com.syntex.player`
(`MainActivity.kt`: `if (JustPlusPlayer.matches(playerPackage.lowercase()))`).
Поэтому в настройках Lampa нужно выбрать именно «Lampa Player».


Реализовано из Playlist API (`docs/PLAYLIST_API.md`):

* чтение `playlist` (`items[]`, `start_index`, `title`, `headers`, `result_callback`),
  старт с нужной серии и её позиции;
* переключение серий кнопками (сохраняет позицию текущей, открывает выбранную);
* отчёт при выходе: `uri`, `index`, `position_sec`, `duration_sec`, `positions_sec[]`,
  `end_by` — через `setResult` и через `result_callback`, если Lampa его передала.

Пока не реализовано: автопереход на следующую серию по концу файла, периодические
отчёты `report_interval_sec`, `voices`/`qualities`/`subtitles` из плейлиста,
`history` в отчёте.

### Автопоиск серий, когда Lampa присылает один item

Lampa нередко передаёт один элемент плейлиста на весь сезон. Тогда плеер сам
перечисляет файлы на стриминговом сервере:

* URL вида `http://host:port/stream/<name>?link=<hash>&index=<N>&play`;
* HEAD-запрос `…/stream?link=<hash>&index=<i>&play` отвечает `200` и заголовком
  `ETag`, в котором лежит hex-кодированное имя файла
  (`…/Severance.S01E03….mkv`) — из него берётся `SxxEyy`;
* индексы 1..N перебираются до трёх подряд «пустых»; для этого торрента найдено 9 серий.

Серии показываются строкой «‹ S01E03 ›» под таймлайном; навигация с пульта:
«вниз» — фокус на стрелки серий, ещё «вниз» — открыть список аудиодорожек,
«вверх» — закрыть. Переключение серии пересоздаёт медиаэлемент с новым `index`.




## Остаточная проблема: PQ «frameRateControl» (уже без участия звука)

Форк убрал отказ A (мёртвый звук + стоп картинки), но после **сильной перемотки назад**
воспроизводится отказ B — и теперь он чистый, без Dolby:

```
E/PqLink: frameRateControl : PqId[0] Drop input index 7 with frm_idx 3380 by factor (1/3)
E/PqLink: frameRateControl : PqId[0] Drop input index 3 with frm_idx 3381 by factor (2/3)
```

При этом в том же состоянии:

* аудиотрек — `AUDIO_FORMAT_PCM_16_BIT`, активен, звук идёт;
* `DecoderFormat=Ac3` — 0, `utils_out_write_data: timeout` — 0;
* пауза/возобновление **не помогают** — PQ-состояние «залипает»;
* помогает только перезапуск видео (пересоздание видео-пайплайна), перезагрузка не нужна.

Это **тот же дефект, что описан для телевизоров на MediaTek Pentonic**:
[moonlight-android#1406](https://github.com/moonlight-stream/moonlight-android/issues/1406) —
`PqLink frameRateControl: out_frame_rate 60000, in_frame_rate 120000 => 1/2`, затем
`Drop input index ... by factor (1/2)`. То есть PQ сравнивает «входную» частоту кадров
с 60 Гц панели и при `in > out` начинает выбрасывать кадры в этой пропорции
(у нас факторы `1/3` и `2/3` — то есть PQ считает входную частоту примерно втрое выше
частоты панели, что физически неверно для 24p-контента).

Панель на этом ТВ имеет единственный режим `3840x2160@60`, переключения частоты нет,
так что вся конверсия 24p→60 ложится на PQ-движок, и его оценка входной частоты кадров
после перемотки сбивается и остаётся сбитой.

Что можно сделать:

1. **Простое**: после сильной перемотки назад перезапускать видео (выход + запуск) —
   это пересоздаёт видео-пайплайн/PQ и возвращает плавность.
2. **В плеере (сделано)**: отключены вызовы `Surface.setFrameRate()` в media3. Обнаружено,
   что каждая перемотка меняет `frameRateOverride` дисплея (60 Гц ↔ пусто), из-за чего
   hwcomposer/PQ каждый раз перестраивается — и в какой-то момент его оценка входной
   частоты кадров «залипает». В форке стратегия смены частоты кадров поверхности
   принудительно выставлена в `VIDEO_CHANGE_FRAME_RATE_STRATEGY_OFF`
   (через рефлексию на `MediaCodecVideoRenderer.changeFrameRateStrategy`).

   Проверка после этого: 5 раундов по (12 перемоток назад + 6 вперёд) —
   **0 сообщений `Drop input index`**, картинка плавная, звук PCM идёт
   (до патча в этом же сценарии было 452–3196 дропов).

   **Однако баг всё равно воспроизвёлся** в другом сценарии: перемотка **в самый конец**
   файла, затем в середину. В логе в этот момент: `state=BUFFERING`, позиция прыгает
   120482 → 180003 → 240003 → 2040352 (конец ≈34 мин), и через ~0.4 с после этого
   начинаются `Drop input index` (693 сообщения/мин, ~11.5 дропов/с).
   Звук при этом остаётся исправным: PCM-трек активен, `DecoderFormat=Ac3` — 0,
   `utils_out_write_data: timeout` — 0.

   То есть триггер — не любая перемотка, а переход в **небуферизованную область
   вплоть до конца файла** (и последующий возврат). Похоже, после `BUFFERING`
   видео-рендерер выдаёт пачку кадров «догоняющего» воспроизведения, PQ-движок
   меряет по ним завышенную входную частоту и уходит в режим дропа, из которого
   сам не выходит.

   Дальнейшие варианты (не реализованы):
   * даунмикс в стерео (низкая задержка звука, меньше «догоняющих» пачек кадров);
   * автоматическое пересоздание видео-поверхности при больших перемотках
     (автоматизация ручного «перезапустить видео», цена — короткий флик).

   **Реализовано (вариант 2): авто-пересоздание видео-поверхности.**
   В `PlayerListener.onPositionDiscontinuity` при `DISCONTINUITY_REASON_SEEK`
   и |Δ позиции| > 30 c планируется пересоздание видео-поверхности:
   текущий `SurfaceView` (или `TextureView`) удаляется из `PlayerView`,
   создаётся новый, и в колбэке `surfaceCreated` он подключается к плееру
   (`player.setVideoSurface(...)`). Задержка 300 мс после seek, повторы склеиваются.
   Это пересоздаёт видео-слой в дисплейном пайплайне — тот же эффект, что ручной
   перезапуск видео, но без переоткрытия потока. В логе: `JustPCM: video surface
   re-created after large seek`. Цена — короткий флик в момент прыжка.


3. **В поддержку Xiaomi**: приложить этот отчёт; ключевые строки —
   `PqLink frameRateControl ... Drop input index ... by factor (1/3)/(2/3)` и тот факт,
   что панель работает в 60 Гц, а PQ неверно оценивает входную частоту кадров после seek.


