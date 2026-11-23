## The payload line is a Ponder scene (2026-11-23, payload-line-scene)

The owner's answer on the Running page: row `n1123d-payload-line-blueprint`, "Build the Ponder scene". The 11-23 playtest's belt line turned a Micro-Alloy Sheet into a launched satellite with no hand on it, and worked the first time, but a player had to derive its 14 stations from two recipes.

**Built:**
- A second scene on the Swarm Satellite Payload, "Making Swarm Satellite Payloads on One Belt" (`MachineScenes.payloadLine`, structure `payload_line`): one belt 18 long, the frame's six stations outlined in green and the payload's eight in blue, a Solar Tracker in the row at its head and after each Spout, and at the end a funnel over the belt against a Scaffold block standing for the launch ring.
- Six lines of words: what the line is; the frame's stations; the payload's; that a Spout turns no shaft, so the machines after it want a drive of their own; what to hand each Deployer and Spout, and that sheets are clicked onto the belt's start; and the funnel against the ring, with the belt one block below the pad.
- `docs/ponder-catalog.md`; `docs/design/machines-and-materials.md`, "Ponder scenes".

**Tests:** `PonderCatalogTest` (the scene and its structure are listed). The words are data: a fault in the lang provider (the fourth line cut short) was caught by the datagen check after a green baseline ("1 files differ in src/generated").

CLIENTLOOK

**Defaults taken alone:** the scene shows the line standing and turning, and nothing rides the belt (the two assembly scenes do the same); it shows one Solar Tracker for the first eight stations, where the playtest needed three, and says "a long row wants more than one" without a number, because stress is a config value; the ring is one Scaffold block, not a pad; no blueprint of the line was made (the answer was the scene alone).

The scene's last two lines lean on two builds of the same day: a click puts a sheet on a belt (`belt-hand-feed`) and the ring passes payloads to the controller (`pad-click-loads`).

- Closes: n1123d-payload-line-blueprint
