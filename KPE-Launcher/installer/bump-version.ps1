param([string]$NewVersion)

$ErrorActionPreference = "Stop"
$Root = Split-Path -Parent $PSScriptRoot
$Utf8 = New-Object System.Text.UTF8Encoding($false)

# Files that contain the launcher version. Add new ones here.
$Files = @(
    "pom.xml",
    "KPEClubLauncher.iss",
    "build-win64.bat",
    "build-win32.bat",
    "src/main/java/site/kpeclub/launcher/download/LauncherUpdater.java",
    "src/main/resources/fxml/main.fxml",
    "README.md",
    "SECURITY.md",
    "PRIVACY.md"
)

function Read-Text($rel) {
    # GetString keeps a BOM if the file has one, so it is written back unchanged.
    $Utf8.GetString([IO.File]::ReadAllBytes((Join-Path $Root $rel)))
}

# pom.xml holds the current version
if ((Read-Text "pom.xml") -notmatch '<artifactId>launcher</artifactId>\s*<version>(\d+\.\d+\.\d+)</version>') {
    Write-Host "ERROR: could not read the current version from pom.xml"; exit 1
}
$Old = $Matches[1]
$v = [version]$Old
$Next = "{0}.{1}.{2}" -f $v.Major, $v.Minor, ($v.Build + 1)

if (-not $NewVersion) {
    Write-Host "Current version: $Old"
    $NewVersion = Read-Host "New version [$Next]"
    if (-not $NewVersion) { $NewVersion = $Next }
}
if ($NewVersion -notmatch '^\d+\.\d+\.\d+$') { Write-Host "ERROR: use the format X.Y.Z"; exit 1 }
if ([version]$NewVersion -le $v) { Write-Host "ERROR: $NewVersion is not higher than $Old"; exit 1 }

# Read and change everything first, so a missing file stops the tool before any write
$Pattern = '(?<![\d.])' + [regex]::Escape($Old) + '(?!\d)'
$Changes = @{}
foreach ($f in $Files) {
    $text = Read-Text $f
    if ($text -match $Pattern) { $Changes[$f] = $text -replace $Pattern, $NewVersion }
    else { Write-Host "WARNING: $Old not found in $f" }
}

$log = Read-Text "update.md"
$entry = "## KPE Launcher v$NewVersion ($(Get-Date -Format 'yyyy-MM-dd'))`r`n`r`n* TODO: describe the changes.`r`n`r`n"
$at = $log.IndexOf("## KPE Launcher v")
if ($at -lt 0) { $at = $log.Length }
$Changes["update.md"] = $log.Insert($at, $entry)

foreach ($f in $Changes.Keys) {
    [IO.File]::WriteAllText((Join-Path $Root $f), $Changes[$f], $Utf8)
    Write-Host "  updated $f"
}
Write-Host "Done: $Old -> $NewVersion. Now edit the TODO line in update.md."
