## spin-bounds-in-frame: a tilted spinning ship throws only what is within its own blocks (2026-11-28)

The known-issues sweep (the owner, 2026-11-28: worst for a player first, one branch per issue). Spin gravity throws what is inside a turning ship's bounds outward from its axis. "Inside its bounds" was the box Sable finds a ship by, which stands square to the world. A tilted ship fills that box only in part, so a loose item, or a body, past a tilted ship's corner was thrown too, and the hold rule could take a body there into the ship's frame.

- **`SpinFields.at`.** Sable's box still finds the ships near the place. A ship now pulls only when the place is within its own block bounds (its plot's bounding box), in its own frame (`holds`). A ship whose bounds this side can't read, or whose box is empty, keeps Sable's box, as before.
- **`SpinFields.within` (new, pure):** both corner blocks are in, their far faces too.
- The pull itself, its axis and its sum over ships are unchanged. So is the hold rule, which reads `at` and so gets the same bounds.
- **Left, and narrowed in `docs/known-issues.md`:** each pulled entity still asks Sable for ships every tick, with no cache, not measured.
- `docs/design/world-and-dust.md`, "Spin gravity": the bounds are the ship's own, in its frame.
- **Tests.**
  - `SpinGravityGameTests.aTiltedSpinningShipLeavesWhatIsPastItsBlocksAlone` (main, new): the deck and mast of `aSpinningShipThrowsWhatIsAboardOutward`, tilted 45 degrees and spun about its own up. An item beside the mast is thrown outward. One off the axis three blocks under the deck, inside Sable's box but past the ship's blocks, does not move.
  - `SpinBoundsTest` (unit, new): a point among the blocks, the corner faces, and a point past each kind of face.

Faults caught: 2 of 2. The ship's own bounds not asked ("an item past the tilted ship's blocks, inside the box square to the world, moved 2.3238481055154154": the bug as it was); and a face one block too far (the unit test, "past +x").

Not seen in a client: no text changed. A body on thrusters goes by the same `SpinFields.at` on its own client, which reads the client's copy of the ship's bounds; the GameTest reads the server's.

## Decisions pending (for the owner)
- None.
