## `debug look <pos>` turns the real camera at a point (2026-11-23, debug-look)

The owner's answer on the Running page (row `n1123c-debug-look`, "Build it"). In the playtest a click could not be aimed by `/tp`: the angles were worked out from the server's eye, and the client's camera is somewhere else on some bodies.

**Built:** `/void_reclaimer debug look <pos>` (decimals and `~` allowed). The server passes the point to the player's client (`DebugLookPayload`); the client (`client/camera/DebugLookClient`) reads after each frame where the camera was drawn from and how far the middle of the screen is off the point, and turns the view as the mouse would, until it is within 0.05 degrees or 60 frames have gone. It then says in chat and the log ("Debug look:") where the camera is, the yaw and pitch, and what a click lands on. The angles are `DebugLook.angles` and `DebugLook.off`, pure. In third person it turns about the eyes; photo mode is left alone and the look waits for `/vrphoto exit`. Listed in `docs/debug-commands.md`.

**Tests:** `DebugLookTest` (the four ways, up and down, the game's own view vector along the angles goes through the point, the angle off).

Faults caught, three of three after a green baseline: the yaw's sign turned ("west: yaw ==> expected: <90.0> but was: <-90.0>"), the pitch's sign turned ("up and south: pitch ==> expected: <-45.0> but was: <45.0>"), and the angle off taken against a view of any length ("a point half way up ==> expected: <45.0> but was: <0.0>").

The known-issues line on aiming a click from a Mech (playtest-dyson-tier1) is deleted: `debug look` is the aim it asked for.

Client look: on a Mech at the arena, `debug look 20003.5 208.5 19999.5` at a gold block 3.8 blocks off and above read "from the camera at 20000.50 206.44 20000.50 (3.8 b): yaw -108.4, pitch -33.0; a click lands on Block of Gold at 20003 208 19999, its west face", and a corner of the same block (20003.1 208.9 19999.1) the same block; in third person (F5) the same angles. On a Ship, whose camera sits in its cockpit and moves as the view turns, a point 33.9 blocks off settled at yaw -33.7, pitch -11.1 from the camera at 20002.06 208.99 20002.85, and a second point at yaw 45.0, pitch 50.9 from 19999.79 206.70 20001.21: the camera had moved 3 blocks with the view and the look followed it. A point inside the cockpit (1.5 blocks from the camera) did not settle and said so: "still 105.96 degrees off after 60 frames".

**Defaults taken alone:** it aims the middle of the screen (the camera), not the eyes; on a body with a cockpit a click goes from the eyes, so the line names what the click lands on, which there can be another block. 0.05 degrees and 60 frames.

- Closes: n1123c-debug-look
