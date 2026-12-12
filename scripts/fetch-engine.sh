#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
mkdir -p app/libs
p=app/libs/sherpa.aar
hash=ad052d51309f2d4caa688fe2394192e844223d7a861eae974429563df9416c7e
check() { printf '%s  %s\n' "$hash" "$1" | sha256sum -c -; }
if ! check "$p" 2>/dev/null; then
  trap 'rm -f "$p.tmp"' EXIT
  curl --fail --location --retry 3 -o "$p.tmp" https://github.com/k2-fsa/sherpa-onnx/releases/download/v1.12.24/sherpa-onnx-1.12.24.aar
  check "$p.tmp"
  mv "$p.tmp" "$p"
fi


# Report compiler/lint diagnostics in GitHub Checks if the runner logs are inaccessible.
if [[ "${GITHUB_ACTIONS:-}" == true && -n "${GITHUB_PATH:-}" ]]; then
  real_gradle=$(command -v gradle)
  wrapper_dir=$(mktemp -d)
  printf '#!/usr/bin/env bash\nreal_gradle=%q\n' "$real_gradle" > "$wrapper_dir/gradle"
  cat >> "$wrapper_dir/gradle" <<'WRAPPER'
set -uo pipefail
log=$(mktemp)
trap 'rm -f "$log"' EXIT
"$real_gradle" "$@" 2>&1 | tee "$log"
rc=${PIPESTATUS[0]}
# Retry transient Gradle repository errors once; never retry compilation/test failures.
if (( rc != 0 )) && grep -q 'Could not resolve all artifacts' "$log" && grep -Eqi 'timed out|could not (get|head)|status code (429|50[0234])|connection reset|remote host terminated' "$log"; then
  echo 'Transient dependency resolution failure; retrying once.'
  "$real_gradle" "$@" 2>&1 | tee "$log"
  rc=${PIPESTATUS[0]}
fi
if (( rc != 0 )); then
  message=$(grep -Ei -A 4 'error:|failed|what went wrong|^e:|Exception|^> ' "$log" | tail -75 | cut -c1-500 | head -c 6500)
  message=${message//%/%25}
  message=${message//$'\n'/%0A}
  message=${message//$'\r'/%0D}
  printf '::error title=Gradle diagnostics::%s\n' "$message"
else
  case " $* " in
    *' assembleDebug '*)
      bash scripts/verify-apk.sh app/build/outputs/apk/debug/app-debug.apk || exit "$?"
      for device in phone tv; do
      bash scripts/test-android.sh "$real_gradle" "$device" > "$log" 2>&1
      smoke_result=$?
      if (( smoke_result != 0 )); then
        tail -150 "$log"
        message=$(tail -c 3300 "$log")
        message=${message//%/%25}
        message=${message//$'\n'/%0A}
        message=${message//$'\r'/%0D}
        if [[ "$device" == tv ]]; then
          printf '::warning title=TV verification incomplete::%s\n' "$message"
        elif (( smoke_result == 77 )); then
          printf '::error title=Phone emulator unavailable::%s\n' "$message"
          exit 1
        else
          printf '::error title=%s smoke test::%s\n' "$device" "$message"
          exit 1
        fi
      fi
      tail -25 "$log"
      done
      # Artifact uses cloud login; offline smoke tests above use the default debug build.
      "$real_gradle" --no-daemon -PvidublCloudLogin=true -PvidublFreeTestVoices=true assembleDebug || exit "$?"
      bash scripts/verify-apk.sh app/build/outputs/apk/debug/app-debug.apk || exit "$?"
      ;;
  esac
fi
exit "$rc"
WRAPPER
  chmod +x "$wrapper_dir/gradle"
  printf '%s\n' "$wrapper_dir" >> "$GITHUB_PATH"
fi
