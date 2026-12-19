## Ships: closing-warning, the look ahead and the collision alarm (2026-12-18, closing-warning)

PR 4 of the crash plan (`docs/design/ships-and-stations.md`, "Crash damage: the feel, the warning and the Repair Bay"; the owner's answer: a warning when closing faster than the break speed, a time-to-impact line behind the HUD Link, and an alarm under 3 seconds for everyone aboard). This PR is the look and the alarm; the band's line is the next PR, `closing-hud`.

- `ship/ClosingWarning`: every 5 ticks, each vessel with a pilot at a Helm looks ahead along its motion, 10 seconds of flight and at most 640 blocks (`ClosingMath.reach`), only while faster than `crash.safeSpeed`. One clip from each point of a 3 x 3 x 3 lattice in the vessel's box, past its own blocks (Sable's `ClipContextExtension`), never into an unloaded chunk (`SensorRay.loadedReach`); a hit counts only where a clip back along the way, on the vessel's own blocks alone, meets its hull, which gives the gap and the vessel's own block. It breaks at `CrashRules.speedFor` of the softer of the two (`BlockWear.crashHardness`; a block no crash breaks counts as infinitely hard). When the vessel closes faster than that, everyone aboard (`crewOf`) is sent `ClosingWarningPayload(seconds, closing)` each look, and `CLEAR` once when it ends. It assumes what is ahead stands still and the vessel keeps its speed.
- `client/hud/ClientClosing`: keeps the warning (it ends by itself 15 ticks after the last word) and sounds `void_reclaimer:closing_alarm` (subtitle "Collision alarm"; a vanilla stand-in) every half second under 3 seconds, HUD Link or not.

Tests: `ClosingMathTest` (the reach, the time, the warn rule at and over the break speed, the alarm and its beeps); payload sample; GameTest `ClosingWarningGameTests` (a deck 20 blocks short of glass at 40 b/s is half a second off, meets glass and warns; flown away, nothing; at the safe speed, no look). A second GameTest, `aWallOnlyTheDecksColumnWouldMeetIsMeasuredFromTheColumn`: a wall only a two-block column set back on the deck reaches is measured from the column (23 blocks), not from the front of the box (20).
Faults: see the ship's fault run.
Not seen in a client: the alarm is to be heard with the stretch's batch client look.
Placeholder: the alarm sound (vanilla stand-in).
Left: the HUD line (`closing-hud`); a vessel with only a listening computer and the CC method and event (`closing-cc`); another vessel's own motion is not counted.

## Decisions pending (for the owner)
- (n1218k-da-closing-look) The collision warning looks 10 seconds ahead, at most 640 blocks, every 5 ticks, for piloted vessels; it uses the softer of the vessel's block and what it meets; it assumes what is ahead stands still. The alarm beeps every half second under 3 seconds. Decided alone (implementation and sound).
