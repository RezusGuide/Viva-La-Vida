# Портреты Живы: листы Батыра по пять эмоций (21.12, в git их нет) -> textures/gui/zhiva/face/<облик>/<эмоция>.png, 256x256.
# before — private/faces.webp, живая, до правды; after — private/faces-hologram.webp, голограмма, после правды.
# Какая эмоция на какой повод — client/ZhivaDialogHud.FACES. Рамки листа отрезаны, лицо у всех на одном месте; знаки у лица остались.
# Запуск: powershell -File art/zhiva/make_faces.ps1 [-Preview <файл.png>] — предпросмотр: все пять в ряд, крупно и как в игре (64 px).
param([string]$Preview = "")
Add-Type -AssemblyName PresentationCore, WindowsBase
$root = Split-Path -Parent (Split-Path -Parent $PSScriptRoot)
$sheets = [ordered]@{ # сторона вырезки и левый верхний угол каждой; листы 1536 x 1024
    before = @{ file = 'faces.webp'; side = 400; cuts = [ordered]@{ calm = @(68, 24); joy = @(563, 24); anger = @(1097, 24); sad = @(262, 531); fear = @(870, 531) } }
    after = @{ file = 'faces-hologram.webp'; side = 440; cuts = [ordered]@{ calm = @(32, 2); joy = @(545, 2); anger = @(1060, 2); sad = @(235, 520); fear = @(925, 520) } }
}
function Save($bmp, $path) {
    $e = New-Object Windows.Media.Imaging.PngBitmapEncoder; $e.Frames.Add([Windows.Media.Imaging.BitmapFrame]::Create($bmp))
    $s = [IO.File]::Create($path); $e.Save($s); $s.Close()
}
function Draw($w, $h, $body) {
    $v = New-Object Windows.Media.DrawingVisual
    [Windows.Media.RenderOptions]::SetBitmapScalingMode($v, 'HighQuality')
    $c = $v.RenderOpen(); & $body $c; $c.Close()
    $r = New-Object Windows.Media.Imaging.RenderTargetBitmap $w, $h, 96, 96, ([Windows.Media.PixelFormats]::Pbgra32); $r.Render($v)
    return $r
}
$rows = @()
foreach ($look in $sheets.Keys) {
    $t = $sheets[$look]
    $src = [Windows.Media.Imaging.BitmapFrame]::Create((New-Object Uri (Join-Path $PSScriptRoot "private\$($t.file)")), 'None', 'OnLoad')
    if ($src.PixelWidth -ne 1536 -or $src.PixelHeight -ne 1024) { throw "$($t.file) другого размера: $($src.PixelWidth) x $($src.PixelHeight)" }
    $out = Join-Path $root "src\main\resources\assets\vivacore\textures\gui\zhiva\face\$look"
    New-Item -ItemType Directory -Force $out | Out-Null
    $faces = @()
    foreach ($k in $t.cuts.Keys) {
        $crop = New-Object Windows.Media.Imaging.CroppedBitmap $src, (New-Object Windows.Int32Rect $t.cuts[$k][0], $t.cuts[$k][1], $t.side, $t.side)
        $img = Draw 256 256 { param($c) $c.DrawImage($crop, (New-Object Windows.Rect 0, 0, 256, 256)) }
        Save $img (Join-Path $out "$k.png")
        [IO.File]::WriteAllText((Join-Path $out "$k.png.mcmeta"), '{"texture":{"blur":true}}')
        $faces += $img
    }
    $rows += , $faces
    "$look : $($t.cuts.Keys -join ', ')"
}
if ($Preview -ne "") {
    $sheet = Draw 1300 (340 * $rows.Count) { param($c) $y = 0
        foreach ($row in $rows) { $i = 0
            foreach ($f in $row) {
                $c.DrawImage($f, (New-Object Windows.Rect ($i * 260), $y, 256, 256)); $c.DrawImage($f, (New-Object Windows.Rect ($i * 260), ($y + 266), 64, 64)); $i++
            }
            $y += 340 } }
    Save $sheet $Preview
}
