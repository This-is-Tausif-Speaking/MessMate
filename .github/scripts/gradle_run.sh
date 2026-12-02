#!/usr/bin/env bash
# Runs Gradle, streaming its output to the job log. On failure it republishes
# the compiler errors as ::error workflow annotations, so they show up in the
# PR checks UI (and via the Checks API) instead of being buried in the log,
# and appends a tail of the log to the job summary.
#
# Usage: bash .github/scripts/gradle_run.sh <gradle args...>
set -u

log_file="$(mktemp)"
trap 'rm -f "$log_file"' EXIT

gradle "$@" --console=plain 2>&1 | tee "$log_file"
status="${PIPESTATUS[0]}"

if [ "$status" -ne 0 ]; then
  ws="${GITHUB_WORKSPACE:-$PWD}/"

  esc() { printf '%s' "$1" | sed 's/%/%25/g; s/\r/%0D/g; s/\n/%0A/g'; }
  esc_prop() { esc "$1" | sed 's/:/%3A/g; s/,/%2C/g'; }

  # Kotlin:  e: file:///abs/path/File.kt:12:34 message
  #          e: /abs/path/File.kt:12:34 message
  # Java:    /abs/path/File.java:12: error: message
  # AAPT:    /abs/path/res/values/strings.xml:12:4: error: message
  # The KSP "ApplicationManager.getApplication() is null" line is logged with
  # an error prefix during Room processing but does not fail the build; skip it.
  grep -aE '(^e: |: error:)' "$log_file" \
    | grep -av 'ApplicationManager.getApplication()' \
    | head -n 50 | while IFS= read -r line; do
    if [[ "$line" =~ ^e:\ (file://)?([^:]+):([0-9]+):([0-9]+):?\ (.*)$ ]]; then
      file="${BASH_REMATCH[2]#"$ws"}"; ln="${BASH_REMATCH[3]}"; col="${BASH_REMATCH[4]}"; msg="${BASH_REMATCH[5]}"
      echo "::error file=$(esc_prop "$file"),line=$ln,col=$col::$(esc "$msg")"
    elif [[ "$line" =~ ^(file://)?([^:]+):([0-9]+):\ (error:\ )?(.*)$ ]]; then
      file="${BASH_REMATCH[2]#"$ws"}"; ln="${BASH_REMATCH[3]}"; msg="${BASH_REMATCH[5]}"
      echo "::error file=$(esc_prop "$file"),line=$ln::$(esc "$msg")"
    else
      echo "::error::$(esc "$line")"
    fi
  done

  if [ -n "${GITHUB_STEP_SUMMARY:-}" ]; then
    {
      echo "### Gradle failure (\`gradle $*\`)"
      echo ""
      echo '```'
      tail -n 60 "$log_file"
      echo '```'
    } >> "$GITHUB_STEP_SUMMARY"
  fi
fi

exit "$status"
