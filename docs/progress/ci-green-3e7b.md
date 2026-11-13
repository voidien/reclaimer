## The full CI on 3e7b5b77 is green in 839 s (2026-11-12)
- Eight code merges since the last full CI (846e8833): the pylon stress default (1a69f47a), the Backup Core picture's place (ceb05854), Log 0004's words (2ea62c6e), shell damage (6773c493), First Green (3c55cedd), Standing (dec75574), the census of unread items (664c6493) and the Charging Pad's Ponder drone (f2e616a8). The run was on `3e7b5b77` on the Omen, started from the `reclaimer-w2` worktree at 20:03 to have one green result for the end of the stretch: the build and unit tests, the tool tests, both GameTest suites with real chunk saves (174 s and 76 s), datagen up to date, and the 31 main restart tests in two lanes (555 s). `HANDOFF.md` says so, and its merge counter is 0 again.
- Not checked: loading a world saved before these changes. The CI only makes fresh worlds, and none of the eight changes touches how a world is saved except the two new milestone keys (First Green and Standing), which an older save simply does not have yet.
- First Green moved the Bio Engine's recipe from Earthfall to its own milestone, and `docs/reachability.md` does not mention the Bio Engine, so it needed no new run of `tools/reachability.py`.

## Ideas for the owner
- **`tools/ci-local.sh` could keep its last result in a file** (say `build/ci-result.txt` in `reclaimer-ci`: the commit, the seconds, green or red), beside the per-step logs it already writes. Today the closing line ("done in 839s: main at 3e7b5b77 is green") is printed only on the terminal of whoever started the run, so a session that did not start it, or one restarted in the middle of it, cannot tell which commit the last full CI covered and whether it was green until `HANDOFF.md` is edited. Small, and it makes "whoever runs it reads the result and tells the other" something the other machine can read for itself.

## Decisions pending (for the owner)
- None.
