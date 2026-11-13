#!/usr/bin/env bash
# Installs the weekly ship-cost bench timer for this user: a copy of tools/bench-weekly.sh in ~/.local/bin, the two units in
# ~/.config/systemd/user, and the timer enabled. Run it on the machine that should bench (the T14). Undo: systemctl --user disable --now
# reclaimer-bench.timer, then delete the three files.
set -eu
here="$(cd "$(dirname "$0")" && pwd)"
mkdir -p "$HOME/.local/bin" "$HOME/.config/systemd/user"
install -m 755 "$here/../bench-weekly.sh" "$HOME/.local/bin/reclaimer-bench-weekly"
install -m 644 "$here/reclaimer-bench.service" "$here/reclaimer-bench.timer" "$HOME/.config/systemd/user/"
systemctl --user daemon-reload
systemctl --user enable --now reclaimer-bench.timer
systemctl --user list-timers reclaimer-bench.timer --no-pager
