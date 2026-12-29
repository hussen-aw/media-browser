#!/bin/bash
set -euo pipefail

REPO_DIR="$(cd "$(dirname "$0")" && pwd)"
TV_IP="${1:-192.168.178.21}"

export PATH="/opt/homebrew/bin:/usr/local/bin:$PATH"

echo "Prüfe aktuellen GitHub-Actions-Build..."
RUN_ID=$(gh run list --workflow="build-android.yml" -L 1 --json databaseId -q '.[0].databaseId')

if [ -z "$RUN_ID" ]; then
  echo "Kein Workflow-Lauf gefunden."
  exit 1
fi

STATUS=$(gh run view "$RUN_ID" --json status -q '.status')
if [ "$STATUS" != "completed" ]; then
  echo "Build #$RUN_ID läuft noch ($STATUS) – warte auf Fertigstellung..."
  gh run watch "$RUN_ID" --exit-status
fi

CONCLUSION=$(gh run view "$RUN_ID" --json conclusion -q '.conclusion')
if [ "$CONCLUSION" != "success" ]; then
  echo "Build #$RUN_ID ist fehlgeschlagen ($CONCLUSION). Zeige Fehlerlog:"
  gh run view "$RUN_ID" --log-failed | tail -n 60
  exit 1
fi

echo "Lade APKs von Build #$RUN_ID herunter..."
rm -rf "$REPO_DIR/apks/tv" "$REPO_DIR/apks/mobile"
mkdir -p "$REPO_DIR/apks/tv" "$REPO_DIR/apks/mobile"

gh run download "$RUN_ID" -n media-browser-tv-debug -D "$REPO_DIR/apks/tv"
gh run download "$RUN_ID" -n media-browser-mobile-debug -D "$REPO_DIR/apks/mobile"

echo ""
echo "Fertig heruntergeladen:"
ls -lh "$REPO_DIR/apks/tv/"*.apk "$REPO_DIR/apks/mobile/"*.apk

echo ""
read -r -p "Fire-TV-APK jetzt per ADB auf $TV_IP installieren? [j/N] " REPLY
if [[ "$REPLY" =~ ^[JjYy]$ ]]; then
  adb connect "$TV_IP:5555"
  if ! adb -s "$TV_IP:5555" install -r "$REPO_DIR/apks/tv/"*.apk; then
    echo "Signatur-Konflikt erkannt – deinstalliere alte Debug-Version und installiere neu..."
    adb -s "$TV_IP:5555" uninstall com.mediabrowser.tv || true
    adb -s "$TV_IP:5555" install "$REPO_DIR/apks/tv/"*.apk
  fi
  echo "Fire-TV-APK erfolgreich installiert!"
fi
