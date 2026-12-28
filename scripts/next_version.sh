#!/usr/bin/env bash
# Prints the version the next release will publish.
set -euo pipefail
cd "$(dirname "$0")/.."
current=$(git tag --list | sed -n 's/^v\{0,1\}\([0-9]*\.[0-9]*\.[0-9]*\)$/\1/p' | sort -V | tail -n 1)
IFS=. read -r major minor patch <<<"$current"
next="$major.$minor.$((patch + 1))"
# The 1.0 series ended at 1.0.119.
[[ "$major.$minor" == 1.0 ]] && next=1.1.0
echo "$next"
