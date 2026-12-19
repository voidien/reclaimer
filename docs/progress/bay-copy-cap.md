## Repair Bay: no cap on the size of a vessel's copy

- Builds the owner's answer on the Running page, `n1218k-q-bay-copy-cap`.
- The owner's answer of 2026-12-19 (`n1218k-q-bay-copy-cap`: no cap): a Repair Bay keeps a copy of a vessel of any size. The `repairBay.mostCopyBlocks` config (50,000) is gone, with `BayCopies.Kind.TOO_BIG`, its `debug bay` line and the cracked-block check that kept an older copy of a vessel over the cap. A server's toml that still has the key loses it the next time NeoForge corrects the file.
- No new test: the rule is the absence of a limit, and a vessel over the old 50,000 blocks is too big for a GameTest; the copy tests (`BayCopyGameTests`, `BayCopyTest`) still pass through the same path, now with no count first.
- Not seen in a client: the config screen loses one line (its lang lines go with `runData`).

## Decisions pending (for the owner)
- None.
