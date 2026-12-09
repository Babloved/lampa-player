# Чистка Xiaomi TV (MiTV-MOEU1)

Отключено обратимо (pm disable-user --user 0). Данные не удалялись, вернуть можно
командой `adb shell pm enable <пакет>` (полный список — restore-bloat.ps1).

История правок:
- **2026-11-28** — отключено 53 пакета.
- **2026-12-09** — возвращены 3 пакета: `com.google.android.katniss`,
  `com.google.android.tts`, `com.mitv.overseaservice` (см. ниже).
  Актуально — **50 отключён**.

## ⚠️ Возвращено 2026-12-09

### 1. Голосовой ввод: katniss + tts

**Симптомы:** не работал голосовой поиск с пульта (кнопка микрофона), значок
микрофона/индикатор записи оставался висеть.

**Причина:** `com.google.android.katniss` (Google ТВ-поиск / Ассистент) был в
списке «телеметрия/реклама» и отключён. Это не только поиск: именно katniss
предоставляет системе `VoiceInteractionService` и `RecognitionService` для
Android TV. Без него кнопка микрофона на пульте шлёт
`android.speech.action.WEB_SEARCH`, обработчика нет — поиск не открывается:

```
I/ActivityTaskManager: START u0 {act=android.speech.action.WEB_SEARCH} ...
  result code=-91
```

`com.google.android.tts` (Google TTS + `VoiceInputMethodService`, «голосовой
ввод» с экранной клавиатуры) был отключён вместе с ним, хотя прописан в
`enabled_input_methods` — голосовая клавиатура тоже не работала.

**Проверка после включения** — сервисы должны находиться (до фикса списки пустые):

```powershell
adb shell cmd package query-services -a android.service.voice.VoiceInteractionService
#   -> .../KatnissVoiceInteractionService
adb shell cmd package query-services -a android.speech.RecognitionService
#   -> KatnissRecognitionService, GoogleTTSRecognitionService
```

Кнопка микрофона снова открывает голосовой поиск, микрофон захватывается на время
разговора и отпускается после закрытия (`dumpsys appops` — `RECORD_AUDIO: allow;
duration=+9s...`), индикатор записи гаснет.

### 2. Светодиод на корпусе: com.mitv.overseaservice

**Симптом:** светодиод-индикатор на корпусе ТВ горит постоянно, в том числе в
режиме ожидания.

**Причина:** `overseaService` — это и есть сервис, который переключает
светодиод по состоянию питания. При уходе в standby он отправляет
`XiaomiSetLedState color_off` / `flicker_off`, а драйвер (`bspmserver` →
`vendor_bsp_setMonoLed`, узел `/proc/leds/pwm_leds`) гасит LED. Пакет был
отключён при чистке, поэтому LED оставался в последнем состоянии «включён».

После включения пакета и перезагрузки в логе видно штатное выключение:

```
D oseaService: XiaomiSetLedState =8
D oseaService: XiaomiSetLedState:  state:color_off
D MiTvApiSysCfg: RANGO-STR-RESUME-LED-STATE-color_off
D bspmserver: osea-m_action_value=TEST, m_action_path = /proc/leds/pwm_leds
D oseaService: XiaomiSetLedState =4
D oseaService: XiaomiSetLedState:  state:flicker_off
```

Помимо LED, в этом пакете `overseaBluetoothRCService` (Bluetooth-пульт),
`netflixService` и `bootCompletedReceiver` (инициализация при загрузке).

**Итог:** включить обратно и перезагрузить ТВ:

```powershell
adb shell pm enable --user 0 com.google.android.katniss
adb shell pm enable --user 0 com.google.android.tts
adb shell pm enable --user 0 com.mitv.overseaservice
adb reboot
```

или `docs/fix-tv-services.ps1` (включает и проверяет).

**Вывод:** `com.google.android.katniss`, `com.google.android.tts` и
`com.mitv.overseaservice` — системные для этого ТВ, отключать нельзя.

## Отключено: телеметрия / реклама / рекомендации
- com.miui.tv.analytics, com.xiaomi.statistic
- com.google.android.tvrecommendations, com.google.android.feedback
- com.google.android.partnersetup, com.google.android.backdrop
- com.android.adservices.api, com.android.federatedcompute.services,
  com.android.ondevicepersonalization.services
- com.google.android.apps.mediashell (Cast-приёмник)

## Отключено: неиспользуемые приложения Google
- com.google.android.youtube.tv, com.google.android.youtube.tvmusic (SmartTube остался)
- com.google.android.play.games
- com.google.android.marvin.talkback

## Отключено: служебное, не влияющее на нужные приложения
- com.android.printspooler, com.android.providers.calendar, com.android.providers.contacts,
  com.google.android.syncadapters.calendar
- com.android.dreams.basic, com.android.wallpaperbackup
- com.android.healthconnect.controller, com.android.health.connect.backuprestore
- com.android.nearby.halfsheet, com.android.uwb.resources, com.android.virtualmachine.res
- com.android.tv.feedbackconsent, com.android.companiondevicemanager, com.android.managedprovisioning

## Отключено: Mi / MiTV оболочка
- com.mitv.gallery, com.mitv.videoplayer, com.mitv.dream, com.mitv.toolhouse
- com.mitv.livetv, com.mitv.livetv.ci_mediatek (эфирное ТВ не используется)
- com.mediatek.dtv.tvinput.atsctuner, com.mediatek.dtv.tvinput.isdbtuner, com.iwedia.tvinput (тюнеры)
- com.mitv.tvhome.mitvplus, com.mitv.tvhome.michannel, com.mitv.tvhome.atv (рекомендации на главной)
- com.xiaomi.mimusic2, com.xiaomi.mitv.mediaexplorer, com.xiaomi.mitv.smartshare
- com.xiaomi.mi_connect_service, com.xiaomi.wfdsinkhelperservice, com.xiaomi.tvqs.overseas.y24
- com.xiaomi.android.tvsetup.partnercustomizer, com.xiaomo.tv.milegal, com.xm.webcontent
- com.netflix.tokenmanager (Netflix не используется)

## Удалены пользовательские приложения (не используются)
- org.videolan.vlc
- ru.ivi.client (IVI)
- com.internet.tvbrowser (TV Browser)
- com.brouken.player (официальный JustPlayer; Lampa запускает наш com.lampaua.player)

Вернуть — переустановить из Play Store или APK.

## НЕ трогать (нужно для повседневной работы)
- top.rootu.lampa, com.lampaua.player (наш плеер), org.smarttube.stable,
  com.yablio.sendfilestotv
- **com.mitv.overseaservice (светодиод/индикатор, Bluetooth-пульт, загрузка)**
- **com.google.android.katniss (голосовой поиск/Ассистент), com.google.android.tts
  (синтез речи + голосовой ввод клавиатуры)**
- com.android.vending (Play Store), com.google.android.gms, com.google.android.webview
- com.android.tv.settings, com.android.systemui, com.android.bluetooth, com.android.networkstack*
- com.dolby.android.audio.service (звук), com.google.android.inputmethod.latin (клавиатура)
- com.mediatek.* (тюнеры, сеть, апдейтер), com.android.providers.(settings|media|downloads)
- com.spocky.projengmenu (лаунчер), com.cybercat.adbappcontrol.tv (ADB AppControl)

## Проверено после чистки
- Lampa запускается и открывает сериал
- SmartTube запускается (BrowseActivity)
- Send Files to TV запускается
- Аудиотракт: AUDIO_FORMAT_PCM_16_BIT (Dolby-сервис включён)
- Crash-буфер пуст, /data свободно ~22 ГБ
- 2026-12-09: голосовой поиск с пульта работает; светодиод гаснет в режиме
  ожидания (katniss + tts + overseaservice включены)

## Важно
Kinopoisk в списке пакетов не найден — способ просмотра нужно уточнить,
чтобы случайно не задеть.
