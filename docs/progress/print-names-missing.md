## 2026-12-21: A print that runs out names the block it needs (`print-names-missing`)

Found by reading the code in the known-issues sweep.

- The Nanite Swarm printing a deployed schematic, or a Monolith's or pylon's ghost, stopped with "Nothing left to print with". A schematic can take dozens of kinds of block, and nothing said which one was missing.
- It now says "Needs Iron Block in the offhand or pack to print on.", with the name of what the lowest unpaid cell in reach takes first. The words are those of the Swarm's refill of a ghost aboard a vessel.
- What it prints, and in what order, is as before.
- Tests: `SchematicPrintGameTests.theSwarmPrintsADeployedBlueprintFromTheBottomUp` and the Monolith's print test in `GhostPrintGameTests` read the line and the name in it.
- A row on the Running page (decided alone, yours to undo): `n1221n-da-print-names-missing`.

Not seen in a client: the tests read the line sent to the player; it shows in the action bar as the old one did.
