#!/bin/bash
set -eu
B=${BUILD_TOOLS:-/tmp/sdk/android-15}
K=${KOTLIN_HOME:-/tmp/sdk/kotlinc}
A=${ANDROID_JAR:-/tmp/sdk/android-35/android.jar}
mkdir -p out
"$B/aapt2" compile --dir res -o out/res.zip
"$B/aapt2" link -I "$A" --manifest AndroidManifest.xml -o out/base.apk out/res.zip
"$K/bin/kotlinc" *.kt -classpath "$A" -jvm-target 1.8 -d out/code.jar
"$B/d8" --min-api 26 --lib "$A" --output out out/code.jar "$K/lib/kotlin-stdlib.jar"
(cd out && zip -q base.apk classes.dex)
"$B/zipalign" -f 4 out/base.apk out/aligned.apk
key=${KEYSTORE:-out/test.p12}
if [ -z "${STORE_PASS:-}" ]; then
 [ -f out/pass ] || (umask 077 && openssl rand -hex 24 > out/pass)
 export STORE_PASS=$(cat out/pass)
fi
if [ ! -e "$key" ]; then
 keytool -genkeypair -keystore "$key" -storepass:env STORE_PASS -alias pdfwall -keyalg RSA -keysize 3072 -validity 9500 -dname CN=PDFWall
fi
"$B/apksigner" sign --ks "$key" --ks-pass env:STORE_PASS --out out/PDFWall.apk out/aligned.apk
"$B/apksigner" verify --verbose out/PDFWall.apk
