## Tools: the precheck stops on a note slip before the heavy queue (2026-12-09, `precheck-note-lines`)
- The owner's "Build it" on `n1209n-idea-precheck-note-lines`: `tools/ship.sh --precheck` already runs every note check (the Client look line, the known-issues line, old wording, `progress_fold.py --check`) before it stops, since they sit before its exit; this branch adds the test that pins it, with no change to `tools/ship.sh`.
- Tests: `tools/test_ship.sh`, a screen change whose note says only "Not seen in a client:" stops `--precheck` with the reason, before fastTest. Passes.
- Fault check (`tools/fault.py "tool bash tools/test_ship.sh"`): the client-look check skipped under `--precheck` was caught ("a precheck passed a screen change with no client look"). An earlier hand-made fault (a throwaway commit and a hard reset) was blocked by the auto-mode classifier and not retried; `tools/fault.py` is the sanctioned way.
- Closes: n1209n-idea-precheck-note-lines
- Not seen in a client: a tool test only.

## Decisions pending (for the owner)
- None.
