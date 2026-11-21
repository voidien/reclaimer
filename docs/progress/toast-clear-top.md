## toast-clear-top: the cloud's name keeps clear of our toasts at the top centre (2026-11-21)
Found in the first hour's second client pass (a fresh survival world, 1280 x 720 at GUI scale 3): flying into the first cloud reaches First Dust, and its toast, "Log 0002: Matter", drew at the top right over the end of the Dust Sensor's line at the top centre ("Carbon cloud: 1% de...") for its ten seconds, just when that line first matters. The signal bars and the map already step down under our toasts (`ToastClearance`, i162); the stack at the top centre now also keeps left of the leftmost of our toasts while one is drawn (`ToastClearance.left`, noted with the bottom by `HudCorners.noteToast`, read in `TopCentreLayer`), so its lines move left or are cut to the room left instead of lying under the toast. Vanilla's own toasts still say nothing here.
- Tests: `ToastClearanceTest.theTopCentreKeepsLeftOfTheLeftmostToastWhileItShows`, `withNoToastTheTopCentreKeepsItsRoom`, `aFirstDustToastLeavesTheCloudsNameItsRoomAtTheTopCentre` (GUI 427: the band ends left of the toast and the 147 px name still fits).
- Fault caught (1 of 1): `left` always `NONE` fails two of them. Client look: (a fresh survival world, 1280 x 720 at GUI scale 3, the first Carbon cloud) with First Dust's toast up, "Carbon cloud: 1% density" stands whole left of it, and goes back to the middle once the toast has gone.

## Decisions pending

## Ideas for the owner
