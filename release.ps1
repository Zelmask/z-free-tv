[CmdletBinding()]
param(
    [Parameter(Mandatory = $true)]
    [ValidateNotNullOrEmpty()]
    [string]$KeystorePath,

    [Parameter(Mandatory = $true)]
    [ValidateNotNullOrEmpty()]
    [string]$KeyAlias
)

$ErrorActionPreference = 'Stop'

function ConvertTo-PlainText {
    param([System.Security.SecureString]$SecureValue)

    $pointer = [IntPtr]::Zero
    try {
        $pointer = [Runtime.InteropServices.Marshal]::SecureStringToBSTR($SecureValue)
        [Runtime.InteropServices.Marshal]::PtrToStringBSTR($pointer)
    }
    finally {
        if ($pointer -ne [IntPtr]::Zero) {
            [Runtime.InteropServices.Marshal]::ZeroFreeBSTR($pointer)
        }
    }
}

$repoRoot = $PSScriptRoot
if (-not (Test-Path -LiteralPath $KeystorePath -PathType Leaf)) {
    throw "Keystore not found: $KeystorePath"
}
$resolvedKeystorePath = (Resolve-Path -LiteralPath $KeystorePath).Path

$javaHomeCandidates = @()
if ($env:JAVA_HOME) {
    $javaHomeCandidates += $env:JAVA_HOME
}
if ($env:ProgramFiles) {
    $javaHomeCandidates += Join-Path $env:ProgramFiles 'Android\Android Studio\jbr'
}
if ($env:LOCALAPPDATA) {
    $javaHomeCandidates += Join-Path $env:LOCALAPPDATA 'Programs\Android Studio\jbr'
}

$javaHome = $javaHomeCandidates |
    Where-Object { Test-Path -LiteralPath (Join-Path $_ 'bin\java.exe') -PathType Leaf } |
    Select-Object -First 1

if (-not $javaHome) {
    $javaCommand = Get-Command java.exe -ErrorAction SilentlyContinue
    if ($javaCommand) {
        $javaHome = Split-Path -Parent (Split-Path -Parent $javaCommand.Source)
    }
}
if (-not $javaHome) {
    throw 'Java was not found. Set JAVA_HOME or install a JDK (Android Studio JBR is supported).'
}

$sdkCandidates = @()
if ($env:ANDROID_SDK_ROOT) {
    $sdkCandidates += $env:ANDROID_SDK_ROOT
}
if ($env:ANDROID_HOME) {
    $sdkCandidates += $env:ANDROID_HOME
}
if ($env:LOCALAPPDATA) {
    $sdkCandidates += Join-Path $env:LOCALAPPDATA 'Android\Sdk'
}

$sdkRoot = $sdkCandidates |
    Where-Object { Test-Path -LiteralPath (Join-Path $_ 'build-tools') -PathType Container } |
    Select-Object -First 1
if (-not $sdkRoot) {
    throw 'Android SDK build-tools were not found. Set ANDROID_SDK_ROOT or ANDROID_HOME.'
}

$buildToolsRoot = Join-Path $sdkRoot 'build-tools'
$buildTools = Get-ChildItem -LiteralPath $buildToolsRoot -Directory |
    Where-Object {
        $_.Name -match '^\d+(\.\d+)+$' -and
        (Test-Path -LiteralPath (Join-Path $_.FullName 'zipalign.exe') -PathType Leaf) -and
        (Test-Path -LiteralPath (Join-Path $_.FullName 'apksigner.bat') -PathType Leaf)
    } |
    Sort-Object { [version]$_.Name } -Descending |
    Select-Object -First 1
if (-not $buildTools) {
    throw "No Android build-tools installation with zipalign and apksigner was found under $buildToolsRoot."
}

$zipalign = Join-Path $buildTools.FullName 'zipalign.exe'
$apksigner = Join-Path $buildTools.FullName 'apksigner.bat'
$gradleWrapper = Join-Path $repoRoot 'gradlew.bat'
$buildOutput = Join-Path $repoRoot 'app\build\outputs\apk\release'
$unsignedApk = Join-Path $buildOutput 'app-release-unsigned.apk'
$releaseDirectory = Join-Path $repoRoot 'app\release'
$releaseApk = Join-Path $releaseDirectory 'z-free-tv.apk'
$checksumFile = "$releaseApk.sha256"

$temporaryPrefix = 'z-free-tv-' + [Guid]::NewGuid().ToString('N')
$alignedApk = Join-Path $buildOutput "$temporaryPrefix-aligned.apk"
$signedApk = Join-Path $buildOutput "$temporaryPrefix-signed.apk"
$temporaryChecksum = Join-Path $buildOutput "$temporaryPrefix.sha256"
$keystorePasswordVariable = "ZFREE_TV_KS_PASS_$temporaryPrefix"
$keyPasswordVariable = "ZFREE_TV_KEY_PASS_$temporaryPrefix"
$keystorePassword = $null
$keyPassword = $null

$previousJavaHome = $env:JAVA_HOME
$previousPath = $env:Path
try {
    $env:JAVA_HOME = $javaHome
    $env:Path = "$(Join-Path $javaHome 'bin');$previousPath"

    Push-Location -LiteralPath $repoRoot
    try {
        & $gradleWrapper ':app:assembleRelease'
        if ($LASTEXITCODE -ne 0) {
            throw "Gradle release build failed with exit code $LASTEXITCODE."
        }
    }
    finally {
        Pop-Location
    }

    if (-not (Test-Path -LiteralPath $unsignedApk -PathType Leaf)) {
        throw "Unsigned release APK not found: $unsignedApk"
    }

    & $zipalign -f 4 $unsignedApk $alignedApk
    if ($LASTEXITCODE -ne 0) {
        throw "zipalign failed with exit code $LASTEXITCODE."
    }

    & $zipalign -c 4 $alignedApk
    if ($LASTEXITCODE -ne 0) {
        throw "zipalign verification failed with exit code $LASTEXITCODE."
    }

    $keystorePassword = Read-Host 'Keystore password' -AsSecureString
    $keyPassword = Read-Host 'Key password' -AsSecureString
    if ($keystorePassword.Length -eq 0 -or $keyPassword.Length -eq 0) {
        throw 'Keystore and key passwords must not be empty.'
    }

    try {
        [Environment]::SetEnvironmentVariable(
            $keystorePasswordVariable,
            (ConvertTo-PlainText $keystorePassword),
            'Process'
        )
        [Environment]::SetEnvironmentVariable(
            $keyPasswordVariable,
            (ConvertTo-PlainText $keyPassword),
            'Process'
        )

        & $apksigner sign `
            --ks $resolvedKeystorePath `
            --ks-key-alias $KeyAlias `
            --ks-pass "env:$keystorePasswordVariable" `
            --key-pass "env:$keyPasswordVariable" `
            --out $signedApk `
            $alignedApk
        if ($LASTEXITCODE -ne 0) {
            throw "APK signing failed with exit code $LASTEXITCODE."
        }
    }
    finally {
        [Environment]::SetEnvironmentVariable($keystorePasswordVariable, $null, 'Process')
        [Environment]::SetEnvironmentVariable($keyPasswordVariable, $null, 'Process')
    }

    & $apksigner verify --verbose $signedApk
    if ($LASTEXITCODE -ne 0) {
        throw "APK signature verification failed with exit code $LASTEXITCODE."
    }

    $hash = (Get-FileHash -LiteralPath $signedApk -Algorithm SHA256).Hash.ToLowerInvariant()
    $checksumLine = "$hash  z-free-tv.apk"
    [System.IO.File]::WriteAllText(
        $temporaryChecksum,
        $checksumLine + [Environment]::NewLine,
        [System.Text.Encoding]::ASCII
    )

    New-Item -ItemType Directory -Path $releaseDirectory -Force | Out-Null
    Move-Item -LiteralPath $signedApk -Destination $releaseApk -Force
    Move-Item -LiteralPath $temporaryChecksum -Destination $checksumFile -Force

    Write-Host "Release APK: $releaseApk"
    Write-Host "SHA-256 file: $checksumFile"
    Write-Host "SHA-256: $hash"
}
finally {
    foreach ($temporaryFile in @($alignedApk, $signedApk, $temporaryChecksum)) {
        if (Test-Path -LiteralPath $temporaryFile -PathType Leaf) {
            Remove-Item -LiteralPath $temporaryFile -Force -ErrorAction SilentlyContinue
        }
    }
    [Environment]::SetEnvironmentVariable($keystorePasswordVariable, $null, 'Process')
    [Environment]::SetEnvironmentVariable($keyPasswordVariable, $null, 'Process')
    if ($null -ne $keystorePassword) {
        $keystorePassword.Dispose()
    }
    if ($null -ne $keyPassword) {
        $keyPassword.Dispose()
    }
    $env:JAVA_HOME = $previousJavaHome
    $env:Path = $previousPath
}
