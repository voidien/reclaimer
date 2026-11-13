## Probe Launcher: the range slot is held at what a menu slot carries (2026-11-13)
A menu's data slot reaches the client as a 16-bit short, and the Probe Launcher sent `(int) range()` in one. The config lets the base range go to 100,000 blocks and each coil to 100,000 more, so a launcher with all 12 coils could be given 1.3 million blocks and the slot wrapped: the screen then showed a short or even negative range, and drew its map chart to a wrong radius. `ProbeMath.slotRange` holds the number between 0 and `Short.MAX_VALUE` (32,767 blocks); the server still checks a shot against the true range, so the only change is what the screen shows and draws its chart to, and only for a config far past the defaults (250 base, 500 a coil, 6,250 with all 12).

- Test: `ProbeMathTest.aRangeFitsTheMenusSixteenBitSlot`.
- Found by the Omen's review list (item 3); the other slots are fine (`FLIGHT_SECONDS` was already clamped, the rest are small).
