## 2026-11-13: Asteroid tug, PR 1: the Asteroid Tug grabs a rock and holds it fast (`AsteroidTugBlockEntity`, `RockFill`)

**Finished.** The owner's answers on the tug (2026-11-02): the ship block first, and you tow; a rock becomes a Sable ship when it grabs on, up to about 500 blocks. Black holes Phase 1 came first by the owner's order of 2026-11-13; this is the next item.

- **The Asteroid Tug** (`asteroid/AsteroidTugBlock`, `AsteroidTugBlockEntity`): a ship block with a face, like the Docking Clamp. Powered, on sneak-use or from a computer it grabs the rock its face touches; unpowered (if power grabbed it), on sneak-use again or from a computer it lets go.
  - **A rock of the world** touching the face (the middle of the cell in front of the face, in the world) is taken whole: every block of `void_reclaimer:asteroid_blocks` joined to it face to face (`asteroid/RockFill`, pure, `RockFillTest`), up to `asteroids.tugMostBlocks` (500, new config). It becomes a ship named `void_reclaimer:towed_rock`. A rock with more blocks stays as it is ("too big").
  - **A rock already a ship**, one that broke off (`void_reclaimer:rock_fragment`) or one a tug let go, is taken as it is, if it has no more blocks than that. Any other ship's rock (a station built onto a rock) is not.
  - **Held by a Sable fixed joint** (`PhysicsPipeline.addConstraint` with `FixedConstraintConfiguration`) at the middle of the tug's front cell, the two turned as they are, with contacts between them off. The tug's ship carries the rock and feels its mass.
  - **Over a load:** the joint is not saved. The tug keeps the rock's ship id (`rock_ship`) and makes the joint again once both are loaded, if the rock still touches its face; if not, it has "lost" it.
  - **Let go,** the rock stays a ship, moving as it was. A tug that is broken lets go.
- **CC:** `AsteroidTugPeripheral` (`isHolding`, `isHeldFast`, `getHeldBlocks`, `getStatus`, `grab`, `release`), in `docs/CC_PERIPHERALS.md`.
- **Recipe:** Replicator, blocks, Starship milestone, 50 / 40 / 10 / 60 dust, 60 s (a placeholder price, a little over the Docking Clamp's).
- **Placeholder textures:** `block/asteroid_tug_face`, `_side`, `_back` (the Docking Clamp's, rust-tinted), in `docs/art/ASSETS.md`.
- **Tests:** GameTests `AsteroidTugGameTests.aTugHoldsARockFastAndLetsItGo` and `aTurnedShipHoldsARockAsItLay` (a ship turned a quarter turn grabs a rock: it neither jumps nor turns, so the joint's anchors and turn are right); `CCPeripheralGameTests.theAsteroidTugIsAPeripheral`; unit `RockFillTest` (4). The block is listed in `docs/ponder-catalog.md`.
- **Fault checks (`tools/fault.py`, 4 of 4 caught):** no joint made at the grab ("no joint holds the rock"); no too-big refusal ("a rock of 27 blocks, past a most of 26: HOLDING"); the joint made unturned ("1.720 blocks and 90.0 degrees from how it lay"); RockFill never looking up (`RockFillTest`, 2 failed).

**Known issues.**
- No mining while towed is not built yet: a held rock can still be drilled. Next PR.
- No event at the grab yet (`CLAUDE.md`, "Extensibility" 4): next PR, with the mining rule.
- A held rock whose ship is gone for good (removed by a command) keeps the tug holding until it is let go by hand.
- The rock is held where it touched, so a rock grabbed off centre turns the ship's centre of mass off its thrusters' line: the ship yaws as it pushes. That is the physics of a tow; the Helm's autopilot is not told of the rock.

## Decisions pending (for the owner)
- **A Sable fixed joint, not a merge into the ship's plot.** The Docking Clamp moves a visitor's blocks into the station, which needs the two level and square; a tug grabbing a rock of the world (never turned) would need the ship square to the world. Default: a joint, any angle. Row `n1113z-tug-joint` on the Running page.
- **A rock already a ship is taken only if it is a broken-off piece or a towed rock.** Default: yes, so a tug can't tow a station built onto a rock. Row `n1113z-tug-loose-rocks`.
- **Recipe price and milestone** (Starship, 50 / 40 / 10 / 60). Row `n1113z-tug-price`.

## Ideas for the owner
- Goggles lines for the tug (holding, blocks, held fast), as the clamp has.
- A HUD mark on the rock a tug's face would grab, the way the Docking layer marks a clamp.
