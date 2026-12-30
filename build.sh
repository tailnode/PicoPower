#!/bin/bash
set -euo pipefail
cd "$(dirname "$0")"
if [[ -n ${ANDROID_HOME:-} ]]; then
    api="$ANDROID_HOME/platforms/android-35/android.jar"
    tools="$ANDROID_HOME/build-tools/${BUILD_TOOLS_VERSION:-35.0.0}"
else
    api=../.tools/android-35/android.jar
    tools=../.tools/android-15
    export JAVA_HOME="$PWD/../.tools/jdk/Contents/Home"
fi
export PATH="${JAVA_HOME:+$JAVA_HOME/bin:}$tools:$PATH"
[[ -r "$api" ]] || { echo 'Missing Android platform 35. Check ANDROID_HOME.' >&2; exit 1; }
for tool in java javac jar aapt2 d8 zip zipalign apksigner; do
    command -v "$tool" >/dev/null || { echo "Missing tool: $tool" >&2; exit 1; }
done
out=build
mkdir -p "$out"
work=$(mktemp -d "$out/run.XXXXXXXX")
trap 'rm -rf "$work"' EXIT
javac --release 11 -encoding UTF-8 -classpath "$api" -d "$work" ./*.java
java -cp "$work" local.pico.power.MeterTest
(cd "$work" && jar cf app.jar $(find local -name '*.class' ! -name '*Test.class'))
aapt2 compile --dir res -o "$work/resources.zip"
aapt2 link -I "$api" --manifest AndroidManifest.xml -R "$work/resources.zip" -o "$work/base.apk"
compiler=(d8)
if [[ -n ${D8_JAR:-} ]]; then
    compiler=(java -cp "$D8_JAR" com.android.tools.r8.D8)
fi
"${compiler[@]}" --min-api 31 --lib "$api" --output "$work" "$work/app.jar"
(cd "$work" && zip -q base.apk classes.dex)
zipalign -f 4 "$work/base.apk" "$work/aligned.apk"
if [[ -n ${PICO_KEYSTORE:-} ]]; then
    apksigner sign --ks "$PICO_KEYSTORE" --out "$work/PicoPower.apk" "$work/aligned.apk"
    apksigner verify "$work/PicoPower.apk"
    mv "$work/PicoPower.apk" "$out/PicoPower.apk"
    echo 'Signed APK: build/PicoPower.apk'
else
    mv "$work/aligned.apk" "$out/PicoPower-unsigned.apk"
    echo 'Unsigned APK: build/PicoPower-unsigned.apk'
fi
