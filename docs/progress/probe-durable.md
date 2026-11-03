## The launcher's crash claim made true
- The review of the railgun found `getDataStorage().save()` only queues a write, so "on the disk as it fires" wasn't quite so. `Links.saveLevelDataNow` waits for it, at a shot and when a shell comes out.
- A landing waits for its chunk's entities, so it can see a shell of its id that is already on the disk.
- A shell or item a listener refuses waits in its flight and is no longer lost.
- `place()` now uses `Ships.worldCentre`, as the railgun does.
- **Checked, no change:** a shell's outbox goes to the player file, which is written at once, so it doesn't share the queued write. It goes after two saves of its level.
- **Known gap:** a landed Relay is in its chunk while its flight's end is in level data. A crash can double one, and in a window of seconds around a save could lose one.
