## 2026-11-13: Black holes, Phase 2, PR 2: the pilot's HUD warns of a black hole near (`BlackHoleWatch`, `BlackHoleNearPayload`)
The plan's warning (`docs/design/plans.md`, "Black holes and the Matter Extractor": "a HUD warning with the distance to the edge, and a marked point of no return"), for pilots first, since vessels are what a black hole pulls so far (Phase 2, PR 1).

- **The server tells** (`blackhole/BlackHoleWatch`): once a second, each player's client hears of the black hole nearest them from 1.5 times its reach in (its middle, edge, pull and reach, `network/BlackHoleNearPayload`), and of none once they leave; only on a change. Black holes are worked out from the seed, which only the server has.
- **The client keeps it** (`client/hud/ClientBlackHole`), forgotten on leaving the world (`ClientResets`).
- **The pilot's row** (`PilotHudLayer`): at a Helm in a black hole's reach, "BLACK HOLE: EDGE 340 b" in amber (short "HOLE 340 b"), and "BLACK HOLE CLOSE: EDGE 40 b" in red within three edge radii, where the pull beats a starter Drone's thrust. It takes the far-out row's place: one more row would not fit the smallest screen (`HudSlotsTest`), and the pull is the danger there.
- **`/vrphoto blackhole <out> <edge>`:** a made-up black hole near you for the row, in `docs/debug-commands.md`.
- **Tests:** GameTest `BlackHoleWatchGameTests.aPlayerNearABlackHoleIsToldOfIt` (told at its reach and at 1.45 times it, with its numbers; not at 1.55 times, nor in the overworld); unit `PilotHudLayerTest.aBlackHoleRowShowsInItsReachAndTurnsRedPastNoReturn`; `HudShortFormsTest` measures the two short forms.
- **Fault checks (`tools/fault.py`, 3 of 3 caught):** told only from its reach, not 1.5 times it ("not told at 1.45 times its reach"); no red row (`PilotHudLayerTest`); no reach limit on the row (`PilotHudLayerTest`). Not covered by a test: the once-a-second send itself, and the client keeping the word.
- **Seen in the test client** (`quick.sh`, the test ship's Helm, `/vrphoto blackhole 120 24` and `30 24`): "BLACK HOLE: EDGE 120 b" in amber over the speed row, then "BLACK HOLE CLOSE: EDGE 30 b" in red.

**Known issues.**
- A body away from a Helm gets no warning yet: bodies are not pulled yet. The point of no return is the starter Drone's (three edge radii), not worked out from the vessel's own thrust.

## Decisions pending (for the owner)
- **What the pilot's row says and when.** Default: amber with the distance to the edge from the pull's reach in, red within three edge radii, in the far-out row's place. Row `n1113z-hole-row` on the Running page.
