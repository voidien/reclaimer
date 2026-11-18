## 2026-11-18: a far Fabricator job uses your milestones, and never a body's dust
As the owner answered (Running row `n1117h-far-fab-computer`, "Use my milestones from afar, still paying from the storage"), a job queued or a tree planned at a Fabricator's screen from afar no longer follows a computer's rules in two ways:
- **Milestones and known recipes are the opener's**, not the placer's. A Fabricator with no placer saved (placed before 2026-11-14, or by a deployer, schematicannon or command) now takes every milestone recipe from afar that the player could queue at the block, and so does one in a world that limits crafting to known recipes. A computer at the same Fabricator still uses the placer's.
- **Dust comes from the dust blocks alone** (`DustLinks.blocksAround`): a placer standing within `fabricator.bodyDustRange` of their own Fabricator while using its far screen no longer pays its dust from their body. The far screen is told only the blocks' dust (`FabricatorMenu.dustAround`), so it counts recipes the same way.
- Still as a computer's: paid from the storage and the Fabricator's own Forge Energy, a cancel gives back into the storage and the output, and addons are asked with NeoForge's fake player.

Code: `fabricator/StorageCrafting` (`craft` and `queueTree` take the opener, null for a computer), `network/FabricatorActionPayload` passes the player from afar, `fabricator/FabricatorMenu.dustAround`.
GameTest: `FarScreensFabricatorGameTests.aFarFabricatorUsesTheOpenersMilestonesAndNoBodysDust` (178_580).
Checks: 128 of 128 GameTests (`FarScreens,Fabricator`); faults 5 of 5 caught: a far queue and a far tree passed as a computer's (the placer's milestones), a far job's dust from every source, whose milestones always the placer's, and the far screen told the body's dust.
Docs: `docs/design/replicator-and-tools.md` ("Payload"), `docs/design/plans.md` (far screens 2d), `docs/design/ui.md` (the Fabricator from afar).
Not seen in a client: server rules only; the far screen's dust count changes only when the placer stands beside it.
