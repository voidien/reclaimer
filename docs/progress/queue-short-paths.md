## Tools: heavy.sh --queue shortens a scratchpad path (2026-12-11, queue-short-paths)

- From the debug-tools backlog's "The rest" (n1201g-job-short-scratch-path, the owner's Later of 2026-12-02), under the briefing's read-only Laters: `tools/heavy.sh`'s job line, which `--queue`, a waiting job's stderr line and `tools/stretch-status.sh` show, writes a path in a session's folder under `/tmp/claude-*` as `.../` and its file name before the 80-character cut, so a job run from a scratchpad still shows what it runs (it showed only the folder's long name).
- Tests: `tools/test_heavy.sh`, two new checks (the file name shown, the folder not).
- Seen to fail: the sed line taken out, both new checks fail.
- Not seen in a client: a tool, no player text.
- Known issues: none.
- Ref: `queue-short-paths`.

## Decisions pending (for the owner)
- None.
