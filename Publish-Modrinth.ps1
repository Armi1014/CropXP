[CmdletBinding()]
param(
    [Parameter(Mandatory)]
    [ValidatePattern('^\d+\.\d+\.\d+(?:[-+][0-9A-Za-z.-]+)?$')]
    [string]$ReleaseVersion,
    [string]$ProjectId = 'agricultureplus',
    [string]$ChangelogFile = (Join-Path $PSScriptRoot 'MODRINTH_CHANGELOG.md'),
    [string]$TokenFile = (Join-Path $env:USERPROFILE '.codex\modrinth-token.tmp'),
    [string]$PermanentTokenFile = (Join-Path $env:USERPROFILE '.codex\modrinth-token.dpapi'),
    [switch]$DryRun,
    [switch]$Resume,
    [string[]]$VerifiedPublishedVersion = @()
)

$ErrorActionPreference = 'Stop'
$userAgent = "CropXP-development/$ReleaseVersion"
$previousToken = $env:MODRINTH_TOKEN

$targets = @(
    [pscustomobject]@{ Project = 'fabric_1_21'; Version = "$ReleaseVersion-fabric-1.21"; Modern = $false },
    [pscustomobject]@{ Project = 'fabric_1_20_1'; Version = "$ReleaseVersion-fabric-1.20.1"; Modern = $false },
    [pscustomobject]@{ Project = 'fabric_1_21_1'; Version = "$ReleaseVersion-fabric-1.21.1"; Modern = $false },
    [pscustomobject]@{ Project = 'fabric_1_21_11'; Version = "$ReleaseVersion-fabric-1.21.11"; Modern = $false },
    [pscustomobject]@{ Project = 'forge_1_20_1'; Version = "$ReleaseVersion-forge-1.20.1"; Modern = $false },
    [pscustomobject]@{ Project = 'neoforge_1_21_1'; Version = "$ReleaseVersion-neoforge-1.21.1"; Modern = $false },
    [pscustomobject]@{ Project = 'neoforge_1_21_11'; Version = "$ReleaseVersion-neoforge-1.21.11"; Modern = $false },
    [pscustomobject]@{ Project = 'fabric_26_2'; Version = "$ReleaseVersion-fabric-26.2"; Modern = $true },
    [pscustomobject]@{ Project = 'forge_1_21_1'; Version = "$ReleaseVersion-forge-1.21.1"; Modern = $true },
    [pscustomobject]@{ Project = 'forge_26_2'; Version = "$ReleaseVersion-forge-26.2"; Modern = $true },
    [pscustomobject]@{ Project = 'neoforge_26_2'; Version = "$ReleaseVersion-neoforge-26.2"; Modern = $true }
)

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
            & (Join-Path $PSScriptRoot 'gradlew.bat') @effectiveArguments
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
    if ([string]::IsNullOrWhiteSpace($env:MODRINTH_TOKEN)) {
        if (Test-Path -LiteralPath $TokenFile -PathType Leaf) {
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
    if ([string]::IsNullOrWhiteSpace($env:MODRINTH_TOKEN)) {
        throw 'The Modrinth PAT is empty.'
    }
    if (-not (Test-Path -LiteralPath $ChangelogFile -PathType Leaf)) {
        throw "Changelog file not found: $ChangelogFile"
    }

    Invoke-CropXPGradle -Arguments @('cleanAllTargets', 'buildAllTargets', "-Pmod_base_version=$ReleaseVersion", '--no-daemon')
    Invoke-CropXPGradle -Modern -Arguments @('clean', 'buildModernTargets', "-Pmod_base_version=$ReleaseVersion", '--no-daemon')

    foreach ($target in $targets) {
        if ($Resume -and $VerifiedPublishedVersion -contains $target.Version) {
            Write-Host "Skipping explicitly verified version $($target.Version) during resumed preflight."
            continue
        }
        $existing = Get-ModrinthVersion -VersionNumber $target.Version
        if ($null -ne $existing) {
            if ($Resume) {
                Write-Host "Skipping existing version $($target.Version) during resumed preflight."
                continue
            }
            throw "Version $($target.Version) already exists; refusing to prepare a duplicate. Use -Resume only after verifying the partial publication state."
        }
        Invoke-CropXPGradle -Arguments @(
            ":$($target.Project):modrinth",
            "-Pmodrinth_project_id=$ProjectId",
            "-PmodrinthChangelogFile=$ChangelogFile",
            "-Pmod_base_version=$ReleaseVersion",
            '-PmodrinthDebug=true',
            '--no-daemon'
        ) -Modern:$target.Modern
    }

    if ($DryRun) {
        Write-Host 'All eleven Modrinth upload payloads passed their dry-run.'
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
                    Write-Host "Skipping existing verified version $($target.Version)."
                    continue
                }
                throw "Version $($target.Version) already exists; refusing to upload a duplicate."
            }
            Invoke-CropXPGradle -Arguments @(
                ":$($target.Project):modrinth",
                "-Pmodrinth_project_id=$ProjectId",
                "-PmodrinthChangelogFile=$ChangelogFile",
                "-Pmod_base_version=$ReleaseVersion",
                '--no-daemon'
            ) -Modern:$target.Modern
            $uploaded = Wait-ModrinthVersion -VersionNumber $target.Version
            if ($null -eq $uploaded) {
                throw "Modrinth did not return $($target.Version) after waiting 60 seconds for upload propagation."
            }
            Write-Host "Verified $($target.Version) on Modrinth."
        }
    }
} catch {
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
    if (Test-Path -LiteralPath $TokenFile -PathType Leaf) {
        Remove-Item -LiteralPath $TokenFile -Force
        Write-Host 'Deleted the temporary Modrinth PAT file.'
    }
}
