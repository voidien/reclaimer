## Held bodies 2.8b: ladders in the frame (2026-11-08)
- A held player now climbs ladders aboard a ship. Before, it couldn't: vanilla's `onClimbable` looks at the world block where the body is drawn, never the ship's, and a held player's walk never ran vanilla's climb anyway.
- `Holds.climbing`: the block at the feet in the ship's coordinates is a ladder (NeoForge's `isLadder`, so vines, scaffolding and modded climbables count), and `HeldWalk.climbsAlong` keeps only one standing square to the frame's up: a ladder whose facing lies along up is flat on the floor or ceiling. A climbable block with no facing counts.
- `Holds.climbSweep`: vanilla's `handleOnClimbable` along up (`HeldWalk.climb`: each axis across up capped at 0.15, down along up no faster than 0.15, none while sneaking), then 0.2 up (`HeldWalk.climbUp`) after a move that pushes into something or holds jump. The fall so far is forgotten while climbing, so no fall damage on letting go at the bottom.
- `LivingEntityJumpingAccessor` reads vanilla's protected `jumping`.
- Unit tests in `HeldWalkTest`: which ladders climb for every up and facing; the caps, sneaking and the climb's speed along every up.
- GameTest `aHeldPlayerClimbsALadderInItsFrame` (X 318 200, a wall turned 90°): climbs at vanilla's 0.1176 a tick, holds on sneaking, slides at no more than 0.15 a tick back to the wall.

### Known issues
- Held mobs don't climb: only a player's walk runs the climb. Vanilla mobs climb ladders rarely, and only on their own path, which held mobs don't follow.
- A ladder's own climb sound and the climbing pose aren't played or shown, as vanilla's come from `onClimbable` at the drawn world block.
