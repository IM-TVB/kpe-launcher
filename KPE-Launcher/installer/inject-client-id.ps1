param(
    [Parameter(Mandatory=$false)]
    [switch]$Reset
)

$ErrorActionPreference = "Stop"
$RepoRoot = Split-Path -Parent $PSScriptRoot
$AuthJava = Join-Path $RepoRoot "src\main\java\site\kpeclub\launcher\auth\MicrosoftAuth.java"

function Set-ObfuscatedCid([string]$TargetUuid) {
    $Hex = $TargetUuid.Replace("-", "").ToLowerInvariant()
    $Identity = "site.kpeclub.launcher|site.kpeclub.launcher.auth.MicrosoftAuth|http://127.0.0.1:43110/callback|KPE-CID-V2|KPE-GUARD-V222|JAVA_TOOL_OPTIONS|_JAVA_OPTIONS|JDK_JAVA_OPTIONS|--patch-module|-javaagent:|-agentlib:|-agentpath:|-djavax.net.ssl.truststore|HmacSHA256|site.kpeclub.launcher"
    $H = [System.Text.Encoding]::UTF8.GetBytes($Identity)
    $Sha256 = [System.Security.Cryptography.SHA256]::Create()

    for ($r = 0; $r -lt 1024; $r++) {
        $Buf = New-Object byte[] ($H.Length + 4)
        [Array]::Copy($H, 0, $Buf, 0, $H.Length)
        $Buf[$H.Length]     = [byte](($r -shr 24) -band 0xFF)
        $Buf[$H.Length + 1] = [byte](($r -shr 16) -band 0xFF)
        $Buf[$H.Length + 2] = [byte](($r -shr 8) -band 0xFF)
        $Buf[$H.Length + 3] = [byte]($r -band 0xFF)
        $H = $Sha256.ComputeHash($Buf)
    }

    $ObfLiterals = New-Object System.Collections.Generic.List[string]
    for ($i = 0; $i -lt 16; $i++) {
        $RawByte = [Convert]::ToByte($Hex.Substring($i * 2, 2), 16)
        $Salt = (($i * 53) + 0xA7) -band 0xFF
        $ObfByte = ($RawByte -bxor $H[$i] -bxor $Salt) -band 0xFF
        $ObfLiterals.Add(("(byte) 0x{0:x2}" -f $ObfByte))
    }

    $Row1 = "            " + ($ObfLiterals[0..3] -join ", ") + ","
    $Row2 = "            " + ($ObfLiterals[4..7] -join ", ") + ","
    $Row3 = "            " + ($ObfLiterals[8..11] -join ", ") + ","
    $Row4 = "            " + ($ObfLiterals[12..15] -join ", ")

    $NewArrayBlock = @(
        "    private static final byte[] OBFUSCATED_CID = {",
        $Row1,
        $Row2,
        $Row3,
        $Row4,
        "    };"
    ) -join "`r`n"

    $JavaContent = [System.IO.File]::ReadAllText($AuthJava, [System.Text.Encoding]::UTF8)
    $Pattern = "(?s)\s*private static final byte\[\] OBFUSCATED_CID = \{.*?\};"
    $UpdatedContent = [System.Text.RegularExpressions.Regex]::Replace($JavaContent, $Pattern, "`r`n" + $NewArrayBlock)
    [System.IO.File]::WriteAllText($AuthJava, $UpdatedContent, (New-Object System.Text.UTF8Encoding($false)))
}

if ($Reset) {
    Set-ObfuscatedCid "00000000-0000-0000-0000-000000000000"
    Write-Host "[ClientID] Cleaned MicrosoftAuth.java to zero placeholder for public Git push."
    exit 0
}

$ClientId = $env:KPE_CLIENT_ID
$CandidateEnvFiles = @(
    (Join-Path $RepoRoot ".env"),
    (Join-Path (Split-Path -Parent $RepoRoot) ".env"),
    (Join-Path (Split-Path -Parent (Split-Path -Parent $RepoRoot)) ".env")
)

foreach ($EnvFile in $CandidateEnvFiles) {
    if ($ClientId) { break }
    if (Test-Path -LiteralPath $EnvFile) {
        foreach ($Line in (Get-Content -LiteralPath $EnvFile)) {
            $Trimmed = $Line.Trim()
            if (-not $Trimmed -or $Trimmed.StartsWith("#")) { continue }
            if ($Trimmed -match "^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}$") {
                if ($Trimmed -ne "00000000-0000-0000-0000-000000000000") {
                    $ClientId = $Trimmed
                    break
                }
            }
            if ($Trimmed.Contains("=")) {
                $Parts = $Trimmed.Split("=", 2)
                $Key = $Parts[0].Trim()
                $Val = $Parts[1].Trim().Trim('"').Trim("'")
                if (($Key -eq "KPE_CLIENT_ID" -or $Key -eq "CLIENT_ID") -and $Val -and $Val -ne "00000000-0000-0000-0000-000000000000") {
                    $ClientId = $Val
                    break
                }
            }
        }
    }
}

if (-not $ClientId -or $ClientId -eq "00000000-0000-0000-0000-000000000000") {
    # Keep the built-in obfuscated Client ID in MicrosoftAuth.java
    exit 0
}

if ($ClientId -notmatch "^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}$") {
    Write-Error "Invalid KPE_CLIENT_ID in .env: '$ClientId'. Must be a 36-character UUID (xxxxxxxx-xxxx-xxxx-xxxx-xxxxxxxxxxxx)."
    exit 1
}

Set-ObfuscatedCid $ClientId
Write-Host "[ClientID] Loaded custom KPE_CLIENT_ID from .env (SHA-256 identity-bound XOR)."
