#!/usr/bin/env bash
# Publish :sdk to Maven Central using credentials from private.properties.
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
cd "$ROOT"
PROPS="${ROOT}/private.properties"
if [[ ! -f "$PROPS" ]]; then
  echo "error: missing private.properties (see private.properties.example)" >&2
  exit 1
fi
GRADLE_ARGS=()
while IFS='=' read -r key value; do
  [[ -z "${key}" || "${key}" =~ ^# ]] && continue
  GRADLE_ARGS+=("-P${key}=${value}")
done < "$PROPS"
exec ./gradlew :sdk:publishToMavenCentral "${GRADLE_ARGS[@]}" "$@"