## Docs: known issues L178 and L209 checked again and kept (2026-12-02)
- From: the triage of L124, L125, L178 and L209 the session owed (a read-only triager and a skeptic for each); the owner took the recommendations in chat on 2026-12-02: keep L178 and L209 as they are.
- **L178** (a docked vessel's kept `docked` end goes to the first computer listening): its file now says what the 11-23 check left out, that a second computer still learns its vessel is docked through `vr_docked_here` (docked-here, 2026-11-17), so only a kept `vr_autopilot_done` or `vr_undocked` is heard by the first listener alone; that the "handed over once" rule is tested (`StationGameTests.heardAtTheHelm`); and one more case the skeptic found: a vessel docking again at the same clamp within 10 s, its Helm on the same spot, has its restarted computer hear the first dock's `vr_docked` and `vr_autopilot_done` too, since `hold` drops a place's list only once every entry has lapsed.
- **L209** (`quick.sh scale` leaves JEI's list until the screen reopens): its file no longer says the cause is JEI's: it is not traced, and `resizeDisplay` may well reach `ScreenEvent.Init`.
- L124 and L125 are being fixed on their own branches (`wreck-drift-after-crash`, `seat-lost-wake-line`).
- Tests: none (docs only; `tools/known_issues.py --check`).
- Not seen in a client: docs only.

## Ideas for the owner
- (n1202e-l178-drop-on-letgo) **Drop a place's kept events when its vessel is let go.** It would end L178's stale re-dock case (an old `vr_autopilot_done` serial heard on a quick re-dock) without touching the "handed over once" rule. Small, CC only.
- (n1202e-seat-readout-end) **`debug` seat readout shows `seatEnd` and whether the seat block is still there.** `SeatLinkReadout` exists; adding the seat's end time and a look at the block at `link.from()` would make L125's LAN and copied-seat cases visible without a code change (the skeptic's idea).

## Decisions pending (for the owner)
- None.
