## Tools: drop-installer-log, the NeoForge installer's log leaves the repo (2026-12-23)
- `neoforge-21.1.265-installer.jar.log` came in by accident with d51ec0271 (`rejoin-holdack`) and stopped a checkout in the pack's worktree, where the installer had written its own. It is removed and ignored.
- Tests: none needed; `git check-ignore` names the new line for it. Known issues: none. Not seen in a client: no game code.
