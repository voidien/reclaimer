## Tools: a faults file names its test once (2026-12-10, `faults-file-same-test`)
- The owner's "Build it" on `n1209n-idea-faults-file-same-test`: `tools/ship.sh --faults FILE` reads a first line `same-test: TARGET` (after any comments) as fault.py's `--same-test TARGET`, so each fault line below holds only its edits, and a mistyped filter is written once.
- Tests: `tools/test_ship.sh`, a file with the header reaches fault.py as `--same-test`, `main aTest`, then the edits. Fault check (`tools/fault.py "tool bash tools/test_ship.sh"`): the header left as words was caught.
- Closes: n1209n-idea-faults-file-same-test
- Not seen in a client: a tool change only.

## Decisions pending (for the owner)
- (Decided alone: tools.) The header is `same-test:` on the first line that is not a comment, not anywhere in the file, so a fault line can never be read as one by accident.
