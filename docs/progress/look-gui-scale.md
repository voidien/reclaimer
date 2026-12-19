## Tools: look-gui-scale, the look check pins the GUI scale (2026-12-19, look-gui-scale)

A bug fix in `tools/client-test/look-regress.sh`. The look baseline is shot at GUI scale 2, the primary checkout's, but the check played at whatever scale the checkout's `run/options.txt` held. A worktree left at auto (0) or 3 drew every screen at another size, and closing-warning's ship read 119 of 121 looks as changed. The check now pins `guiScale:2` after `look_init`, and `look_keep` puts the checkout's own options back when it ends; `quick.sh` reads the scale from the same file, so its clicks follow.

Tests: run by hand on a scratch `run/options.txt`: pinned during the run, put back after. The next ship that touches client rendering runs it for real.
Not seen in a client: a tool's setting, nothing drawn changes.
