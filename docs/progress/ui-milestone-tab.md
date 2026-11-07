## UI 4.5b: the milestone advancement tab (2026-11-07)
- The owner's call on the plan page (2026-11-06): our own advancement tab mirrors the milestones, vanilla's tabs stay. Built on 4.5a's trigger.
- New `datagen/ModAdvancementProvider` (registered in `DataGenerators` through NeoForge's `AdvancementProvider`) writes `data/void_reclaimer/advancement/milestones/*.json`, one per built-in milestone, each met by `void_reclaimer:milestone` naming it. Titles and descriptions are the milestones' own (`milestone.<ns>.<name>` and `.hint`); the root has its own two lang keys.
- The tree follows `docs/progression.md`: root (Awakening) > First Dust > Diversified > First Structure > Expansion > Starship > First Launches > Dense Swarm; then Structural Lattice > Complete Shell (challenge), and Earthfall (goal) > Restoration (goal) > Climate Shield > What They Left. Schematics are hidden children of the root; the relic logs are hidden children of Earthfall, Still Calling a challenge.
- A built-in milestone with no place in the tree fails datagen. `MilestoneTabTest` (fastTest) reads the generated files: every milestone has an advancement, each reaches the root, none shows a toast.
- A datapack's own milestones get no advancement from us; the datapack can add one with the trigger (docs/design/extension-points.md).
- Seen in the client (world vrui1): the "Void Reclaimer" tab on black, the trunk lit from the root to Starship, First Launches and Dense Swarm shown unlit with their hints, nothing hidden showing.
- **In-game checklist:** press L: a "Void Reclaimer" tab on black, the reached milestones lit, the next ones shown, schematics and logs hidden until found; reaching a milestone shows only the mod's milestone toast, no vanilla advancement toast.

## Decisions pending (for the owner)
- **The tree's shape and icons** (made without the owner): the trunk in the order of play, the sky and Earth as two branches from Dense Swarm, Complete Shell and Still Calling challenges, Earthfall and Restoration goals; icons are a fitting item each (Dust Sensor for First Dust, Ship Keel for Starship, Terraforming Spire for Restoration, ...).
- **No toast and no chat line from the tab** (made without the owner): the milestone toast already says what was reached and what to do next.
- **Schematics and logs hidden until found** (made without the owner), so the tab doesn't list every wreck's secrets.
- **The root reads "Void Reclaimer", "Wake in the void, gather its dust, and take Earth back"**, on black concrete (made without the owner).
