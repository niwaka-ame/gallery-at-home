#!/usr/bin/env bash
# Build the separate instrumentation APK. Uses the same SDK as the app.
set -euo pipefail
cd "$(dirname "$0")/../.."
: "${ANDROID_HOME:=${ANDROID_SDK_ROOT:-}}"
: "${ANDROID_HOME:?Set ANDROID_HOME to the Android SDK}"
tools="$ANDROID_HOME/build-tools/${BUILD_TOOLS_VERSION:-36.0.0}"
platform="$ANDROID_HOME/platforms/android-36/android.jar"
if [[ -n ${JAVA_HOME:-} ]]; then export PATH="$JAVA_HOME/bin:$PATH"; fi
out=$(mktemp -d)
trap 'rm -rf "$out"' EXIT
mkdir -p build "$out"/{classes,dex,assets/seed}
# The app can also stream the paintings normally if no local files are supplied.
if [[ $# -gt 0 ]]; then
    python3 - "$1" "$out/assets/seed" <<'PY'
from pathlib import Path
from hashlib import sha256
import json, shutil, sys
works = json.loads(Path("app/src/main/assets/collection.json").read_text())["works"]
urls = {w["id"]:w["large"] for w in works}
for work in ["AIC-1933.433", "AIC-1954.326", "MET-436535"]:
    filename = sha256(urls[work].encode()).hexdigest() + ".img"
    shutil.copyfile(Path(sys.argv[1]) / (work + ".jpg"), Path(sys.argv[2]) / filename)
PY
fi
"$tools/aapt2" link -o "$out/test.apk" -I "$platform" --manifest tests/android/AndroidManifest.xml \
    -A "$out/assets" -0 img
javac -implicit:none -sourcepath app/src/main/java -encoding UTF-8 -source 8 -target 8 \
    -Xlint:-options -bootclasspath "$platform:$tools/core-lambda-stubs.jar" \
    -d "$out/classes" tests/android/RenderCheck.java
jar cf "$out/test.jar" -C "$out/classes" .
"$tools/d8" --release --min-api 23 --lib "$platform" --output "$out/dex" "$out/test.jar"
(cd "$out/dex" && jar uf "$out/test.apk" classes*.dex)
"$tools/zipalign" -f 4 "$out/test.apk" build/render-test-unsigned.apk
echo "Built build/render-test-unsigned.apk"
