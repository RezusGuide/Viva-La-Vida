# Портреты жителей деревни: исходники (private/, в git их нет — чужие персонажи) -> квадраты 192 и 64 на светлом фоне.
# Запуск: powershell -File art/village/make_portraits.ps1
Add-Type -AssemblyName PresentationCore, WindowsBase
$root = Split-Path -Parent (Split-Path -Parent $PSScriptRoot)
$out = Join-Path $root 'src\main\resources\assets\vivacore\textures\gui\village'
$who = [ordered]@{ '5.png'='elder'; '1.png'='resident_1'; '2.png'='resident_2'; '3.webp'='resident_3'; '4.png'='resident_4'; '6.png'='resident_5'; '7.png'='resident_6'; '8.png'='resident_7' }
foreach ($f in $who.Keys) {
    $uri = New-Object Uri (Join-Path $PSScriptRoot "private\$f")
    $img = [Windows.Media.Imaging.BitmapFrame]::Create($uri, 'None', 'OnLoad')
    foreach ($size in 192, 64) {
        $dir = if ($size -eq 64) { Join-Path $out 'small' } else { $out }
        New-Item -ItemType Directory -Force $dir | Out-Null
        $k = $size * 0.92 / [Math]::Max($img.PixelWidth, $img.PixelHeight)
        $w = $img.PixelWidth * $k; $h = $img.PixelHeight * $k
        $v = New-Object Windows.Media.DrawingVisual
        [Windows.Media.RenderOptions]::SetBitmapScalingMode($v, 'HighQuality')
        $c = $v.RenderOpen()
        $bg = New-Object Windows.Media.LinearGradientBrush ([Windows.Media.Color]::FromRgb(0xCF,0xE3,0xB4)), ([Windows.Media.Color]::FromRgb(0x9F,0xC0,0x7C)), 90
        $c.DrawRectangle($bg, $null, (New-Object Windows.Rect 0, 0, $size, $size))
        $c.DrawImage($img, (New-Object Windows.Rect (($size - $w) / 2), (($size - $h) / 2), $w, $h))
        $c.Close()
        $r = New-Object Windows.Media.Imaging.RenderTargetBitmap $size, $size, 96, 96, ([Windows.Media.PixelFormats]::Pbgra32)
        $r.Render($v)
        $e = New-Object Windows.Media.Imaging.PngBitmapEncoder
        $e.Frames.Add([Windows.Media.Imaging.BitmapFrame]::Create($r))
        $path = Join-Path $dir ($who[$f] + '.png')
        $s = [IO.File]::Create($path); $e.Save($s); $s.Close()
        [IO.File]::WriteAllText("$path.mcmeta", '{"texture":{"blur":true}}')
        "$path $($img.PixelWidth)x$($img.PixelHeight)"
    }
}
