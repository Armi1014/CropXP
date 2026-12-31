[CmdletBinding()]
param(
    [Parameter(Mandatory)]
    [ValidatePattern('^\d+\.\d+\.\d+(?:[-+][0-9A-Za-z.-]+)?$')]
    [string]$ReleaseVersion,
    [string]$ProjectId = 'agricultureplus',
    [string]$ChangelogFile = (Join-Path $PSScriptRoot 'MODRINTH_CHANGELOG.md'),
    [string]$TokenFile = (Join-Path $env:USERPROFILE '.codex\modrinth-token.tmp'),
    [string]$PermanentTokenFile = (Join-Path $env:USERPROFILE '.codex\modrinth-token.dpapi'),
    [switch]$PrepareOnly,
    [switch]$IncludeGitHub,
    [switch]$DryRun,
    [switch]$Resume,
    [string[]]$VerifiedPublishedVersion = @()
)

$ErrorActionPreference = 'Stop'
$userAgent = "CropXP-development/$ReleaseVersion"
$previousToken = $env:MODRINTH_TOKEN
$usedTemporaryToken = $false
. (Join-Path $PSScriptRoot 'scripts/Release.ps1')
if ($PrepareOnly -and ($Resume -or $DryRun -or $IncludeGitHub)) {
    throw 'PrepareOnly builds a local bundle and cannot be combined with publishing switches.'
}
if (!$PrepareOnly -and !$DryRun -and $ReleaseVersion -match '-dev') {
    throw 'Development builds cannot be published.'
}
if ($IncludeGitHub -and ($ProjectId -cne 'agricultureplus' -or $VerifiedPublishedVersion.Count -or
    $ReleaseVersion -notmatch '^\d+\.\d+\.\d+$')) {
    throw 'Combined releases require the CropXP project, a stable version and full verification.'
}
if (!(Test-Path -LiteralPath $ChangelogFile -PathType Leaf) -or
    (Get-Content -LiteralPath $ChangelogFile -TotalCount 1).Trim() -cne "# CropXP $ReleaseVersion") {
    throw "Expected changelog heading '# CropXP $ReleaseVersion'."
}
$commit = $null
if ($IncludeGitHub) {
    $commit = git -C $PSScriptRoot rev-parse HEAD
    if ($LASTEXITCODE -or $commit -notmatch '^[a-f0-9]{40}$') { throw 'Cannot determine release commit.' }
    Assert-CropXPSource $commit "v$ReleaseVersion"
    if ((Get-Content -LiteralPath "$PSScriptRoot/gradle.properties") -cnotcontains "mod_base_version=$ReleaseVersion" -or
        (Resolve-Path $ChangelogFile).Path -cne (Join-Path $PSScriptRoot 'MODRINTH_CHANGELOG.md')) {
        throw 'Commit the release version and shared changelog before a combined release.'
    }
}

$matrix = Get-Content -LiteralPath (Join-Path $PSScriptRoot 'gradle/targets.json') -Raw | ConvertFrom-Json
$targets = @(foreach ($entry in $matrix) {
    $project = "$($entry.loader)_$($entry.minecraft.Replace('.', '_'))"
    [pscustomobject]@{
        Project = $project
        Minecraft = $entry.minecraft
        Loader = $entry.loader
        FileName = "cropxp-$($entry.loader)-$($entry.minecraft)-$ReleaseVersion.jar"
        Sha512 = $null
        Version = "$ReleaseVersion-$($entry.loader)-$($entry.minecraft)"
        Modern = $entry.build -eq 'modern'
    }
})
if (!$targets.Count -or ($targets | Group-Object Project | Where-Object Count -gt 1)) {
    throw 'The target matrix must be nonempty and contain unique projects.'
}

function Invoke-CropXPGradle {
    param(
        [string[]]$Arguments,
        [switch]$Modern
    )

    $previousJavaHome = $env:JAVA_HOME
    $requestedJavaHome = if ($Modern) {
        $env:CROPXP_MODERN_JAVA_HOME
    } else {
        $env:CROPXP_STANDARD_JAVA_HOME
    }
    $effectiveArguments = @($Arguments)
    if (-not $Modern -and $env:GITHUB_ACTIONS -eq 'true') {
        $effectiveArguments += '-Dorg.gradle.jvmargs=-Xmx4G'
        $effectiveArguments += '--max-workers=2'
    }

    try {
        if (-not [string]::IsNullOrWhiteSpace($requestedJavaHome)) {
            $javaExecutable = Join-Path $requestedJavaHome 'bin\java.exe'
            if (-not (Test-Path -LiteralPath $javaExecutable -PathType Leaf)) {
                throw "Configured Java home does not contain bin\java.exe: $requestedJavaHome"
            }
            $env:JAVA_HOME = $requestedJavaHome
        }

        if ($Modern) {
            & (Join-Path $PSScriptRoot 'modern\gradlew.bat') '-p' (Join-Path $PSScriptRoot 'modern') @effectiveArguments
        } else {
            & (Join-Path $PSScriptRoot 'gradlew.bat') '-p' $PSScriptRoot @effectiveArguments
        }
        if ($LASTEXITCODE -ne 0) {
            throw "Gradle failed with exit code $LASTEXITCODE while running: $($effectiveArguments -join ' ')"
        }
    } finally {
        $env:JAVA_HOME = $previousJavaHome
    }
}

function Get-ModrinthVersions {
    Invoke-RestMethod `
        -Uri "https://api.modrinth.com/v2/project/$ProjectId/version" `
        -Headers @{ 'User-Agent' = $userAgent }
}

function Get-ModrinthVersion {
    param([Parameter(Mandatory)][string]$VersionNumber)

    $encodedVersion = [Uri]::EscapeDataString($VersionNumber)
    try {
        Invoke-RestMethod `
            -Uri "https://api.modrinth.com/v2/project/$ProjectId/version/$encodedVersion" `
            -Headers @{ 'User-Agent' = $userAgent }
    } catch {
        if ([int]$_.Exception.Response.StatusCode -eq 404) {
            return $null
        }
        throw
    }
}

function Wait-ModrinthVersion {
    param(
        [Parameter(Mandatory)]
        [string]$VersionNumber,
        [int]$Attempts = 12,
        [int]$DelaySeconds = 5
    )

    for ($attempt = 1; $attempt -le $Attempts; $attempt++) {
        $uploaded = Get-ModrinthVersion -VersionNumber $VersionNumber
        if ($null -ne $uploaded) {
            return $uploaded
        }
        if ($attempt -lt $Attempts) {
            Start-Sleep -Seconds $DelaySeconds
        }
    }
    return $null
}

try {
    if (!$PrepareOnly -and [string]::IsNullOrWhiteSpace($env:MODRINTH_TOKEN)) {
        if (Test-Path -LiteralPath $TokenFile -PathType Leaf) {
            $usedTemporaryToken = $true
            $env:MODRINTH_TOKEN = (Get-Content -LiteralPath $TokenFile -Raw).Trim()
        } elseif (Test-Path -LiteralPath $PermanentTokenFile -PathType Leaf) {
            $secureToken = (Get-Content -LiteralPath $PermanentTokenFile -Raw).Trim() | ConvertTo-SecureString
            $tokenCredential = [System.Management.Automation.PSCredential]::new('modrinth', $secureToken)
            $env:MODRINTH_TOKEN = $tokenCredential.GetNetworkCredential().Password
            Remove-Variable secureToken, tokenCredential
        } else {
            throw 'No MODRINTH_TOKEN environment variable, temporary PAT file, or permanent encrypted PAT file was found.'
        }
    }
    if (!$PrepareOnly -and [string]::IsNullOrWhiteSpace($env:MODRINTH_TOKEN)) {
        throw 'The Modrinth PAT is empty.'
    }
    $bundleDir = Join-Path $PSScriptRoot "build/releases/$ReleaseVersion"
    $stamp = "$bundleDir.commit"
    $useBundle = $PrepareOnly -or $IncludeGitHub
    if ($IncludeGitHub -and $Resume) {
        if ((Get-Content -LiteralPath $stamp -Raw).Trim() -cne $commit) {
            throw 'Cannot resume with a different source commit.'
        }
        $files = @(New-CropXPBundle $PSScriptRoot $ReleaseVersion $targets -Reuse)
    } else {
        if ($IncludeGitHub -and (Test-Path -LiteralPath $stamp)) {
            throw 'A combined bundle already exists. Use -Resume to keep its original bytes.'
        }
        if ($PrepareOnly -and (Test-Path -LiteralPath $stamp)) {
            throw 'Refusing to overwrite an existing combined release bundle.'
        }
        Invoke-CropXPGradle -Arguments @('cleanAllTargets', 'buildAllTargets', "-Pmod_base_version=$ReleaseVersion", '--no-daemon')
        Invoke-CropXPGradle -Modern -Arguments @('cleanAllTargets', 'buildModernTargets', "-Pmod_base_version=$ReleaseVersion", '--no-daemon')
        if ($useBundle) {
            $files = @(New-CropXPBundle $PSScriptRoot $ReleaseVersion $targets)
            if ($IncludeGitHub) { Set-Content -LiteralPath $stamp -Value $commit -Encoding ascii }
        }
    }
    if ($PrepareOnly) { return }
    $bundleArgs = @()
    if ($IncludeGitHub) { $bundleArgs += "-PcropReleaseDir=$bundleDir" }

    foreach ($target in $targets) {
        if ($Resume -and $VerifiedPublishedVersion -contains $target.Version) {
            Write-Host "Skipping explicitly verified version $($target.Version) during resumed preflight."
            continue
        }
        $existing = Get-ModrinthVersion -VersionNumber $target.Version
        if ($null -ne $existing) {
            if ($Resume) {
                if ($IncludeGitHub) { Assert-CropXPVersion $target $existing }
                Write-Host "Skipping existing version $($target.Version) during resumed preflight."
                continue
            }
            throw "Version $($target.Version) already exists; refusing to prepare a duplicate. Use -Resume only after verifying the partial publication state."
        }
        Invoke-CropXPGradle -Arguments ($bundleArgs + @(
            ":$($target.Project):modrinth",
            "-Pmodrinth_project_id=$ProjectId",
            "-PmodrinthChangelogFile=$ChangelogFile",
            "-Pmod_base_version=$ReleaseVersion",
            '-PmodrinthDebug=true',
            '--no-daemon'
        )) -Modern:$target.Modern
    }

    if ($IncludeGitHub) {
        Assert-CropXPSource $commit "v$ReleaseVersion"
        $files = @(New-CropXPBundle $PSScriptRoot $ReleaseVersion $targets -Reuse)
    }
    if ($DryRun) {
        Write-Host "Modrinth preflight complete for $($targets.Count) targets, including any resumed versions."
    } else {
        $metadata = @{
            license_id = 'CC0-1.0'
            client_side = 'optional'
            server_side = 'required'
        } | ConvertTo-Json
        Invoke-RestMethod `
            -Method Patch `
            -Uri "https://api.modrinth.com/v2/project/$ProjectId" `
            -Headers @{ Authorization = $env:MODRINTH_TOKEN; 'User-Agent' = $userAgent } `
            -ContentType 'application/json' `
            -Body $metadata | Out-Null
        foreach ($target in $targets) {
            if ($Resume -and $VerifiedPublishedVersion -contains $target.Version) {
                Write-Host "Skipping explicitly verified published version $($target.Version)."
                continue
            }
            $existing = Get-ModrinthVersion -VersionNumber $target.Version
            if ($null -ne $existing) {
                if ($Resume) {
                    if ($IncludeGitHub) { Assert-CropXPVersion $target $existing }
                    Write-Host "Skipping existing verified version $($target.Version)."
                    continue
                }
                throw "Version $($target.Version) already exists; refusing to upload a duplicate."
            }
            if ($IncludeGitHub) {
                $jar = Join-Path $bundleDir $target.FileName
                if ((Get-FileHash -LiteralPath $jar -Algorithm SHA512).Hash -ne $target.Sha512) {
                    throw "Bundle changed before upload for $($target.Version)."
                }
            }
            Invoke-CropXPGradle -Arguments ($bundleArgs + @(
                ":$($target.Project):modrinth",
                "-Pmodrinth_project_id=$ProjectId",
                "-PmodrinthChangelogFile=$ChangelogFile",
                "-Pmod_base_version=$ReleaseVersion",
                '--no-daemon'
            )) -Modern:$target.Modern
            $uploaded = Wait-ModrinthVersion -VersionNumber $target.Version
            if ($null -eq $uploaded) {
                throw "Modrinth did not return $($target.Version) after waiting 60 seconds for upload propagation."
            }
            if ($IncludeGitHub) { Assert-CropXPVersion $target $uploaded }
            Write-Host "Verified $($target.Version) on Modrinth."
        }
        if ($IncludeGitHub) {
            $files = @(New-CropXPBundle $PSScriptRoot $ReleaseVersion $targets -Reuse)
            foreach ($target in $targets) {
                Assert-CropXPVersion $target (Get-ModrinthVersion -VersionNumber $target.Version)
            }
            Publish-CropXPGitHub $commit $ReleaseVersion $files $ChangelogFile
        }
    }
} catch {
    if ($PrepareOnly) { throw }
    Write-Host "Publishing failed: $($_.Exception.Message)" -ForegroundColor Red
    try {
        $partial = @($targets | ForEach-Object {
            Get-ModrinthVersion -VersionNumber $_.Version
        } | Where-Object { $null -ne $_ } | Select-Object version_number, id, date_published)
        if ($partial) {
            Write-Host "CropXP $ReleaseVersion versions currently visible on Modrinth:"
            $partial | Format-Table -AutoSize
        } else {
            Write-Host "No CropXP $ReleaseVersion versions are currently visible on Modrinth."
        }
    } catch {
        Write-Warning 'Could not query the final partial publication state.'
    }
    exit 1
} finally {
    $env:MODRINTH_TOKEN = $previousToken
    if ($usedTemporaryToken -and (Test-Path -LiteralPath $TokenFile -PathType Leaf)) {
        Remove-Item -LiteralPath $TokenFile -Force
        Write-Host 'Deleted the temporary Modrinth PAT file.'
    }
}
