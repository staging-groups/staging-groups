#!/usr/bin/env bash
# Cuts a release from dev: sets the release version, stamps the changelog, verifies the plugin,
# commits and pushes dev, fast-forwards master to it, waits for Build to pass, pushes the
# v<version> tag, which starts Publish, then moves dev on to the next -SNAPSHOT version.
#
# Usage: scripts/release.sh [patch|minor|major|X.Y.Z] [--dry-run]
#   (none)   the version dev is a snapshot of: 1.4.2-SNAPSHOT releases 1.4.2
#   patch    last release's third component +1
#   minor    last release's second component +1, third reset
#   major    last release's first component +1, second and third reset
#   X.Y.Z    an explicit version, for example 1.4.20
set -euo pipefail

cd "$(git rev-parse --show-toplevel)"

fail() { echo "release: $*" >&2; exit 1; }

kind=snapshot
dry_run=false
for arg in "$@"; do
  case "$arg" in
    --dry-run) dry_run=true ;;
    patch | minor | major) kind=$arg ;;
    [0-9]*.[0-9]*.[0-9]*) kind=explicit; explicit=$arg ;;
    *) fail "unknown argument '$arg'" ;;
  esac
done

current=$(sed -n 's/^pluginVersion *= *//p' gradle.properties | tr -d '[:space:]')
[[ $current =~ ^([0-9]+\.[0-9]+\.[0-9]+)-SNAPSHOT$ ]] || fail "pluginVersion '$current' is not X.Y.Z-SNAPSHOT"
snapshot_of=${BASH_REMATCH[1]}

git fetch --quiet --tags origin
last_tag=$(git tag --list 'v[0-9]*.[0-9]*.[0-9]*' --sort=-version:refname | head -1)
last=${last_tag#v}

if [[ $kind == patch || $kind == minor || $kind == major ]]; then
  [ -n "$last" ] || fail "no earlier release to bump: run without an argument, or give X.Y.Z"
  IFS=. read -r major minor patch <<<"$last"
fi
case "$kind" in
  snapshot) version=$snapshot_of ;;
  patch) version="$major.$minor.$((patch + 1))" ;;
  minor) version="$major.$((minor + 1)).0" ;;
  major) version="$((major + 1)).0.0" ;;
  explicit) version=$explicit ;;
esac
[[ $version =~ ^[0-9]+\.[0-9]+\.[0-9]+$ ]] || fail "'$version' is not X.Y.Z"
if [ -n "$last" ]; then
  highest=$(printf '%s\n%s\n' "$last" "$version" | sort -V | tail -1)
  if [ "$highest" != "$version" ] || [ "$last" = "$version" ]; then
    fail "$version is not above the last release, $last"
  fi
fi
tag="v$version"
IFS=. read -r major minor patch <<<"$version"
next_snapshot="$major.$minor.$((patch + 1))-SNAPSHOT"

echo "Current version: $current"
echo "Last release:    ${last:-none}"
echo "Release:         $version"
echo "Then dev moves to $next_snapshot"
$dry_run && exit 0

[ "$(git branch --show-current)" = dev ] || fail "not on dev"
[ -z "$(git status --porcelain)" ] || fail "working tree is not clean"
git rev-parse -q --verify "refs/tags/$tag" >/dev/null && fail "$tag already exists"
[ "$(git rev-parse dev)" = "$(git rev-parse origin/dev)" ] || fail "dev is not in sync with origin/dev"
git merge-base --is-ancestor origin/master dev || fail "dev does not contain origin/master"

# patchChangelog would stamp an empty section, so refuse to release without entries.
awk '/^## \[Unreleased\]/ {on = 1; next} /^## \[/ {on = 0} on && /^- / {found = 1} END {exit !found}' CHANGELOG.md \
  || fail "CHANGELOG.md has no entries under [Unreleased]"

read -r -p "Release $tag from $(git rev-parse --short dev)? [y/N] " answer
[ "$answer" = y ] || fail "cancelled"

sed -i "s/^pluginVersion *=.*/pluginVersion = $version/" gradle.properties

./gradlew patchChangelog
./gradlew verifyPlugin

git add gradle.properties CHANGELOG.md
git commit -q -m "chore(release): release version $version" -m "Releases version $version."
git push origin dev

git switch master
git merge --ff-only origin/master
git merge --ff-only dev
git push origin master

sha=$(git rev-parse HEAD)
echo "Waiting for Build on $sha..."
run=""
for _ in $(seq 1 60); do
  run=$(gh run list --workflow Build --commit "$sha" --json databaseId -q '.[0].databaseId // empty')
  [ -n "$run" ] && break
  sleep 10
done
[ -n "$run" ] || fail "no Build run appeared for $sha; tag not pushed"
gh run watch "$run" --exit-status || fail "Build failed; tag not pushed"

git tag -a "$tag" -m "Release $version"
git push origin "$tag"

git switch dev
sed -i "s/^pluginVersion *=.*/pluginVersion = $next_snapshot/" gradle.properties
git add gradle.properties
git commit -q -m "chore(release): start version $next_snapshot" -m "Opens development of the version after $version."
git push origin dev

echo "Pushed $tag. Publish: gh run list --workflow Publish --limit 1"
