#!/usr/bin/env bash
set -euo pipefail

# Build and upload a Release archive of Phoebe iOS directly to TestFlight.
#
# Uses your Xcode-signed-in Apple Developer account by default, or App Store Connect
# API key authentication if APP_STORE_CONNECT_API_KEY_ID, APP_STORE_CONNECT_ISSUER_ID,
# and APP_STORE_CONNECT_API_KEY_PATH are set.
#
# Usage:
#   ./scripts/upload-ios-testflight.sh [--version 2026.1214.1707] [--build 474] [--archive-only]

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
INFO_PLIST="$ROOT_DIR/iosApp/iosApp/Info.plist"
EXPORT_OPTIONS="$ROOT_DIR/iosApp/Configuration/ExportOptions-TestFlight.plist"

VERSION=""
BUILD_NUMBER=""
ARCHIVE_ONLY="false"

while [[ $# -gt 0 ]]; do
  case "$1" in
    --version)
      VERSION="$2"
      shift 2
      ;;
    --build)
      BUILD_NUMBER="$2"
      shift 2
      ;;
    --archive-only)
      ARCHIVE_ONLY="true"
      shift
      ;;
    -h|--help)
      sed -n '3,12p' "$0" | sed 's/^# \{0,1\}//'
      exit 0
      ;;
    *)
      echo "Unknown option: $1" >&2
      exit 1
      ;;
  esac
done

if [[ -z "$VERSION" ]]; then
  VERSION="$(grep '^phoebe.versionName=' "$ROOT_DIR/gradle.properties" | cut -d'=' -f2- | tr -d '[:space:]')"
fi
if [[ -z "$BUILD_NUMBER" ]]; then
  BUILD_NUMBER="$(grep '^phoebe.versionCode=' "$ROOT_DIR/gradle.properties" | cut -d'=' -f2- | tr -d '[:space:]')"
fi

IOS_SHORT_VERSION="$(echo "$VERSION" | awk -F. '{ printf "%d.%d.%d", $1, $2, $3 }')"

if [[ ! -f "$ROOT_DIR/iosApp/Configuration/GoogleCast.xcconfig" ]]; then
  echo "Installing Google Cast iOS SDK..."
  "$ROOT_DIR/scripts/install-ios-google-cast-sdk.sh"
fi

if [[ ! -f "$ROOT_DIR/native/projectm/ios-device/lib/libprojectM-4.a" ]]; then
  echo "Building libprojectM for iOS device..."
  "$ROOT_DIR/scripts/build-projectm.sh" ios-device
fi

TMP_DIR="$(mktemp -d)"
INFO_BACKUP="$TMP_DIR/Info.plist.bak"
cp "$INFO_PLIST" "$INFO_BACKUP"

cleanup() {
  cp "$INFO_BACKUP" "$INFO_PLIST"
  rm -rf "$TMP_DIR"
}
trap cleanup EXIT

echo "Setting CFBundleShortVersionString=$IOS_SHORT_VERSION and CFBundleVersion=$BUILD_NUMBER..."
plutil -replace CFBundleShortVersionString -string "$IOS_SHORT_VERSION" "$INFO_PLIST"
plutil -replace CFBundleVersion -string "$BUILD_NUMBER" "$INFO_PLIST"

ARCHIVE_PATH="$ROOT_DIR/build/ios-testflight/Phoebe-$IOS_SHORT_VERSION-$BUILD_NUMBER.xcarchive"
EXPORT_PATH="$TMP_DIR/export"
mkdir -p "$(dirname "$ARCHIVE_PATH")"

AUTH_ARGS=()
if [[ -n "${APP_STORE_CONNECT_API_KEY_ID:-}" && -n "${APP_STORE_CONNECT_ISSUER_ID:-}" && -n "${APP_STORE_CONNECT_API_KEY_PATH:-}" ]]; then
  AUTH_ARGS=(
    -authenticationKeyPath "$APP_STORE_CONNECT_API_KEY_PATH"
    -authenticationKeyID "$APP_STORE_CONNECT_API_KEY_ID"
    -authenticationKeyIssuerID "$APP_STORE_CONNECT_ISSUER_ID"
  )
fi

echo "Archiving Phoebe iOS ($IOS_SHORT_VERSION build $BUILD_NUMBER)..."
if (( ${#AUTH_ARGS[@]} > 0 )); then
  xcodebuild \
    -project "$ROOT_DIR/iosApp/iosApp.xcodeproj" \
    -scheme iosApp \
    -configuration Release \
    -destination "generic/platform=iOS" \
    -archivePath "$ARCHIVE_PATH" \
    CODE_SIGNING_ALLOWED=NO \
    CODE_SIGNING_REQUIRED=NO \
    archive
else
  xcodebuild \
    -project "$ROOT_DIR/iosApp/iosApp.xcodeproj" \
    -scheme iosApp \
    -configuration Release \
    -destination "generic/platform=iOS" \
    -archivePath "$ARCHIVE_PATH" \
    -allowProvisioningUpdates \
    archive
fi

echo "Created archive: $ARCHIVE_PATH"
if [[ "$ARCHIVE_ONLY" == "true" ]]; then
  exit 0
fi

echo "Uploading archive to TestFlight..."
xcodebuild -exportArchive \
  -archivePath "$ARCHIVE_PATH" \
  -exportPath "$EXPORT_PATH" \
  -exportOptionsPlist "$EXPORT_OPTIONS" \
  -allowProvisioningUpdates \
  "${AUTH_ARGS[@]}"

echo "Upload complete! Check App Store Connect -> Phoebe -> TestFlight."
