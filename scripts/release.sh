#!/usr/bin/env bash
#
# Cuts a Notificapp release: bumps version.properties, writes the F-Droid changelog for the new
# versionCode, commits, creates an annotated v<versionName> tag and (after confirmation) pushes.
# Pushing the tag IS the release: F-Droid builds from it and .github/workflows/release.yml
# attaches an APK to a GitHub Release. See docs/RELEASING.md.
#
# Usage: scripts/release.sh [--patch|--minor|--major] [--dry-run] [--yes]
#
#   --patch     Default. 1.2.3 -> 1.2.4
#   --minor     1.2.3 -> 1.3.0
#   --major     1.2.3 -> 2.0.0
#   --dry-run   Print the planned version, tag and changelog draft; change nothing.
#   --yes       Skip both confirmation prompts (bump and push).
#
# Changelog: fastlane/metadata/android/en-US/changelogs/<versionCode>.txt. If it already exists it
# is kept; otherwise a draft is built from feat/fix commit subjects since the last tag and opened
# in $VISUAL/$EDITOR. Lines starting with '#' are dropped. F-Droid caps it at 500 characters.
#
# Requirements: on `main`, no uncommitted changes to tracked files, `main` equal to origin/main.

set -euo pipefail

cd "$(dirname "$0")/.."

VERSION_FILE="version.properties"
CHANGELOG_DIR="fastlane/metadata/android/en-US/changelogs"
CHANGELOG_MAX_CHARS=500
BUMP_TYPE="patch"
DRY_RUN=false
ASSUME_YES=false

usage() { sed -n '9,14p' "$0" | sed 's/^# \{0,1\}//'; }
fail() { echo "error: $*" >&2; exit 1; }

while [ $# -gt 0 ]; do
  case "$1" in
    --patch) BUMP_TYPE="patch" ;;
    --minor) BUMP_TYPE="minor" ;;
    --major) BUMP_TYPE="major" ;;
    --dry-run) DRY_RUN=true ;;
    --yes) ASSUME_YES=true ;;
    -h|--help) usage; exit 0 ;;
    *) usage; fail "unknown argument: $1" ;;
  esac
  shift
done

confirm() {
  [ "$ASSUME_YES" = true ] && return 0
  local answer
  read -r -p "$1 [y/N] " answer
  [[ "$answer" =~ ^[Yy]$ ]]
}

read_prop() { sed -n "s/^$1=//p" "$VERSION_FILE" | tr -d '[:space:]'; }

if [ "$DRY_RUN" = false ]; then
  [ "$(git rev-parse --abbrev-ref HEAD)" = "main" ] || fail "releases are cut from 'main'"
  [ -z "$(git status --porcelain --untracked-files=no)" ] || fail "uncommitted changes to tracked files"
  git fetch --quiet origin main --tags
  [ "$(git rev-parse HEAD)" = "$(git rev-parse FETCH_HEAD)" ] || fail "local main differs from origin/main"
fi

version_code=$(read_prop versionCode)
version_name=$(read_prop versionName)
[[ "$version_code" =~ ^[0-9]+$ ]] || fail "versionCode in $VERSION_FILE is not a number"
[[ "$version_name" =~ ^[0-9]+\.[0-9]+\.[0-9]+$ ]] || fail "versionName in $VERSION_FILE is not major.minor.patch"

IFS='.' read -r major minor patch <<< "$version_name"
case "$BUMP_TYPE" in
  patch) patch=$((patch + 1)) ;;
  minor) minor=$((minor + 1)); patch=0 ;;
  major) major=$((major + 1)); minor=0; patch=0 ;;
esac
new_name="$major.$minor.$patch"
new_code=$((version_code + 1))
new_tag="v$new_name"
changelog_file="$CHANGELOG_DIR/$new_code.txt"

git rev-parse -q --verify "refs/tags/$new_tag" >/dev/null && fail "tag $new_tag already exists"

# Draft changelog from user-facing commit types since the previous release tag.
last_tag=$(git describe --tags --abbrev=0 --match 'v[0-9]*' 2>/dev/null || true)
range="${last_tag:+$last_tag..}HEAD"
draft=$(git log --no-merges --format='%s' "$range" \
  | sed -nE 's/^(feat|fix)(\([^)]*\))?!?: (.+)$/\3/p' \
  | awk '{ print "* " toupper(substr($0, 1, 1)) substr($0, 2) }')

echo "Bump:       $BUMP_TYPE"
echo "Version:    $version_name ($version_code) -> $new_name ($new_code)"
echo "Tag:        $new_tag"
echo "Since:      ${last_tag:-<first tag>}"
echo "Changelog:  $changelog_file$([ -f "$changelog_file" ] && echo ' (exists, kept)')"
echo

if [ "$DRY_RUN" = true ]; then
  echo "Changelog draft from commits:"
  echo "${draft:-  (no feat/fix commits)}"
  echo
  echo "Dry run: nothing changed."
  exit 0
fi

confirm "Bump to $new_name and write the changelog?" || fail "aborted"

# Restore version.properties if anything fails before the release commit exists.
committed=false
restore() { [ "$committed" = true ] || git checkout -- "$VERSION_FILE" 2>/dev/null || true; }
trap restore EXIT

tmp=$(mktemp)
sed -e "s/^versionCode=.*/versionCode=$new_code/" -e "s/^versionName=.*/versionName=$new_name/" \
  "$VERSION_FILE" > "$tmp" && mv "$tmp" "$VERSION_FILE"

if [ ! -f "$changelog_file" ]; then
  mkdir -p "$CHANGELOG_DIR"
  {
    echo "# Notificapp $new_name: user-facing changelog for F-Droid (max $CHANGELOG_MAX_CHARS characters)."
    echo "# Rewrite the commit subjects below for users. Lines starting with '#' are removed."
    echo "${draft:-* }"
  } > "$changelog_file"
  "${VISUAL:-${EDITOR:-vi}}" "$changelog_file"
  tmp=$(mktemp)
  grep -v '^#' "$changelog_file" | sed -e :a -e '/^\n*$/{$d;N;ba' -e '}' > "$tmp" || true
  mv "$tmp" "$changelog_file"
fi

chars=$(LC_ALL=en_US.UTF-8 wc -m < "$changelog_file" | tr -d ' ')
[ -n "$(tr -d '[:space:]*' < "$changelog_file")" ] || fail "changelog $changelog_file is empty"
[ "$chars" -le "$CHANGELOG_MAX_CHARS" ] \
  || fail "changelog is $chars characters, F-Droid allows $CHANGELOG_MAX_CHARS (edit $changelog_file and rerun)"

git add "$VERSION_FILE" "$changelog_file"
git commit --quiet -m "chore(release): $new_tag"
committed=true
git tag -a "$new_tag" -m "Notificapp $new_name"
echo "Created release commit and tag $new_tag."

if confirm "Push main and $new_tag to origin? This publishes the release."; then
  git push origin main
  git push origin "$new_tag"
  echo "Released $new_tag. F-Droid picks it up from the tag; CI builds the GitHub Release."
else
  echo "Not pushed. To publish: git push origin main && git push origin $new_tag"
  echo "To undo:       git tag -d $new_tag && git reset --hard HEAD~1"
fi
