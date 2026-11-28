# Чистка Xiaomi TV (MiTV-MOEU1) — 2026-11-28

Отключено обратимо (pm disable-user --user 0) — **49 пакетов**. Данные не удалялись,
вернуть можно командой adb shell pm enable <пакет> (полный список — restore-bloat.ps1).

## Телеметрия / реклама / рекомендации
- com.miui.tv.analytics, com.xiaomi.statistic
- com.google.android.tvrecommendations, com.google.android.feedback
- com.google.android.partnersetup, com.google.android.backdrop
- com.android.adservices.api, com.android.federatedcompute.services,
  com.android.ondevicepersonalization.services
- com.google.android.katniss (поиск/ассистент Google)
- com.google.android.apps.mediashell (Cast-приёмник)

## Неиспользуемые приложения Google
- com.google.android.youtube.tv, com.google.android.youtube.tvmusic (SmartTube остался)
- com.google.android.play.games
- com.google.android.tts, com.google.android.marvin.talkback

## Служебное, не влияющее на нужные приложения
- com.android.printspooler, com.android.providers.calendar, com.android.providers.contacts,
  com.google.android.syncadapters.calendar
- com.android.dreams.basic, com.android.wallpaperbackup
- com.android.healthconnect.controller, com.android.health.connect.backuprestore
- com.android.nearby.halfsheet, com.android.uwb.resources, com.android.virtualmachine.res
- com.android.tv.feedbackconsent, com.android.companiondevicemanager, com.android.managedprovisioning

## Mi / MiTV оболочка
- com.mitv.gallery, com.mitv.videoplayer, com.mitv.dream, com.mitv.toolhouse, com.mitv.overseaservice
- com.mitv.livetv, com.mitv.livetv.ci_mediatek (эфирное ТВ не используется)
- com.mitv.tvhome.mitvplus, com.mitv.tvhome.michannel (рекомендации на главной)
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

## НЕ трогал (работает как раньше)
- top.rootu.lampa, com.lampaua.player (наш плеер), org.smarttube.stable,
  com.yablio.sendfilestotv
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

## Важно
Kinopoisk в списке пакетов не найден — способ просмотра нужно уточнить,
чтобы случайно не задеть.