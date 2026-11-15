## 2026-11-15: an anchored station outlives a crash (tests only)
- **Done:** `RestartGameTests.anAnchoredStationOutlivesACrash` (Before/After, batch `anchor_crash`, at x 82,400; in the main `restart:` matrix of `build.yml`), the Station Anchor A2 item from the 2026-11-13 audit. Before: a deck with a Station Anchor, assembled as its station (`AnchorHoldGameTests.withAnchoredDeck`), named, given the name "AnchorCrash", a fixed owner, five iron ingots in its chest and half its reserve; it must hold and have told addons "anchored" once; then a full save and a halt. After: the station comes back, the Anchor holds it again, has told addons nothing (its `held` was saved), and keeps its name, owner, chest and a reserve above 0 and no larger than it had.
- **Fault checks (`tools/fault.py`, restart form), one at a time in `StationAnchorBlockEntity.saveAdditional`:** 3 of 3 caught. `held` not saved: "the Anchor told addons again after the crash" (it said "anchored" on its first tick). `energy` not saved: "the Anchor does not hold its station after the crash" (holds false, and it told "let_go_empty"). `chest` not saved: "the Anchor's chest came back with" an empty slot. The pair passes cold in about 30 s; its first run failed only because the After half read the Anchor after setting the station down, so it now reads everything first.
- **Not covered:** the saved warning flags (`told_low`, `told_empty`): their only trace is whether an online owner gets a second toast, too much for a restart test.
- Docs: `docs/design/ships-and-stations.md`, the Station Anchor A2 hold bullet, names the test. `HANDOFF.md`: the T14's reprice is done (it asked for that line to be put right).
- No game code changed.

## Decisions pending (for the owner)
- None.

## Ideas for the owner
- None.
