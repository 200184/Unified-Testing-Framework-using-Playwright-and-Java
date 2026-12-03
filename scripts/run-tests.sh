#!/usr/bin/env bash
# Orchestrator: builds the framework once, runs the requested suites, writes a summary,
# and exits non-zero if any suite failed. Used by the Jenkinsfile and by developers locally.
#
# Options (each can also be set as an environment variable of the same upper-case name):
#   --suite   all | core | ui | api | db | perf      (default: all)
#   --tags    JUnit tag expression, e.g. "smoke" or "TC-001 | TC-002"
#   --base-url URL of the system under test (blank = embedded demo app)
#   --env     name of framework-<env>.properties
#   --browser-path  local Chrome/Chromium binary for UI tests
#   --users / --duration   load shape for perf (perf suite only)
#   RUN_PERF=true  also runs the performance simulation after the selected suites
set -u

ROOT="$(cd "$(dirname "$0")/.." && pwd)"
SUITE="${SUITE:-all}"
TAGS="${TAGS:-}"
BASE_URL="${BASE_URL:-}"
ENV_NAME="${ENV_NAME:-}"
BROWSER_PATH="${BROWSER_PATH:-${UI_BROWSER_PATH:-}}"
PERF_USERS="${PERF_USERS:-10}"
PERF_DURATION="${PERF_DURATION:-30}"
RUN_PERF="${RUN_PERF:-false}"
OUT="$ROOT/target/orchestrator"
SIMULATION="com.framework.perf.UsersApiSimulation"

usage() {
  sed -n '2,15p' "$0" | sed 's/^# \{0,1\}//'
}

while [[ $# -gt 0 ]]; do
  case "$1" in
    --suite) SUITE="$2"; shift 2 ;;
    --tags) TAGS="$2"; shift 2 ;;
    --base-url) BASE_URL="$2"; shift 2 ;;
    --env) ENV_NAME="$2"; shift 2 ;;
    --browser-path) BROWSER_PATH="$2"; shift 2 ;;
    --users) PERF_USERS="$2"; shift 2 ;;
    --duration) PERF_DURATION="$2"; shift 2 ;;
    -h|--help) usage; exit 0 ;;
    *) echo "Unknown option: $1" >&2; usage >&2; exit 2 ;;
  esac
done

case "$SUITE" in
  all|core|ui|api|db|perf) ;;
  *) echo "Invalid --suite '$SUITE' (use all, core, ui, api, db or perf)" >&2; exit 2 ;;
esac

# Environment: must match a file in framework-core/src/main/resources/environments/
ENV_DIR="$ROOT/framework-core/src/main/resources/environments"
READ_ONLY=false
if [[ -n "$ENV_NAME" ]]; then
  if [[ ! -f "$ENV_DIR/$ENV_NAME.properties" ]]; then
    echo "Unknown environment '$ENV_NAME'. Available: $(ls "$ENV_DIR" | sed 's/\.properties$//' | tr '\n' ' ')" >&2
    exit 2
  fi
  if grep -q '^env.readOnly=true' "$ENV_DIR/$ENV_NAME.properties"; then
    READ_ONLY=true
    # Read-only environments run only the tests tagged "read", unless tags are given explicitly.
    [[ -z "$TAGS" ]] && TAGS="read"
  fi
fi

PROPS=()
[[ -n "$BASE_URL" ]] && PROPS+=("-Dapp.baseUrl=$BASE_URL")
[[ -n "$ENV_NAME" ]] && PROPS+=("-Denv=$ENV_NAME")
[[ -n "$BROWSER_PATH" ]] && PROPS+=("-Dui.browser.executablePath=$BROWSER_PATH")
[[ -n "$TAGS" ]] && PROPS+=("-Dtest.groups=$TAGS")

mkdir -p "$OUT"
SUMMARY="$OUT/summary.txt"
: > "$SUMMARY"
FAILED=0
echo "environment: ${ENV_NAME:-default}$([[ "$READ_ONLY" == "true" ]] && echo " (read-only)") | suite: $SUITE | tags: ${TAGS:-all}" >> "$SUMMARY"

# run_step NAME MAVEN_ARGS... : runs mvn, logs to target/orchestrator/NAME.log, records the result
run_step() {
  local name="$1"; shift
  local log="$OUT/$name.log"
  echo "==> $name"
  (cd "$ROOT" && mvn -B -ntp "$@" ${PROPS[@]+"${PROPS[@]}"}) > "$log" 2>&1
  local rc=$?
  local counts
  counts=$(grep -E "Tests run:" "$log" | tail -1 | sed 's/.*Tests run: //')
  if [[ $rc -eq 0 ]]; then
    echo "$name: PASSED${counts:+ ($counts)}" >> "$SUMMARY"
  else
    echo "$name: FAILED${counts:+ ($counts)} - see $log" >> "$SUMMARY"
    FAILED=1
  fi
  return $rc
}

# 1. Build and install all modules so the suites can resolve framework-core.
if ! run_step build install -DskipTests; then
  echo "build: FAILED - cannot run suites" >> "$SUMMARY"
  cat "$SUMMARY"
  exit 1
fi

# 2. Test suites. Each runs even when an earlier one failed, so one report covers everything.
want() { [[ "$SUITE" == "all" || "$SUITE" == "$1" ]]; }
want core && run_step core -pl framework-core test
want ui && run_step ui -pl ui-tests test
want api && run_step api -pl api-tests test
want db && run_step db -pl db-tests test

# 3. Performance: only when asked, because it is slower and not a functional gate.
if [[ "$SUITE" == "perf" || "$RUN_PERF" == "true" ]]; then
  if [[ "$READ_ONLY" == "true" ]]; then
    echo "perf: SKIPPED - load tests create data and cannot run in a read-only environment" >> "$SUMMARY"
  else
  run_step perf -pl perf-tests gatling:test \
    "-Dgatling.simulationClass=$SIMULATION" \
    "-Dperf.users=$PERF_USERS" "-Dperf.durationSeconds=$PERF_DURATION"
  fi
fi

# 4. HTML report (always, even when a suite failed): totals, per-module counts, failures.
REPORT_DIR="$ROOT/target/report"
if [[ -d "$ROOT/framework-core/target/classes" ]]; then
  java -cp "$ROOT/framework-core/target/classes" com.framework.core.report.ReportGenerator \
    "$ROOT" "$REPORT_DIR" "$SUMMARY" > "$OUT/report.log" 2>&1 \
    && echo "report: $REPORT_DIR/index.html" >> "$SUMMARY" \
    || echo "report: FAILED to generate - see $OUT/report.log" >> "$SUMMARY"
fi

echo
echo "===== Summary ====="
cat "$SUMMARY"
if [[ $FAILED -ne 0 ]]; then
  echo "Overall: FAILED"
  exit 1
fi
echo "Overall: PASSED"
