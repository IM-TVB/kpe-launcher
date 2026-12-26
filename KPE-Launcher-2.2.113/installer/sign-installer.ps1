param(
    [Parameter(Mandatory=$false)]
    [string]$InstallerExe = "",
    [Parameter(Mandatory=$false)]
    [switch]$PrepareCertOnly
)

$ErrorActionPreference = "Continue"
$RepoRoot = Split-Path -Parent $PSScriptRoot
$CertOutput = Join-Path $PSScriptRoot "KPEClub-Publisher.cer"
$CustomPfx = if ($env:KPE_PFX_PATH) { $env:KPE_PFX_PATH } else { Join-Path $PSScriptRoot "kpeclub.pfx" }

function Wait-FileUnlock {
    param(
        [Parameter(Mandatory=$true)][string]$Path,
        [int]$MaxAttempts = 60,
        [int]$DelayMs = 500
    )
    for ($i = 1; $i -le $MaxAttempts; $i++) {
        try {
            $fs = [System.IO.File]::Open(
                $Path,
                [System.IO.FileMode]::Open,
                [System.IO.FileAccess]::ReadWrite,
                [System.IO.FileShare]::None
            )
            $fs.Close()
            $fs.Dispose()
            return $true
        } catch {
            if ($i -eq 1) {
                Write-Host "[Sign] Waiting for antivirus/Windows lock to release $(Split-Path -Leaf $Path)..."
            }
            Start-Sleep -Milliseconds $DelayMs
        }
    }
    return $false
}

# Remove Mark-of-the-Web (Zone.Identifier) from project scripts/sources during cert prep
if ($PrepareCertOnly) {
    Get-ChildItem -Path $RepoRoot -Recurse -File -ErrorAction SilentlyContinue |
        Where-Object { $_.FullName -notmatch '\\(target|Output|\.mvn)\\' } |
        ForEach-Object {
            Unblock-File -LiteralPath $_.FullName -ErrorAction SilentlyContinue
        }
}

$SignCert = $null

if (Test-Path -LiteralPath $CustomPfx) {
    Write-Host "Using commercial code-signing certificate: $CustomPfx"
    if ($env:KPE_PFX_PASSWORD) {
        $SecPass = ConvertTo-SecureString $env:KPE_PFX_PASSWORD -AsPlainText -Force
        $SignCert = Get-PfxCertificate -FilePath $CustomPfx -Password $SecPass
    } else {
        $SignCert = Get-PfxCertificate -FilePath $CustomPfx
    }
} else {
    $Subject = "CN=KPE Club, O=KPE Club, C=KH"
    $SignCert = Get-ChildItem Cert:\CurrentUser\My -CodeSigningCert -ErrorAction SilentlyContinue |
        Where-Object { $_.Subject -eq $Subject -and $_.NotAfter -gt (Get-Date) } |
        Select-Object -First 1

    if (-not $SignCert) {
        Write-Host "Generating KPE Club Authenticode Publisher Certificate ($Subject)..."
        $SignCert = New-SelfSignedCertificate `
            -Subject $Subject `
            -FriendlyName "KPE Club Official Publisher" `
            -Type CodeSigningCert `
            -KeyUsage DigitalSignature `
            -KeyAlgorithm RSA `
            -KeyLength 2048 `
            -HashAlgorithm SHA256 `
            -CertStoreLocation "Cert:\CurrentUser\My" `
            -NotAfter (Get-Date).AddYears(5)
    }

    if ($SignCert) {
        Export-Certificate -Cert $SignCert -FilePath $CertOutput -Force | Out-Null
        # Trust in CurrentUser Root and TrustedPublisher so Windows recognizes "KPE Club" as a verified publisher
        Import-Certificate -FilePath $CertOutput -CertStoreLocation "Cert:\CurrentUser\Root" -ErrorAction SilentlyContinue | Out-Null
        Import-Certificate -FilePath $CertOutput -CertStoreLocation "Cert:\CurrentUser\TrustedPublisher" -ErrorAction SilentlyContinue | Out-Null
    }
}

if ($SignCert -and $SignCert.Thumbprint) {
    $UpdaterJava = Join-Path $RepoRoot "src\main\java\site\kpeclub\launcher\download\LauncherUpdater.java"
    if (Test-Path -LiteralPath $UpdaterJava) {
        $Thumb = $SignCert.Thumbprint.Replace(" ", "").ToUpperInvariant()
        $Content = [System.IO.File]::ReadAllText($UpdaterJava, [System.Text.Encoding]::UTF8)
        $Updated = [System.Text.RegularExpressions.Regex]::Replace(
            $Content,
            'private static final String PINNED_CERT_THUMBPRINT = "[0-9A-Fa-f]{40}";',
            ('private static final String PINNED_CERT_THUMBPRINT = "' + $Thumb + '";')
        )
        [System.IO.File]::WriteAllText($UpdaterJava, $Updated, (New-Object System.Text.UTF8Encoding($false)))
        Write-Host "[Sign] Pinned certificate thumbprint $Thumb in LauncherUpdater.java"
    }
}

if ($PrepareCertOnly) {
    exit 0
}

if (-not $InstallerExe -or -not (Test-Path -LiteralPath $InstallerExe)) {
    Write-Error "[Sign] Installer executable not found: $InstallerExe"
    exit 1
}
if (-not $SignCert) {
    Write-Error "[Sign] No code-signing certificate available."
    exit 1
}

Unblock-File -LiteralPath $InstallerExe -ErrorAction SilentlyContinue
Write-Host "Signing $InstallerExe with publisher 'KPE Club'..."

$SigResult = $null
$MaxSignRetries = 6
for ($attempt = 1; $attempt -le $MaxSignRetries; $attempt++) {
    $unlocked = Wait-FileUnlock -Path $InstallerExe -MaxAttempts 60 -DelayMs 500
    if (-not $unlocked) {
        Write-Warning "[Sign] File still locked after waiting (attempt $attempt/$MaxSignRetries)..."
        Start-Sleep -Seconds 2
        continue
    }

    try {
        $SigResult = Set-AuthenticodeSignature -FilePath $InstallerExe -Certificate $SignCert -HashAlgorithm SHA256 -TimestampServer "http://timestamp.digicert.com" -ErrorAction Stop
        if ($SigResult -and $SigResult.SignerCertificate -and $SigResult.Status -ne "NotSigned") {
            break
        }
    } catch {
        Write-Host "[Sign] Timestamped signing attempt $attempt/$MaxSignRetries failed: $($_.Exception.Message)"
    }

    # Wait briefly in case AV re-locked the file, then retry without remote timestamp
    $null = Wait-FileUnlock -Path $InstallerExe -MaxAttempts 20 -DelayMs 500
    try {
        $SigResult = Set-AuthenticodeSignature -FilePath $InstallerExe -Certificate $SignCert -HashAlgorithm SHA256 -ErrorAction Stop
        if ($SigResult -and $SigResult.SignerCertificate -and $SigResult.Status -ne "NotSigned") {
            break
        }
    } catch {
        Write-Host "[Sign] Local signing attempt $attempt/$MaxSignRetries failed: $($_.Exception.Message)"
    }

    if ($attempt -lt $MaxSignRetries) {
        Start-Sleep -Milliseconds 1500
    }
}

if (-not $SigResult -or -not $SigResult.SignerCertificate -or $SigResult.Status -eq "NotSigned") {
    Write-Error "[Sign] FAILED to sign $InstallerExe after $MaxSignRetries attempts (file may still be locked by antivirus or another process)."
    exit 1
}

Write-Host "Signature Status: $($SigResult.Status) ($($SigResult.SignerCertificate.Subject))"
exit 0
