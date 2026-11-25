#!/bin/sh
set -eu
cd "$(dirname "$0")"
mkdir -p build
"${JAVA_HOME:+$JAVA_HOME/bin/}javac" --release 11 -encoding UTF-8 -d build src/*.java src/ast/*.java src/visitor/*.java src/symbols/*.java src/types/*.java test/*.java
