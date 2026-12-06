#!/bin/bash
set -e
export JAVA_HOME=$(ls -d $HOME/tc/jdk-17*|head -1); export PATH=$JAVA_HOME/bin:$PATH
BT=$HOME/tc/sdk/build-tools/36.0.0; AJ=$HOME/tc/sdk/platforms/android-36/android.jar
cd "$(dirname "$0")/.."; rm -rf out; mkdir -p out/classes out/dex out/gen
# Default version stamp comes from update.json so a build can never ship a stale versionCode.
VC=${VC:-$(python3 -c "import json;print(json.load(open('update.json'))['versionCode'])")}
VN=${VN:-$(python3 -c "import json;print(json.load(open('update.json'))['versionName'])")}
$BT/aapt2 compile --dir res -o out/res.zip
$BT/aapt2 link -o out/base.apk -I $AJ --manifest AndroidManifest.xml -A assets out/res.zip --min-sdk-version 23 --target-sdk-version 34 --version-code $VC --version-name $VN --java out/gen
javac -encoding UTF-8 -source 8 -target 8 -Xlint:-options -cp $AJ -d out/classes src/com/zaidlh/quran_app/*.java $(find out/gen -name "*.java")
$BT/d8 --release --min-api 23 --lib $AJ --output out/dex $(find out/classes -name '*.class')
cp out/base.apk out/unsigned.apk
(cd out/dex && zip -q ../unsigned.apk classes.dex)
$BT/zipalign -f -p 4 out/unsigned.apk out/aligned.apk
P=$(cat "${PASSFILE:?set PASSFILE}")
$BT/apksigner sign --ks "${KEYSTORE:?set KEYSTORE}" --ks-key-alias quran --ks-pass pass:$P --key-pass pass:$P --out out/quran-app-$VN.apk out/aligned.apk
$BT/apksigner verify --print-certs out/quran-app-$VN.apk
ls -l out/quran-app-$VN.apk
