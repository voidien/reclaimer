## 2026-12-21: Queue missing pays for a part once (`blueprint-queue-once`)
- **Queue** on the Body tab (a Body Blueprint's missing parts) did not look at what the Replicator was making. A second press while the first one's jobs ran paid for the same parts again. It now leaves out parts in the queue, and parts finished and held for want of room in the inventory.
- It ended on "Queued 0 Replicator jobs for missing parts." over the reason, so a player with no dust never saw "Not enough dust." The line now carries the reason, and says when nothing is missing or the parts are on their way. Chat names the parts no unlocked design makes from dust alone; before, they were passed over without a word.
- The Body Blueprint's Replicator description said Apply queues the jobs. Apply rebuilds the body; Queue makes the parts. It says so now.
- Client look: Queue pressed three times on the Body tab with a blueprint of a hull and a rotor arm (2026-12-21): with no dust "Nothing queued. Not enough dust." and the hull named in chat; with dust "Queued 2 Replicator jobs for missing parts."; pressed again, "Nothing to queue: the Replicator is making the missing parts already."
- Test: `SectionCareGameTests.queueMissingPaysForAPartOnceAndSaysWhyNoMore`.

## Decisions pending (for the owner)
- (n1221j-da-blueprint-queue-once) Decided alone: the words Queue missing says when it queues less than is missing, or nothing.
