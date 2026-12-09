TV cleanup: restore script (run: adb shell "pm enable <pkg>" for each)
State: 2026-12-09 — com.google.android.katniss, com.google.android.tts и
com.mitv.overseaservice возвращены и должны оставаться включёнными:
katniss/tts — голосовой поиск, Ассистент и голосовой ввод с клавиатуры,
overseaservice — светодиод-индикатор на корпусе (гаснет в режиме ожидания).
Подробности — tv-cleanup.md, скрипт проверки — fix-tv-services.ps1.

adb shell pm enable com.miui.tv.analytics
adb shell pm enable com.xiaomi.statistic
adb shell pm enable com.google.android.tvrecommendations
adb shell pm enable com.google.android.youtube.tv
adb shell pm enable com.google.android.youtube.tvmusic
adb shell pm enable com.google.android.play.games
adb shell pm enable com.google.android.feedback
adb shell pm enable com.google.android.partnersetup
adb shell pm enable com.google.android.backdrop
adb shell pm enable com.google.android.apps.mediashell
adb shell pm enable com.google.android.katniss
adb shell pm enable com.google.android.tts
adb shell pm enable com.google.android.marvin.talkback
adb shell pm enable com.android.printspooler
adb shell pm enable com.android.providers.calendar
adb shell pm enable com.android.providers.contacts
adb shell pm enable com.android.dreams.basic
adb shell pm enable com.android.wallpaperbackup
adb shell pm enable com.android.healthconnect.controller
adb shell pm enable com.android.health.connect.backuprestore
adb shell pm enable com.android.federatedcompute.services
adb shell pm enable com.android.ondevicepersonalization.services
adb shell pm enable com.android.adservices.api
adb shell pm enable com.android.nearby.halfsheet
adb shell pm enable com.android.uwb.resources
adb shell pm enable com.android.virtualmachine.res
adb shell pm enable com.android.tv.feedbackconsent
adb shell pm enable com.android.companiondevicemanager
adb shell pm enable com.android.managedprovisioning
adb shell pm enable com.google.android.syncadapters.calendar
adb shell pm enable com.netflix.tokenmanager
adb shell pm enable com.mitv.gallery
adb shell pm enable com.mitv.videoplayer
adb shell pm enable com.mitv.dream
adb shell pm enable com.mitv.toolhouse
adb shell pm enable com.mitv.overseaservice
adb shell pm enable com.mitv.livetv
adb shell pm enable com.mitv.livetv.ci_mediatek
adb shell pm enable com.xiaomi.mimusic2
adb shell pm enable com.xiaomi.mitv.mediaexplorer
adb shell pm enable com.xiaomi.mitv.smartshare
adb shell pm enable com.xiaomi.mi_connect_service
adb shell pm enable com.xiaomi.wfdsinkhelperservice
adb shell pm enable com.xiaomi.tvqs.overseas.y24
adb shell pm enable com.xiaomi.android.tvsetup.partnercustomizer
adb shell pm enable com.xiaomo.tv.milegal
adb shell pm enable com.xm.webcontent
adb shell pm enable com.mitv.tvhome.mitvplus
adb shell pm enable com.mitv.tvhome.michannel