area: Ships and stations (Sable, Aeronautics, the ship layer)
status: open
checked: 2026-12-17

The Hull Camera's id counter (the overworld attachment `void_reclaimer:camera_ids`, `shipcam/CameraIds`) is written only when the overworld saves (autosave or quit), while a camera's `camera_id` is written as soon as its chunk unloads. A camera placed (id 12), its chunk unloaded and written, then a crash before the next autosave: on reload the counter reads 11 and the next camera placed is also 12. Ids from outside the world (a structure or schematic carrying `camera_id:500` in a world whose counter is 3) collide the same way later. The fix (cam-block's review, 2026-12-17): on the server, when a camera's block entity loads with an id, raise the counter to at least that id (`CameraIds.atLeast`), and have the restart pair assert the counter is at least the id aboard. To be fixed before `cam-screen`, which finds cameras by id.
