#!/usr/bin/env bash
set -eu
cd "$(dirname "$0")"
mvn -B -ntp package dependency:build-classpath -Dmdep.outputFile=target/native-cp
generated=$(mktemp -d target/clover-metadata.XXXXXX)
trap 'rm -rf "$generated"' EXIT
cp="target/classes:$(cat target/native-cp)"
javac --release 17 -cp "$cp:target/test-classes" -proc:only \
  -processorpath target/classes \
  -d "$generated" src/test/java/com/github/clover/clover/*.java
cp="$generated:target/test-classes:$cp"
repo=com.github.clover.clover.UserRepository
java -cp "$cp" com.github.clover.clover.NativeSmoke "$repo"
native-image -Ob --no-fallback -cp "$cp" com.github.clover.clover.NativeSmoke -o target/clover-smoke
target/clover-smoke "$repo"
