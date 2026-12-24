#!/usr/bin/env bash
set -euo pipefail

# Ensure Homebrew and Android SDK paths are available on self-hosted macOS runners,
# especially when running under launchd (LaunchAgent) with a minimal default PATH.

prepend_path() {
  local dir="$1"
  if [[ -d "${dir}" ]]; then
    if [[ -n "${GITHUB_PATH:-}" ]]; then
      echo "${dir}" >> "${GITHUB_PATH}"
    fi
    case ":${PATH}:" in
      *":${dir}:"*) ;;
      *) export PATH="${dir}:${PATH}" ;;
    esac
  fi
}

prepend_path "/opt/homebrew/bin"
prepend_path "/opt/homebrew/sbin"
prepend_path "/usr/local/bin"

if [[ -z "${ANDROID_HOME:-}" && -z "${ANDROID_SDK_ROOT:-}" ]]; then
  if [[ -d "${HOME}/Library/Android/sdk" ]]; then
    if [[ -n "${GITHUB_ENV:-}" ]]; then
      {
        echo "ANDROID_HOME=${HOME}/Library/Android/sdk"
        echo "ANDROID_SDK_ROOT=${HOME}/Library/Android/sdk"
      } >> "${GITHUB_ENV}"
    fi
    echo "Configured ANDROID_HOME=${HOME}/Library/Android/sdk"
  fi
fi
