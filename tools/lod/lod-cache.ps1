<#
.SYNOPSIS
  Кеш дальней прорисовки (Voxy + Voxy Server Side) для экспорта сборки под адрес хостинга.

.DESCRIPTION
  Voxy 0.2.15 хранит ландшафт в .voxy\saves\<адрес>\<id мира>, где <адрес> — строка из списка серверов, ":" заменено на "_",
  а <id мира> — SHA-256(хеш сида + ключ измерения), первые 32 знака. Voxy Server Side (lss 0.20.0) хранит свежесть столбцов в
  .vss\cache\<адрес>.world-<хеш сида>, в адресе всё кроме a-z A-Z 0-9 . _ - заменено на "_". Сервер отдаёт клиенту только то,
  чего у него нет или что изменилось (сводки регионов).
  Ключ — только адрес из списка серверов и сид, не IP: кеш, набранный на 127.0.0.1:25565 с тем же миром, равен кешу d2pt.ru:25565.
  Скрипт копирует папки этого мира из -From в -To и добавляет сервер -To в список серверов. Ничего не удаляет: прежнее — в «убрано».

.EXAMPLE
  powershell -ExecutionPolicy Bypass -File lod-cache.ps1
  powershell -ExecutionPolicy Bypass -File lod-cache.ps1 -From "127.0.0.1:25565" -To "d2pt.ru:25565" -Clean
#>
param(
    [string]$Instance = (Join-Path $env:APPDATA "PrismLauncher\instances\Viva La Vida 2"),
    [string]$World = "",
    [string]$From = "127.0.0.1:25565",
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

function Size([string]$p) {
    if (-not (Test-Path -LiteralPath $p)) { return 0 }
    return (Get-ChildItem -LiteralPath $p -Recurse -File -Force | Measure-Object Length -Sum).Sum
}
function Move-ToTrash([string]$p, [string]$rel) {
    $dst = Join-Path $trash $rel
    Write-Host "  в убрано: $p"
    if ($DryRun) { return }
    New-Item -ItemType Directory -Force (Split-Path $dst) | Out-Null
    Move-Item -LiteralPath $p -Destination $dst
}
function Copy-Dir([string]$src, [string]$dst, [string]$rel) {
    if (-not (Test-Path -LiteralPath $src)) { Write-Host "  нет: $src"; return 0 }
    if (Test-Path -LiteralPath $dst) { Move-ToTrash $dst $rel }
    $n = Size $src
    Write-Host ("  {0} -> {1} ({2:N0} МБ)" -f $src, $dst, ($n / 1MB))
    if (-not $DryRun) {
        New-Item -ItemType Directory -Force (Split-Path $dst) | Out-Null
        Copy-Item -LiteralPath $src -Destination $dst -Recurse
    }
    return $n
}

$voxy = Join-Path $game ".voxy\saves"
$vss = Join-Path $game ".vss\cache"
$fv = Join-Path $voxy (Voxy-Key $From); $tv = Join-Path $voxy (Voxy-Key $To)
$total = 0
if ($From -ne $To) {
    Write-Host "Voxy: $From -> $To"
    foreach ($id in $ids.Values) { $total += Copy-Dir (Join-Path $fv $id) (Join-Path $tv $id) ("voxy\" + (Voxy-Key $To) + "\$id") }
    if ((Test-Path -LiteralPath (Join-Path $fv "config.json")) -and -not $DryRun) {
        New-Item -ItemType Directory -Force $tv | Out-Null
        Copy-Item -LiteralPath (Join-Path $fv "config.json") -Destination (Join-Path $tv "config.json") -Force
    }
    Write-Host "VSS: $From -> $To"
    $total += Copy-Dir (Join-Path $vss ((Vss-Key $From) + ".$sub")) (Join-Path $vss ((Vss-Key $To) + ".$sub")) ("vss\" + (Vss-Key $To) + ".$sub")
}

if ($Clean) {
    Write-Host "Чистка: кеши других адресов и других миров — в убрано"
    if (Test-Path $voxy) {
        Get-ChildItem -LiteralPath $voxy -Directory | Where-Object { $_.Name -ne (Voxy-Key $To) } | ForEach-Object { Move-ToTrash $_.FullName ("voxy\" + $_.Name) }
        if (Test-Path -LiteralPath $tv) {
            Get-ChildItem -LiteralPath $tv -Directory | Where-Object { $ids.Values -notcontains $_.Name } | ForEach-Object { Move-ToTrash $_.FullName ("voxy\" + (Voxy-Key $To) + "\" + $_.Name) }
        }
    }
    if (Test-Path $vss) {
        Get-ChildItem -LiteralPath $vss -Directory | Where-Object { $_.Name -ne ((Vss-Key $To) + ".$sub") } | ForEach-Object { Move-ToTrash $_.FullName ("vss\" + $_.Name) }
    }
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
Write-Host ("Готово. Скопировано {0:N0} МБ. Кеш под {1}: Voxy {2:N0} МБ, VSS {3:N0} КБ" -f ($total / 1MB), $To, ((Size $tv) / 1MB),
    ((Size (Join-Path $vss ((Vss-Key $To) + ".$sub"))) / 1KB))
