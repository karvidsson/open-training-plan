#!/usr/bin/env bash
# Build, sign and publish a direct (GitHub Releases) build of Open Training.
#
#   scripts/release.sh 0.1.2 ["Short release notes"]
#
# Signing comes from an env file outside the repo (default ~/.config/opentraining/release.env)
# exporting OT_KEYSTORE, OT_KEYSTORE_PASSWORD and OT_KEY_ALIAS. Every release must be signed
# with the same key, or installed apps cannot update to it.
# Set OT_COMMIT_TRAILER to append a trailer line to the version-bump commit.
set -euo pipefail

version="${1:?usage: scripts/release.sh <version> [notes]}"
notes="${2:-Open Training $version.}"
if [[ ! "$version" =~ ^([0-9]+)\.([0-9]+)\.([0-9]+)$ ]]; then
  echo "version must be X.Y.Z, got '$version'" >&2; exit 1
fi
major=${BASH_REMATCH[1]}; minor=${BASH_REMATCH[2]}; patch=${BASH_REMATCH[3]}
if (( minor > 99 || patch > 99 )); then echo "minor and patch must be below 100" >&2; exit 1; fi
code=$(( major * 10000 + minor * 100 + patch ))

cd "$(dirname "$0")/.."
env_file="${OT_ENV_FILE:-$HOME/.config/opentraining/release.env}"
[[ -f "$env_file" ]] || { echo "missing $env_file" >&2; exit 1; }
# shellcheck disable=SC1090
source "$env_file"
: "${OT_KEYSTORE:?}" "${OT_KEYSTORE_PASSWORD:?}"

if git rev-parse "v$version" >/dev/null 2>&1; then echo "tag v$version already exists" >&2; exit 1; fi
if [[ -n "$(git status --porcelain -- . ':!version.properties')" ]]; then
  echo "android/ has uncommitted changes; commit them first" >&2; exit 1
fi

printf 'versionName=%s\nversionCode=%s\n' "$version" "$code" > version.properties

./gradlew --console=plain -q testDirectReleaseUnitTest assembleDirectRelease

apk=app/build/outputs/apk/direct/release/app-direct-release.apk
[[ -f "$apk" ]] || { echo "no signed APK at $apk (is the keystore set?)" >&2; exit 1; }
rm -rf dist && mkdir dist
cp "$apk" "dist/open-training-$version.apk"
(cd dist && shasum -a 256 "open-training-$version.apk" > SHA256SUMS)

msg="android: release v$version"
[[ -n "${OT_COMMIT_TRAILER:-}" ]] && msg="$msg"$'\n\n'"$OT_COMMIT_TRAILER"
git add version.properties
git diff --cached --quiet || git commit -q -m "$msg"
git push -q origin HEAD

gh release create "v$version" "dist/open-training-$version.apk" dist/SHA256SUMS \
  --target "$(git rev-parse HEAD)" \
  --title "Open Training $version" \
  --notes "$notes

Android APK for direct install. Check it with \`shasum -a 256 -c SHA256SUMS\`. Installed copies update themselves from here unless updates are switched off in Profile."

echo "published v$version (versionCode $code): $(cat dist/SHA256SUMS)"
