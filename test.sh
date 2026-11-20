#!/usr/bin/env sh
set -eu
cd "$(dirname "$0")"
mkdir -p build
jdk=
if [ -n "${JAVA_HOME:-}" ]; then jdk="$JAVA_HOME/bin/"; fi
"${jdk}javac" --release 21 --add-modules jdk.httpserver -encoding UTF-8 -d build \
    src/main/java/*.java src/test/java/SelfTest.java
exec "${jdk}java" --add-modules jdk.httpserver -Djava.awt.headless=true -cp build SelfTest "$@"
