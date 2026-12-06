# Mueve la ventana de Minecraft fuera de la pantalla sin activarla, para poder medir mientras se usa el PC.
# uso: powershell -NoProfile -File offscreen.ps1 [segundos]
param([int]$Seconds = 600)
Add-Type @"
using System;
using System.Runtime.InteropServices;
public static class SnowWin {
    [DllImport("user32.dll")] public static extern bool SetWindowPos(IntPtr h, IntPtr after, int x, int y, int cx, int cy, uint flags);
    [DllImport("user32.dll")] public static extern bool GetWindowRect(IntPtr h, out RECT r);
    [StructLayout(LayoutKind.Sequential)] public struct RECT { public int L, T, R, B; }
}
"@
# SWP_NOSIZE | SWP_NOZORDER | SWP_NOACTIVATE
$flags = 0x0001 -bor 0x0004 -bor 0x0010
$end = (Get-Date).AddSeconds($Seconds)
while ((Get-Date) -lt $end) {
    foreach ($p in Get-Process java, javaw -ErrorAction SilentlyContinue) {
        $h = $p.MainWindowHandle
        $t = $p.MainWindowTitle
        if ($h -eq [IntPtr]::Zero -or -not ($t.StartsWith('Minecraft') -or $t.StartsWith('Snow Client'))) { continue }
        $r = New-Object SnowWin+RECT
        [void][SnowWin]::GetWindowRect($h, [ref]$r)
        if ($r.L -gt -5000) { [void][SnowWin]::SetWindowPos($h, [IntPtr]::Zero, -8000, 0, 0, 0, $flags) }
    }
    Start-Sleep -Milliseconds 150
}
