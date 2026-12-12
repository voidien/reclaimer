## Orbital Computer: the top speed here (2026-12-12, `orbit-top-here`)

The owner's Build it on `n1211w-idea-orbit-top-readout` (the Running page, answered by 2026-12-12; the idea was the Lever A reviewer's).
- `client/hud/OrbitalComputerLines.rows(..., top)`: a row under the speeds, "TOP SPEED HERE X b/s" ("TOP HERE X b/s", "TOP X"), when `top` is above zero; the older overloads pass NaN (none).
- `client/hud/OrbitalComputerHudLine`: a body's top is `Handling.of(player).maxSpeed()` in blocks a second, the raised top of rock-orbit lever A in a big rock's field; a vessel's readout (`reading.ship()`) gets none, its top not being modelled.
- Lang: `hud.void_reclaimer.orbital.top` and its `.mid` and `.short` (provider and the generated `en_us.json`, in its sorted place).
- `docs/design/plans.md`: a line under the Orbital Computer's built PRs.

Tests: `OrbitalComputerLinesTest.aBodysTopSpeedHereIsTheRowUnderTheSpeedsAndAVesselHasNone`; `tools/fault.py` 2 of 2 caught (the row never added; the row under the speed's key).
Client look: (look-batch-1212b, a Mech with a Gravimeter carrying the Orbital Computer, in this branch's client) by a giant Silicate rock (286 wide), 220 blocks from its middle and falling in: "TOP SPEED HERE 13.1 b/s" under "SPEED 14.5 b/s, CIRCLE 10.9 b/s", lever A's raised top; at rest against the rock 12.5. `quick.sh hud` at eight GUI sizes: "TOP SPEED HERE" at 640 wide, "TOP HERE 12.5 b/s" at 480, "TOP 12.5" at 320, each in its place under the speeds. By a small black hole 100 blocks out (inside its 160 reach): "TOP SPEED HERE 12.5 b/s" under "SPEED 0.0 b/s, CIRCLE 8.3 b/s". Shots: ~/Projects/reclaimer-audit/solo-1212b/looks/orbit-top-here-rock.png, -rock-falling.png, -rock-narrow.png, -rock-hud-sheet.png, -blackhole.png. Seen beside it, not this branch's: the passes row reads "PASSES 0-InfinityM b, HITS" for a fall with no far point and "PASSES 0 TO -46 b OFF THE ROCK" against the rock (look-batch-1212b's note).

## Decisions pending (for the owner)
- (n1212a-da-orbit-top-words) Decided alone, wording and layout: the top speed is its own row under the speeds, worded "TOP SPEED HERE X b/s", then "TOP HERE X b/s", then "TOP X" as the room shrinks, on a body's readout only (a vessel's top is not modelled). Keep or Undo it.
