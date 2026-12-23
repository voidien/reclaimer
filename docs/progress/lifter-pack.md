## 2026-12-22: The Lifter, a pack that carries one block whole (`lifter-pack`)

### Where the block is
One rule: **the carried block is in the pack's `void_reclaimer:lifter_load` component, or it is in the world, and never in both.** The pack is a section of a body, or an item once it is off one; wherever that body or item goes, the block goes in it. No other place ever holds it.

The block is known by its own id (`control/BlockIdentity`, saved inside the block entity). A move has to be written in two files, the world's and the player's, and no two files change at once. So before the second copy can exist on the disk, the load says where: `at`, a dimension and a cell. Whoever comes back with a load that names a cell looks there first. **A block entity with the load's id stands there: the world has it, the load is dropped. None does: the pack has it.** A crash between any two writes ends in one of the two, as long as each write that was waited for did reach the disk. Two gaps are left open, each a known issue: a disk that refuses a write without saying so (`lifter-unseen-failed-write`), and other chunks the player moved things in by hand just before (`lifter-saves-ahead-of-chunks`).

| Moment | In memory | On the disk, in the order written | After a crash right here |
|---|---|---|---|
| Lift, 1 | world | the block's chunk, or its vessel, with the block's id | world |
| Lift, 2 | pack, `at` = its old cell | the player, with the load | the block stands at `at`: world |
| Lift, 3 | pack | the chunk, without the block | nothing at `at`: pack |
| Lift, 4 | pack, no `at` | the player again, when the block came from a vessel | pack |
| Set down, 1 | pack, `at` = its new cell | the player | nothing at `at`: pack |
| Set down, 2 | world | the chunk or vessel, with the block | the block stands at `at`: world |
| Set down, 3 | world | the player, without the load | world |
| A write that is seen to fail (disk slow, chunk gone) | first of a lift: nothing is moved. Later: `at` stays, and is tried again each second | | as the row it stopped in |
| Beside a vault that would join it | refused both ways: neither set down there nor lifted while a neighbour counts it as its own (`LiftRules.joins`, `partOf`). Two that join share out their contents, and a move writes only one of them | | |
| The only block of its vessel | refused (`LAST_OF_VESSEL`): Sable writes that the vessel is gone at its next save only | | |
| Placing throws, or the block does not take its data | pack, the cell is emptied again | | as Set down, 1 |

| What happens to the body | Where the block goes | Where in the code |
|---|---|---|
| Log-out, log-in | stays in the pack; `at`, if a crash left one, is looked up at log-in | `Lifters.onLogin` |
| Another dimension, a portal, a jump | stays in the pack | nothing to do |
| Climbing into another body (`Climbs.climb`) | stays in the pack of the body left behind, in that body's saved snapshot | `BodySnapshot.take`: no change |
| Link to a shell, a hop, a wake (`Links`) | the same: with the body whose back it is on | no change |
| Dock, undock (`Docks.dock`, `Docks.part`) | the same | no change |
| Escape from a lost frame, a drone body (`GoneBodies.goOn`) | the same | no change |
| `Runners.settle` (each take, and a section on or off) | the Lifter has no such step: a trip ends when a body is left, a carried block does not | none |
| Death of the main body (`Links.leaveWreck`) | set down in the nearest free cell before the snapshot is taken, so the wreck holds the pack without it | `Lifters.putDownAtDeath` |
| A flown shell lost (`Links.wake`, `lost`) | the same | the same |
| Death with `keepInventory` | the body is kept, and the block with it | no change |
| No free cell at all, or an addon refuses it | stays in the pack, inside the wreck; the wreck gives the pack back as an item that still holds it | `Lifters.putDownAtDeath` |
| The edge of a black hole, a shell gone for good | gone with the body and all it carried, as the hole's rule has it | `Links.loseForGood`: no change |
| The pack taken off, or another put in its place | refused while it carries: set it down first | `BodyRules.Check.CARRYING` |
| The section under the pack changes and the pack no longer fits | the pack comes off as an item, the block in it | `BodyRules`: no change |
| The pack as an item (from a wreck) | in the item. Used on a block it sets it down; fitted, it carries on. Fire, lava, a blast and time do not end such an item | `SectionItem` |
| Broken down as an artifact | refused while it holds a block | `ArtifactUse` |
| The block can't be read (its mod is gone, its data is newer) | stays in the pack as saved, never set down, never dropped | `LifterLoad`, kept as the tag it was read from |

### What was built
- `body/lifter`: `LiftRules` (what is lifted, where it goes), `LifterLoad` (the block, raw as saved), `Lifters` (the moves, the writes, log-in, death), `LiftCheck` (one line for each refusal). `link/WorldWrites` holds the chunk and vessel writes that `HandOver` had; the Runner's order of writes is unchanged.
- An empty hand's sneaking use lifts; any other empty-hand use sets down, against the face aimed at or 2 to 4 blocks ahead.
- **A machine that runs:** its job, stores and progress go with it, and it stands still while carried. **An open screen** closes first. **A name** stays. **Links** by the place (a Helper Drone's, a Runner's home, a storage link) end as if the block were broken. **An owner** stays; another player's block is refused.
- Half the thrust while it carries, worked into the body's stats, so the readouts agree. No tool works.
- The item, its recipe, words, tags, a placeholder icon, and a price test. `src/generated` was written by hand to match the providers; a `runData` changed nothing in it.

### Tests
- `LifterGameTests` (15), `LifterRestartGameTests` (6 crash pairs), `LifterShipGameTests` (3 and 2 crash pairs, the Aeronautics suite), and the unit tests `LifterLoadTest`, `LifterStateTest`, `ComponentPricesTest`. What has run is in the next lines.
- Run: `fastTest` green; `LifterGameTests` 15 of 15, `LifterShipGameTests` 3 of 3 (the Aeronautics suite; before the last change to the vault test and to where a lift's sound plays).
- Seen to fail: 4 of 4 unit faults and 2 of 2 on `LifterStateTest`; of 24 GameTest faults, run in five groups, 19 failed their own test with their own message, and the other 5 (the log-in settle, open air ahead, a neighbour's claim on a vault, a vessel's only block, not over a vessel's box) were not shown by those groups and went into a second run with two new ones (a death aboard, the load not saved): all seven were caught, each by a message that is its own, and 7 of their 8 tests failed. `aBodyClimbedOutOfKeepsTheChest` passed with the load not saved, because a climb hands the body over in memory; its own fault (the load left off the body climbed out of) failed it: "the body left holds 0".
- Not run: the crash pairs (`LifterRestartGameTests`, the two aboard a vessel, the Runner's two again) and their 6 faults, ready in `reclaimer-audit/packs-1222/lifter/batch-restart.txt`; so the order of writes in the first table is reasoned, not yet seen across a real crash.
- No test yet: a chunk or vessel that will not write (`OWED`, "The world could not be saved just now"), a Lifter on a body that is docked or flown by remote control, and a Create machine turning as it is lifted.
- Not seen in a client: everything; the carried block is drawn by the next branch, `lifter-look`.

### For the reviewer
- Start with the two tables above, then `Lifters.lift`, `move` and `settle`.
- The writes of a move all come inside one tick. A set-down whose world write fails leaves the player's old file saying "in doubt" and is tried again each second; a log-out in that time writes the player without it.
- The load is stripped for clients (`LifterLoad.STREAM_CODEC`): a client's copy of the pack must never come back to the server. The one known way is the creative inventory (`lifter-creative-pack-item`).
- Not covered: a crash in the middle of a move, then **another** player who breaks or moves that block before the first one logs in again. Nothing stands at `at` by then, so the pack keeps its copy too. It takes a server with two players and a crash inside one tick.
- A lift or a set-down in a world with vessels loaded has Sable save them all, on the server's thread.

- Left: the item's icon is a placeholder drawn from its model (`textures/item/lifter_pack.png`).
- After the review: the two refusals above, each with its test; a lift that fails halfway saves the player at once; a set-down at death comes before the link is read (these last two have no test of their own).
- Known issues: `lifter-creative-pack-item`, `lifter-unseen-failed-write`, `lifter-saves-ahead-of-chunks`; the item census does not look inside a pack (`runner-item-census`).

## Decisions pending (for the owner)
- (n1222z-q-lifter-numbers) **The Lifter's numbers.** Half the push while it carries (your answer), a weight of 0.15, tier 1. It costs no energy, but does not lift in low power. The load weighs nothing. Options: (1, recommended) keep them; (2) the load weighs something too.
- (n1222z-q-lifter-price) **Its price: 28 metallic, 13 silicate, 1 carbon and 1 ice in dust alone, or 24, 5, 1, 1 and a circuit; 45 seconds, at First Structure.** The sum: the hinge as a Diver's tank (8, 3, 1, 1), two Tool Claws (10, 6) and two Rotor Arms (10, 4); a circuit stands for 4 metallic and 8 silicate of it. Options: (1, recommended) keep it; (2) twice the dust.
- (n1222z-q-lifter-double-chest) **Half a double chest is refused,** with "That is part of something bigger." Options: (1, recommended) keep it; (2) lift one half, and the other stays as a single chest.
- (n1222z-q-lifter-only-block) **The only block of a vessel stays,** with "That is the only block of its vessel, so it stays." A crash right after such a lift would otherwise bring the chest back on its vessel and leave it in the pack too. Options: (1, recommended) keep it; (2) let it be lifted, with more work on the save.
- (n1222z-q-lifter-vault-join) **An Item Vault is not set down beside another vault,** with "It would join the one beside it. Set it down somewhere else." Options: (1, recommended) keep it; (2) let them join properly, built later.
- (n1222z-q-lifter-list) **What it lifts:** chests, trapped chests, barrels, Create's Item Vault (one block), the Fabricator, Charging Pad, Electrolyzer, Spinner, Cloud Siphon, Heater and Steam Turbine. The Dust Tank and the Blueprint Printer are not on it, as a sneaking click on them already does something else. Ender chests, shulker boxes, fluid tanks and the Relic Locker are not on it either. Options: (1, recommended) keep it; (2) add the Dust Tank and Blueprint Printer, whose own sneaking click then waits until the Lifter is off.
- (n1222z-q-lifter-black-hole) **A black hole's edge takes the block with the body,** as it takes all else the body carried. Options: (1, recommended) keep it; (2) set it down outside first.
- (n1222z-q-lifter-vessel-save) **Vessels are saved at each lift and set-down,** so that a crash never doubles or loses a chest from one. With many vessels loaded this may be felt as a short pause; it is not measured yet. Options: (1, recommended) keep it; (2) refuse to lift aboard a vessel.
- (n1222z-q-lifter-ids) **Saved names and the API:** components `lifter` (`carrying_push`) and `lifter_load`; tags `lifter_can_carry` and `lifter_never_carries`; `LifterEvent`; `OwnedBlock`. The pack joins the artifact bases. Options: (1, recommended) keep them; (2) other names, before a save holds them.
- (n1222z-q-lifter-icon) **Its icon** is drawn from the model for now. Options: (1, recommended) one from Retro Diffusion with the next batch; (2) keep this one.
- (n1222z-da-lifter-controls) **Its controls:** sneak-use with an empty hand lifts, use sets down, and a sneaking use while it carries opens doors and chests as usual. Yours to undo.
- (n1222z-da-lifter-facing) **A block keeps its facing** when it is set down. Yours to undo.
- (n1222z-da-lifter-stays-on) **The pack does not come off while it carries,** and a loaded pack from a wreck is not ended by fire or time. Yours to undo.
- (n1222z-da-lifter-words) **Its words:** the refusals, the tooltip and the Replicator's line. Yours to undo.
