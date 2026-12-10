## Tests: the GameTest pack's copies of built-in entries are listed with the real ones' fingerprints (2026-12-10, `pack-shadow-check`)
- `GameTestPackShadowsTest` finds every file in `resources/gametest_pack/data` with the same path as one of ours in `src/main/resources/data` or `src/generated/resources/data` (a tag or data map counts only with `"replace": true`, since without it it adds rather than replaces). Each must be listed with why its copy differs and a fingerprint of the real entry (12 hex digits of the SHA-256 of its compact JSON). When the real entry changes, the fingerprint fails, so the stale copy can't quietly hide the change from the GameTests; a new copy, or a listed one gone, fails too. A source check, in `fastTest`.
- Today: three copies, all deliberately different: the `monolith` and `pylon` monolith shapes (two one-block layers, to fit a GameTest structure) and the `restored` terraform profile (the built-in swaps plus dried kelp to moss, for `SpireGameTests`). The pack's 44 tags and data maps in our namespace all add, none replaces.
- Fault check (`tools/fault.py "unit *GameTestPackShadowsTest"`), 2 of 2 caught: the real `pylon` shape changed (one layer's height), and a pack tag (`tier4_cores`) made `"replace": true`.
- Closes: n1201d-pack-shadow-check
- Not seen in a client: a unit test only.

## Decisions pending (for the owner)
- (Decided alone: tests.) A listed copy is pinned to a fingerprint of the real entry rather than compared with it: all three differ on purpose, so equality can't be asked; a real change makes the test fail until someone looks at the copy and updates the fingerprint.
- (Decided alone: tests.) A tag or data map in the pack counts as a copy only with `"replace": true`; one that adds entries leaves ours in place.
