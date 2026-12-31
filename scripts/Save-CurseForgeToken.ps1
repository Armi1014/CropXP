# Windows PowerShell or PowerShell 7 on Windows. The token never enters command history.
$ErrorActionPreference = 'Stop'
if ($env:OS -ne 'Windows_NT') { throw 'Windows DPAPI is required.' }
$path = Join-Path $env:USERPROFILE '.codex\secrets\cropxp-curseforge.dpapi'
$null = New-Item -ItemType Directory -Force -Path (Split-Path $path)
$secret = Read-Host 'CurseForge Authors API token (hidden)' -AsSecureString
try {
    if (!$secret.Length) { throw 'Token is empty. Nothing saved.' }
    $encrypted = ConvertFrom-SecureString -SecureString $secret
    [IO.File]::WriteAllText($path, $encrypted, [Text.Encoding]::ASCII)
    Write-Host "Saved for this Windows account in $path"
} finally {
    $secret.Dispose()
}
