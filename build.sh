#!/bin/bash
set -eu
: "${SDK:?Android SDK yolu}" "${KEYSTORE:?Anahtar dosyası}" "${KS_PASS:?Parola}"
bt="${BT:-$SDK/build-tools/34.0.0}"
api="$SDK/platforms/android-34/android.jar"
out=$(mktemp -d)
trap 'rm -rf "$out"' EXIT
mkdir "$out/classes"
xz="$out/xz.jar"
z="$out/zstd.aar"
if [ -n "${MAP_DEPS:-}" ]; then
 cp "$MAP_DEPS/xz.jar" "$xz"
 cp "$MAP_DEPS/zstd.aar" "$z"
else
 curl --retry 3 -fsSL https://repo.maven.apache.org/maven2/org/tukaani/xz/1.10/xz-1.10.jar -o "$xz"
 curl --retry 3 -fsSL https://repo.maven.apache.org/maven2/com/github/luben/zstd-jni/1.5.6-9/zstd-jni-1.5.6-9.aar -o "$z"
fi
echo "95c63c1a55b22dd6453890a419cc1a640f790bbf7d8ae82db1e30aefefb08888  $xz"|sha256sum -c -
echo "2a12ef28305a42c967bb0ad7ab13b87b33e70eb0df29e487979e11b390c7109f  $z"|sha256sum -c -
unzip -p "$z" classes.jar > "$out/zstd.jar"
zip -qd "$xz" 'META-INF/versions/*'
cpmap="$api:$xz:$out/zstd.jar"
if [ -n "${MAP_DEPS:-}" ]; then
 cp "$MAP_DEPS/r8-8.5.35.jar" "$out/d8.jar"
else
 curl -fsSL --retry 3 https://dl.google.com/dl/android/maven2/com/android/tools/r8/8.5.35/r8-8.5.35.jar -o "$out/d8.jar"
fi
echo "4733945987ee0a840fafc34080b135259e01678412e07212b23f706334290294  $out/d8.jar" |sha256sum -c -
"$bt/aapt2" link -I "$api" --manifest AndroidManifest.xml -o "$out/base.apk"
if [ -n "${ECJ:-}" ]; then
 java -jar "$ECJ" -8 -proc:none -cp "$cpmap" -d "$out/classes" *.java
else
 javac -source 8 -target 8 -classpath "$cpmap" -d "$out/classes" *.java
fi
java -cp "$out/d8.jar" com.android.tools.r8.D8 --min-api 26 --lib "$api" --output "$out" "$out"/classes/org/robot/iz/*.class "$xz" "$out/zstd.jar"
(cd "$out" && unzip -q zstd.aar "jni/*/*.so" && mv jni lib && zip -qr base.apk classes*.dex lib)
"$bt/zipalign" -f 4 "$out/base.apk" "$out/aligned.apk"
"$bt/apksigner" sign --v4-signing-enabled false --ks "$KEYSTORE" --ks-pass env:KS_PASS --out Robot-Iz.apk "$out/aligned.apk"
"$bt/apksigner" verify --verbose Robot-Iz.apk
sha256sum Robot-Iz.apk
