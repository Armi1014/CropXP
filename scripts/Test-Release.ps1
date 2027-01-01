# Run with pwsh -File scripts/Test-Release.ps1. No credentials or network needed.
$ErrorActionPreference = 'Stop'
. (Join-Path $PSScriptRoot 'Release.ps1')

function Assert-Rejected([scriptblock]$Action, [string]$Expected) {
    try { & $Action } catch {
        if ($_.Exception.Message -like "*$Expected*") { return }
        throw
    }
    throw "Expected rejection for $Expected"
}

$root = Join-Path ([IO.Path]::GetTempPath()) "cropxp-test-$([guid]::NewGuid())"
$version = '1.2.0'
$target = [pscustomobject]@{
    Project = 'fabric_1_20_1'
    Minecraft = '1.20.1'
    Loader = 'fabric'
    FileName = 'cropxp-fabric-1.20.1-1.2.0.jar'
    Version = '1.2.0-fabric-1.20.1'
    Sha512 = $null
}
$libs = Join-Path $root 'fabric_1_20_1/build/libs'
New-Item $libs -ItemType Directory -Force | Out-Null
$jar = Join-Path $libs $target.FileName
$zip = [IO.Compression.ZipFile]::Open($jar, 'Create')
try { $null = $zip.CreateEntry('net/laslow/cropxp/AdminCommands.class') } finally { $zip.Dispose() }
$files = @(New-CropXPBundle $root $version @($target))
if ($files.Count -ne 2) { throw 'Expected one JAR and one checksum file' }
$null = New-CropXPBundle $root $version @($target) -Reuse
$remote = @{
    version_number = $target.Version
    project_id = 'd3lKBDnb'
    version_type = 'release'
    status = 'listed'
    files = @(@{primary = $true; filename = $target.FileName; hashes = @{sha512 = $target.Sha512}})
    loaders = @('fabric')
    game_versions = @('1.20.1')
}
Assert-CropXPVersion $target $remote
$remote.files[0].hashes.sha512 = 'bad'
Assert-Rejected { Assert-CropXPVersion $target $remote } 'Modrinth metadata'
$remote.files[0].hashes.sha512 = $target.Sha512
$remote.loaders = @('forge')
Assert-Rejected { Assert-CropXPVersion $target $remote } 'Modrinth metadata'

$release = @{
    author = @{login = 'Armi1014'}
    tag_name = 'v1.2.0'
    target_commitish = 'test'
    draft = $true
    prerelease = $false
    assets = @(foreach ($path in $files) {
        @{name = [IO.Path]::GetFileName($path); state = 'uploaded'; digest = "sha256:$((Get-FileHash $path).Hash)"}
    })
}
Assert-CropXPGitHubAssets $release $files 'test' 'v1.2.0' $true
Assert-Rejected { Assert-CropXPGitHubAssets $release $files 'other' 'v1.2.0' $true } 'metadata'
$release.assets[0].digest = 'bad'
Assert-Rejected { Assert-CropXPGitHubAssets $release $files 'test' 'v1.2.0' $true } 'Incorrect GitHub asset'
[IO.File]::AppendAllText($files[0], 'changed')
Assert-Rejected { New-CropXPBundle $root $version @($target) -Reuse } 'checksum mismatch'
Remove-Item -LiteralPath ($files + $jar) -Force
foreach ($dir in @($libs, 'fabric_1_20_1/build', 'fabric_1_20_1', 'build/releases/1.2.0', 'build/releases', 'build', '.')) {
    [IO.Directory]::Delete([IO.Path]::GetFullPath($dir, $root))
}
Write-Host 'Release checks passed.'
