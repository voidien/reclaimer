## i036: the pinned readout seen in the game (2026-11-13)
- Checked in the headless client at 16a5cefa: a Holo Projector at 0, 100, 3 showing `backup_core`, with Backup Cores at 3, 0, 0 and -2, 0, 0 from it. `holo 0 100 3 pin 3 0 0` showed the core's lines, and both the goggles and Jade said "Reads the block at 3, 0, 0 from it"; `pin 0 0 0` was refused in red with "Pin a block other than the projector, within the readout range.". With the pinned core broken the hologram went blank and did not move to the core at -2; after `unpin` it read that core and the goggles line went away.

## Ideas for the owner
- **Say why a pinned readout is blank** (i036, 2026-11-13): while the pinned block is gone or is not the readout's kind, the hologram shows nothing and the goggles still say "Reads the block at x, y, z from it". A dim "nothing there to read" under it, in the goggles or on the hologram, would tell a player the pin is why.
