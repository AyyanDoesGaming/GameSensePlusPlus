# Rebuild the Windows GameSense++ mark with GDI+ vector primitives on a 16-unit grid.
using namespace System.Drawing
using namespace System.Drawing.Drawing2D
using namespace System.IO
$ErrorActionPreference = 'Stop'
Add-Type -AssemblyName System.Drawing

function New-DeckIcon([int]$size) {
    $img = [Bitmap]::new($size,$size,[Imaging.PixelFormat]::Format32bppArgb)
    $g = [Graphics]::FromImage($img)
    $g.ScaleTransform($size/16.0,$size/16.0)
    $g.SmoothingMode = [SmoothingMode]::AntiAlias
    $g.PixelOffsetMode = [PixelOffsetMode]::Half
    function paintPanel([float]$inset,[float]$radius,$top,$bottom) {
        $path = [GraphicsPath]::new()
        $d = 2 * $radius
        $p = 16 - $inset - $d
        $path.AddArc($inset,$inset,$d,$d,180,90)
        $path.AddArc($p,$inset,$d,$d,270,90)
        $path.AddArc($p,$p,$d,$d,0,90)
        $path.AddArc($inset,$p,$d,$d,90,90)
        $path.CloseFigure()
        $brush = [LinearGradientBrush]::new([PointF]::new(0,0),[PointF]::new(0,16),[ColorTranslator]::FromHtml($top),[ColorTranslator]::FromHtml($bottom))
        $g.FillPath($brush,$path)
        $brush.Dispose()
        $path.Dispose()
    }
    paintPanel 0 3 '#10234E' '#070D32'
    paintPanel .22 2.8 '#DBFFFF' '#5774F5'
    paintPanel .55 2.5 '#197DF9' '#150D65'
    paintPanel .87 2.2 '#284DDE' '#151057'
    $small = $size -le 24
    if (!$small) {
        $gloss = [GraphicsPath]::new()
        $gloss.AddArc([RectangleF]::new(.92,.92,4.4,4.4),180,90)
        $gloss.AddArc([RectangleF]::new(10.68,.92,4.4,4.4),270,90)
        $gloss.AddLine([PointF]::new(15.08,3.12),[PointF]::new(15.08,4.5))
        $gloss.AddBezier([PointF]::new(15.08,4.5),[PointF]::new(10,3.8),[PointF]::new(5,8.6),[PointF]::new(.92,8))
        $gloss.CloseFigure()
        $shine = [LinearGradientBrush]::new([PointF]::new(0,.8),[PointF]::new(0,8.5),[Color]::FromArgb(110,153,235,255),[Color]::FromArgb(15,120,235,255))
        $g.FillPath($shine,$gloss)
        $gloss.Dispose()
        $shine.Dispose()
    }
    $cyan = [LinearGradientBrush]::new([PointF]::new(0,1),[PointF]::new(0,7.1),[Color]::White,[Color]::Cyan)
    $light = [LinearGradientBrush]::new([PointF]::new(0,9),[PointF]::new(0,14.1),[Color]::White,[ColorTranslator]::FromHtml('#C2E9FF'))
    $shade = [SolidBrush]::new([Color]::FromArgb(175,6,4,67))
    $h = @(2,4,5,3,2)
    for ($i=0;$i -lt 5;$i++){
        $x = 1+3*$i
        if ($small) { $g.FillRectangle($cyan,$x,(7-$h[$i]),2,$h[$i]) }
        else {
            for ($j=0;$j -lt $h[$i];$j++){
                $g.FillRectangle($cyan,[RectangleF]::new((1.85+2.65*$i),(6-$j),1.7,0.84))
            }
        }
    }
    foreach ($center in @(4,12)){
        $g.TranslateTransform($center,11)
        if (!$small) {
            $g.TranslateTransform([Math]::Sign(8-$center)*.58,0)
            $g.ScaleTransform(.91,.91)
        }
        $g.FillRectangle($shade,-3,-.5,6,2)
        $g.FillRectangle($shade,-1,-2.5,2,6)
        $g.FillRectangle($light,-3,-1,6,2)
        $g.FillRectangle($light,-1,-3,2,6)
        $g.ResetTransform()
        $g.ScaleTransform($size/16.0,$size/16.0)
    }
    $cyan.Dispose()
    $shade.Dispose()
    $light.Dispose()
    $g.Dispose()
    return $img
}

$resources = Join-Path $PSScriptRoot '../src/main/resources'
$sizes = 16,20,24,32,40,48,64,96,128,256
$out = [MemoryStream]::new()
$writer = [BinaryWriter]::new($out)
$writer.Write([uint16]0)
$writer.Write([uint16]1)
$writer.Write([uint16]$sizes.Count)
$offset = 6 + 16*$sizes.Count
$data = [MemoryStream]::new()
foreach ($n in $sizes) {
    $bmp = New-DeckIcon $n
    $png = [MemoryStream]::new()
    $bmp.Save($png,[Imaging.ImageFormat]::Png)
    $bmp.Dispose()
    $writer.Write([uint16](($n%256)*257))
    $writer.Write([uint16]0)
    $writer.Write([uint16]1)
    $writer.Write([uint16]32)
    $writer.Write([uint32]$png.Length)
    $writer.Write([uint32]($offset+$data.Length))
    $png.WriteTo($data)
    if ($n -eq 256) { [File]::WriteAllBytes((Join-Path $resources 'icon.png'),$png.ToArray()) }
    $png.Dispose()
}
$data.WriteTo($out)
[File]::WriteAllBytes((Join-Path $resources 'icon.ico'),$out.ToArray())
$data.Dispose()
$writer.Dispose()
$out.Dispose()


