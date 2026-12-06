param([string]$Dir)
# Snow Client - ayudante de medios (Windows). Lee la sesion de reproduccion del sistema (Spotify, navegador, etc.)
# y recibe ordenes por el archivo cmd.txt. Escribe state.json y thumb.png en $Dir.
$ErrorActionPreference = 'SilentlyContinue'
Add-Type -AssemblyName System.Runtime.WindowsRuntime
Add-Type -AssemblyName System.Drawing
$null = [Windows.Media.Control.GlobalSystemMediaTransportControlsSessionManager,Windows.Media.Control,ContentType=WindowsRuntime]
$null = [Windows.Media.Control.GlobalSystemMediaTransportControlsSessionMediaProperties,Windows.Media.Control,ContentType=WindowsRuntime]
$null = [Windows.Storage.Streams.IRandomAccessStreamWithContentType,Windows.Storage.Streams,ContentType=WindowsRuntime]
$null = [Windows.Media.MediaPlaybackAutoRepeatMode,Windows.Media,ContentType=WindowsRuntime]

$asTask = ([System.WindowsRuntimeSystemExtensions].GetMethods() | Where-Object { $_.Name -eq 'AsTask' -and $_.GetParameters().Count -eq 1 -and $_.GetParameters()[0].ParameterType.Name -eq 'IAsyncOperation`1' })[0]
function Await($op, $type) {
    $task = $asTask.MakeGenericMethod($type).Invoke($null, @($op))
    $null = $task.Wait(5000)
    return $task.Result
}

Add-Type -MemberDefinition '[DllImport("user32.dll")] public static extern void keybd_event(byte bVk, byte bScan, uint dwFlags, UIntPtr dwExtraInfo);' -Name Keys -Namespace Snow
function PressKey([byte]$vk) {
    [Snow.Keys]::keybd_event($vk, 0, 0, [UIntPtr]::Zero)
    [Snow.Keys]::keybd_event($vk, 0, 2, [UIntPtr]::Zero)
}

$cmdFile = Join-Path $Dir 'cmd.txt'
$stateFile = Join-Path $Dir 'state.json'
$stateTmp = Join-Path $Dir 'state.tmp'
$thumbFile = Join-Path $Dir 'thumb.png'
$utf8 = New-Object System.Text.UTF8Encoding($false)

function Save-Thumb($p) {
    try {
        if (-not $p.Thumbnail) { return $false }
        $rs = Await ($p.Thumbnail.OpenReadAsync()) ([Windows.Storage.Streams.IRandomAccessStreamWithContentType])
        if (-not $rs) { return $false }
        $net = [System.IO.WindowsRuntimeStreamExtensions]::AsStreamForRead($rs)
        $img = [System.Drawing.Image]::FromStream($net)
        $side = [Math]::Min($img.Width, $img.Height)
        $sx = [int](($img.Width - $side) / 2)
        $sy = [int](($img.Height - $side) / 2)
        $bmp = New-Object System.Drawing.Bitmap 128, 128
        $g = [System.Drawing.Graphics]::FromImage($bmp)
        $g.InterpolationMode = [System.Drawing.Drawing2D.InterpolationMode]::HighQualityBicubic
        $g.DrawImage($img, (New-Object System.Drawing.Rectangle 0, 0, 128, 128), $sx, $sy, $side, $side, [System.Drawing.GraphicsUnit]::Pixel)
        $g.Dispose()
        $tmpPng = Join-Path $Dir 'thumb.tmp'
        $bmp.Save($tmpPng, [System.Drawing.Imaging.ImageFormat]::Png)
        $bmp.Dispose(); $img.Dispose(); $net.Dispose()
        Move-Item -Force $tmpPng $thumbFile
        return $true
    } catch { return $false }
}

$mgrType = [Windows.Media.Control.GlobalSystemMediaTransportControlsSessionManager]
$mgr = Await ($mgrType::RequestAsync()) $mgrType
$ver = 0; $tick = 0; $lastKey = $null; $hasThumb = $false

while ($true) {
    $tick++
    $s = $mgr.GetCurrentSession()

    if (Test-Path $cmdFile) {
        $cmd = (Get-Content $cmdFile -Raw).Trim()
        Remove-Item $cmdFile -Force
        switch ($cmd) {
            'volup'   { PressKey 0xAF }
            'voldown' { PressKey 0xAE }
            'toggle'  { if ($s) { $null = Await ($s.TryTogglePlayPauseAsync()) ([bool]) } }
            'next'    { if ($s) { $null = Await ($s.TrySkipNextAsync()) ([bool]) } }
            'prev'    { if ($s) { $null = Await ($s.TrySkipPreviousAsync()) ([bool]) } }
            'repeat'  {
                if ($s) {
                    $m = $s.GetPlaybackInfo().AutoRepeatMode
                    $cur = 0
                    if ($m -ne $null) { $cur = [int]$m }
                    $n = 2
                    if ($cur -eq 2) { $n = 1 } elseif ($cur -eq 1) { $n = 0 }
                    $null = Await ($s.TryChangeAutoRepeatModeAsync([Windows.Media.MediaPlaybackAutoRepeatMode]$n)) ([bool])
                }
            }
        }
        Start-Sleep -Milliseconds 150
        $s = $mgr.GetCurrentSession()
    }

    $state = @{ ok = $false }
    if ($s) {
        $p = Await ($s.TryGetMediaPropertiesAsync()) ([Windows.Media.Control.GlobalSystemMediaTransportControlsSessionMediaProperties])
        $pb = $s.GetPlaybackInfo()
        if ($p) {
            $key = "$($p.Title)|$($p.Artist)|$($p.AlbumTitle)|$($s.SourceAppUserModelId)"
            if ($key -ne $lastKey) { $lastKey = $key; $hasThumb = Save-Thumb $p; $ver++ }
            elseif (-not $hasThumb -and ($tick % 5 -eq 0)) { $hasThumb = Save-Thumb $p; if ($hasThumb) { $ver++ } }
            $rep = ''
            if ($pb.AutoRepeatMode -ne $null) { $rep = [string]$pb.AutoRepeatMode }
            $state = @{ ok = $true; title = [string]$p.Title; artist = [string]$p.Artist; status = [string]$pb.PlaybackStatus; repeat = $rep; thumb = $ver; hasThumb = $hasThumb }
        }
    }
    [System.IO.File]::WriteAllText($stateTmp, ($state | ConvertTo-Json -Compress), $utf8)
    Move-Item -Force $stateTmp $stateFile
    Start-Sleep -Milliseconds 600
}
