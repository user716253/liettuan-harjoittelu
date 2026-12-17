#!/usr/bin/env bash
# Rakentaa allekirjoitetun APK:n ilman Gradleä Android SDK:n työkaluilla.
# Vaatii: JDK (javac, keytool) ja Android SDK (ANDROID_HOME tai ANDROID_SDK_ROOT).
# Allekirjoitus: KEYSTORE, KEYSTORE_PASSWORD, KEY_ALIAS, KEY_PASSWORD ympäristömuuttujat.
# Ilman niitä käytetään debug-avainta (vain testaukseen).
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/.." && pwd)"
ANDROID_DIR="$ROOT/android"
SDK="${ANDROID_HOME:-${ANDROID_SDK_ROOT:-$HOME/Android/Sdk}}"
BUILD_TOOLS="$(ls -d "$SDK"/build-tools/*/ | sort -V | tail -1)"
PLATFORM_JAR="$(ls -d "$SDK"/platforms/android-*/android.jar | sort -V | tail -1)"
OUT="$ROOT/dist"
WORK="$(mktemp -d)"
trap 'rm -rf "$WORK"' EXIT

mkdir -p "$OUT" "$WORK/assets" "$WORK/classes" "$WORK/compiled-res"

# Sovellus yhdeksi tiedostoksi + Android-äänisilta (natiivi TTS ja puheentunnistus)
python3 - "$ROOT/index.html" "$ANDROID_DIR/shim.js" "$WORK/assets/index.html" <<'PYEOF'
import sys
html = open(sys.argv[1], encoding='utf-8').read()
shim = open(sys.argv[2], encoding='utf-8').read()
html = html.replace('<head>', '<head>\n' + shim, 1)
open(sys.argv[3], 'w', encoding='utf-8').write(html)
PYEOF

# Resurssit
"$BUILD_TOOLS/aapt2" compile --dir "$ANDROID_DIR/res" -o "$WORK/compiled-res/res.zip"
"$BUILD_TOOLS/aapt2" link \
  -o "$WORK/unsigned.apk" \
  -I "$PLATFORM_JAR" \
  --manifest "$ANDROID_DIR/AndroidManifest.xml" \
  -A "$WORK/assets" \
  "$WORK/compiled-res/res.zip"

# Java-koodi -> dex
find "$ANDROID_DIR/src" -name '*.java' > "$WORK/sources.txt"
javac -encoding UTF-8 -source 8 -target 8 -classpath "$PLATFORM_JAR" -d "$WORK/classes" @"$WORK/sources.txt"
"$BUILD_TOOLS/d8" --lib "$PLATFORM_JAR" --output "$WORK" $(find "$WORK/classes" -name '*.class')

# Dex APK:n sisään, kohdistus ja allekirjoitus
cd "$WORK" && zip -q unsigned.apk classes.dex
"$BUILD_TOOLS/zipalign" -f 4 "$WORK/unsigned.apk" "$WORK/aligned.apk"

if [ -z "${KEYSTORE:-}" ]; then
  KEYSTORE="$WORK/debug.keystore"
  KEYSTORE_PASSWORD="android"
  KEY_ALIAS="androiddebugkey"
  KEY_PASSWORD="android"
  keytool -genkeypair -keystore "$KEYSTORE" -alias "$KEY_ALIAS" -keyalg RSA -keysize 2048 \
    -validity 10000 -storepass "$KEYSTORE_PASSWORD" -keypass "$KEY_PASSWORD" \
    -dname "CN=Android Debug,O=Android,C=US" > /dev/null 2>&1
fi

"$BUILD_TOOLS/apksigner" sign \
  --ks "$KEYSTORE" --ks-pass "pass:$KEYSTORE_PASSWORD" \
  --ks-key-alias "$KEY_ALIAS" --key-pass "pass:$KEY_PASSWORD" \
  --out "$OUT/liettuan-harjoittelu.apk" "$WORK/aligned.apk"

"$BUILD_TOOLS/apksigner" verify --verbose "$OUT/liettuan-harjoittelu.apk" | head -3
echo "Valmis: $OUT/liettuan-harjoittelu.apk"
