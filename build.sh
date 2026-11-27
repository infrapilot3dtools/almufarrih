#!/usr/bin/env bash
# Voice2Text build script - no Android Studio or Gradle needed.
# Requirements: Linux, JDK 17, Python 3 + Pillow, git, curl, cmake, unzip, zip.
# Optional env: V2T_SDK (reuse an Android SDK), V2T_WHISPER (reuse a whisper.cpp checkout)
# Output: ./voice2text.apk
set -e
ROOT="$(cd "$(dirname "$0")" && pwd)"
WORK="$ROOT/.build"
mkdir -p "$WORK"
SDK="${V2T_SDK:-$WORK/sdk}"
WC="${V2T_WHISPER:-$WORK/whisper.cpp}"

if [ ! -d "$SDK/platforms" ]; then
  mkdir -p "$SDK/cmdline-tools"
  curl -sL -o "$WORK/cmdtools.zip" https://dl.google.com/android/repository/commandlinetools-linux-11076708_latest.zip
  unzip -q "$WORK/cmdtools.zip" -d "$SDK/cmdline-tools"
  mv "$SDK/cmdline-tools/cmdline-tools" "$SDK/cmdline-tools/latest"
  yes | "$SDK/cmdline-tools/latest/bin/sdkmanager" --sdk_root="$SDK" --licenses > /dev/null 2>&1 || true
  "$SDK/cmdline-tools/latest/bin/sdkmanager" --sdk_root="$SDK" "platforms;android-34" "build-tools;34.0.0" "ndk;26.3.11579264"
fi
BT="$SDK/build-tools/34.0.0"
AJAR="$SDK/platforms/android-34/android.jar"
NDK="$SDK/ndk/26.3.11579264"

if [ ! -d "$WC" ]; then
  git clone --depth 1 https://github.com/ggerganov/whisper.cpp "$WC"
fi
if [ ! -f "$WC/build-android/bin/libwhisper.so" ]; then
  cmake -S "$WC" -B "$WC/build-android" \
    -DCMAKE_TOOLCHAIN_FILE="$NDK/build/cmake/android.toolchain.cmake" \
    -DANDROID_ABI=arm64-v8a -DANDROID_PLATFORM=android-26 -DCMAKE_BUILD_TYPE=Release \
    -DWHISPER_BUILD_EXAMPLES=OFF -DWHISPER_BUILD_TESTS=OFF -DWHISPER_BUILD_SERVER=OFF \
    -DBUILD_SHARED_LIBS=ON -DGGML_OPENMP=OFF
  cmake --build "$WC/build-android" -j"$(nproc)"
fi

python3 gen_icons.py
mkdir -p res/values res/values-en
cp strings.ar.xml res/values/strings.xml
cp strings.en.xml res/values-en/strings.xml

mkdir -p "$WORK/libs"
"$NDK/toolchains/llvm/prebuilt/linux-x86_64/bin/aarch64-linux-android26-clang++" \
  -O2 -shared -fPIC -static-libstdc++ \
  -o "$WORK/libs/libwhisper-jni.so" whisper_jni.cpp \
  -I"$WC/include" -I"$WC/ggml/include" -L"$WC/build-android/bin" -lwhisper

rm -rf "$WORK/b" && mkdir -p "$WORK/b/gen" "$WORK/b/classes" "$WORK/b/dex" "$WORK/b/stage/lib/arm64-v8a"
"$BT/aapt2" compile --dir res -o "$WORK/b/res.zip"
"$BT/aapt2" link -o "$WORK/b/base.apk" -I "$AJAR" --manifest AndroidManifest.xml --java "$WORK/b/gen" "$WORK/b/res.zip"
find "$WORK/b/gen" -name '*.java' > "$WORK/srcs.txt" 2>/dev/null || true
echo "$ROOT/MainActivity.java" >> "$WORK/srcs.txt"
echo "$ROOT/WhisperJni.java" >> "$WORK/srcs.txt"
javac --release 8 -encoding UTF-8 -cp "$AJAR" -d "$WORK/b/classes" @"$WORK/srcs.txt"
"$BT/d8" --min-api 26 --lib "$AJAR" --output "$WORK/b/dex" $(find "$WORK/b/classes" -name '*.class')
cp "$WC/build-android/bin/libggml-base.so" "$WC/build-android/bin/libggml-cpu.so" \
   "$WC/build-android/bin/libggml.so" "$WC/build-android/bin/libwhisper.so" \
   "$WORK/libs/libwhisper-jni.so" "$WORK/b/stage/lib/arm64-v8a/"
cp "$WORK/b/base.apk" "$WORK/b/app.apk"
(cd "$WORK/b" && zip -qj app.apk dex/classes.dex)
(cd "$WORK/b/stage" && zip -qr ../app.apk lib)
"$BT/zipalign" -f 4 "$WORK/b/app.apk" "$WORK/b/app-aligned.apk"
if [ ! -f "$WORK/keystore.jks" ]; then
  keytool -genkeypair -keystore "$WORK/keystore.jks" -alias key -keyalg RSA -keysize 2048 \
    -validity 10000 -storepass change-me -keypass change-me -dname "CN=Voice2Text" > /dev/null 2>&1
  echo "NOTE: signed with a throwaway keystore (.build/keystore.jks, password change-me). Replace for real releases."
fi
"$BT/apksigner" sign --ks "$WORK/keystore.jks" --ks-pass pass:change-me --key-pass pass:change-me \
  --out "$ROOT/voice2text.apk" "$WORK/b/app-aligned.apk"
"$BT/apksigner" verify "$ROOT/voice2text.apk"
echo "Built: $ROOT/voice2text.apk"
