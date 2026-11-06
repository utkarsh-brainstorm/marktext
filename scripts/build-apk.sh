#!/usr/bin/env bash
set -e

DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
BUILD_DIR="$DIR/android-build"

echo "=== MarkText Android APK Builder ==="

mkdir -p "$BUILD_DIR/tools"

# Download build tools if missing
if [ ! -f "$BUILD_DIR/tools/android.jar" ]; then
  echo "Downloading android.jar (API 34)..."
  curl -fL -o "$BUILD_DIR/tools/android.jar" "https://raw.githubusercontent.com/Sable/android-platforms/master/android-34/android.jar"
fi

if [ ! -f "$BUILD_DIR/tools/r8.jar" ]; then
  echo "Downloading r8.jar..."
  curl -fL -o "$BUILD_DIR/tools/r8.jar" "https://maven.google.com/com/android/tools/r8/8.2.42/r8-8.2.42.jar"
fi

# 1. Build Vue frontend if dist doesn't exist
if [ ! -f "$DIR/frontend/dist/index.html" ]; then
  echo "[1/6] Building Vue 3 frontend bundle..."
  cd "$DIR/frontend"
  npm run build
else
  echo "[1/6] Using existing Vue 3 build (run 'npm run build' in frontend/ to recompile if needed)..."
fi

# 2. Copy assets
echo "[2/6] Copying web assets into Android project..."
rm -rf "$BUILD_DIR/app/src/main/assets"
mkdir -p "$BUILD_DIR/app/src/main/assets"
cp -r "$DIR/frontend/dist"/* "$BUILD_DIR/app/src/main/assets/"

# 3. Clean and prepare build directories
echo "[3/6] Compiling Android resources (aapt)..."
mkdir -p "$BUILD_DIR/gen" "$BUILD_DIR/obj" "$BUILD_DIR/bin"
rm -rf "$BUILD_DIR/gen"/* "$BUILD_DIR/obj"/* "$BUILD_DIR/bin"/*

aapt package -f -m \
  -J "$BUILD_DIR/gen" \
  -M "$BUILD_DIR/app/src/main/AndroidManifest.xml" \
  -S "$BUILD_DIR/app/src/main/res" \
  -I "$BUILD_DIR/tools/android.jar"

# 4. Compile Java sources
echo "[4/6] Compiling Java sources (javac)..."
javac -d "$BUILD_DIR/obj" \
  -cp "$BUILD_DIR/tools/android.jar" \
  "$BUILD_DIR/gen/io/marktext/app/R.java" \
  "$BUILD_DIR/app/src/main/java/io/marktext/app/"*.java

# 5. Convert classes to DEX
echo "[5/6] Dexing bytecode (D8)..."
java -cp "$BUILD_DIR/tools/r8.jar" com.android.tools.r8.D8 \
  --lib "$BUILD_DIR/tools/android.jar" \
  --output "$BUILD_DIR/bin" \
  "$BUILD_DIR/obj/io/marktext/app/"*.class

# 6. Package, Align, and Sign
echo "[6/6] Packaging and signing APK..."
aapt package -f \
  -M "$BUILD_DIR/app/src/main/AndroidManifest.xml" \
  -S "$BUILD_DIR/app/src/main/res" \
  -A "$BUILD_DIR/app/src/main/assets" \
  -I "$BUILD_DIR/tools/android.jar" \
  -F "$BUILD_DIR/bin/unaligned.apk"

cd "$BUILD_DIR/bin"
aapt add unaligned.apk classes.dex

zipalign -v -p 4 "$BUILD_DIR/bin/unaligned.apk" "$BUILD_DIR/bin/aligned.apk"

if [ ! -f "$BUILD_DIR/debug.keystore" ]; then
  keytool -genkeypair -v -keystore "$BUILD_DIR/debug.keystore" \
    -storepass android -alias androiddebugkey -keypass android \
    -keyalg RSA -keysize 2048 -validity 10000 \
    -dname "CN=Android Debug,O=Android,C=US"
fi

apksigner sign \
  --ks "$BUILD_DIR/debug.keystore" \
  --ks-pass pass:android \
  --key-pass pass:android \
  --v1-signing-enabled true \
  --v2-signing-enabled true \
  --v3-signing-enabled true \
  --out "$DIR/MarkText.apk" \
  "$BUILD_DIR/bin/aligned.apk"

if [ -d "/sdcard/Download" ]; then
  cp "$DIR/MarkText.apk" "/sdcard/Download/MarkText.apk"
  echo "Copied APK to /sdcard/Download/MarkText.apk"
fi

if [ -d "/sdcard" ]; then
  cp "$DIR/MarkText.apk" "/sdcard/MarkText.apk"
fi

echo "=== Build Complete! ==="
echo "Final APK: $DIR/MarkText.apk"
ls -lh "$DIR/MarkText.apk"
