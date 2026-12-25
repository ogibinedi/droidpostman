#!/data/data/com.termux/files/usr/bin/bash
set -euo pipefail

PROJ="$(cd "$(dirname "$0")" && pwd)"
BUILD="$PROJ/build"
ANDROID_JAR="$PROJ/tools/android.jar"
VERSION_FILE="$PROJ/version.properties"
KS_PROPS="$PROJ/keystore.properties"
APP_ID="com.icl.droidpostman"
AUTHOR="Igoy Creative Lab."
LICENSE_NAME="MIT"

if [ ! -f "$VERSION_FILE" ]; then
    echo "Missing $VERSION_FILE" >&2
    exit 1
fi
source "$VERSION_FILE"
BUILD_DATE="$(date -u +%Y-%m-%d)"
OUT="$PROJ/DroidPostman-v${VERSION_NAME}+${VERSION_CODE}.apk"

if [ ! -f "$KS_PROPS" ]; then
    mkdir -p "$PROJ/tools"
    GEN_PASS="$(python3 -c 'import secrets, string; a = string.ascii_letters + string.digits; print("".join(secrets.choice(a) for _ in range(24)))')"
    cat > "$KS_PROPS" <<EOF
storeFile=tools/droidpostman.jks
storePassword=$GEN_PASS
keyAlias=droidpostman
keyPassword=$GEN_PASS
EOF
    chmod 600 "$KS_PROPS"
    echo "Created $KS_PROPS (keep this file private and back it up!)"
fi
source "$KS_PROPS"
KEYSTORE="$PROJ/$storeFile"

rm -rf "$BUILD"
mkdir -p "$BUILD/res" "$BUILD/gen/com/icl/droidpostman" "$BUILD/classes" "$BUILD/dex"

# Generate BuildConfig from version.properties
cat > "$BUILD/gen/com/icl/droidpostman/BuildConfig.java" <<EOF
package com.icl.droidpostman;

public final class BuildConfig {
    public static final String APPLICATION_ID = "$APP_ID";
    public static final String VERSION_NAME = "$VERSION_NAME";
    public static final int VERSION_CODE = $VERSION_CODE;
    public static final String BUILD_DATE = "$BUILD_DATE";
    public static final String AUTHOR = "$AUTHOR";
    public static final String LICENSE = "$LICENSE_NAME";

    private BuildConfig() {}
}
EOF

echo "[1/6] aapt2 compile"
aapt2 compile --dir "$PROJ/res" -o "$BUILD/res/resources.zip"

echo "[2/6] aapt2 link (v${VERSION_NAME}, build ${VERSION_CODE})"
aapt2 link -o "$BUILD/unsigned.apk" -I "$ANDROID_JAR" \
    --manifest "$PROJ/AndroidManifest.xml" --java "$BUILD/gen" \
    --version-code "$VERSION_CODE" --version-name "$VERSION_NAME" \
    --min-sdk-version 26 --target-sdk-version 34 "$BUILD/res/resources.zip"

echo "[3/6] javac"
javac --release 11 -Xlint:-options -classpath "$ANDROID_JAR" -d "$BUILD/classes" \
    $(find "$PROJ/src" "$BUILD/gen" -name "*.java")

echo "[4/6] d8"
d8 --min-api 26 --lib "$ANDROID_JAR" --output "$BUILD/dex" \
    $(find "$BUILD/classes" -name "*.class")

echo "[5/6] add classes.dex"
python3 -c "import sys,zipfile; z=zipfile.ZipFile(sys.argv[1],'a',zipfile.ZIP_DEFLATED); z.write(sys.argv[2],'classes.dex'); z.close()" \
    "$BUILD/unsigned.apk" "$BUILD/dex/classes.dex"

echo "[6/6] zipalign + sign"
zipalign -f 4 "$BUILD/unsigned.apk" "$BUILD/aligned.apk"
if [ ! -f "$KEYSTORE" ]; then
    keytool -genkeypair -keystore "$KEYSTORE" -storetype JKS \
        -alias "$keyAlias" -keyalg RSA -keysize 2048 -validity 10000 \
        -storepass "$storePassword" -keypass "$keyPassword" \
        -dname "CN=DroidPostman, O=Igoy Creative Lab., C=ID" >/dev/null 2>&1
    chmod 600 "$KEYSTORE"
    echo "Generated JKS keystore: $KEYSTORE"
fi

rm -f "$PROJ/DroidPostman.apk" "$PROJ/DroidPostman.apk.idsig"
apksigner sign --ks "$KEYSTORE" --ks-key-alias "$keyAlias" \
    --ks-pass "pass:$storePassword" --key-pass "pass:$keyPassword" \
    --out "$OUT" "$BUILD/aligned.apk"
apksigner verify "$OUT" && echo "Signature OK ($OUT)"
ls -lh "$OUT"

DOWNLOADS="$HOME/storage/downloads"
if [ -d "$DOWNLOADS" ]; then
    rm -f "$DOWNLOADS/DroidPostman.apk" "$DOWNLOADS"/DroidPostman-v*.apk
    cp "$OUT" "$DOWNLOADS/" && echo "Copied to $DOWNLOADS/$(basename "$OUT")"
fi
