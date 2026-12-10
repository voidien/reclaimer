## Tests: the spot clash check reads far shells (spots-far-shells)

2026-12-10, a test helper under the owner's standing yes (idea answered "Later" on the Running page; in `docs/debug-tools-backlog.md`).

Closes: n1120z-spots-far-shells

## What was built
- `GameTestSpotsTest` was taught the far shells' form rather than giving each far spot a fixed number: a fixed number would still need the check to learn `farShell`'s `Vec3` argument, and the config form keeps the tests following the seat's range. It now reads `new Vec3(...)` (cut to its block), decimals, `pos.getX()`/`getY()`/`getZ()`, `double` and `Vec3` locals, and `Config.X.get()` as the default `Config.java` writes (`configDefaults`; a GameTest run deletes the config file, so that is the value every run sees; a default that is not a plain number is left out).
- A `LinkReachGameTests.farShell(helper, origin, far, ...)` call, from any class, gives two spots: its origin (radius 1, the `inEntityTickingArea` inside it) and its far spot (radius 64, `FAR_RADIUS`: `farShell` fails when that chunk is loaded already, and a forced 3 x 3 loads two more chunks round it).
- It found one clash at once: `UplinkSeatGameTests.aTallBodyOrdersRecoversAndPicksAtASeatBesideItsEyes` (149,200, radius 16, default batch) held the chunks of `LinkSignalGameTests.aSeatWillNotReachAShellOutOfRange`'s far shell (149,224), so the far test would fail "the test's far chunk is loaded already" whenever both ran at once. The tall-body test moved to 155,000 (a free X).

## Tests
- `GameTestSpotsTest.aFarShellsSpotIsWorkedOutFromTheConfigsDefault`: a far shell at the seat's range plus 200, from the config's default; a cube 66 past it does not clash, one 65 past does.
- `GameTestSpotsTest.aConfigDefaultIsReadAsWritten`: a define over several lines, a `;` in a comment, and a non-number default left out.
- Faults (`tools/fault.py`), 5 of 5 caught: `farShell` dropped from the calls, the far radius 0, the config default not read, `getX()` read as 0, and the clash put back (the tall-body test at 149,200).

## Decisions pending (for the owner)
- Decided alone (tools, tests and debug aids): taught the check the config form instead of fixed far numbers; the far spot's reach is 64 blocks each way (four chunks), the origin's 1, as `farShell`'s own area.
- Decided alone (tools, tests and debug aids): `aTallBodyOrdersRecoversAndPicksAtASeatBesideItsEyes` moved from X 149,200 to 155,000 to clear the far shell it overlapped.

Not seen in a client: no player text.
