#!/usr/bin/env bash
set -euo pipefail
work=$(mktemp -d)
trap 'rm -rf "$work"' EXIT
cd "$work"
# Synthetic, ephemeral keys and passwords; never production.
for alias in approved other; do
  keytool -genkeypair -alias "$alias" -keyalg RSA -keysize 2048 -validity 365 -dname "CN=$alias educational fixture" -storetype PKCS12 -keystore "$alias.p12" -storepass local-demo-only -keypass local-demo-only -noprompt >/dev/null 2>&1
done
keytool -exportcert -alias approved -keystore approved.p12 -storepass local-demo-only -file approved.cer >/dev/null 2>&1
keytool -importcert -alias approved -file approved.cer -keystore trust.p12 -storetype PKCS12 -storepass local-demo-only -noprompt >/dev/null 2>&1
printf 'original\n' > payload.txt
jar --create --file unsigned.jar payload.txt
for alias in approved other; do
  jarsigner -keystore "$alias.p12" -storepass local-demo-only -signedjar "$alias.jar" unsigned.jar "$alias" >/dev/null 2>&1
done
verify() { jarsigner -verify -strict -keystore trust.p12 -storetype PKCS12 -storepass local-demo-only "$1" approved; }
verify approved.jar
expect_reject() {
  if verify "$1" > reject.log 2>&1; then
    echo "Unexpected acceptance: $1" >&2; exit 1
  fi
  echo "Rejected $1"
}
expect_reject unsigned.jar
expect_reject other.jar
cp approved.jar tampered.jar
printf 'changed\n' > payload.txt
jar --update --file tampered.jar payload.txt
expect_reject tampered.jar
cp approved.jar extra.jar
printf 'extra\n' > extra.txt
jar --update --file extra.jar extra.txt
expect_reject extra.jar
echo 'JAR signature proof: 1 accepted, 4 rejected'
