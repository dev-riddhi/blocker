<#
.SYNOPSIS
    Builds, installs, and launches the Blocker Android App on a selected ADB device.
.EXAMPLE
    .\run.ps1
    .\run.ps1 -BuildType release
    .\run.ps1 -BuildType debug -DeviceSerial emulator-5554
#>
param(
    [ValidateSet("debug", "release")]
    [string]$BuildType,

    [string]$DeviceSerial
)

$ErrorActionPreference = "Stop"

# Helper function to find ADB executable automatically
function Get-AdbExecutable {
    $cmd = Get-Command adb -ErrorAction SilentlyContinue
    if ($cmd) { return "adb" }

    $candidates = @(
        "$env:ANDROID_HOME\platform-tools\adb.exe",
        "$env:ANDROID_SDK_ROOT\platform-tools\adb.exe",
        "$env:LOCALAPPDATA\Android\Sdk\platform-tools\adb.exe",
        "C:\Users\Riddhi Raman Sarkar\AppData\Local\Android\Sdk\platform-tools\adb.exe"
    )
    foreach ($path in $candidates) {
        if ($path -and (Test-Path $path)) {
            return $path
        }
    }
    return "adb"
}

$adb = Get-AdbExecutable

# 0. Build Rust JNI .so libraries
if (Test-Path "rust-adblock-jni") {
    if (-not $env:ANDROID_NDK_HOME) {
        $sdkRoots = @($env:ANDROID_HOME, $env:ANDROID_SDK_ROOT, "C:\Sdks\Android", "$env:LOCALAPPDATA\Android\Sdk", "C:\Users\Riddhi Raman Sarkar\AppData\Local\Android\Sdk")
        if (Test-Path "local.properties") {
            $sdkLine = Get-Content "local.properties" | Where-Object { $_ -match "^sdk\.dir=" } | Select-Object -First 1
            if ($sdkLine) {
                $propSdk = ($sdkLine -replace "^sdk\.dir=", "") -replace "\\\\", "\" -replace "\\:", ":"
                $sdkRoots = @($propSdk) + $sdkRoots
            }
        }
        foreach ($sdk in $sdkRoots) {
            if ($sdk -and (Test-Path "$sdk\ndk")) {
                $ndkDir = Get-ChildItem "$sdk\ndk" -Directory | Sort-Object Name -Descending | Select-Object -First 1
                if ($ndkDir) {
                    $env:ANDROID_NDK_HOME = $ndkDir.FullName
                    break
                }
            }
        }
    }
    Write-Host "`n[+] Building Rust JNI (.so) libraries..." -ForegroundColor Cyan
    Push-Location "rust-adblock-jni"
    try {
        cargo ndk -t arm64-v8a -t armeabi-v7a -t x86_64 -o ..\app\src\main\jniLibs build --release
    } finally {
        Pop-Location
    }
}

# 1. Discover ADB Devices
Write-Host "`n[+] Querying connected ADB devices..." -ForegroundColor Cyan
$rawDevices = & $adb devices | Select-String -Pattern "\tdevice$"
$devices = @()
foreach ($line in $rawDevices) {
    $serial = ($line.Line -split '\t')[0].Trim()
    if ($serial) {
        $devices += $serial
    }
}

if ($devices.Count -eq 0) {
    Write-Host "[!] Error: No ADB devices or emulators connected." -ForegroundColor Red
    Write-Host "    Please connect a device via USB/Wi-Fi or start an emulator and try again.`n" -ForegroundColor Yellow
    exit 1
}

# 2. Select Device
$selectedDevice = ""
if ($DeviceSerial -and ($devices -contains $DeviceSerial)) {
    $selectedDevice = $DeviceSerial
} elseif ($devices.Count -eq 1) {
    $selectedDevice = $devices[0]
    Write-Host "[*] Auto-selected single device: $selectedDevice" -ForegroundColor Green
} else {
    Write-Host "`nMultiple ADB devices detected:" -ForegroundColor Yellow
    for ($i = 0; $i -lt $devices.Count; $i++) {
        Write-Host "  [$($i + 1)] $($devices[$i])"
    }
    $choice = Read-Host "`nSelect device number [1-$($devices.Count)]"
    $index = [int]$choice - 1
    if ($index -ge 0 -and $index -lt $devices.Count) {
        $selectedDevice = $devices[$index]
    } else {
        Write-Host "[!] Invalid selection. Aborting." -ForegroundColor Red
        exit 1
    }
}

# 3. Select Build Type
if (-not $BuildType) {
    Write-Host "`nSelect Build Type:" -ForegroundColor Yellow
    Write-Host "  [1] Debug (default)"
    Write-Host "  [2] Release"
    $buildChoice = Read-Host "`nSelect build type [1/2] (Default: 1)"
    if ($buildChoice -eq "2" -or $buildChoice -like "*release*") {
        $BuildType = "release"
    } else {
        $BuildType = "debug"
    }
}

Write-Host "`n[+] Selected Target Device: $selectedDevice" -ForegroundColor Green
Write-Host "[+] Selected Build Type:    $BuildType" -ForegroundColor Green

# 4. Build App
Write-Host "`n[+] Building APK via Gradle ($BuildType)..." -ForegroundColor Cyan
if ($BuildType -eq "release") {
    & .\gradlew.bat app:assembleRelease
    $apkPath = "app\build\outputs\apk\release\app-release.apk"
} else {
    & .\gradlew.bat app:assembleDebug
    $apkPath = "app\build\outputs\apk\debug\app-debug.apk"
}

if (-not (Test-Path $apkPath)) {
    Write-Host "[!] Build failed or APK not found at $apkPath" -ForegroundColor Red
    exit 1
}

# 5. Install APK
Write-Host "`n[+] Installing APK to device ($selectedDevice)..." -ForegroundColor Cyan
& $adb -s $selectedDevice install -r -t -d $apkPath
if ($LASTEXITCODE -ne 0) {
    Write-Host "[!] APK Installation failed." -ForegroundColor Red
    exit 1
}

# 6. Launch App
Write-Host "`n[+] Launching MainActivity on $selectedDevice..." -ForegroundColor Green
& $adb -s $selectedDevice shell am start -n com.riddhiramansarkar.appstore.blocker.com/.MainActivity

Write-Host "`n[✓] App successfully launched!`n" -ForegroundColor Green
