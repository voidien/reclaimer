## 2026-12-25: a blueprint with a piston out prints to its end (`print-no-item`)
- **Fixed:** a blueprint of a ship or station with a piston out never read done: the piston's head has no item, so the Blueprint Printer passed it by and still counted it as to come, and the Nanite Swarm said the place was blocked. Such a block is no longer waited for (`SchematicPrint.left`); the piston puts its head out itself when it has a signal. Any other block with no item, that Create can't print either, is the same.
- Found by the review of the station pieces (their solar wing's sheets are such blocks, `blueprint-wing-out-never-done` on that branch); read in the code, then seen in the new test's fault.
- **Tests:** `BlueprintPrinterGameTests.aBlockWithNoItemIsNotWaitedFor`, seen to fail with the check taken out (`tools/fault.py`).
- Known issues: none. A block of ours that has an item but nothing to pay it with (a carved block of a gone mod) is still counted, as something is missing there.
- Not seen in a client: nothing a player sees changed but the printer's "done".
