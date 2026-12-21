<#
.SYNOPSIS
  Кеш дальней прорисовки (Voxy + Voxy Server Side) для экспорта сборки под адрес хостинга.

.DESCRIPTION
  Voxy 0.2.15 хранит ландшафт в .voxy\saves\<адрес>\<id мира>, где <адрес> — строка из списка серверов, ":" заменено на "_",
  а <id мира> — SHA-256(хеш сида + ключ измерения), первые 32 знака. Voxy Server Side (lss 0.20.0) хранит свежесть столбцов в
  .vss\cache\<адрес>.world-<хеш сида>, в адресе всё кроме a-z A-Z 0-9 . _ - заменено на "_". Сервер отдаёт клиенту только то,
  чего у него нет или что изменилось (сводки регионов).
  Ключ — только адрес из списка серверов и сид, не IP: кеш, набранный на 127.0.0.1:25565 с тем же миром, равен кешу d2pt.ru:25565.
  Источник — любой адрес (127.0.0.1, LAN, IPv6 …), у которого есть и Voxy, и VSS этого мира; из нескольких — самый свежий по времени файлов.
  -From задаёт адрес вручную. Источника нет — ошибка, ничего не меняется и не чистится. Если кеш под -To свежее всех, он и остаётся.
  Скрипт копирует папки этого мира под ключ -To, сверяет копию (число файлов и байт) и только потом, при -Clean, убирает остальное.
  Ничего не удаляет: прежнее — в «убрано».

.EXAMPLE
  powershell -ExecutionPolicy Bypass -File lod-cache.ps1
  powershell -ExecutionPolicy Bypass -File lod-cache.ps1 -DryRun
  powershell -ExecutionPolicy Bypass -File lod-cache.ps1 -From "127.0.0.1:25565" -To "d2pt.ru:25565" -Clean
#>
param(
    [string]$Instance = (Join-Path $env:APPDATA "PrismLauncher\instances\Viva La Vida 2"),
    [string]$World = "",
    [string]$From = "",
    [string]$To = "d2pt.ru:25565",
    [string]$Name = "Viva La Vida",
    [switch]$Clean,
    [switch]$DryRun
)
$ErrorActionPreference = "Stop"
$game = Join-Path $Instance "minecraft"
if ($World -eq "") { $World = Join-Path $Instance "сервер\world" }
$stamp = Get-Date -Format "yyyy-MM-dd_HHmm"
$trash = Join-Path $Instance "убрано\lod-cache-$stamp"

function Get-Seed([string]$levelDat) {
    $fs = [IO.File]::OpenRead($levelDat)
    try {
        $gz = New-Object IO.Compression.GZipStream($fs, [IO.Compression.CompressionMode]::Decompress)
        $ms = New-Object IO.MemoryStream
        $gz.CopyTo($ms)
        $b = $ms.ToArray()
    } finally { $fs.Close() }
    # TAG_Long "seed" в Data.WorldGenSettings: 04 00 04 73 65 65 64 + 8 байт big-endian
    $pat = [byte[]](4, 0, 4, 0x73, 0x65, 0x65, 0x64)
    for ($i = 0; $i -lt $b.Length - 15; $i++) {
        $ok = $true
        for ($j = 0; $j -lt 7; $j++) { if ($b[$i + $j] -ne $pat[$j]) { $ok = $false; break } }
        if ($ok) {
            $v = [byte[]]$b[($i + 7)..($i + 14)]
            [Array]::Reverse($v)
            return [BitConverter]::ToInt64($v, 0)
        }
    }
    throw "В $levelDat нет seed"
}

function Get-Sha([byte[]]$data) { return [Security.Cryptography.SHA256]::Create().ComputeHash($data) }

# BiomeManager.obfuscateSeed: Guava sha256().hashLong(seed).asLong() — оба в little-endian
$seed = Get-Seed (Join-Path $World "level.dat")
$zoom = [BitConverter]::ToInt64((Get-Sha ([BitConverter]::GetBytes([long]$seed))), 0)
$ids = [ordered]@{}
foreach ($dim in "overworld", "the_nether", "the_end") {
    $h = Get-Sha ([Text.Encoding]::UTF8.GetBytes("$zoom" + "ResourceKey[minecraft:dimension / minecraft:$dim]"))
    $ids[$dim] = (($h | ForEach-Object { $_.ToString("x2") }) -join "").Substring(0, 32)
}
$sub = "world-" + ([BitConverter]::ToUInt64([BitConverter]::GetBytes([long]$zoom), 0)).ToString("x16")

function Voxy-Key([string]$addr) { return $addr.Replace(":", "_") }
function Vss-Key([string]$addr) { $s = [regex]::Replace($addr, "[^a-zA-Z0-9._-]", "_"); if ($s -eq "") { "_" } else { $s } }

Write-Host "Мир: $World"
Write-Host "  seed $seed, ключ VSS $sub"
$ids.GetEnumerator() | ForEach-Object { Write-Host ("  Voxy {0}: {1}" -f $_.Key, $_.Value) }

$running = Get-CimInstance Win32_Process -Filter "Name='java.exe' or Name='javaw.exe'" |
    Where-Object { $_.CommandLine -like "*$game*" -and $_.CommandLine -notlike "*nogui*" }
if ($running -and -not $DryRun) { throw "Клиент Minecraft этой сборки запущен (PID $($running.ProcessId)). Закройте игру и запустите снова." }

function Files([string]$p) { return @(Get-ChildItem -LiteralPath $p -Recurse -File -Force) }
function Size([string]$p) {
    if (-not (Test-Path -LiteralPath $p)) { return 0 }
    return [long](Files $p | Measure-Object Length -Sum).Sum
}
function Move-ToTrash([string]$p, [string]$rel) {
    $dst = Join-Path $trash $rel
    Write-Host "  в убрано: $p"
    if ($DryRun) { return }
    New-Item -ItemType Directory -Force (Split-Path $dst) | Out-Null
    Move-Item -LiteralPath $p -Destination $dst
}
function Copy-Checked([string]$src, [string]$dst, [string]$rel) {
    if (Test-Path -LiteralPath $dst) { Move-ToTrash $dst $rel }
    Write-Host ("  {0} -> {1} ({2:N1} МБ)" -f $src, $dst, ((Size $src) / 1MB))
    if ($DryRun) { return }
    New-Item -ItemType Directory -Force (Split-Path $dst) | Out-Null
    Copy-Item -LiteralPath $src -Destination $dst -Recurse
    if ((Size $src) -ne (Size $dst) -or @(Files $src).Count -ne @(Files $dst).Count) { throw "Копия не совпала с $src. Источник цел, чистки не было." }
}

$voxy = Join-Path $game ".voxy\saves"
$vss = Join-Path $game ".vss\cache"
$toV = Voxy-Key $To
$toS = (Vss-Key $To) + ".$sub"

# Все адреса, под которыми лежит кеш этого мира: папка верхнего мира Voxy + корзина VSS. Имя папки Voxy — адрес с «_» вместо «:»,
# поэтому корзина VSS выводится прямо из имени папки.
$found = @()
if (Test-Path -LiteralPath $voxy) {
    foreach ($dir in Get-ChildItem -LiteralPath $voxy -Directory -Force) {
        $w = Join-Path $dir.FullName $ids["overworld"]
        $b = Join-Path $vss ((Vss-Key $dir.Name) + ".$sub")
        if (-not (Test-Path -LiteralPath $w)) { continue }
        if (-not (Test-Path -LiteralPath $b)) { Write-Host "  $($dir.Name): есть Voxy, но нет VSS — не годится (сервер прислал бы всё заново)"; continue }
        $f = @(Files $w)
        $g = @(Files $b)
        if ($f.Count -eq 0 -or $g.Count -eq 0) { continue }
        $found += [pscustomobject]@{ Key = $dir.Name; Dir = $dir.FullName; Vss = $b; Size = [long]($f | Measure-Object Length -Sum).Sum
            Time = (($f + $g) | Measure-Object LastWriteTime -Maximum).Maximum }
    }
}
$found = @($found | Sort-Object Time -Descending)
Write-Host "Кеш этого мира:"
$found | ForEach-Object { Write-Host ("  {0}: {1:N1} МБ, {2:dd.MM.yyyy HH:mm}" -f $_.Key, ($_.Size / 1MB), $_.Time) }
$src = if ($From -ne "") { $found | Where-Object { $_.Key -eq (Voxy-Key $From) } | Select-Object -First 1 } else { $found | Select-Object -First 1 }
if (-not $src) {
    $what = if ($From -ne "") { "под адресом $From" } else { "ни под одним адресом" }
    throw "Кеш этого мира не найден $what. Ничего не изменено. Зайдите клиентом на сервер с этим миром, дождитесь загрузки горизонта и закройте игру."
}
$target = $found | Where-Object { $_.Key -eq $toV } | Select-Object -First 1
if ($target -and $src.Key -ne $toV -and $From -eq "" -and $src.Size -lt $target.Size / 2) {
    throw ("Свежий кеш {0} вдвое меньше того, что уже лежит под {1}: похоже, туда заходили ненадолго. Ничего не изменено. Если нужен именно он — укажите -From." -f $src.Key, $To)
}

if ($src.Key -eq $toV) {
    Write-Host "Источник: $toV — кеш уже под нужным ключом, копировать нечего"
} else {
    Write-Host "Источник: $($src.Key) -> $toV"
    foreach ($id in $ids.Values) {
        $w = Join-Path $src.Dir $id
        if (Test-Path -LiteralPath $w) { Copy-Checked $w (Join-Path (Join-Path $voxy $toV) $id) "voxy\$toV\$id" }
    }
    $cfg = Join-Path $src.Dir "config.json"
    if ((Test-Path -LiteralPath $cfg) -and -not $DryRun) { Copy-Item -LiteralPath $cfg -Destination (Join-Path (Join-Path $voxy $toV) "config.json") -Force }
    Copy-Checked $src.Vss (Join-Path $vss $toS) "vss\$toS"
}

if ($Clean) {
    Write-Host "Чистка: кеши других адресов и других миров — в убрано"
    Get-ChildItem -LiteralPath $voxy -Directory -Force | Where-Object { $_.Name -ne $toV } | ForEach-Object { Move-ToTrash $_.FullName ("voxy\" + $_.Name) }
    $tv = Join-Path $voxy $toV
    if (Test-Path -LiteralPath $tv) {
        Get-ChildItem -LiteralPath $tv -Directory -Force | Where-Object { $ids.Values -notcontains $_.Name } | ForEach-Object { Move-ToTrash $_.FullName ("voxy\$toV\" + $_.Name) }
    }
    Get-ChildItem -LiteralPath $vss -Directory -Force | Where-Object { $_.Name -ne $toS } | ForEach-Object { Move-ToTrash $_.FullName ("vss\" + $_.Name) }
}

# Список серверов: добавить To первой строкой, если её нет (servers.dat — несжатый NBT)
function Nbt-Str([IO.BinaryWriter]$w, [string]$s) {
    $b = [Text.Encoding]::UTF8.GetBytes($s)
    $w.Write([byte]($b.Length -shr 8)); $w.Write([byte]($b.Length -band 255)); $w.Write($b)
}
$dat = Join-Path $game "servers.dat"
$have = (Test-Path $dat) -and ([Text.Encoding]::UTF8.GetString([IO.File]::ReadAllBytes($dat)).Contains($To))
if (-not $have) {
    Write-Host "servers.dat: добавляю «$Name» — $To (прежний файл — в убрано)"
    if (-not $DryRun) {
        if (Test-Path $dat) { New-Item -ItemType Directory -Force $trash | Out-Null; Copy-Item $dat (Join-Path $trash "servers.dat") }
        $ms = New-Object IO.MemoryStream; $w = New-Object IO.BinaryWriter($ms)
        $w.Write([byte]10); Nbt-Str $w ""
        $w.Write([byte]9); Nbt-Str $w "servers"; $w.Write([byte]10)
        $w.Write([byte]0); $w.Write([byte]0); $w.Write([byte]0); $w.Write([byte]1)
        $w.Write([byte]8); Nbt-Str $w "name"; Nbt-Str $w $Name
        $w.Write([byte]8); Nbt-Str $w "ip"; Nbt-Str $w $To
        $w.Write([byte]0)
        $w.Write([byte]0)
        $w.Flush(); [IO.File]::WriteAllBytes($dat, $ms.ToArray())
    }
}
Write-Host ("Готово{0}. Кеш под {1}: Voxy {2:N1} МБ, VSS {3:N0} КБ" -f $(if ($DryRun) { " (только показ)" }), $To, ((Size (Join-Path $voxy $toV)) / 1MB),
    ((Size (Join-Path $vss $toS)) / 1KB))
