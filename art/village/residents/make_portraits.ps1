# Портреты жителей деревни: лист Батыра portraits.jpeg (4×2) -> квадраты 192 и 64, textures/gui/resident/<id>.png и small/<id>.png.
# Запуск: powershell -File art/village/residents/make_portraits.ps1
Add-Type -AssemblyName PresentationCore, WindowsBase
$root = Split-Path -Parent (Split-Path -Parent (Split-Path -Parent $PSScriptRoot))
$out = Join-Path $root 'src\main\resources\assets\vivacore\textures\gui\resident'
$who = 'elder', 'fisher', 'counter', 'grumbler', 'gardener', 'painter', 'reader', 'trader'
$sheet = [Windows.Media.Imaging.BitmapFrame]::Create((New-Object Uri (Join-Path $PSScriptRoot 'portraits.jpeg')), 'None', 'OnLoad')
$cellW = $sheet.PixelWidth / 4; $cellH = $sheet.PixelHeight / 2
$side = 330; $left = 3; $top = 30                                    # квадрат внутри клетки 336×378: швы и лишний фон сверху — мимо
for ($i = 0; $i -lt 8; $i++) {
    $rect = New-Object Windows.Int32Rect ([int](($i % 4) * $cellW + $left)), ([int]([Math]::Floor($i / 4) * $cellH + $top)), $side, $side
    $img = New-Object Windows.Media.Imaging.CroppedBitmap $sheet, $rect
    foreach ($size in 192, 64) {
        $dir = if ($size -eq 64) { Join-Path $out 'small' } else { $out }
        New-Item -ItemType Directory -Force $dir | Out-Null
        $v = New-Object Windows.Media.DrawingVisual
        [Windows.Media.RenderOptions]::SetBitmapScalingMode($v, 'HighQuality')
        $c = $v.RenderOpen()
        $c.DrawImage($img, (New-Object Windows.Rect 0, 0, $size, $size))
        $c.Close()
        $r = New-Object Windows.Media.Imaging.RenderTargetBitmap $size, $size, 96, 96, ([Windows.Media.PixelFormats]::Pbgra32)
        $r.Render($v)
        $e = New-Object Windows.Media.Imaging.PngBitmapEncoder
        $e.Frames.Add([Windows.Media.Imaging.BitmapFrame]::Create($r))
        $path = Join-Path $dir ($who[$i] + '.png')
        $s = [IO.File]::Create($path); $e.Save($s); $s.Close()
        [IO.File]::WriteAllText("$path.mcmeta", '{"texture":{"blur":true}}')
    }
}
