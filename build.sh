#!/bin/bash
# Manual APK build (no Gradle): aapt2 -> javac -> d8 (app + mail jars) -> zipalign -> apksigner
#
# Requirements:
#   - JDK 17 (JAVA_HOME or java/javac/keytool on PATH)
#   - Android SDK with platform android-34 and build-tools 34.0.0
#     (ANDROID_HOME or ANDROID_SDK_ROOT)
# The JavaMail jars are downloaded from Maven Central on first build.
# A local signing keystore is generated on first build under keystore/
# (never commit it; it is in .gitignore).
set -euo pipefail
cd "$(dirname "$0")"

if [ -n "${JAVA_HOME:-}" ]; then
    export PATH="$JAVA_HOME/bin:$PATH"
fi
SDK="${ANDROID_HOME:-${ANDROID_SDK_ROOT:-}}"
if [ -z "$SDK" ]; then
    echo "Set ANDROID_HOME (or ANDROID_SDK_ROOT) to your Android SDK." >&2
    exit 1
fi
BT="$SDK/build-tools/34.0.0"
ANDROID_JAR="$SDK/platforms/android-34/android.jar"

mkdir -p libs
MAIL_JAR="$PWD/libs/android-mail-1.6.7.jar"
ACT_JAR="$PWD/libs/android-activation-1.6.7.jar"
[ -f "$MAIL_JAR" ] || curl -sSL -o "$MAIL_JAR" \
    https://repo1.maven.org/maven2/com/sun/mail/android-mail/1.6.7/android-mail-1.6.7.jar
[ -f "$ACT_JAR" ] || curl -sSL -o "$ACT_JAR" \
    https://repo1.maven.org/maven2/com/sun/mail/android-activation/1.6.7/android-activation-1.6.7.jar

OUT=build
rm -rf "$OUT"
mkdir -p "$OUT/classes" "$OUT/dex" "$OUT/resmeta/META-INF"

# JavaMail provider resources must sit at the APK root for the classloader to find them.
for j in "$MAIL_JAR" "$ACT_JAR"; do
    (cd "$OUT/resmeta" && unzip -o -q "$j" 'META-INF/mailcap*' 'META-INF/javamail*' || true)
done
rm -f "$OUT/resmeta/META-INF/MANIFEST.MF"

# 1) resources + manifest -> base apk
"$BT/aapt2" compile --dir src/res -o "$OUT/res.zip"
"$BT/aapt2" link -o "$OUT/base.apk" -I "$ANDROID_JAR" \
    --manifest src/AndroidManifest.xml "$OUT/res.zip"

# 2) java -> dex (app classes + mail libraries)
javac -encoding UTF-8 --release 8 \
    -cp "$ANDROID_JAR:$MAIL_JAR:$ACT_JAR" \
    -d "$OUT/classes" $(find src/java -name '*.java')
"$BT/d8" --lib "$ANDROID_JAR" --min-api 26 --output "$OUT/dex" \
    $(find "$OUT/classes" -name '*.class') "$MAIL_JAR" "$ACT_JAR"

# 3) pack dex + javamail resources, align, sign
cp "$OUT/base.apk" "$OUT/unsigned.apk"
(cd "$OUT/dex" && zip -q "../unsigned.apk" classes.dex)
(cd "$OUT/resmeta" && zip -q -r "../unsigned.apk" META-INF)
"$BT/zipalign" -f 4 "$OUT/unsigned.apk" "$OUT/aligned.apk"

KS="$PWD/keystore/simplemailtalk.keystore"
if [ ! -f "$KS" ]; then
    mkdir -p keystore
    PW=$(head -c 24 /dev/urandom | base64 | tr -d '/+=' | head -c 24)
    echo "$PW" > "$PWD/keystore/.pass"
    chmod 600 "$PWD/keystore/.pass"
    keytool -genkeypair -keystore "$KS" -alias simplemailtalk -keyalg RSA -keysize 2048 \
        -validity 10000 -storepass "$PW" -keypass "$PW" \
        -dname "CN=android-mail-chat, O=local"
fi
PW=$(cat "$PWD/keystore/.pass")

"$BT/apksigner" sign --ks "$KS" --ks-pass "pass:$PW" --key-pass "pass:$PW" \
    --out simplemailtalk.apk "$OUT/aligned.apk"
"$BT/apksigner" verify --print-certs simplemailtalk.apk | head -3
"$BT/aapt2" dump badging simplemailtalk.apk | grep -E "package:|application-label:|sdkVersion|targetSdkVersion" || true
ls -la simplemailtalk.apk
