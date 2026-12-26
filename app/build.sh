#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
TC="$HOME/workspace/android-toolchain"
export JAVA_HOME="$TC/jdk"
export PATH="$JAVA_HOME/bin:$PATH"
BT="$TC/sdk/build-tools/34.0.0"
ANDROID_JAR="$TC/sdk/platforms/android-34/android.jar"
rm -rf build && mkdir -p build/gen build/classes build/dex
"$BT/aapt2" compile --dir res -o build/compiled.zip
"$BT/aapt2" link -o build/unsigned.apk -I "$ANDROID_JAR" \
  --manifest AndroidManifest.xml --java build/gen -A assets build/compiled.zip
find src build/gen -name '*.java' > build/sources.txt
javac -g:none -source 8 -target 8 -encoding UTF-8 -cp "$ANDROID_JAR" \
  -d build/classes @build/sources.txt
"$BT/d8" --lib "$ANDROID_JAR" --min-api 26 --output build/dex \
  $(find build/classes -name '*.class')
cd build && zip -q unsigned.apk -j dex/classes.dex && cd ..
# 重压缩瘦身（resources.arsc 保持存储对齐），安装包 base64 才推得上 GitHub
python3 - <<'PYEOF'
import zipfile, shutil
src = zipfile.ZipFile('build/unsigned.apk')
dst = zipfile.ZipFile('build/recompressed.apk', 'w', zipfile.ZIP_DEFLATED, compresslevel=9)
for item in src.infolist():
    data = src.read(item.filename)
    # aapt2 写中文资产名时不带 UTF-8 标志，zipfile 会按 cp437 解出乱码；
    # 直接重写会把乱码再编码一遍，App 按中文名就找不到表情图。先还原真名。
    name = item.filename
    if not (item.flag_bits & 0x800):
        try:
            name = name.encode('cp437').decode('utf-8')
        except (UnicodeEncodeError, UnicodeDecodeError):
            pass
    if name == 'resources.arsc':
        dst.writestr(name, data, compress_type=zipfile.ZIP_STORED)
    else:
        dst.writestr(name, data)
dst.close(); src.close()
shutil.move('build/recompressed.apk', 'build/unsigned.apk')
PYEOF
"$BT/zipalign" -f 4 build/unsigned.apk build/aligned.apk
if [ ! -f debug.keystore ]; then
  keytool -genkeypair -keystore debug.keystore -storepass android -keypass android \
    -alias androiddebugkey -keyalg RSA -keysize 2048 -validity 10000 \
    -dname "CN=Android Debug,O=Android,C=US" >/dev/null 2>&1
fi
mkdir -p "$HOME/workspace/your_files"
"$BT/apksigner" sign --ks debug.keystore --ks-pass pass:android \
  --key-pass pass:android --out "$HOME/workspace/your_files/niannian.apk" build/aligned.apk
"$BT/apksigner" verify --print-certs "$HOME/workspace/your_files/niannian.apk" > build/certs.txt && sed -n "1,3p" build/certs.txt
"$BT/aapt2" dump badging "$HOME/workspace/your_files/niannian.apk" > build/badging.txt && sed -n "1,6p" build/badging.txt
ls -lh "$HOME/workspace/your_files/niannian.apk"
echo BUILD_OK
