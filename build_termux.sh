#!/data/data/com.termux/files/usr/bin/bash
set -e

echo "============================================"
echo "  YESMIN AI - OPPO A7 Termux APK Builder"
echo "============================================"

# 1. Check Java 17 & Gradle
if ! command -v java >/dev/null 2>&1; then
  echo "[!] Java nahi mila. Pehle chalayein: pkg install openjdk-17 -y"
  exit 1
fi

if ! command -v gradle >/dev/null 2>&1; then
  echo "[!] Gradle nahi mila. Termux mein chalayein: pkg install gradle -y"
  exit 1
fi

# 2. Configure OPPO A7 Low-RAM safe JVM args locally for this Termux build
export GRADLE_OPTS="-Xmx1536m -XX:MaxMetaspaceSize=512m -Dfile.encoding=UTF-8"

# 3. Verify Android SDK path
if [ -z "$ANDROID_HOME" ] && [ -d "$HOME/android-sdk" ]; then
  export ANDROID_HOME="$HOME/android-sdk"
  export ANDROID_SDK_ROOT="$HOME/android-sdk"
fi

if [ -z "$ANDROID_HOME" ]; then
  echo "[!] ANDROID_HOME set nahi hai. TERMUX_BUILD_GUIDE_HINDI.md padhein."
  exit 1
fi

echo "[*] ANDROID_HOME = $ANDROID_HOME"
if [ ! -f debug.keystore ]; then
  echo "[*] Generating debug.keystore..."
  keytool -genkeypair -noprompt -keystore debug.keystore -storepass android -alias androiddebugkey -keypass android -keyalg RSA -keysize 2048 -validity 10000 -dname "CN=Android Debug,O=Android,C=US"
fi
echo "[*] Building Debug APK (--no-daemon for low RAM)..."

gradle assembleDebug --no-daemon -Dorg.gradle.jvmargs="-Xmx1536m -Dfile.encoding=UTF-8" -Dorg.gradle.workers.max=2

APK_PATH="app/build/outputs/apk/debug/app-debug.apk"
if [ -f "$APK_PATH" ]; then
  mkdir -p /sdcard/Download
  cp "$APK_PATH" /sdcard/Download/YESMIN_AI.apk
  echo ""
  echo "[OK] APK ban gaya! Saved at: /sdcard/Download/YESMIN_AI.apk"
  echo "Ab phone ke File Manager -> Download -> YESMIN_AI.apk kholkar Install karein."
else
  echo "[!] APK file nahi mili. Upar diye error logs check karein."
  exit 1
fi
