#!/usr/bin/env bash
# 微型 OSD APK：aapt2 link -> javac -> d8 -> zipalign -> apksigner
set -e
cd "$(dirname "$0")"

JDK='D:\dev\android\jdk-17.0.21+9'
BT='D:\dev\android\sdk\build-tools\34.0.0'
AJ='D:\dev\android\sdk\platforms\android-34\android.jar'
export JAVA_HOME="$JDK"

AAPT="$BT/aapt2.exe"
JAVAC="$JDK/bin/javac.exe"
KEYTOOL="$JDK/bin/keytool.exe"
D8="$BT/d8.bat"
ZIPALIGN="$BT/zipalign.exe"
APKSIGNER="$BT/apksigner.bat"
PY="../.venv2/Scripts/python.exe"

rm -rf build
mkdir -p build/classes build/dex

echo "[1/5] aapt2 link (manifest only)"
"$AAPT" link -o build/base.apk -I "$AJ" --manifest AndroidManifest.xml \
    --min-sdk-version 24 --target-sdk-version 34

echo "[2/5] javac"
"$JAVAC" -encoding UTF-8 -source 8 -target 8 -cp "$AJ" -d build/classes \
    src/com/pocket/osd/OsdActivity.java > build/javac.log 2>&1 || {
    cat build/javac.log; echo "javac FAILED" >&2; exit 1; }
grep -v "bootstrap class path" build/javac.log || true

echo "[3/5] d8 -> classes.dex"
CLASSES=$(find build/classes -name '*.class' | tr '\n' ' ')
"$D8" --lib "$AJ" --min-api 24 --output build/dex $CLASSES

"$PY" - << 'PYEOF'
import shutil, zipfile
shutil.copy('build/base.apk', 'build/unsigned.apk')
with zipfile.ZipFile('build/unsigned.apk', 'a', zipfile.ZIP_DEFLATED) as z:
    z.write('build/dex/classes.dex', 'classes.dex')
print('  dex added')
PYEOF
"$ZIPALIGN" -f 4 build/unsigned.apk build/aligned.apk

echo "[4/5] sign"
KS=osd.keystore
if [ ! -f "$KS" ]; then
  "$KEYTOOL" -genkeypair -v -keystore "$KS" -alias osd \
      -keyalg RSA -keysize 2048 -validity 10000 \
      -storepass pocket123 -keypass pocket123 \
      -dname "CN=Pocket OSD, OU=Dev, O=Home, L=CN, ST=CN, C=CN" > /dev/null 2>&1
fi
"$APKSIGNER" sign --ks "$KS" --ks-pass pass:pocket123 --key-pass pass:pocket123 \
    --out osd-signed.apk build/aligned.apk

echo "[5/5] verify + embed"
"$APKSIGNER" verify --verbose osd-signed.apk | head -4
cp osd-signed.apk ../android_app/assets/osd-signed.apk
ls -la osd-signed.apk
echo "OSD BUILD OK"
