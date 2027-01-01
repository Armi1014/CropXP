# Local release helpers. Keep GitHub writes out of hosted workflows.
function New-CropXPBundle {
    param([string]$Root, [string]$Version, [array]$Targets, [switch]$Reuse)

    $out = Join-Path $Root "build/releases/$Version"
    New-Item -ItemType Directory -Force -Path $out | Out-Null
    $sums = foreach ($target in $Targets) {
        $name = $target.FileName
        $jar = Join-Path $Root "$($target.Project)/build/libs/$name"
        $dest = Join-Path $out $name
        if (!$Reuse) { Copy-Item -LiteralPath $jar -Destination $dest -Force }
        $zip = [IO.Compression.ZipFile]::OpenRead($dest)
        try {
            if (!$zip.GetEntry('net/laslow/cropxp/AdminCommands.class')) {
                throw "Unexpected CropXP contents in $name"
            }
        } finally { $zip.Dispose() }
        $target.Sha512 = (Get-FileHash -LiteralPath $dest -Algorithm SHA512).Hash.ToLowerInvariant()
        $sha = (Get-FileHash -LiteralPath $dest -Algorithm SHA256).Hash.ToLowerInvariant()
        "$sha  $name"
    }
    $checksum = Join-Path $out 'SHA256SUMS.txt'
    $expected = (($sums | Sort-Object) -join "`n") + "`n"
    if ($Reuse) {
        if ([IO.File]::ReadAllText($checksum) -cne $expected) { throw 'Bundle checksum mismatch.' }
    } else {
        [IO.File]::WriteAllText($checksum, $expected, [Text.UTF8Encoding]::new($false))
    }
    $files = @($Targets | ForEach-Object {Join-Path $out $_.FileName}) + $checksum
    if (@(Get-ChildItem -LiteralPath $out -Force).Count -ne $files.Count) {
        throw "Unexpected files in $out. Inspect the directory before proceeding."
    }
    Write-Host "Prepared $($Targets.Count) JARs and SHA256SUMS.txt in $out"
    return $files
}

function Assert-CropXPVersion {
    param($Target, $Remote)
    $files = @($Remote.files)
    if ($Remote.project_id -cne 'd3lKBDnb' -or $Remote.version_type -cne 'release' -or
        $Remote.version_number -cne $Target.Version -or $Remote.status -ne 'listed' -or
        ($Remote.game_versions -join ',') -cne $Target.Minecraft -or
        ($Remote.loaders -join ',') -cne $Target.Loader -or $files.Count -ne 1 -or
        !$files[0].primary -or $files[0].filename -cne $Target.FileName -or
        !$Target.Sha512 -or $files[0].hashes.sha512 -ne $Target.Sha512) {
        throw "Modrinth metadata or SHA512 differs for $($Target.Version). No overwrite attempted."
    }
}

function Invoke-CropXPGh {
    $result = & gh @args
    if ($LASTEXITCODE) { throw 'GitHub CLI failed. Inspect the draft before retrying.' }
    return $result
}

function Assert-CropXPSource {
    param([string]$Commit, [string]$Tag)
    $repo = 'Armi1014/CropXP'
    if ($env:GITHUB_ACTIONS -or ($env:GH_HOST -and $env:GH_HOST -ne 'github.com')) {
        throw 'Use the local GitHub CLI on github.com for a combined release.'
    }
    Invoke-CropXPGh auth status --hostname github.com | Out-Null
    $login = Invoke-CropXPGh api user --hostname github.com --jq .login
    if ($login -cne 'Armi1014') { throw 'GitHub account mismatch.' }
    $head = git -C (Split-Path $PSScriptRoot) rev-parse HEAD
    if ($LASTEXITCODE -or $head -cne $Commit) { throw 'Source commit changed.' }
    $changes = git -C (Split-Path $PSScriptRoot) status --porcelain
    if ($LASTEXITCODE -or $changes) { throw 'A combined release requires a clean checkout.' }
    $main = Invoke-CropXPGh api "repos/$repo/commits/main" --jq .sha
    if ($main -cne $Commit) { throw 'HEAD must match GitHub main.' }
    $tags = Invoke-CropXPGh api "repos/$repo/git/matching-refs/tags/$Tag" --jq '.[].ref'
    if (@($tags) -contains "refs/tags/$Tag") { throw "Tag $Tag is already in use." }
    $existing = Invoke-CropXPGh api "repos/$repo/releases?per_page=100" --paginate --jq '.[].tag_name'
    if (@($existing) -contains $Tag) { throw "Release or draft $Tag already exists." }
}

function Assert-CropXPGitHubAssets {
    param($Release, [array]$Files, [string]$Commit, [string]$Tag, [bool]$Draft)
    if ($Release.author.login -cne 'Armi1014' -or $Release.tag_name -cne $Tag -or
        $Release.target_commitish -cne $Commit -or $Release.draft -ne $Draft -or
        $Release.prerelease -or $Release.assets.Count -ne $Files.Count) {
        throw 'Unexpected release metadata or file count.'
    }
    foreach ($path in $Files) {
        $asset = @($Release.assets | Where-Object name -CEQ ([IO.Path]::GetFileName($path)))
        if ($asset.Count -ne 1 -or $asset[0].state -ne 'uploaded' -or
            $asset[0].digest -ne ('sha256:' + (Get-FileHash -LiteralPath $path -Algorithm SHA256).Hash)) {
            throw "Incorrect GitHub asset for $path"
        }
    }
}

function Publish-CropXPGitHub {
    param([string]$Commit, [string]$Version, [array]$Files, [string]$Notes)
    $repo = 'Armi1014/CropXP'
    $tag = "v$Version"
    Assert-CropXPSource $Commit $tag
    Invoke-CropXPGh release create $tag --repo $repo --draft --target $Commit --title "CropXP $Version" --notes-file $Notes @Files
    $id = Invoke-CropXPGh release view $tag --repo $repo --json databaseId --jq .databaseId
    if ($id -notmatch '^\d+$') { throw 'Could not identify release draft.' }
    $draft = Invoke-CropXPGh api "repos/$repo/releases/$id" | ConvertFrom-Json
    Assert-CropXPGitHubAssets $draft $Files $Commit $tag $true
    Invoke-CropXPGh release edit $tag --repo $repo --draft=false --latest
    $published = Invoke-CropXPGh api "repos/$repo/releases/tags/$tag" | ConvertFrom-Json
    Assert-CropXPGitHubAssets $published $Files $Commit $tag $false
    $tagCommit = Invoke-CropXPGh api "repos/$repo/commits/$tag" --jq .sha
    if ($tagCommit -cne $Commit) { throw 'Published tag points at an unexpected commit.' }
}
