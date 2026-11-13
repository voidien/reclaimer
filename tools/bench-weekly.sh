#!/usr/bin/env bash
# The weekly ship-cost bench (i088, the owner's yes of 2026-11-13): tools/bench.sh on the CI worktree's checkout of origin/main, so what it
# measures is what CI builds. It takes the lock tools/ci-local.sh holds, so a CI run in that worktree is never disturbed: that week's
# bench is skipped, with a line saying so. The report goes to LOGDIR/bench-YYYY-MM-DD.log.
#
#   tools/bench-weekly.sh [LOGDIR]      LOGDIR is ~/Projects/reclaimer-scratch by default
#
# It runs from a systemd user timer (tools/systemd/), as a copy in ~/.local/bin, so a checkout that changes under it cannot change it.
set -u
ci=${VR_CI_WORKTREE:-$HOME/Projects/reclaimer-ci}
logdir=${1:-$HOME/Projects/reclaimer-scratch}
[ -d "$ci" ] || { echo "no CI worktree at $ci: make one with git worktree add --detach $ci origin/main" >&2; exit 2; }
cd "$ci" || exit 2
mkdir -p build "$logdir"
exec 8>build/ci.lock
flock -n 8 || { echo "a CI run holds $ci: no bench this week"; exit 0; }
git fetch -q origin || { echo "could not fetch origin" >&2; exit 4; }
[ -z "$(git status --porcelain --untracked-files=no)" ] || { echo "$ci has local changes: it is for CI runs only" >&2; exit 2; }
git checkout -q --detach origin/main || exit 2
rm -rf run
log=$logdir/bench-$(date +%F).log
{
  echo "bench on $(git log -1 --format='%h %s' | cut -c1-90), $(hostname), $(date -Is)"
  tools/heavy.sh tools/bench.sh
  echo "status $?"
} > "$log" 2>&1 8>&-
tail -12 "$log"
