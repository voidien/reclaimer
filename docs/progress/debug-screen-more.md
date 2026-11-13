## Debug: `debug screen` opens the Probe Launcher, the Station Core and the Station Anchor too (i072, 2026-11-13)
The second slice of `debug screen NAME [pos]` (`debug/DebugMenus`, the first landed as 6af5de31): three more blocks whose menu reads only its own block entity, each placed for real and opened as the server's menu, so every slot and button works.

- `probe`: a Relay in the payload slot, a casing, all twelve coils, a full buffer and its aim 3,000 blocks east and 2,000 south of the block. No shaft turns it, so its status line says no rotation until a Create shaft does (the real launcher's own rule; the picture of `/vrphoto screen` made its numbers up instead).
- `station_core` and `station_anchor`: a name as long as a station's goes, a dozen stacks (ten for the Anchor) in the chest and a gold ingot in slot 100, which a station of one block keeps closed, so the screen has to page to what a closed slot still holds. The Anchor's buffer is full. These are real stations: each registers as one while its block stands, so break the block when done.
- Left of i072: the Monolith (a village round it) and the Shell Picker (a seat with shells), which need that scene built, and the Backup Core, whose screen has no menu. Those stay pictures of `/vrphoto screen`.

Test: `DebugMenusGameTests.debugScreenPlacesTheRealBlockAndOpensItsRealMenu` now loops over all seven names and checks the launcher's coils, payload, casing, buffer and aim, the Core's name, first stack and far slot, and the Anchor's chest, far slot and buffer. Docs: the `debug screen` row of `docs/debug-commands.md` and the i072 line of `docs/approved-ideas.md`.

**Seen to fail** (`tools/fault.py`, 7 of 7 caught): no coils, no aim, no payload, no gold in the Core, no name for the Core, no energy in the Anchor and no gold in the Anchor's chest.
