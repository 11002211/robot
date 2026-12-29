#!/bin/bash
set -eu
: "${SDK:?Android SDK yolu}" "${KEYSTORE:?Anahtar dosyası}" "${KS_PASS:?Parola}"
bt="${BT:-$SDK/build-tools/34.0.0}"
api="$SDK/platforms/android-34/android.jar"
out=$(mktemp -d)
trap 'rm -rf "$out"' EXIT
mkdir "$out/classes"
"$bt/aapt2" link -I "$api" --manifest AndroidManifest.xml -o "$out/base.apk"
if [ -n "${ECJ:-}" ]; then
 java -jar "$ECJ" -8 -proc:none -cp "$api" -d "$out/classes" *.java
else
 javac -source 8 -target 8 -classpath "$api" -d "$out/classes" *.java
fi
"$bt/d8" --min-api 26 --lib "$api" --output "$out" "$out"/classes/org/robot/iz/*.class
(cd "$out" && python3 -c 'import zipfile; zipfile.ZipFile("base.apk","a").write("classes.dex")')
"$bt/zipalign" -f 4 "$out/base.apk" "$out/aligned.apk"
"$bt/apksigner" sign --v4-signing-enabled false --ks "$KEYSTORE" --ks-pass env:KS_PASS --out Robot-Iz.apk "$out/aligned.apk"
"$bt/apksigner" verify --verbose Robot-Iz.apk
sha256sum Robot-Iz.apk
