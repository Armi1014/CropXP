#requires -Version 7.2
[CmdletBinding()]
param(
    [Parameter(Mandatory)][ValidatePattern('^\d+\.\d+\.\d+$')][string]$Version,
    [Parameter(Mandatory)][string]$Bundle,
    [string]$Changelog,
    [ValidateRange(1,1000)][int]$Limit = 1000,
    [switch]$Upload
)

$ErrorActionPreference = 'Stop'
$root = Split-Path $PSScriptRoot
$project = 1924706
$baseUri = 'https://minecraft.curseforge.com/api'
$state = Join-Path $env:LOCALAPPDATA "CropXP/CurseForge/$project/$Version"
$tokenPath = Join-Path $env:USERPROFILE '.codex/secrets/cropxp-curseforge.dpapi'
$bundlePath = (Resolve-Path -LiteralPath $Bundle).Path
$sheet = Join-Path $root "docs/curseforge/uploads-$Version.csv"
$loaderNames = @{fabric='Fabric'; forge='Forge'; neoforge='NeoForge'}
# CurseForge has separate game version types for Bukkit and Bedrock with identical names.
$series = @{'1.20'=75125; '1.21'=77784; '26.1'=83806; '26.2'=86297; '26.3'=88556; '26.4'=90730}
$existing = @{}
$history = Join-Path $root "docs/curseforge/submitted-$Version.csv"
if (Test-Path -LiteralPath $history) {
    foreach ($row in Import-Csv -LiteralPath $history) {
        if ($row.CurseForgeID -notmatch '^(manual|[1-9][0-9]*)$' -or $existing.ContainsKey($row.File)) {
            throw "Invalid submission record for $($row.File)"
        }
        $existing[$row.File] = $row
    }
}
if (!$Changelog) {
    $Changelog = if ($Version -eq '1.1.2') { Join-Path $root 'docs/curseforge/changelog-1.1.2.md' }
                 else { Join-Path $root 'MODRINTH_CHANGELOG.md' }
}
$notes = (Get-Content -LiteralPath $Changelog -Raw).Trim()
if (($notes -split '\r?\n')[0] -cne "# CropXP $Version") { throw 'Changelog version mismatch.' }

$hashes = @{}
foreach ($line in Get-Content -LiteralPath (Join-Path $bundlePath 'SHA256SUMS.txt')) {
    if ($line -cnotmatch '^([a-f0-9]{64})  (cropxp-[a-z]+-[0-9.]+-[0-9.]+\.jar)$' -or $hashes.ContainsKey($Matches[2])) {
        throw 'Invalid or duplicate checksum line.'
    }
    $hashes[$Matches[2]] = $Matches[1]
}
if (Test-Path -LiteralPath $sheet) {
    $targets = @(Import-Csv -LiteralPath $sheet)
    foreach ($t in $targets) {
        if ($hashes[$t.File] -cne $t.SHA256) { throw "Published checksum mismatch for $($t.File)" }
    }
} else {
    $targets = @(Get-Content "$root/gradle/targets.json" -Raw | ConvertFrom-Json)
}
if (!$targets.Count -or $targets.Count -ne $hashes.Count) { throw 'Bundle does not match target list.' }
$seen = @{}
$items = foreach ($target in $targets) {
    $mc = $target.minecraft
    $loader = $loaderNames[$target.loader]
    $family = ($mc -split '\.')[0..1] -join '.'
    if (!$loader -or !$series[$family] -or $mc -notmatch '^\d+\.\d+(\.\d+)?$') {
        throw "Unknown loader or game series for $mc. Review the CurseForge version catalog."
    }
    $name = "cropxp-$($loader.ToLowerInvariant())-$mc-$Version.jar"
    if ($seen[$name] -or !$hashes[$name]) { throw "Missing or duplicate target $name" }
    $seen[$name] = $true
    $jar = Get-Item -LiteralPath (Join-Path $bundlePath $name)
    if ($jar.LinkType -or (Get-FileHash -LiteralPath $jar.FullName -Algorithm SHA256).Hash -ne $hashes[$name]) {
        throw "Invalid release file $name"
    }
    $zip = [IO.Compression.ZipFile]::OpenRead($jar.FullName)
    try {
        $meta = if ($loader -eq 'Fabric') { 'fabric.mod.json' }
                elseif ($loader -eq 'Forge' -or $mc -eq '1.20.1') { 'META-INF/mods.toml' }
                else { 'META-INF/neoforge.mods.toml' }
        if (!$zip.GetEntry('net/laslow/cropxp/CropXP.class') -or !$zip.GetEntry($meta)) {
            throw "Wrong JAR metadata in $name"
        }
    } finally { $zip.Dispose() }
    [pscustomobject]@{Name=$name; File=$jar; Loader=$loader; Minecraft=$mc; Java=$target.java; Series=$series[$family]}
}

function Get-CatalogId([string]$Name, [int]$Type) {
    $ids = @($catalog[$Type.ToString()][$Name])
    if ($ids.Count -ne 1 -or [int]$ids[0] -le 0) { throw "Unknown or ambiguous $Name in CurseForge group $Type" }
    [int]$ids[0]
}

function Invoke-CurseRequest([string]$Path, [hashtable]$Form) {
    $params = @{
        Uri = "$baseUri/$Path"
        Headers = $headers
        TimeoutSec = 60
        MaximumRedirection = 0
        SkipHttpErrorCheck = $true
        ErrorAction = 'Stop'
        Verbose = $false
        Debug = $false
    }
    if ($Form) { $params.Method = 'Post'; $params.Form = $Form }
    try { $response = Invoke-WebRequest @params } catch {
        throw "CurseForge request failed for $Path. Inspect the dashboard before retrying."
    }
    if ($response.StatusCode -notin 200,201) {
        $detail = ($response.Content -replace [regex]::Escape($headers['X-Api-Token']), '[redacted]') -replace '[^ -~]',' '
        throw "CurseForge HTTP $($response.StatusCode) for $Path. $($detail.Substring(0,[Math]::Min(300,$detail.Length)))"
    }
    $response.Content | ConvertFrom-Json
}

$lock = $null
$secret = (Get-Content -LiteralPath $tokenPath -Raw).Trim() | ConvertTo-SecureString
$headers = @{'User-Agent'="CropXP/$Version (Armi1014)"}
try {
    $headers['X-Api-Token'] = ([pscredential]::new('author',$secret)).GetNetworkCredential().Password.Trim()
    $catalog = @{}
    foreach ($entry in (Invoke-CurseRequest 'game/versions')) {
        $group = [string]$entry.gameVersionTypeID
        if (!$catalog[$group]) { $catalog[$group] = @{} }
        if (!$catalog[$group].ContainsKey($entry.name)) { $catalog[$group][$entry.name] = @() }
        $catalog[$group][$entry.name] += $entry.id
    }
    $null = New-Item -Path $state -ItemType Directory -Force
    $lock = [IO.File]::Open((Join-Path $state 'upload.lock'), 'OpenOrCreate', 'ReadWrite', 'None')
    $plan = @(foreach ($item in $items) {
        $name = $item.Name
        $receipt = Join-Path $state "$name.json"
        $known = $existing[$name]
        if ($known -and $known.SHA256 -cne $hashes[$name]) {
            throw "Published file changed: $name"
        }
        if (Test-Path -LiteralPath $receipt) {
            $saved = Get-Content -LiteralPath $receipt -Raw | ConvertFrom-Json
            if ($saved.project -ne $project -or $saved.file -cne $name -or
                $saved.sha256 -cne $hashes[$name] -or [long]$saved.id -le 0 -or
                ($known -and $known.CurseForgeID -ne [string]$saved.id)) {
                throw "Unresolved upload record for $name. Check the Authors dashboard."
            }
            Write-Host "Already submitted: $name ($($saved.id))"
            continue
        }
        if ($known) {
            Write-Host "Previously submitted: $name ($($known.CurseForgeID))"
            continue
        }
        $metadata = [ordered]@{
            changelog = $notes
            changelogType = 'markdown'
            displayName = "CropXP $Version | $($item.Loader) $($item.Minecraft)"
            releaseType = 'release'
            isMarkedForManualRelease = $false
            gameVersions = @(
                Get-CatalogId $item.Minecraft $item.Series
                Get-CatalogId $item.Loader 68441
                Get-CatalogId "Java $($item.Java)" 2
                Get-CatalogId 'Client' 75208
                Get-CatalogId 'Server' 75208
            )
        }
        if ($item.Loader -eq 'Fabric') {
            $metadata.relations = @{projects = @(
                @{slug='fabric-api'; type='requiredDependency'}
                @{slug='cloth-config'; type='requiredDependency'}
                @{slug='modmenu'; type='optionalDependency'}
            )}
        }
        [pscustomobject]@{Item=$item; Metadata=$metadata; Receipt=$receipt}
    })
    Write-Host "CropXP $Version / project $project / verified $($items.Count) / pending $($plan.Count)"
    foreach ($job in $plan | Select-Object -First $Limit) {
        $name = $job.Item.Name
        $metadata = $job.Metadata | ConvertTo-Json -Depth 6 -Compress
        if (!$Upload) { Write-Host "Plan: $name [$($job.Metadata.gameVersions -join ',')]"; continue }
        if ((Get-FileHash -LiteralPath $job.Item.File.FullName -Algorithm SHA256).Hash -ne $hashes[$name]) {
            throw "Changed after verification: $name"
        }
        # A timeout may happen after a successful POST. Never replay an uncertain upload.
        $record = [ordered]@{project=$project; file=$name; sha256=$hashes[$name]; id=$null; utc=[DateTime]::UtcNow.ToString('o')}
        $record | ConvertTo-Json | Out-File -LiteralPath $job.Receipt -Encoding utf8NoBOM -NoClobber
        $result = Invoke-CurseRequest "projects/$project/upload-file" @{metadata=$metadata; file=$job.Item.File}
        if ([long]$result.id -le 0) { throw "No CurseForge ID returned for $name" }
        $record.id = [long]$result.id
        $record | ConvertTo-Json | Set-Content -LiteralPath $job.Receipt -Encoding utf8NoBOM
        Write-Host "Accepted: $name ($($result.id))"
        Start-Sleep -Seconds 2
    }
} finally {
    if ($lock) { $lock.Dispose() }
    $headers.Clear()
    $secret.Dispose()
}
