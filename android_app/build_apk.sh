#!/usr/bin/env bash
# 手工构建 APK：aapt2 -> javac -> d8 -> zipalign -> apksigner（不使用 Gradle）
#
# 换机器基本不用改代码，按下面几种方式提供工具链即可：
#   export JAVA_HOME=/path/to/jdk-17
#   export ANDROID_HOME=/path/to/android-sdk        # 或用 ANDROID_SDK_ROOT
# 也可以直接覆盖具体路径：
#   JDK=... BT=... AJ=... PY=... bash build_apk.sh
#
# 签名：
#   默认用本目录的 app.keystore，口令取环境变量 KS_PASS 或 .keystore.pass 文件。
#   如果 keystore 不存在，会生成一把新的并把随机口令写进 .keystore.pass
#   （注意：换密钥会导致已安装用户必须先卸载，正式发布请沿用原来那把）。
set -e
cd "$(dirname "$0")"

need() {
    if [ -z "$1" ] || [ ! -e "$1" ]; then
        echo "缺少 $2：'$1'" >&2
        echo "请设置环境变量，或按脚本头部注释传入 JDK=... / BT=... / AJ=..." >&2
        exit 1
    fi
}

# ---------- 1. JDK ----------
JDK="${JDK:-${JAVA_HOME:-}}"
if [ -z "$JDK" ]; then
    # 常见位置兜底
    for c in "/c/Program Files/Eclipse Adoptium"/*/ /c/Program\ Files/Java/*/; do
        [ -x "$c/bin/javac.exe" ] && JDK="$c" && break
        [ -x "$c/bin/javac" ] && JDK="$c" && break
    done
fi
need "$JDK/bin/javac" "JDK"
need "$JDK/bin/keytool" "keytool（随 JDK 提供）"
export JAVA_HOME="$JDK"

# ---------- 2. Android SDK ----------
SDK="${ANDROID_HOME:-${ANDROID_SDK_ROOT:-}}"
if [ -z "${BT:-}" ] && [ -n "$SDK" ]; then
    # 优先 34.0.0，否则取版本号最大的一个
    if [ -d "$SDK/build-tools/34.0.0" ]; then
        BT="$SDK/build-tools/34.0.0"
    else
        BT="$(ls -d "$SDK"/build-tools/*/ 2>/dev/null | sort -V | tail -n1)"
    fi
fi
if [ -z "${AJ:-}" ] && [ -n "$SDK" ]; then
    if [ -f "$SDK/platforms/android-34/android.jar" ]; then
        AJ="$SDK/platforms/android-34/android.jar"
    else
        AJ="$(ls "$SDK"/platforms/*/android.jar 2>/dev/null | sort -V | tail -n1)"
    fi
fi
need "$BT/aapt2.exe" "build-tools（aapt2）"
need "$AJ" "android.jar"

AAPT="$BT/aapt2.exe"
D8="$BT/d8.bat"
ZIPALIGN="$BT/zipalign.exe"
APKSIGNER="$BT/apksigner.bat"
JAVAC="$JDK/bin/javac.exe"
KEYTOOL="$JDK/bin/keytool.exe"

# ---------- 3. Python（只用来把 classes.dex 塞进 APK）----------
PY="${PY:-}"
if [ -z "$PY" ]; then
    for c in python3 python py; do
        if command -v "$c" >/dev/null 2>&1; then PY="$c"; break; fi
    done
fi
need "$(command -v "$PY" 2>/dev/null)" "python（任意 3.x）"

# ---------- 4. 签名密钥 ----------
KS="${KS:-app.keystore}"
KS_ALIAS="${KS_ALIAS:-pocket}"
if [ -z "${KS_PASS:-}" ] && [ -f .keystore.pass ]; then
    KS_PASS="$(cat .keystore.pass)"
fi
if [ ! -f "$KS" ]; then
    KS_PASS="$(head -c 18 /dev/urandom | base64 | tr -dc 'A-Za-z0-9' | head -c 24)"
    echo "[0/7] 没有找到 $KS，生成新密钥（口令写入 .keystore.pass，别提交它）"
    "$KEYTOOL" -genkeypair -v -keystore "$KS" -alias "$KS_ALIAS" \
        -keyalg RSA -keysize 2048 -validity 10000 \
        -storepass "$KS_PASS" -keypass "$KS_PASS" \
        -dname "CN=Pocket Monitor, OU=Dev, O=Home, L=CN, ST=CN, C=CN" >/dev/null
    printf '%s' "$KS_PASS" > .keystore.pass
fi
if [ -z "$KS_PASS" ]; then
    echo "缺少签名口令：设置环境变量 KS_PASS，或把口令写进 $(pwd)/.keystore.pass" >&2
    exit 1
fi

# ---- 防呆：带 BOM 的 .java 会让 javac 报「非法字符」，这里自动去掉 ----
for f in $(find src -name '*.java'); do
    if [ "$(head -c 3 "$f" | od -An -tx1 | tr -d ' \n')" = "efbbbf" ]; then
        tail -c +4 "$f" > "$f.tmp" && mv "$f.tmp" "$f"
        echo "  stripped BOM: $f"
    fi
done
rm -rf build
mkdir -p build/compiled build/gen build/classes build/dex

echo "[1/7] aapt2 compile res"
"$AAPT" compile --dir res -o build/compiled/res.zip

echo "[2/7] aapt2 link（manifest + 资源 + assets）"
"$AAPT" link -o build/base.apk \
    -I "$AJ" \
    --manifest AndroidManifest.xml \
    -R build/compiled/res.zip \
    -A assets \
    --java build/gen \
    --min-sdk-version 24 --target-sdk-version 34 \
    --auto-add-overlay

echo "[3/7] javac"
# 编译 src 下所有 .java，排除只用于桌面验证的工具类。
# 这样新增类不用再手动往清单里加（旧脚本容易漏，报「找不到符号」）。
EXCLUDE="Dbg.java DesktopTest.java GuardianTest.java ShellTest.java PrepKey.java"
SRCS=""
for f in $(find src -name '*.java' | sort); do
    base="$(basename "$f")"
    skip=0
    for e in $EXCLUDE; do [ "$base" = "$e" ] && skip=1; done
    [ "$skip" = "1" ] && continue
    SRCS="$SRCS $f"
done
echo "    编译 $(echo $SRCS | wc -w) 个类（跳过桌面验证工具）"
if ! "$JAVAC" -encoding UTF-8 -source 8 -target 8 -nowarn \
        -cp "$AJ" -d build/classes $SRCS \
        $(find build/gen -name 'R.java') > build/javac.log 2>&1; then
    cat build/javac.log
    echo "javac 失败" >&2
    exit 1
fi
grep -av "bootstrap class path" build/javac.log || true
for c in MainActivity Ui AppState Monitor AdbConnection AuthKeys Haptics; do
    [ -f "build/classes/com/pocket/mimonitor/$c.class" ] || {
        echo "缺少 class: $c" >&2; exit 1; }
done

echo "[4/7] d8 -> classes.dex"
# 用相对路径，避免 60+ 个绝对路径撞 Windows 命令行长度上限
CLASSES="$(find build/classes -name '*.class')"
"$D8" --lib "$AJ" --min-api 24 --output build/dex $CLASSES

echo "[5/7] 组装 APK"
"$PY" - << 'PYEOF'
import shutil, zipfile
shutil.copy('build/base.apk', 'build/unsigned.apk')
with zipfile.ZipFile('build/unsigned.apk', 'a', zipfile.ZIP_DEFLATED) as z:
    z.write('build/dex/classes.dex', 'classes.dex')
print('    entries =', len(zipfile.ZipFile('build/unsigned.apk').namelist()))
PYEOF
"$ZIPALIGN" -f 4 build/unsigned.apk build/aligned.apk

echo "[6/7] 签名"
"$APKSIGNER" sign --ks "$KS" --ks-key-alias "$KS_ALIAS" \
    --ks-pass "pass:$KS_PASS" --key-pass "pass:$KS_PASS" \
    --out GPro27U-Console.apk build/aligned.apk

echo "[7/7] 校验"
"$APKSIGNER" verify --verbose --print-certs GPro27U-Console.apk | head -8
"$AAPT" dump badging GPro27U-Console.apk | head -4
ls -la *.apk
echo "BUILD OK：GPro27U-Console.apk"
