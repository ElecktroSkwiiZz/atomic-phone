#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
out="$(mktemp -d)"
trap 'rm -rf "$out"' EXIT
javac -d "$out" app/src/main/java/com/jbatomic/phone/ShieldRules.java tests/ShieldRulesTest.java app/src/main/java/com/jbatomic/phone/DialSearch.java tests/DialSearchTest.java
java -cp "$out" ShieldRulesTest

java -cp "$out" com.jbatomic.phone.DialSearchTest
