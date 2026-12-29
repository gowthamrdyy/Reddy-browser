#!/usr/bin/env bash
# Run from a terminal with access to GitHub and the owner's Git credentials.
set -euo pipefail
cd "$(dirname "$0")/.."
repo=gowthamrdyy/Reddy-browser
case "$(git remote get-url --push --all origin)" in
  "https://github.com/$repo.git"|"git@github.com:$repo.git") ;;
  *) echo 'Unexpected push destination. Check git remote -v.' >&2; exit 1 ;;
esac
[[ $(git branch --show-current) == main ]] || { echo 'Expected branch main.' >&2; exit 1; }
sha=$(git rev-parse HEAD)
echo "Pushing committed main $sha"
git push origin main
remote=$(git ls-remote --exit-code origin refs/heads/main)
[[ ${remote%%[[:space:]]*} == "$sha" ]] || { echo 'Remote main differs from the local commit.' >&2; exit 1; }
echo "Verified main. Android runs: https://github.com/$repo/actions/workflows/android-device.yml"
if ! command -v gh >/dev/null || ! gh auth status --hostname github.com >/dev/null 2>&1; then
  echo 'GitHub CLI login unavailable. Check the run at the link above.'
  exit 0
fi
for attempt in {1..12}; do
  id=$(gh run list --repo "$repo" --workflow android-device.yml --commit "$sha" --event push \
      --json databaseId --jq '.[0].databaseId // empty')
  if [[ -n $id ]]; then
    if gh run watch "$id" --repo "$repo" --exit-status; then exit 0; fi
    gh run view "$id" --repo "$repo" --log-failed | tail -60
    exit 1
  fi
  sleep 5
done
echo 'No matching Android run found within one minute. Check Actions.' >&2
exit 2
