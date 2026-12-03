#!/usr/bin/env bash
# Encrypts a value for a properties file. The value is read from stdin, so it stays out of shell history.
#   printf '%s' 'the-password' | FRAMEWORK_MASTER_KEY='...' scripts/encrypt-secret.sh
#   printf '%s' 'ENC(...)' | FRAMEWORK_MASTER_KEY='...' scripts/encrypt-secret.sh decrypt
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
MODE="${1:-encrypt}"
if [[ ! -d "$ROOT/framework-core/target/classes" ]]; then
  (cd "$ROOT" && mvn -q -B -pl framework-core -DskipTests compile)
fi
java -cp "$ROOT/framework-core/target/classes" com.framework.core.config.SecretCipher "$MODE"
