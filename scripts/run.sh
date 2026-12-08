#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$ROOT_DIR"

if [[ -f ".env" ]]; then
  set -a
  # shellcheck disable=SC1091
  source ".env"
  set +a
fi

JAR="target/orbit-mission-control-1.0.0-all.jar"
if [[ ! -f "$JAR" ]]; then
  echo "Building ORBIT executable package..."
  mvn -q clean package -DskipTests
fi

exec java -jar "$JAR" "$@"
