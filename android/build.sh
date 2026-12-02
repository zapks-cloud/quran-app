#!/bin/bash
# بناء APK بدون Gradle: aapt2 + javac + d8 + zipalign + apksigner
# الاستخدام: VERSION_CODE=1 VERSION_NAME=1.0.0 KEYSTORE=... STOREPASS_FILE=... ./build.sh
set -eo pipefail
cd "$(dirname "$0")"
TC=${TC:-$HOME/tc}
export JAVA_HOME=${JAVA_HOME:-$TC/jdk-17.0.21.1+2}; export PATH=$JAVA_HOME/bin:$PATH
BT=${BT:-$TC/sdk/build-tools/34.0.0}; AJ=${AJ:-$TC/sdk/platforms/android-34/android.jar}
VC=${VERSION_CODE:-1}; VN=${VERSION_NAME:-1.0.0}
rm -rf out && mkdir -p out/res out/gen out/classes out/dex
$BT/aapt2 compile --dir res -o out/res
$BT/aapt2 link -o out/base.apk -I $AJ --manifest AndroidManifest.xml -R out/res/*.flat -A assets \
  --java out/gen --min-sdk-version 24 --target-sdk-version 34 --version-code $VC --version-name $VN --auto-add-overlay
javac -encoding UTF-8 -source 8 -target 8 -nowarn -bootclasspath $AJ -d out/classes $(find java out/gen -name '*.java') 2>&1 | grep -v 'warning' || true
$BT/d8 --min-api 24 --lib $AJ --output out/dex $(find out/classes -name '*.class')
cp out/base.apk out/unsigned.apk && (cd out/dex && zip -q ../unsigned.apk classes.dex)
$BT/zipalign -f -p 4 out/unsigned.apk out/aligned.apk
if [ -n "$KEYSTORE" ]; then
  $BT/apksigner sign --ks "$KEYSTORE" --ks-key-alias "${KEY_ALIAS:-fbplaylist}" --ks-pass file:"$STOREPASS_FILE" --out out/app.apk out/aligned.apk
  $BT/apksigner verify --verbose --print-certs out/app.apk | grep -E 'Verifies|v2|v3|SHA-256'
else cp out/aligned.apk out/app.apk; fi
ls -l out/app.apk
