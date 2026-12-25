#!/data/data/com.termux/files/usr/bin/bash
set -euo pipefail

PROJ="$(cd "$(dirname "$0")/.." && pwd)"
OUT="$PROJ/build/test-classes"

rm -rf "$OUT"
mkdir -p "$OUT"

javac --release 11 -d "$OUT" \
    $(find "$PROJ/src/com/icl/droidpostman/domain" "$PROJ/test" -name "*.java") \
    "$PROJ/src/com/icl/droidpostman/data/InMemoryCookieJar.java" \
    "$PROJ/src/com/icl/droidpostman/data/HttpUrlConnectionGateway.java"

java -cp "$OUT" com.icl.droidpostman.domain.usecase.DomainTest
java -cp "$OUT" com.icl.droidpostman.data.HttpGatewayTest
