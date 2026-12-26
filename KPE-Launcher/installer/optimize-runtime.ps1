param(
    [Parameter(Mandatory=$false)]
    [switch]$PreJlink,
    [Parameter(Mandatory=$false)]
    [switch]$PostJlink
)

$ErrorActionPreference = "Continue"
Add-Type -AssemblyName System.IO.Compression
Add-Type -AssemblyName System.IO.Compression.FileSystem

$RepoRoot = Split-Path -Parent $PSScriptRoot
$ModulesDir = Join-Path $RepoRoot "target\modules"
$JfxNativesDir = Join-Path $RepoRoot "target\jfx-natives"
$RuntimeDir = Join-Path $RepoRoot "target\runtime"

# Essential JavaFX native DLLs (excludes 4.5 MB d3dcompiler_47.dll, prism_es2.dll, and duplicate MSVC/UCRT DLLs)
$NeededJfxDlls = @(
    "glass.dll",
    "javafx_font.dll",
    "javafx_iio.dll",
    "prism_common.dll",
    "prism_d3d.dll",
    "prism_sw.dll",
    "decora_sse.dll",
    "concrt140.dll"
)

if ($PreJlink) {
    if (Test-Path -LiteralPath $JfxNativesDir) {
        Remove-Item -LiteralPath $JfxNativesDir -Recurse -Force
    }
    New-Item -ItemType Directory -Path $JfxNativesDir -Force | Out-Null

    # Remove empty 300-byte OpenJFX aggregator marker JARs (and 64-bit -win.jar if building 32-bit -win-x86.jar) so jlink never sees duplicate modules
    $HasX86Jfx = @(Get-ChildItem -Path $ModulesDir -Filter "javafx-*-win-x86.jar" -File -ErrorAction SilentlyContinue).Count -gt 0
    Get-ChildItem -Path $ModulesDir -Filter "javafx-*.jar" -File -ErrorAction SilentlyContinue | ForEach-Object {
        if ($_.Length -lt 2048) {
            Remove-Item -LiteralPath $_.FullName -Force -ErrorAction SilentlyContinue
        } elseif ($HasX86Jfx -and $_.Name.EndsWith("-win.jar", [System.StringComparison]::OrdinalIgnoreCase)) {
            Remove-Item -LiteralPath $_.FullName -Force -ErrorAction SilentlyContinue
        }
    }

    Get-ChildItem -Path $ModulesDir -Filter "javafx-*.jar" -File -ErrorAction SilentlyContinue | ForEach-Object {
        $JarPath = $_.FullName
        $Zip = [System.IO.Compression.ZipFile]::Open($JarPath, [System.IO.Compression.ZipArchiveMode]::Update)
        try {
            $EntriesToDelete = New-Object System.Collections.Generic.List[System.IO.Compression.ZipArchiveEntry]
            foreach ($Entry in $Zip.Entries) {
                $Name = $Entry.Name
                if ($Name.EndsWith(".dll", [System.StringComparison]::OrdinalIgnoreCase)) {
                    if ($NeededJfxDlls -contains $Name.ToLowerInvariant()) {
                        $DestFile = Join-Path $JfxNativesDir $Name
                        [System.IO.Compression.ZipFileExtensions]::ExtractToFile($Entry, $DestFile, $true)
                    }
                    $EntriesToDelete.Add($Entry)
                } elseif ($Entry.FullName.StartsWith("META-INF/maven/", [System.StringComparison]::OrdinalIgnoreCase)) {
                    $EntriesToDelete.Add($Entry)
                }
            }
            foreach ($Entry in $EntriesToDelete) {
                $Entry.Delete()
            }
        } finally {
            $Zip.Dispose()
        }
    }
    exit 0
}

if ($PostJlink) {
    $BinDir = Join-Path $RuntimeDir "bin"
    $LibDir = Join-Path $RuntimeDir "lib"
    $ConfDir = Join-Path $RuntimeDir "conf"
    $LegalDir = Join-Path $RuntimeDir "legal"

    # Copy deduplicated JavaFX native DLLs directly into target\runtime\bin so JavaFX never extracts to ~/.openjfx/cache
    if (Test-Path -LiteralPath $JfxNativesDir) {
        Get-ChildItem -Path $JfxNativesDir -Filter "*.dll" -File | ForEach-Object {
            Copy-Item -LiteralPath $_.FullName -Destination (Join-Path $BinDir $_.Name) -Force
        }
    }

    if (Test-Path -LiteralPath $LegalDir) {
        Remove-Item -LiteralPath $LegalDir -Recurse -Force -ErrorAction SilentlyContinue
    }

    # Prune unused JDK executables and AWT/Swing/2D/JMX/debug DLLs.
    # NOTE: awt.dll is intentionally KEPT - javax.imageio.ImageIO (used to decode
    # Modrinth WebP icons via WebpSupport) loads it through Toolkit.<clinit>;
    # removing it throws UnsatisfiedLinkError "no awt in system library path" and
    # every icon silently falls back to its letter placeholder.
    $UnusedBinFiles = @(
        "java.exe", "keytool.exe", "kinit.exe", "klist.exe", "ktab.exe",
        "jabswitch.exe", "jaccessinspector.exe", "jaccesswalker.exe", "rmiregistry.exe", "jrunscript.exe",
        "fontmanager.dll", "freetype.dll", "javajpeg.dll", "lcms.dll", "mlib_image.dll",
        "prefs.dll", "management.dll", "management_ext.dll", "management_agent.dll", "instrument.dll",
        "j2pkcs11.dll", "j2pcsc.dll", "jaas.dll", "sspi_bridge.dll", "w2k_lsa_auth.dll",
        "jsound.dll", "splashscreen.dll", "jawt.dll", "rmi.dll", "dt_shmem.dll", "dt_socket.dll",
        "jdwp.dll", "javaaccessbridge.dll", "windowsaccessbridge-64.dll", "windowsaccessbridge-32.dll",
        "le.dll", "extnet.dll", "attach.dll", "saproc.dll", "syslookup.dll"
    )
    foreach ($F in $UnusedBinFiles) {
        $P = Join-Path $BinDir $F
        if (Test-Path -LiteralPath $P) {
            Remove-Item -LiteralPath $P -Force -ErrorAction SilentlyContinue
        }
    }

    # Prune unused compiler/font/debug files in lib\ and conf\
    $UnusedLibFiles = @(
        "jrt-fs.jar", "src.zip", "ct.sym", "classlist",
        "jawt.lib", "jvm.lib",
        "psfont.properties.ja", "psfontj2d.properties",
        "fontconfig.bfc", "fontconfig.properties.src"
    )
    # If 32-bit runtime has both bin\client\jvm.dll and bin\server\jvm.dll, keep client\jvm.dll and remove duplicate server\jvm.dll
    $ClientJvm = Join-Path $BinDir "client\jvm.dll"
    $ServerDir = Join-Path $BinDir "server"
    if ((Test-Path -LiteralPath $ClientJvm) -and (Test-Path -LiteralPath $ServerDir)) {
        Remove-Item -LiteralPath $ServerDir -Recurse -Force -ErrorAction SilentlyContinue
    }
    foreach ($F in $UnusedLibFiles) {
        $P = Join-Path $LibDir $F
        if (Test-Path -LiteralPath $P) {
            Remove-Item -LiteralPath $P -Force -ErrorAction SilentlyContinue
        }
    }

    foreach ($F in @("sound.properties", "logging.properties", "management")) {
        $P = Join-Path $ConfDir $F
        if (Test-Path -LiteralPath $P) {
            Remove-Item -LiteralPath $P -Recurse -Force -ErrorAction SilentlyContinue
        }
    }
    exit 0
}
