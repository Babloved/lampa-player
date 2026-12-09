# Возврат системных сервисов Xiaomi TV (MiTV-MOEU1), отключённых при чистке.
#
# Зачем: при чистке bloatware были отключены пакеты, без которых ломается
# повседневная работа телевизора:
#   * com.google.android.katniss        — голосовой поиск/Ассистент
#                                         (VoiceInteractionService + RecognitionService);
#   * com.google.android.tts            — синтез речи и голосовой ввод с клавиатуры;
#   * com.mitv.overseaservice           — светодиод-индикатор на корпусе
#                                         (XiaomiSetLedState color_off на standby),
#                                         Bluetooth-пульт, инициализация при загрузке.
#
# Использование:
#   .\docs\fix-tv-services.ps1                 # первый подключённый ТВ
#   .\docs\fix-tv-services.ps1 -Device 10.1.30.60:5555 -Reboot

param(
    [string]$Device = '',
    [switch]$Reboot
)

$ErrorActionPreference = 'Stop'

$adb = 'C:\android-tools\sdk\platform-tools\adb.exe'
if (-not (Test-Path $adb)) {
    $adb = (Get-Command adb -ErrorAction SilentlyContinue).Source
}
if (-not $adb) {
    throw 'adb не найден: укажите путь в переменной $adb.'
}

if (-not $Device) {
    $Device = (& $adb devices) |
        Select-String '^\S+\s+device$' |
        ForEach-Object { ($_ -split '\s+')[0] } |
        Select-Object -First 1
}
if (-not $Device) {
    throw 'Нет подключённого ТВ: включите ADB на телевизоре (adb connect <ip>:5555).'
}

Write-Host "Устройство: $Device"

$packages = @(
    'com.google.android.katniss',
    'com.google.android.tts',
    'com.mitv.overseaservice'
)
foreach ($pkg in $packages) {
    & $adb -s $Device shell "pm enable --user 0 $pkg"
}

# Проверка голосовых сервисов: оба должны разрешаться системой.
$checks = [ordered]@{
    'VoiceInteractionService' = 'android.service.voice.VoiceInteractionService'
    'RecognitionService'      = 'android.speech.RecognitionService'
}
$failed = $false
foreach ($name in $checks.Keys) {
    $out = & $adb -s $Device shell "cmd package query-services -a $($checks[$name])"
    $ok = ($out -join "`n") -match [regex]::Escape('com.google.android.katniss')
    Write-Host ("{0}: {1}" -f $name, $(if ($ok) { 'OK' } else { 'НЕ НАЙДЕН' }))
    if (-not $ok) { $failed = $true }
}

# overseaService управляет светодиодом; он стартует при загрузке.
$osPid = (& $adb -s $Device shell 'pidof com.mitv.overseaservice') -join ''
if ($osPid.Trim()) {
    Write-Host "overseaService: OK (pid $($osPid.Trim()))"
} else {
    Write-Host 'overseaService: не запущен — нужен перезапуск ТВ'
    $failed = $true
}

if ($Reboot -or $failed) {
    Write-Host 'Перезагрузка ТВ...'
    & $adb -s $Device reboot
    Write-Host 'После загрузки: голосовой поиск работает, светодиод гаснет в режиме ожидания.'
    if ($failed) { exit 1 }
}
Write-Host 'Готово.'
