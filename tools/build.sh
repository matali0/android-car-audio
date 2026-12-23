#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
root=$PWD
umask 077
mkdir -p dist build .local
work=$(mktemp -d "$root/build/run.XXXXXXXX")
trap 'rm -rf "$work"' EXIT
pack(){
 local f=$work/$2.zip
 (cd modules/"$1"; shift 2; zip -q "$f" "$@")
 unzip -tq "$f"
 mv "$f" dist/
}
pack receiver BT-Sink-v1.6 module.prop action.sh check.sh common.sh customize.sh service.sh test.bin
pack speaker HFP-Speaker-v2.2 module.prop assemble.sh check.sh customize.sh post-fs-data.sh record.sh verify.sh skip_mount data/{0,1,2,3,4,5,6,8,9,10,pre,alias}
pack audio POCO-HFP-Audio-v3.0 module.prop action.sh assemble.sh check.sh customize.sh post-fs-data.sh receiver.sh record.sh service.sh verify.sh mic.xml route.xml skip_mount data/{0,1,2,3,4,5,6,8,9,10,pre,alias}
if [[ ${1:-} != modules ]]; then
 peer=${PEER_SUFFIX:-}
 [[ -z $peer || $peer =~ ^[a-fA-F0-9]{2}:[a-fA-F0-9]{2}$ ]] || { echo 'PEER_SUFFIX biçimi hatalı (örnek AA:BB)' >&2;exit 1; }
 peer=${peer^^}
 sdk=${ANDROID_HOME:-$HOME/Android/Sdk}
 jar=${ANDROID_JAR:-$sdk/platforms/android-35/android.jar}
 bt=${BUILD_TOOLS:-$sdk/build-tools/35.0.0}
 [[ -f "$jar" && -f "$bt/core-lambda-stubs.jar" ]] || { echo "SDK 35 veya Build Tools bulunamadı" >&2;exit 1; }
 export PATH="$bt:$PATH"
 key=${SIGNING_STORE:-$root/.local/debug.p12}
 pass=pass:android
 if [[ -n ${SIGNING_STORE:-} ]];then
  [[ "$key" = /* && -f "$key" && ${SIGNING_PASSWORD_FILE:-} = /* && -f "$SIGNING_PASSWORD_FILE" ]] || { echo "İmza için mutlak dosya yolları gerekli" >&2;exit 1; }
  pass=file:$SIGNING_PASSWORD_FILE
 elif [[ ! -f "$key" ]];then
  keytool -genkeypair -keystore "$key" -alias debug -keyalg RSA -keysize 3072 -validity 3650 -storetype PKCS12 -storepass android -dname 'CN=Local Debug'
 fi
 radio=${RADIO_MAC:-}
 [[ -z $radio || $radio =~ ^([a-fA-F0-9]{2}:){5}[a-fA-F0-9]{2}$ ]] || { echo "RADIO_MAC geçersiz" >&2; exit 1; }
 radio=${radio^^}
 for app in hfptest relay performance;do
  cp -r apps/"$app" "$work/"
  (
   cd "$work/$app"
   mkdir classes out
   sed -i "s/@PEER_SUFFIX@/$peer/g" src/*.java
   assets=(); extra=(); cpflags=()
   if [[ $app == relay ]]; then
    name=POCO-HFP-Auto-v3.1; api=30
    assets=(-A assets); extra=(stubs/*.java); cpflags=(--classpath classes)
    sed -i "s/@PEER_SUFFIX@/${peer:-AA:BB}/g" mocks/BluetoothDevice.java
   elif [[ $app == performance ]];then
    name=Performance-v4.15; api=27; assets=(-A assets)
    sed -i "s/@RADIO_MAC@/$radio/g" src/Main.java assets/index.html
   else
    name=HFP-Test-v1.2; api=27
   fi
   java com.sun.tools.javac.Main -encoding UTF-8 -source 8 -target 8 -bootclasspath "$jar:$bt/core-lambda-stubs.jar" -d classes src/*.java "${extra[@]}"
   if [[ $app == relay ]];then
    java com.sun.tools.javac.Main -cp classes -d mockout mocks/*.java stubs/{IXposedHookLoadPackage,XC_LoadPackage,XC_MethodHook}.java
    java -ea -cp mockout:classes de.robv.android.xposed.XposedBridge
   fi
   d8 --min-api "$api" --lib "$jar" "${cpflags[@]}" --output out classes/tr/ma/*/*.class
   aapt2 compile --dir res -o out/res.zip
   aapt2 link -I "$jar" --manifest AndroidManifest.xml "${assets[@]}" -o out/test.apk out/res.zip
   (cd out;zip -q test.apk classes.dex)
   zipalign -f 4 out/test.apk out/aligned.apk
   apksigner sign --ks "$key" --ks-pass "$pass" --v4-signing-enabled false --out "$work/$name.apk" out/aligned.apk
   apksigner verify --verbose "$work/$name.apk"
   mv "$work/$name.apk" "$root/dist/"
  )
 done
 (cd dist; zip -q "$work/Android-Apps.zip" HFP-Test-v1.2.apk POCO-HFP-Auto-v3.1.apk Performance-v4.15.apk)
 mv "$work/Android-Apps.zip" dist/
fi
(cd dist
 files=(BT-Sink-v1.6.zip HFP-Speaker-v2.2.zip POCO-HFP-Audio-v3.0.zip)
 if [[ ${1:-} != modules ]];then files+=(Android-Apps.zip Performance-v4.15.apk HFP-Test-v1.2.apk POCO-HFP-Auto-v3.1.apk);fi
 sha256sum "${files[@]}" > SHA256SUMS
 sha256sum -c SHA256SUMS)
