## far-rocks-cause: why small rock vessels pile up far above a base (2026-11-26)

Replay finding 79 (row `n1126i-far-rocks-pile-up`), the cause read from the code; no game code changed.

- `Fracture.send` gives a piece that breaks off 1 to 3 b/s along its way out and nothing ever slows or removes it. `Fracture` tries the ways in `Direction.values()` order and takes the first with rock behind the hole and 24 clear blocks ahead: a hole drilled into the top of a rock sends its piece up.
- A piece going sideways leaves the loaded chunks within a few hundred blocks and freezes there. One going straight up stays in the columns the player keeps loaded and drifts for every hour they are at the base: 59,318 blocks is 5 to 16 hours at 1 to 3 b/s.
- The unnamed vessels (1, 4, 7 and 10 blocks) are most likely parts cut off a piece: Sable splits the vessel and the part keeps the speed and gets no name, which fits two pairs at the same height (y 20,189 and 20,201; 30,949 and 30,978).
- Not checked: a piece going down past the world's floor (none is in the save), and the cost of many such vessels.

Known issues: one line under "Ships and stations". The rule (remove a bare rock piece well past the world's top or bottom, or let a piece come to rest) waits on the owner's answer.

## Decisions pending (for the owner)
- (n1126i-far-rocks-pile-up) **What becomes of a rock piece that drifts off for good?** Default taken: nothing changed. Recommended: remove a bare rock piece (nothing but rock aboard) once it is a few hundred blocks past the world's top or bottom. Other options: a piece slows to rest after a few hundred blocks; both; leave it. On the Running Decisions page.
