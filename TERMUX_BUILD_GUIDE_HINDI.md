# YESMIN AI — Termux (OPPO A7) Full Build & APK Guide (सरल हिंदी में)

इस पूरे प्रोजेक्ट की **100% वर्किंग कोडिंग** पहले से इस ZIP / प्रोजेक्ट में मौजूद है।
Google AI Studio के **Settings / Export menu -> Download ZIP** से पूरा प्रोजेक्ट एक `.zip` फाइल में डाउनलोड करें, फिर अपने OPPO A7 के Termux में नीचे दिए स्टेप्स चलाएं।

---

## 1. OPPO A7 के लिए ज़रूरी जानकारी
- OPPO A7 में RAM (3GB/4GB) सीमित होती है। इसलिए बिल्ड करते समय `--no-daemon` और `-Xmx1536m` का उपयोग करें (जो `build_termux.sh` में पहले से सेट है)।
- नोट: यदि Termux में Android Gradle Plugin (AGP 9.x) / AAPT2 `aarch64` बाइनरी चलने में दिक्कत आए, तो आप AI Studio के Settings menu से सीधे **APK/AAB Download** कर सकते हैं या प्रोजेक्ट को GitHub पर Push करके GitHub Actions से फ्री में APK बना सकते हैं।

---

## 2. Termux में प्रोजेक्ट सेटअप व APK बनाने के कमांड्स

### Step 1: स्टोरेज अनुमति और पैकेज इंस्टॉल करें
```bash
termux-setup-storage
pkg update && pkg upgrade -y
pkg install openjdk-17 gradle git wget unzip -y
```

### Step 2: डाउनलोड की हुई ZIP फाइल को Termux में अनज़िप करें
(मान लें आपने ZIP को `Download/yesmin-ai.zip` में सेव किया है)
```bash
mkdir -p ~/YesminAI
cd ~/YesminAI
unzip /sdcard/Download/*.zip
```

### Step 3: Android SDK Command-Line Tools सेट करें (पहली बार के लिए)
```bash
mkdir -p ~/android-sdk/cmdline-tools
cd ~/android-sdk/cmdline-tools
wget https://dl.google.com/android/repository/commandlinetools-linux-11076708_latest.zip -O tools.zip
unzip tools.zip
mv cmdline-tools latest
rm tools.zip

export ANDROID_HOME=~/android-sdk
export PATH=$PATH:$ANDROID_HOME/cmdline-tools/latest/bin:$ANDROID_HOME/platform-tools

yes | sdkmanager --licenses
sdkmanager "platform-tools" "platforms;android-36" "build-tools;36.0.0"
```

### Step 4: Termux में APK Build करें
```bash
cd ~/YesminAI
chmod +x build_termux.sh
./build_termux.sh
```

सफल होने पर APK यहाँ सेव होगा:
`/sdcard/Download/YESMIN_AI.apk`

---

## 3. APK इंस्टॉल करने का तरीका
1. अपने OPPO A7 का **File Manager** खोलें।
2. **Download** फोल्डर में `YESMIN_AI.apk` पर टैप करें।
3. **Install from Unknown Sources** की अनुमति दें और **Install** दबाएं।

---

## 4. आम समस्याएं और समाधान (Troubleshooting)
1. **OutOfMemory / Daemon killed:**
   `gradle assembleDebug --no-daemon -Dorg.gradle.jvmargs="-Xmx1280m" -Dorg.gradle.workers.max=1` चलाएं और बाकी बैकग्राउंड ऐप्स बंद रखें।
2. **AAPT2 Daemon error on ARM64 Termux:**
   कुछ Android 8.1 डिवाइस में Google की default `aapt2` बाइनरी नहीं चलती; ऐसे में `pkg install aapt2` करके `gradle.properties` में `-Dandroid.aapt2FromMavenOverride=$(which aapt2)` जोड़कर चलाएं, या AI Studio Settings से सीधे APK डाउनलोड करें।
3. **Gemini AI कनेक्शन:**
   ऐप खुलने पर **Settings** में जाएं — डिफ़ॉल्ट **Firebase AI Logic** बिना API Key के चलता है, या आप अपना **Personal Gemini API Key** भी डालकर **Connect / Test Gemini API** दबा सकते हैं।
