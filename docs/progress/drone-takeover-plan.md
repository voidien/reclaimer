## 2026-11-17: drone takeover, the plan
The plan for taking over a helper drone, the next item of build order step 6 (`docs/design/plans.md`, "Remote control", "Next, drone takeover"). It is docs only, with no code. It builds on the Antenna page's three answers (`ar1116-drone-body`, `ar1116-drone-job`, `ar1116-drone-range`, all as recommended) and splits the work into four PRs: your drones on the shell list (saved data), the takeover on the server (reviewer), the drone body's limits, and the picker rows and HUD on the client (order as corrected by `drone-takeover-pr1-detail`).
Not seen in a client: docs only, nothing in the game changes.

## Decisions pending (for the owner)
- `n1117d-drone-entity`: what the player flies. Default taken: the drone becomes the body for the link, as a shell does. The `HelperDrone` leaves the world and its saved tag rides in the link and its outbox. It is made again from that tag on any end, so there is one copy, a crash rebuilds it, and its job pauses by not running. The other choices: riding the drone with the camera on it, or a stand-in entity beside the parked drone.
- `n1117d-drone-list`: how a drone is found. Default taken: on the shell list, marked as a drone, so the picker, the signal rows and the hop need no second list. The other choice is a list of its own.
- `n1117d-drone-death`: a drone body that dies. Default taken: a wreck as a shell's, holding the Helper Drone item and its stack. The other choice is the drone dropping as an item where it died.
