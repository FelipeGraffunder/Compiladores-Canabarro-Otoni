#!/bin/sh
set -eu
cd "$(dirname "$0")"
sh compilar.sh
"${JAVA_HOME:+$JAVA_HOME/bin/}java" -cp build ParserTest
"${JAVA_HOME:+$JAVA_HOME/bin/}java" -cp build AstTest
"${JAVA_HOME:+$JAVA_HOME/bin/}java" -cp build SymbolTableTest
"${JAVA_HOME:+$JAVA_HOME/bin/}java" -cp build IdentificacaoTest
"${JAVA_HOME:+$JAVA_HOME/bin/}java" -cp build TiposTest
