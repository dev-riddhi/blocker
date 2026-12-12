#!/usr/bin/env bash
# Blocker Build, Install & Run Script (Bash)

set -e

BUILD_TYPE=""
DEVICE_SERIAL=""

# Helper function to find ADB executable automatically
get_adb() {
  if command -v adb &> /dev/null; then
    echo "adb"
  elif [ -n "$ANDROID_HOME" ] && [ -f "$ANDROID_HOME/platform-tools/adb" ]; then
    echo "$ANDROID_HOME/platform-tools/adb"
  elif [ -n "$ANDROID_SDK_ROOT" ] && [ -f "$ANDROID_SDK_ROOT/platform-tools/adb" ]; then
    echo "$ANDROID_SDK_ROOT/platform-tools/adb"
  elif [ -f "$HOME/AppData/Local/Android/Sdk/platform-tools/adb.exe" ]; then
    echo "$HOME/AppData/Local/Android/Sdk/platform-tools/adb.exe"
  elif [ -f "/c/Users/Riddhi Raman Sarkar/AppData/Local/Android/Sdk/platform-tools/adb.exe" ]; then
    echo "/c/Users/Riddhi Raman Sarkar/AppData/Local/Android/Sdk/platform-tools/adb.exe"
  else
    echo "adb"
  fi
}

ADB=$(get_adb)

# 0. Build Rust JNI .so libraries
if [ -d "rust-adblock-jni" ]; then
  if [ -z "$ANDROID_NDK_HOME" ]; then
    for sdk in "$ANDROID_HOME" "$ANDROID_SDK_ROOT" "/c/Sdks/Android" "$HOME/AppData/Local/Android/Sdk" "/c/Users/Riddhi Raman Sarkar/AppData/Local/Android/Sdk"; do
      if [ -n "$sdk" ] && [ -d "$sdk/ndk" ]; then
        ndk_dir=$(ls -1d "$sdk/ndk"/* 2>/dev/null | sort -V | tail -n 1)
        if [ -n "$ndk_dir" ]; then
          export ANDROID_NDK_HOME="$ndk_dir"
          break
        fi
      fi
    done
  fi
  echo ""
  echo "[+] Building Rust JNI (.so) libraries..."
  (cd rust-adblock-jni && cargo ndk -t arm64-v8a -t armeabi-v7a -t x86_64 -o ../app/src/main/jniLibs build --release)
fi

# Parse command line flags
while [[ $# -gt 0 ]]; do
  case $1 in
    -b|--build)
      BUILD_TYPE="$2"
      shift 2
      ;;
    -d|--device)
      DEVICE_SERIAL="$2"
      shift 2
      ;;
    *)
      shift
      ;;
  esac
done

echo ""
echo "[+] Querying connected ADB devices..."
DEVICES=($("$ADB" devices | grep -E '\tdevice$' | awk '{print $1}'))

if [ ${#DEVICES[@]} -eq 0 ]; then
  echo "[!] Error: No connected ADB devices or emulators found."
  echo "    Please connect a device via USB/Wi-Fi or start an emulator and try again."
  exit 1
fi

# Select device
if [ -n "$DEVICE_SERIAL" ]; then
  SELECTED_DEVICE="$DEVICE_SERIAL"
elif [ ${#DEVICES[@]} -eq 1 ]; then
  SELECTED_DEVICE="${DEVICES[0]}"
  echo "[*] Auto-selected single device: $SELECTED_DEVICE"
else
  echo ""
  echo "Multiple ADB devices detected:"
  for i in "${!DEVICES[@]}"; do
    echo "  [$((i+1))] ${DEVICES[$i]}"
  done
  read -p "Select device number [1-${#DEVICES[@]}]: " CHOICE
  INDEX=$((CHOICE-1))
  if [ $INDEX -ge 0 ] && [ $INDEX -lt ${#DEVICES[@]} ]; then
    SELECTED_DEVICE="${DEVICES[$INDEX]}"
  else
    echo "[!] Invalid selection. Aborting."
    exit 1
  fi
fi

# Select build type
if [ -z "$BUILD_TYPE" ]; then
  echo ""
  echo "Select Build Type:"
  echo "  [1] Debug (default)"
  echo "  [2] Release"
  read -p "Select build type [1/2] (Default: 1): " BUILD_CHOICE
  if [ "$BUILD_CHOICE" == "2" ] || [ "$BUILD_CHOICE" == "release" ]; then
    BUILD_TYPE="release"
  else
    BUILD_TYPE="debug"
  fi
fi

echo ""
echo "[+] Selected Target Device: $SELECTED_DEVICE"
echo "[+] Selected Build Type:    $BUILD_TYPE"

# Build App
echo ""
echo "[+] Building APK via Gradle ($BUILD_TYPE)..."
if [ "$BUILD_TYPE" == "release" ]; then
  ./gradlew app:assembleRelease
  APK_PATH="app/build/outputs/apk/release/app-release.apk"
else
  ./gradlew app:assembleDebug
  APK_PATH="app/build/outputs/apk/debug/app-debug.apk"
fi

if [ ! -f "$APK_PATH" ]; then
  echo "[!] Build failed or APK not found at $APK_PATH"
  exit 1
fi

# Install APK
echo ""
echo "[+] Installing APK to device ($SELECTED_DEVICE)..."
"$ADB" -s "$SELECTED_DEVICE" install -r -t -d "$APK_PATH"

# Launch App
echo ""
echo "[+] Launching MainActivity on $SELECTED_DEVICE..."
"$ADB" -s "$SELECTED_DEVICE" shell am start -n com.riddhiramansarkar.appstore.blocker.com/.MainActivity

echo ""
echo "[✓] App successfully launched!"
