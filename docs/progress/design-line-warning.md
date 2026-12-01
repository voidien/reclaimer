## Tools: verify warns about design doc lines over 3,000 characters (2026-12-01)
- **Why:** the owner's answer to row n1201a-d-big-docs ("Add a warning in verify for docs/design lines over 3,000 characters"). A range read brings a long line in whole, and the two biggest design docs had grown lines up to 13,671 characters; the warning keeps new ones from piling up unseen.
- **What changed:**
  - `tools/long_lines.py [FILE...]` prints one `long` line for each design doc with lines over 3,000 characters (counted as characters, not bytes), naming each line's number and length and saying to break it into a bold label and sub-bullets. With no FILE it reads every `docs/design/*.md`; a file that is gone is passed over. It always exits 0.
  - `tools/verify.sh` asks it as a warning, outside `run`, so it never fails a run: for the `docs/design/*.md` files the branch changed, and for all of them on `tools/verify.sh all`. Its test runs when the tool or the test changes, and on `all`.
  - The test is in the "Tool tests" step of `.github/workflows/build.yml`, which `tools/ci-local.sh` reads. `docs/debug-commands.md` lists the tool and `docs/testing.md` says what the warning is.
  - On today's `main` it names 34 lines in 9 files (ships-and-stations 10, ui 7, world-and-dust 4, plans 3, machines-and-materials 3, replicator-and-tools 3, body 2, earth 1, hit-boxes 1); `big-docs-headings` takes the ship and plans docs' 13 away.
- **Tests:** `tools/test_long_lines.py` (5): a line over the limit is named with its number and length and one of exactly 3,000 is not; the limit counts characters, not bytes; a short file and a gone one print nothing and never fail; with no file it reads the design docs; `tools/verify.sh` asks it outside `run` for the changed design docs.
  - `tools/fault.py` (`tool python3 tools/test_long_lines.py`): 6 of 6 caught, each failure read:
    - the limit made `>=`: a line of exactly 3,000 named ("2 (3,000)") and the 3,000 two-byte characters warned of;
    - bytes counted in place of characters: "3,000 characters are 6,000 bytes, and within the limit";
    - a gone file raised: "long_lines: no check: [Errno 2] No such file" on stderr;
    - a file with no long lines warned anyway: "0 lines over 3,000 characters";
    - verify's call put inside `run`: "a warning, never a check that can fail the run";
    - verify asking about every changed doc, not the design docs: "`\^docs/design/` not found".
  - `./gradlew fastTest` passes (`DebugCommandsListedTest`, `ToolTestsListedTest` among it); `tools/test_verify_order.py` passes.

## Decisions pending (for the owner)
- Decided alone (layout / tools), under the trial's rule for tools: the warning names only the design docs a branch changed (all of them on `tools/verify.sh all`), so a branch that does not touch them sees nothing; and its wording. Answers n1201a-d-big-docs. Running page row n1201c-da-long-lines-warning.
