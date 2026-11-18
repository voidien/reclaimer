## 2026-11-18: the Swarm puts a ghost back (block wear PR 6c)
A plain click with the Nanite Swarm aimed at a broken block's ghost aboard a vessel puts the block back as it stood, whole. This ends PR 6 (ghosts kept, drawn and refilled).
- `blockwear/SwarmRefill`: fills the ghost in front of the face clicked, placed against that face. It pays the block from the offhand and then the pack as Swarm printing pays (`SchematicPrint.pay`, now public, with Create's item requirement, so a double slab takes two), plus a block's nanite energy (`naniteEnergy`, 1), after the block is placed. It is placed as Create's Schematicannon places a block, and then NeoForge's place event is asked, so a mod that guards blocks can refuse it and nothing is paid. A block that would close on the player's own body is not placed ("Something is in the way."). Carrying none says "Needs <block> in the offhand or pack to put it back." A creative body pays nothing. It counts as a block placed for the Replicator's milestones, as printing does.
- `Ghosts.fillable`: the cheap one-place check the handoff asked for. It looks at one ghost, never the vessel's whole list. The ghost must be kept, its place empty and beside a loaded block of its own vessel. A place found filled drops its ghost there and then. It replaces `Ghosts.at`, which rebuilt the vessel's whole list for one place and was never called.
- `ToolModules.NANITE_SWARM`: on a plain click at a block, a ghost in front of its face is filled first. If there is none, the block is mended (5c) as before. A refused refill (no block carried, the body in the way) takes the click and does not fall through to a mend.
- Client, `client/input/GhostAim`: walks the look in each vessel's own frame (`BlockGetter.traverseBlocks`) through the ghost places the client draws (`WearGhostRenderer.places`, kept as sets beside the lists). It takes the first ghost before any block of that vessel and before what the look hits in the world. The click goes to the server as the face of the vessel's block beside the ghost, the one behind it along the look first; the server already takes a client's aim at a ship's block (`Modules.takesAim`). `ClientNaniteController` sends it on a plain right-click even when the look hits nothing (a hole at the hull's edge with open space behind). The white outline marks the ghost a click fills. The ghost the eyes are in is passed over.
- GameTest `BlockWearGameTests.theSwarmPutsAGhostBackFromTheOffhandThenThePack`, through `Modules.use` with the client's aim:
  - hull plating stairs turned north and upside down come back exactly as they stood, from the offhand first, for 1 energy, and the ghost goes;
  - the next refill is paid from the pack;
  - with none carried, or with the body in the place, nothing is placed or paid;
  - a ghost beside only another ghost waits, and fills once the stairs are back;
  - a place in the world is no ghost.
- Lang: `message.void_reclaimer.nanite.refill_wants`, `refill_refused`; the body check reuses `nanite.blocked`.
- `SwarmRefill.Result` is listed under "Fixed sets" in `docs/design/extension-points.md`.
- Checks: the 13 `BlockWear` GameTests and fastTest pass. Faults 9 of 10 caught. Caught:
  - the click never refills, and the click's refill result ignored (the Swarm then does not cool down);
  - the pack paid before the offhand;
  - nothing paid;
  - the ghost kept after filling;
  - the block's default state placed in place of the ghost's;
  - a ghost beside only ghosts filled;
  - no body check;
  - no energy taken.

  The one not caught only ignored the refill's result while the refill still ran. The cooldown check was added for it, and the two hook faults above replace it.
- Seen in the headless client with Sodium:
  - the vessel was a row of hull plating with upside-down stairs and a Docking Clamp on top; the stairs were worn past failing with `debug blockwear <plot pos> wear 4`;
  - with the Swarm the tool, standing four blocks off and looking through the stairs' place at open space, the ghost's pale box showed with the white outline round it;
  - one right-click put the stairs back from the offhand (2 became 1), and `debug ghosts` then listed none.
- Docs: `docs/design/plans.md` (6c done), `docs/design/replicator-and-tools.md` (the Swarm).

## Decisions pending (for the owner)
- **A click puts back the one ghost aimed at** (Running row `n1118b-refill-which`). Printing a Monolith's ghost fills cells by itself, two a use. A ship's holes are each aimed at, because each is a different block from the pack. The other ways: every ghost in reach, two a use like printing; or the one aimed at and the ghosts beside it.
- **Only a ghost beside a block of its vessel is filled** (Running row `n1118b-refill-beside`). A line of holes fills from the hull inward, and nothing is built hanging from air. The other way fills any ghost still standing (one that reaches the hull through other ghosts).
- **An addon refuses a refill through NeoForge's own place event, not an event of ours** (Running row `n1118b-refill-event`). It is the event every block-guarding mod already listens to, and printing a blueprint asks it too. The other way adds a `GhostFillEvent` beside `BlockMendEvent`.
