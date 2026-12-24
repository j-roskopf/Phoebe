#!/usr/bin/env bash
set -euo pipefail

# Restore the user's macOS keychain search list and remove temporary signing artifacts.
# Safe to run with `if: always()` on both self-hosted and GitHub-hosted macOS runners.

keychains_backup="${RUNNER_TEMP:-/tmp}/original-keychains.txt"
tf_keychains_backup="${RUNNER_TEMP:-/tmp}/testflight-prev-keychains.txt"
tf_default_backup="${RUNNER_TEMP:-/tmp}/testflight-prev-default-keychain.txt"
tf_keychain_path="${RUNNER_TEMP:-/tmp}/testflight-cloud-signing.keychain-db"

restore_list_file=""
if [[ -f "${keychains_backup}" ]]; then
  restore_list_file="${keychains_backup}"
elif [[ -f "${tf_keychains_backup}" ]]; then
  restore_list_file="${tf_keychains_backup}"
fi

if [[ -n "${restore_list_file}" ]]; then
  original_keychains=()
  while IFS= read -r kc; do
    if [[ -n "${kc}" && "${kc}" != "${CI_TEMP_KEYCHAIN_PATH:-}" && "${kc}" != "${tf_keychain_path}" ]]; then
      original_keychains+=("${kc}")
    fi
  done < "${restore_list_file}"

  if (( ${#original_keychains[@]} > 0 )); then
    security list-keychains -d user -s "${original_keychains[@]}" || true
  fi
fi
rm -f "${keychains_backup}" "${tf_keychains_backup}"

if [[ -s "${tf_default_backup}" ]]; then
  prev_default_kc="$(cat "${tf_default_backup}")"
  if [[ -n "${prev_default_kc}" && "${prev_default_kc}" != "${tf_keychain_path}" ]]; then
    security default-keychain -d user -s "${prev_default_kc}" || true
  fi
fi
rm -f "${tf_default_backup}"

if [[ -f "${tf_keychain_path}" ]]; then
  security delete-keychain "${tf_keychain_path}" 2>/dev/null || rm -f "${tf_keychain_path}"
fi

if [[ -n "${CI_TEMP_KEYCHAIN_PATH:-}" ]]; then
  security delete-keychain "${CI_TEMP_KEYCHAIN_PATH}" 2>/dev/null || true
  rm -f "${CI_TEMP_KEYCHAIN_PATH}"
fi

if [[ -n "${CI_TEMP_CERT_PATH:-}" ]]; then
  rm -f "${CI_TEMP_CERT_PATH}"
fi

if [[ -n "${CI_TEMP_PROVISIONING_PROFILE_PATH:-}" ]]; then
  if [[ -n "${CI_TEMP_PROVISIONING_PROFILE_BACKUP_PATH:-}" && -f "${CI_TEMP_PROVISIONING_PROFILE_BACKUP_PATH}" ]]; then
    mv -f "${CI_TEMP_PROVISIONING_PROFILE_BACKUP_PATH}" "${CI_TEMP_PROVISIONING_PROFILE_PATH}"
  else
    rm -f "${CI_TEMP_PROVISIONING_PROFILE_PATH}"
  fi
fi
