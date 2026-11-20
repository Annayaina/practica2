#!/usr/bin/env sh
set -eu
cd "$(dirname "$0")"
mkdir -p build
jdk=
if [ -n "${JAVA_HOME:-}" ]; then jdk="$JAVA_HOME/bin/"; fi
"${jdk}javac" --release 21 -encoding UTF-8 -d build src/main/java/*.java
exec "${jdk}java" -cp build Main "$@"
