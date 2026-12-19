# Портрет-заглушка Живы: private/all.jpg (картинка Батыра, в git её нет) -> textures/gui/zhiva/all.png, 256x256.
# Пока all.png есть, он стоит на всех поводах и обоих обликах; убрать его — вернутся картинки по поводам.
# Белый фон снаружи рисунка меняется на тёмный холодный: заливка от краёв, сглаженный контур сохраняется (умножение цвета).
# Запуск: powershell -File art/zhiva/make_all.ps1
Add-Type -AssemblyName PresentationCore, WindowsBase
Add-Type -TypeDefinition @'
using System; using System.Collections.Generic;
public static class Backdrop {
    static int Min(byte[] p, int i) { return Math.Min(p[i], Math.Min(p[i + 1], p[i + 2])); }
    public static void Fill(byte[] p, int w, int h, double[] top, double[] bottom) {
        bool[] seen = new bool[w * h]; var q = new Queue<int>();
        for (int x = 0; x < w; x++) { q.Enqueue(x); q.Enqueue((h - 1) * w + x); }
        for (int y = 0; y < h; y++) { q.Enqueue(y * w); q.Enqueue(y * w + w - 1); }
        while (q.Count > 0) {
            int n = q.Dequeue(); if (seen[n]) continue;
            seen[n] = true; if (Min(p, n * 4) < 110) continue; // контур: сам закрашивается, дальше не идём
            int x = n % w, y = n / w;
            if (x > 0) q.Enqueue(n - 1); if (x < w - 1) q.Enqueue(n + 1);
            if (y > 0) q.Enqueue(n - w); if (y < h - 1) q.Enqueue(n + w);
        }
        for (int n = 0; n < w * h; n++) if (seen[n]) {
            double t = (double)(n / w) / h;
            for (int c = 0; c < 3; c++) p[n * 4 + c] = (byte)(p[n * 4 + c] / 255.0 * (top[c] + (bottom[c] - top[c]) * t));
        }
    }
}
'@
$root = Split-Path -Parent (Split-Path -Parent $PSScriptRoot)
$src = [Windows.Media.Imaging.BitmapFrame]::Create((New-Object Uri (Join-Path $PSScriptRoot 'private\all.jpg')), 'None', 'OnLoad')
$img = New-Object Windows.Media.Imaging.FormatConvertedBitmap $src, ([Windows.Media.PixelFormats]::Bgra32), $null, 0
$w = $img.PixelWidth; $h = $img.PixelHeight
$px = New-Object byte[] ($w * $h * 4); $img.CopyPixels($px, $w * 4, 0)
[Backdrop]::Fill($px, $w, $h, @(190, 170, 130), @(150, 125, 85)) # B, G, R
$full = [Windows.Media.Imaging.BitmapSource]::Create($w, $h, 96, 96, [Windows.Media.PixelFormats]::Bgra32, $null, $px, $w * 4)
$v = New-Object Windows.Media.DrawingVisual
[Windows.Media.RenderOptions]::SetBitmapScalingMode($v, 'HighQuality')
$c = $v.RenderOpen(); $c.DrawImage($full, (New-Object Windows.Rect 0, 0, 256, 256)); $c.Close()
$r = New-Object Windows.Media.Imaging.RenderTargetBitmap 256, 256, 96, 96, ([Windows.Media.PixelFormats]::Pbgra32); $r.Render($v)
$e = New-Object Windows.Media.Imaging.PngBitmapEncoder; $e.Frames.Add([Windows.Media.Imaging.BitmapFrame]::Create($r))
$path = Join-Path $root 'src\main\resources\assets\vivacore\textures\gui\zhiva\all.png'
$s = [IO.File]::Create($path); $e.Save($s); $s.Close()
[IO.File]::WriteAllText("$path.mcmeta", '{"texture":{"blur":true}}')
"$w x $h -> $path"
