#!/usr/bin/env bash
# Build from a local Android SDK and JDK. No Maven or network downloads.
set -euo pipefail
# A release always needs the saved key and a separate password file.
release=false
if [[ $# -gt 0 ]]; then
  [[ $# -eq 3 && $1 == --release ]] || { echo "Usage: bash build.sh [--release KEYSTORE PASSWORD_FILE]" >&2; exit 2; }
  [[ -f $2 && -s $3 ]] || { echo "Missing release keystore or password file" >&2; exit 2; }
  release=true
  release_key="$(realpath "$2")"
  release_password="$(realpath "$3")"
fi
cd "$(dirname "$0")"
: "${ANDROID_HOME:=${ANDROID_SDK_ROOT:-}}"
: "${ANDROID_HOME:?Set ANDROID_HOME to the Android SDK}"
TOOLS="$ANDROID_HOME/build-tools/${BUILD_TOOLS_VERSION:-36.0.0}"
PLATFORM="$ANDROID_HOME/platforms/android-36/android.jar"
if [[ -n ${JAVA_HOME:-} ]]; then export PATH="$JAVA_HOME/bin:$PATH"; fi
test -e "$PLATFORM" && test -x "$TOOLS/aapt2" || { echo 'Install platforms;android-36 and build-tools;36.0.0' >&2; exit 1; }
OUT=$(mktemp -d)
trap 'rm -rf "$OUT"' EXIT
SRC=app/src/main
mkdir -p build "$OUT"/{java,classes,dex,assets}
# Keep the repository's previews grouped by museum. The app reads ordinary
# assets/thumbs/*.webp files, so no archives are unpacked on the TV.
cp -R "$SRC/assets/." "$OUT/assets/"
for archive in "$PWD"/artwork/thumbnails/*.zip; do
  (cd "$OUT/assets" && jar xf "$archive")
done
cp LICENSE NOTICE "$OUT/assets/"
"$TOOLS/aapt2" compile --dir "$SRC/res" -o "$OUT/res.zip"
"$TOOLS/aapt2" link -o "$OUT/raw.apk" -I "$PLATFORM" --manifest "$SRC/AndroidManifest.xml" \
  --java "$OUT/java" -A "$OUT/assets" -0 webp -0 jpg "$OUT/res.zip"
find "$SRC/java" "$OUT/java" -name '*.java' | sort > "$OUT/sources"
javac -encoding UTF-8 -source 8 -target 8 -Xlint:-options -bootclasspath "$PLATFORM:$TOOLS/core-lambda-stubs.jar" -d "$OUT/classes" @"$OUT/sources"
jar cf "$OUT/code.jar" -C "$OUT/classes" .
"$TOOLS/d8" --release --min-api 23 --lib "$PLATFORM" --output "$OUT/dex" "$OUT/code.jar"
(cd "$OUT/dex" && jar uf "$OUT/raw.apk" classes*.dex)
"$TOOLS/zipalign" -f 4 "$OUT/raw.apk" "$OUT/aligned.apk"
if $release; then
  KEY="$release_key"
  ALIAS=gallery
  PASS="file:$release_password"
else
  KEY="${GALLERY_KEYSTORE:-$HOME/.android/gallery-at-home-debug.p12}"
  if [[ ! -e "$KEY" && -z "${GALLERY_KEYSTORE:-}" ]]; then
   mkdir -p "$(dirname "$KEY")"
   (umask 077; keytool -genkeypair -alias gallery -keystore "$KEY" -storepass android -keypass android -storetype PKCS12 -keyalg RSA -keysize 3072 -validity 10000 -dname "CN=Gallery at Home Development")
  fi
  if [[ -n "${GALLERY_KEYSTORE:-}" ]]; then : "${GALLERY_PASSWORD:?Set GALLERY_PASSWORD for your key}"; else export GALLERY_PASSWORD=android; fi
  export GALLERY_PASSWORD
  ALIAS="${GALLERY_ALIAS:-gallery}"
  PASS=env:GALLERY_PASSWORD
fi
"$TOOLS/apksigner" sign --ks "$KEY" --ks-key-alias "$ALIAS" --ks-pass "$PASS" --out "$OUT/signed.apk" "$OUT/aligned.apk"
"$TOOLS/apksigner" verify --verbose --print-certs "$OUT/signed.apk" > "$OUT/certificate"
if $release; then
  expected="53501c3fa7511bf59b6ed5f196b77842c1bd66a5df7f89f2a5b314c9a481df37"
  grep -Fxq "Signer #1 certificate SHA-256 digest: $expected" "$OUT/certificate" || {
    echo "Signing certificate does not match the Gallery at Home release certificate." >&2
    exit 1
  }
fi
grep 'certificate SHA-256 digest' "$OUT/certificate"
cp "$OUT/signed.apk" build/Gallery-at-Home.apk
echo "Built $PWD/build/Gallery-at-Home.apk"
