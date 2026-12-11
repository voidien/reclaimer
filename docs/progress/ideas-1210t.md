## Docs: the black-hole audit's three tool ideas (2026-12-10, ideas-1210t)

- The owner asked for a read-only audit of the black holes' physics and looks (their brief of 2026-12-10: gravity, orbits, Sable, the player's frame, capture, rendering and cost, and a decision matrix). It is kept outside the repo in `~/Projects/reclaimer-audit/blackhole-1210/BLACK_HOLE_CURRENT_IMPLEMENTATION_AUDIT.md` and was sent to the owner. Nothing was built from it: the brief keeps every change for the owner's choice. Its three readers each raised one tool idea, listed below and on the Running page.

## Ideas for the owner
- (n1210t-idea-orbit-log) **`debug orbit log <ship> <laps>`: an orbit measured, not judged.** A read-only command that writes a ship's radius, speed, specific energy and angular momentum about the nearest hole (or the debug attractor) each tick to a CSV under `run/logs/`, for N laps. The audit found orbits held for the 4 laps the spike measured (39.39 to 40.65 blocks at r = 40), but nothing measures 20 laps, a save and reload, or a chunk wake's catch-up. Speeds: any question about orbit drift, and a baseline before any orbit change. Size: small (one debug command and a unit test of the sums); touches no save.
- (n1210t-idea-frame-speed-readout) **`debug held` splits a held body's world speed.** One line more: the ship's translation, omega × r at the feet, and the body's own speed in the ship's frame, which sum to the world speed `Holds.worldSpeed` reports. Speeds: boarding, jumping and leaving an orbiting deck, where the frame composition is the question and is now implicit in successive placements. Size: small (`HoldReadout`); read-only.
- (n1210t-idea-blackhole-matched-shots) **A matched-shot script for the black holes.** `tools/client-test` places a hole of each kind and takes the same views of each (face-on, 10° and edge-on, at 3, 10 and 30 edge radii), so the owner's IDEA-002 (glow and contrast against older shots) compares like with like in one command. Speeds: every black-hole look change, and the audit's first step for IDEA-001 and IDEA-002. Size: small to medium (a script over `/vrphoto blackhole` and `quick.sh shot`); no game code.

## Decisions pending (for the owner)
- None.

Known issues: none.
Not seen in a client: ideas only, no player text.
