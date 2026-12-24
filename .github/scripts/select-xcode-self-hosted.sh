#!/usr/bin/env bash
set -euo pipefail

# Select an installed Xcode matching the requested major version without requiring sudo.
# Intended for self-hosted macOS runners where passwordless sudo is not enabled.

required_major="${1:?Usage: select-xcode-self-hosted.sh <major-version>}"

if command -v xcodebuild >/dev/null 2>&1; then
  active_version="$(xcodebuild -version 2>/dev/null | awk 'NR==1 { print $2 }' || true)"
  if [[ "${active_version}" == "${required_major}" || "${active_version}" == "${required_major}."* ]]; then
    echo "Active Xcode ${active_version} already matches required major version ${required_major}."
    exit 0
  fi
fi

best_version=""
best_app=""
shopt -s nullglob
for app in /Applications/Xcode*.app; do
  plist="${app}/Contents/version.plist"
  [[ -f "${plist}" ]] || continue
  version="$(/usr/libexec/PlistBuddy -c 'Print :CFBundleShortVersionString' "${plist}" 2>/dev/null || true)"
  if [[ "${version}" == "${required_major}" || "${version}" == "${required_major}."* ]]; then
    if [[ -z "${best_version}" ]] || [[ "$(printf '%s\n%s\n' "${best_version}" "${version}" | sort -V | tail -n 1)" == "${version}" ]]; then
      best_version="${version}"
      best_app="${app}"
    fi
  fi
done
shopt -u nullglob

if [[ -z "${best_app}" ]]; then
  echo "::error::Could not find an Xcode ${required_major}.x installation in /Applications on this self-hosted runner."
  echo "Installed Xcode bundles:"
  ls -d /Applications/Xcode*.app 2>/dev/null || echo "  (none)"
  exit 1
fi

developer_dir="${best_app}/Contents/Developer"
echo "Selecting Xcode ${best_version} via DEVELOPER_DIR=${developer_dir}"
if [[ -n "${GITHUB_ENV:-}" ]]; then
  echo "DEVELOPER_DIR=${developer_dir}" >> "${GITHUB_ENV}"
fi
