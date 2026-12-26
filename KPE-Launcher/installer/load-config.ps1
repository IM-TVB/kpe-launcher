# Reads build settings from .env and generates:
#   src\main\resources\kpe-config.properties   (baked into the launcher jar)
#   installer\app-config.iss                   (website URL for the installer)
# Values are read at BUILD time only. Nothing here is read by the running launcher from disk.
$ErrorActionPreference = "Stop"
$RepoRoot = Split-Path -Parent $PSScriptRoot
$PropsFile = Join-Path $RepoRoot "src\main\resources\kpe-config.properties"
$IssFile   = Join-Path $PSScriptRoot "app-config.iss"
$Keys = @("KPE_WEBSITE_URL", "KPE_UPDATE_MANIFEST_URL", "KPE_UPDATE_HOSTS", "KPE_SIGNING_THUMBPRINT")

$Values = @{}
$EnvFiles = @(
    (Join-Path $RepoRoot ".env"),
    (Join-Path (Split-Path -Parent $RepoRoot) ".env"),
    (Join-Path (Split-Path -Parent (Split-Path -Parent $RepoRoot)) ".env")
)
foreach ($EnvFile in $EnvFiles) {
    if (-not (Test-Path -LiteralPath $EnvFile)) { continue }
    foreach ($Line in (Get-Content -LiteralPath $EnvFile)) {
        $T = $Line.Trim()
        if (-not $T -or $T.StartsWith("#") -or -not $T.Contains("=")) { continue }
        $Parts = $T.Split("=", 2)
        $K = $Parts[0].Trim()
        $V = $Parts[1].Trim().Trim('"').Trim("'")
        if ($Keys -contains $K -and $V -and -not $Values.ContainsKey($K)) { $Values[$K] = $V }
    }
}
# A real environment variable wins over .env
foreach ($K in $Keys) {
    $E = [Environment]::GetEnvironmentVariable($K)
    if ($E) { $Values[$K] = $E.Trim() }
}

function Fail([string]$Msg) { Write-Error "[Config] $Msg"; exit 1 }
foreach ($K in @("KPE_WEBSITE_URL", "KPE_UPDATE_MANIFEST_URL")) {
    if ($Values.ContainsKey($K) -and $Values[$K] -notmatch '^https://[A-Za-z0-9.-]+(:\d+)?(/\S*)?$') {
        Fail "$K must start with https:// (got '$($Values[$K])')."
    }
}
if ($Values.ContainsKey("KPE_SIGNING_THUMBPRINT")) {
    $Values["KPE_SIGNING_THUMBPRINT"] = $Values["KPE_SIGNING_THUMBPRINT"].Replace(" ", "").ToUpperInvariant()
    if ($Values["KPE_SIGNING_THUMBPRINT"] -notmatch '^[0-9A-F]{40}$') { Fail "KPE_SIGNING_THUMBPRINT must be 40 hex characters." }
}
if ($Values.ContainsKey("KPE_UPDATE_HOSTS")) {
    foreach ($H in $Values["KPE_UPDATE_HOSTS"].Split(",")) {
        if ($H.Trim() -notmatch '^[A-Za-z0-9]([A-Za-z0-9.-]*[A-Za-z0-9])?\.[A-Za-z]{2,}$') { Fail "KPE_UPDATE_HOSTS has an invalid domain: '$($H.Trim())'." }
    }
}

if ($Values.Count -eq 0) {
    Remove-Item -LiteralPath $PropsFile, $IssFile -Force -ErrorAction SilentlyContinue
    Write-Host "[Config] No settings in .env - using built-in defaults."
    exit 0
}

$Utf8 = New-Object System.Text.UTF8Encoding($false)
$Lines = foreach ($K in $Keys) { if ($Values.ContainsKey($K)) { "$K=$($Values[$K])" } }
[System.IO.File]::WriteAllText($PropsFile, (($Lines -join "`n") + "`n"), $Utf8)

if ($Values.ContainsKey("KPE_WEBSITE_URL")) {
    [System.IO.File]::WriteAllText($IssFile, "#define MyAppURL `"$($Values['KPE_WEBSITE_URL'])`"`r`n", $Utf8)
} else {
    Remove-Item -LiteralPath $IssFile -Force -ErrorAction SilentlyContinue
}
Write-Host "[Config] Loaded $($Values.Count) setting(s) from .env."
