param([int]$Key, [int]$Times = 1)
Add-Type -TypeDefinition 'using System.Runtime.InteropServices; public class SnowKb { [DllImport("user32.dll")] public static extern void keybd_event(byte b, byte s, int f, int e); }'
for ($i = 0; $i -lt $Times; $i++) { [SnowKb]::keybd_event([byte]$Key, 0, 0, 0); [SnowKb]::keybd_event([byte]$Key, 0, 2, 0) }
