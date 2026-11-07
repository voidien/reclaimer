## UI 1.6a: the Replicator says why it can't make something (2026-11-06)
The first of two PRs for step 1.6 of the UI plan (`docs/design/ui.md`). An unlocked design whose Replicate button is off now says why, in caution amber at the top of the detail box under the list (up to two lines; the description keeps the lines left):
- "The queue is full: wait for a job to finish."
- "Needs room for 950 Metallic; you can hold 200. Storage Pods and Dust Compressors add room." A price bigger than the body holds comes before any shortage, since no amount of gathering pays it.
- "Needs 830 more Metallic." The first kind short, in the price's order.
- "Needs 2 more Iron Ingot." An item the job takes, once the dust is there.
- The rule is `replicator/WhyNot`, pure, with `WhyNotTest` (runs in `fastTest`): each reason, their order, and nothing to say when the design can be queued, a hair under the price included (as `DustCost.canAfford` has it).

**Test checklist:** a new world: select a design you can't afford: the amber line says how much more of which dust. `/void_reclaimer dust set @s metallic 0` and pick the Mech frame or another big price: "Needs room for …". Queue five jobs: "The queue is full". A recipe with items (a Fabricator part) with none held: "Needs N more …". Everything you can make: no amber line, and the description fills the box as before.
