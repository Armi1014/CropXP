# Select exactly the verified distributable for each module, including versions ending in -dev.
[CmdletBinding()]
param(
    [Parameter(Mandatory)][ValidateSet('standard', 'modern', 'all')][string]$Build,
    [ValidatePattern('^\d+\.\d+\.\d+(?:[-+][0-9A-Za-z.-]+)?$')][string]$Version
)
$ErrorActionPreference = 'Stop'
$root = Split-Path $PSScriptRoot
if (!$Version) {
    $Version = (Get-Content "$root/gradle.properties" -Raw | ConvertFrom-StringData).mod_base_version
}
$targets = Get-Content "$root/gradle/targets.json" -Raw | ConvertFrom-Json
$paths = @(foreach ($target in $targets) {
    if ($Build -ne 'all' -and $target.build -ne $Build) { continue }
    $mc = $target.minecraft
    $loader = $target.loader
    $module = $loader + '_' + $mc.Replace('.', '_')
    $file = "$module/build/libs/cropxp-$loader-$mc-$Version.jar"
    if (!(Test-Path -LiteralPath (Join-Path $root $file) -PathType Leaf)) {
        throw "Missing verified artifact: $file"
    }
    $file
})
if (!$paths.Count -or ($paths | Group-Object | Where-Object Count -gt 1)) {
    throw "Empty or duplicate artifact list for $Build"
}
Write-Host "Selected $($paths.Count) CropXP JARs for $Build"
if ($env:GITHUB_OUTPUT) {
    @('paths<<EOF') + $paths + 'EOF' | Add-Content -LiteralPath $env:GITHUB_OUTPUT -Encoding utf8NoBOM
}
$paths
