#!/usr/bin/env bash
set -euo pipefail

# Import Apple's bundled WWDR and Developer ID intermediate CA certificates from
# Xcode into a temporary CI signing keychain. Fresh macOS machines often lack
# current intermediate CAs (e.g. WWDR G3/G6 or Developer ID G2) in System.keychain,
# which causes `security find-identity -v` and `codesign` to reject valid .p12 certs.

keychain_path="${1:?Usage: import-apple-intermediate-certs.sh <keychain-path>}"

find_cert_dir() {
  local dev_dir="${DEVELOPER_DIR:-}"
  if [[ -z "${dev_dir}" ]] && command -v xcode-select >/dev/null 2>&1; then
    dev_dir="$(xcode-select -p 2>/dev/null || true)"
  fi

  local candidate_dirs=()
  if [[ -n "${dev_dir}" && -d "${dev_dir}/../SharedFrameworks/DVTFoundation.framework/Versions/A/Resources" ]]; then
    candidate_dirs+=("$(cd "${dev_dir}/../SharedFrameworks/DVTFoundation.framework/Versions/A/Resources" && pwd)")
  fi

  local app
  shopt -s nullglob
  for app in /Applications/Xcode.app /Applications/Xcode*.app; do
    local res="${app}/Contents/SharedFrameworks/DVTFoundation.framework/Versions/A/Resources"
    if [[ -d "${res}" ]]; then
      candidate_dirs+=("${res}")
    fi
  done
  shopt -u nullglob

  local dir
  for dir in "${candidate_dirs[@]}"; do
    shopt -s nullglob
    local certs=("${dir}"/AppleWWDRCA*.cer "${dir}"/DeveloperIDCA*.cer)
    shopt -u nullglob
    if (( ${#certs[@]} > 0 )); then
      printf '%s\n' "${dir}"
      return 0
    fi
  done

  return 1
}

if ! cert_dir="$(find_cert_dir)"; then
  echo "::warning::Could not locate bundled Apple intermediate CA certificates in Xcode; relying on system keychains."
  exit 0
fi

shopt -s nullglob
certs=("${cert_dir}"/AppleWWDRCA*.cer "${cert_dir}"/DeveloperIDCA*.cer)
shopt -u nullglob

imported=0
for cert in "${certs[@]}"; do
  if security add-certificates -k "${keychain_path}" "${cert}" 2>/dev/null; then
    imported=$((imported + 1))
  fi
done

echo "Imported ${imported} Apple intermediate CA certificate(s) from ${cert_dir} into ${keychain_path}"
