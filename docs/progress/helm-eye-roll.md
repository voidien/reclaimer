## 2026-12-23: a pilot's eyes stay in the cockpit when the ship rolls (`helm-eye-roll`)
- At a Helm the view, the crosshair and the reach now go from over the chair along the ship's own up. Before, the eyes stood straight up in the world from the chair, so a rolled or pitched ship had its pilot looking out from inside the deck or from outside the cockpit wall (seen on the first ship, play run 18).
- `HelmSeat.eyeShift`, added to `getEyePosition` for a seated pilot and to the camera by the hull as drawn (`ShipCamera.seatGap`). The camera check's Helm cases took the wrong place as the right one, so they passed; they follow the new one.
- No numbers, saves or networking changed.
- Tests: `HelmChairGameTests.aPilotsEyesStayOverTheChairHoweverTheShipIsTurned`. Seen to fail: 2 of 2 faults.
- Client look: play run 20, at the first ship's Helm. A Drone and then a Mech saw the same cockpit through a roll and a pitch of the ship, with the crosshair on the same viewport.
