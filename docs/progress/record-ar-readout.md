## Debug tools: the play-test bundle carries the display readout (2026-12-18, record-ar-readout)

The owner's "Build it" on n1217q-idea-ar-in-record: a display bug from a play test no longer needs the tester to type `/vrclient ar`.

- `/vrclient record bundle`, and the bundle made on leaving a world with `-Dvoid_reclaimer.record=true`, now hold `ar.txt` right after `system.txt`: the lines of `/vrclient ar`, then those of `/vrclient ar pick`, read on the game thread as the bundle is asked for. It is the command's own readout (`ArCheck.bundleText`, through `DisplayReadout`), so later changes to those lines come along. Client only; it writes only into the zip.
- `PlaytestBundle.write` takes named texts written after `system.txt` (not counted in its files); `PlaytestBundle.AR_READOUT` names the entry. The server's `debug record bundle` is unchanged.
- Docs: the `/vrclient record bundle` and `/vrclient ar` rows in `docs/debug-commands.md`; the `playtest-triage` skill says where to look for a display bug.
- Test: `PlaytestBundleTest.theArReadoutGoesInRightAfterSystemTextAndIsNotCountedAsAFile`. Faults (both caught): the texts written empty; the old `write` adding an entry of its own.

Not seen in a client: no text a player reads changes in game (the bundle's chat line is as before); `ar.txt` is the `/vrclient ar` lines, already looked at in `ar-debug`.
Left: none.

## Decisions pending (for the owner)
- (n1218f-da-recar-name) Decided alone: the entry is `ar.txt` at the zip's top, beside `system.txt`, named after the command it copies.
- (n1218f-da-recar-empty) Decided alone: with no display held, `ar.txt` holds the readout's own "world: nothing held" and "hud: nothing held" lines and the picker line; outside a world, one line "not in a world: no display readout"; a readout that throws writes one "could not read" line and the bundle is still made.
