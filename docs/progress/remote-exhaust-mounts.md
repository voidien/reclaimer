## 2026-12-21: Another player's exhaust trail starts at its thrusters (`remote-exhaust-mounts`)
- The trail of another player's body came from the body's middle, because the thruster mounts were read only from the local player's own model. `BoneProbe` now reads them from each other player's body too, as it is drawn and only while its thrusters are shown firing (`wantOthers`, set each tick by `RemoteExhaust`).
- The points are kept from the place the body was drawn at, so they hold from any camera. A body out of view, or one that has just started to thrust, still puffs from its middle for want of points.
- Client only: nothing new is sent or saved.
- Removes the known issue `remote-thrust`.
- Client look: two test clients, one watching the other fly up and forward (2026-12-21). A Drone's puffs leave in two columns under its rotors, a Mech's from its legs and its back.
- Test: `BoneProbeTest.anotherPlayersPointsAreFromWhereItIsDrawnAndGoWithItsThrust`.
