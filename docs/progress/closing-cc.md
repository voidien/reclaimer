## Ships: closing-cc, the Helm's getCollisionWarning and vr_ship_closing (2026-12-19, closing-cc)

PR 5 of the crash plan (`docs/design/ships-and-stations.md`, "Crash damage: the feel, the warning and the Repair Bay"; the owner's answer: a computer at the Helm can read the warning too). Stacked on `closing-warning`.

- `ship/ClosingWarning.lookOnce`: one look per vessel per tick (`LOOKED`), shared by the pilot's warning, the event and the method, so a script that asks every tick costs one look. `EVERY` is public.
- `compat/cc/HelmPeripheral.getCollisionWarning()`: `{ timeToImpact, closing, breakSpeed, willBreak, block }`, or nil when nothing is in the look ahead. The table is built in `ClosingTold.table` (CC's classes are not on the unit tests' classpath).
- `compat/cc/CCEventBridge`: `vr_ship_closing` (seconds, closing speed, will break; -1, 0, false when what was ahead is gone), looked at every 5 ticks for each vessel with a Helm a computer listens to (`ListeningComputers.places`), piloted or not. It is told only on a change (`ClosingTold`): something comes into the look or leaves it, it starts or stops breaking blocks, or each whole second under 3. A computer's queue holds 256 events, and one every look would push the others out.
- Docs: `docs/CC_PERIPHERALS.md` (the method and the event), the ROM help pages (`tools/cc_wiki.py --rom`).

Tests: `ClosingToldTest` (nothing ahead, the second buckets under 3 seconds, a change of breaking is told, the same look is not, the table's `willBreak`); GameTest `ClosingCCGameTests.aHelmsComputerIsWarned` (an unpiloted vessel with a listening computer flown at glass: the method reads it, the event comes once, then the -1 when it is gone).
Faults: see the ship's fault run.
Not seen in a client: no player text (CC values only).

## Decisions pending (for the owner)
- (n1218k-da-closing-cc-shape) `getCollisionWarning()` gives `{ timeToImpact, closing, breakSpeed, willBreak, block }` or nil; `vr_ship_closing` gives (seconds, closing, willBreak), or (-1, 0, false) when gone, told only on a change (whole seconds under 3). Decided alone (the API's shape follows the HUD's warning, one table and one event like `getG` and `vr_ship_crash`); the CC surface is the owner's, so it is a row: Keep, or Undo it for another shape.

Review (one check, the must-fix fixed in this branch: the look read each listened place's block before its chunk was known loaded, so a stale listener's chunk was loaded 4 times a second; now the ship, then `isLoaded`, then the block; the GameTest stops listening at its end). Left, one line each: no hysteresis, so a speed hovering at `crash.safeSpeed` or a grazing ray can tell the event at each look; a computer that starts listening mid-warning hears nothing until the next change; the GameTest's 6-tick window would mostly pass a "told every look" fault.
