#!/usr/bin/env sh
# X O - build target/xo.jar (Maven if available, otherwise javac + jar)
set -e
cd "$(dirname "$0")/.."
if command -v mvn >/dev/null 2>&1; then
  mvn -q -DskipTests package
else
  echo "Maven not found: building with javac and jar..."
  rm -rf target/classes && mkdir -p target/classes
  find src/main/java -name "*.java" > target/sources.txt
  javac --release 17 -encoding UTF-8 -d target/classes @target/sources.txt
  jar --create --file target/xo.jar --main-class xo.client.XOClient -C target/classes .
fi
echo "Build OK: target/xo.jar"
