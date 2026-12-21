# Проверка lod-cache.ps1 на игрушечных папках (секунды; настоящий инстанс не трогает).
param([string]$Work = (Join-Path $env:TEMP "vlv-lod-test"))
$ErrorActionPreference = "Stop"
$script = Join-Path $PSScriptRoot "lod-cache.ps1"
$ow = "5d82973d194895fcd147b33f3e48d8cd"; $sub = "world-a7a8a5aed54b9b7b"; $bad = 0
$lan = "[fe80__8428_31c6_d357_f31e]_25565"; $lanS = "_fe80__8428_31c6_d357_f31e__25565"
function New-Inst([string]$name) {
    $i = Join-Path $Work ($name + "-" + [guid]::NewGuid().ToString("N").Substring(0, 6))
    New-Item -ItemType Directory -Force "$i\minecraft\.voxy\saves", "$i\minecraft\.vss\cache", "$i\сервер\world" | Out-Null
    # level.dat: скрипту нужен только тег seed (сид мира Батыра, ключи проверены по его клиенту)
    $b = [BitConverter]::GetBytes([long]7770723021042519226); [Array]::Reverse($b)
    $fs = [IO.File]::Create("$i\сервер\world\level.dat"); $gz = New-Object IO.Compression.GZipStream($fs, [IO.Compression.CompressionMode]::Compress)
    $d = [byte[]](10, 0, 0, 4, 0, 4, 0x73, 0x65, 0x65, 0x64) + $b + [byte[]](0, 0, 0, 0, 0, 0, 0, 0); $gz.Write($d, 0, $d.Length); $gz.Close(); $fs.Close()
    return $i
}
function Put([string]$i, [string]$addr, [string]$addrS, [int]$kb, [int]$hoursAgo, [string]$id = $ow, [string]$s = $sub) {
    foreach ($f in @(@("$i\minecraft\.voxy\saves\$addr\$id\storage", $kb), @("$i\minecraft\.vss\cache\$addrS.$s", 1))) {
        [IO.Directory]::CreateDirectory($f[0]) | Out-Null
        $file = Join-Path $f[0] "data.bin"; [IO.File]::WriteAllBytes($file, (New-Object byte[] ($f[1] * 1KB)))
        [IO.File]::SetLastWriteTime($file, (Get-Date).AddHours(-$hoursAgo))
    }
}
function Run([string]$i, [string[]]$more) {
    $ErrorActionPreference = "Continue"
    $out = & powershell -NoProfile -ExecutionPolicy Bypass -File $script -Instance $i @more 2>&1 | Out-String
    return [pscustomobject]@{ Code = $LASTEXITCODE; Out = $out }
}
function Kb([string]$i, [string]$addr) { $f = "$i\minecraft\.voxy\saves\$addr\$ow\storage\data.bin"; if (Test-Path -LiteralPath $f) { (Get-Item -LiteralPath $f).Length / 1KB } else { 0 } }
function List([string]$i) { (Get-ChildItem -LiteralPath $i -Recurse -File -Force | ForEach-Object { $_.FullName + $_.Length }) -join "|" }
function Check([bool]$ok, [string]$what) { if ($ok) { "ok    $what" } else { "ПЛОХО $what"; $script:bad++ } }

$i = New-Inst "lan"; Put $i $lan $lanS 80 1; Put $i "127.0.0.1_25565" "127.0.0.1_25565" 30 9 "c89f225afa87749946a4acb93314b867" "world-428609f6021e4bac"
$r = Run $i @("-Clean")
Check ($r.Code -eq 0 -and (Kb $i "d2pt.ru_25565") -eq 80) "кеш из LAN (fe80) найден и перенесён, хотя есть 127.0.0.1 с другим миром"
Check ((Test-Path -LiteralPath "$i\minecraft\.vss\cache\d2pt.ru_25565.$sub") -and @(Get-ChildItem -LiteralPath "$i\minecraft\.voxy\saves").Count -eq 1) "VSS на месте, лишнее убрано"
Check (@(Get-ChildItem -LiteralPath "$i\убрано" -Recurse -File).Count -eq 4) "убранное цело"
$r = Run $i @("-Clean")
Check ($r.Code -eq 0 -and (Kb $i "d2pt.ru_25565") -eq 80) "повторный запуск: кеш под d2pt.ru остаётся"

$i = New-Inst "none"; Put $i "127.0.0.1_25565" "127.0.0.1_25565" 30 1 "c89f225afa87749946a4acb93314b867" "world-428609f6021e4bac"; $was = List $i
$r = Run $i @("-Clean")
Check ($r.Code -ne 0 -and (List $i) -eq $was) "источника нет — ошибка, ни один файл не тронут"

$i = New-Inst "newest"; Put $i "127.0.0.1_25565" "127.0.0.1_25565" 60 20; Put $i $lan $lanS 80 1
$r = Run $i @()
Check ($r.Code -eq 0 -and (Kb $i "d2pt.ru_25565") -eq 80 -and (Kb $i "127.0.0.1_25565") -eq 60) "из двух — самый свежий; без -Clean остальное на месте"
$was = List $i; $r = Run $i @("-From", "10.0.0.5:25565", "-Clean")
Check ($r.Code -ne 0 -and (List $i) -eq $was) "-From без кеша — ошибка, ничего не тронуто"

$i = New-Inst "small"; Put $i "d2pt.ru_25565" "d2pt.ru_25565" 80 5; Put $i "127.0.0.1_25565" "127.0.0.1_25565" 5 1; $was = List $i
$r = Run $i @("-Clean")
Check ($r.Code -ne 0 -and (List $i) -eq $was) "свежий, но крошечный кеш не затирает большой"
"Плохо: $bad. Папки проверки: $Work"
exit $bad
