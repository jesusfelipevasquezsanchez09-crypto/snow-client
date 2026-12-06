param([string]$Cover)
$ErrorActionPreference = 'Stop'
[Console]::OutputEncoding = [System.Text.Encoding]::UTF8
Add-Type -AssemblyName System.Runtime.WindowsRuntime
Add-Type -AssemblyName System.Drawing
$null = [Windows.Media.Control.GlobalSystemMediaTransportControlsSessionManager, Windows.Media.Control, ContentType = WindowsRuntime]
$null = [Windows.Storage.Streams.IRandomAccessStreamWithContentType, Windows.Storage.Streams, ContentType = WindowsRuntime]
$asTask = ([System.WindowsRuntimeSystemExtensions].GetMethods() | Where-Object {
    $_.Name -eq 'AsTask' -and $_.GetParameters().Count -eq 1 -and $_.GetParameters()[0].ParameterType.Name -eq 'IAsyncOperation`1' })[0]
function Await($op, $type) {
    $t = $asTask.MakeGenericMethod($type).Invoke($null, @($op))
    $t.Wait(-1) | Out-Null
    $t.Result
}
function B64($s) { [Convert]::ToBase64String([Text.Encoding]::UTF8.GetBytes([string]$s)) }

$mgr = Await ([Windows.Media.Control.GlobalSystemMediaTransportControlsSessionManager]::RequestAsync()) ([Windows.Media.Control.GlobalSystemMediaTransportControlsSessionManager])
$last = ''
$lastTitle = ''
$coverOk = ''
while ($true) {
    try {
        $s = $mgr.GetCurrentSession()
        if ($s -eq $null) { $line = (B64 '') + '|' + (B64 '') + '|' + (B64 'none') + '|' + (B64 '') }
        else {
            $p = Await ($s.TryGetMediaPropertiesAsync()) ([Windows.Media.Control.GlobalSystemMediaTransportControlsSessionMediaProperties])
            $st = [string]$s.GetPlaybackInfo().PlaybackStatus
            $key = $p.Title + '|' + $p.Artist
            if ($key -ne $lastTitle) {
                $lastTitle = $key
                $coverOk = ''
                try {
                    if ($p.Thumbnail -ne $null) {
                        $stream = Await ($p.Thumbnail.OpenReadAsync()) ([Windows.Storage.Streams.IRandomAccessStreamWithContentType])
                        $net = [System.IO.WindowsRuntimeStreamExtensions]::AsStreamForRead($stream)
                        $img = [System.Drawing.Image]::FromStream($net)
                        $bmp = New-Object System.Drawing.Bitmap 64, 64
                        $g = [System.Drawing.Graphics]::FromImage($bmp)
                        $g.InterpolationMode = 'HighQualityBicubic'
                        $g.DrawImage($img, 0, 0, 64, 64)
                        $g.Dispose(); $img.Dispose(); $net.Dispose()
                        $file = $Cover + '.' + [Math]::Abs($key.GetHashCode()) + '.png'
                        $bmp.Save($file, [System.Drawing.Imaging.ImageFormat]::Png)
                        $bmp.Dispose()
                        $coverOk = $file
                    }
                } catch { $coverOk = '' }
            }
            # posición de la canción (para las letras): ms, cuándo se midió (epoch ms) y duración
            $pos = 0; $upd = 0; $dur = 0
            try { $tl = $s.GetTimelineProperties(); $pos = [long]$tl.Position.TotalMilliseconds; $upd = [long]$tl.LastUpdatedTime.ToUnixTimeMilliseconds(); $dur = [long]($tl.EndTime.TotalMilliseconds) } catch { }
            $line = (B64 $p.Title) + '|' + (B64 $p.Artist) + '|' + (B64 $st) + '|' + (B64 $coverOk) + '|' + $pos + '|' + $upd + '|' + $dur
        }
        if ($line -ne $last) { [Console]::Out.WriteLine($line); [Console]::Out.Flush(); $last = $line }
    } catch { }
    Start-Sleep -Milliseconds 700
}
