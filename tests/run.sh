#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
OUT=$(mktemp -d)
trap 'rm -rf "$OUT"' EXIT
if [[ -n ${JAVA_HOME:-} ]]; then export PATH="$JAVA_HOME/bin:$PATH";fi
javac -encoding UTF-8 -d "$OUT" app/src/main/java/org/galleryathome/tv/{Walk,Renditions,DecodePolicy,ImageDisk}.java tests/{LogicTest,QualityTest}.java
java -cp "$OUT" org.galleryathome.tv.LogicTest
python3 tests/catalogue.py "$OUT/works.tsv"
java -cp "$OUT" org.galleryathome.tv.QualityTest "$OUT/works.tsv"
