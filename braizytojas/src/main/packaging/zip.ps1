# ZIP archyvas programos aplankui (naudoja pakuoti.bat).
# .NET ZipFile skaito failus su FileShare.Read, todel netrukdo antivirusine, tikrinanti naujus failus.
param(
    [Parameter(Mandatory = $true)][string]$Source,
    [Parameter(Mandatory = $true)][string]$Target
)
$ErrorActionPreference = 'Stop'
Add-Type -AssemblyName System.IO.Compression.FileSystem
$src = (Resolve-Path $Source).Path
$dst = Join-Path (Resolve-Path (Split-Path $Target -Parent)).Path (Split-Path $Target -Leaf)
for ($i = 1; $i -le 3; $i++) {
    try {
        if (Test-Path $dst) { Remove-Item $dst -Force }
        [IO.Compression.ZipFile]::CreateFromDirectory($src, $dst, [IO.Compression.CompressionLevel]::Optimal, $true)
        exit 0
    } catch {
        Write-Host "Bandymas $i nepavyko: $($_.Exception.Message)"
        Start-Sleep -Seconds 3
    }
}
exit 1
