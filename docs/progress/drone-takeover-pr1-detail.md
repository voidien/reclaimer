## 2026-11-17: drone takeover, the body made exact
The plan (`docs/design/plans.md`, "Next, drone takeover") is now pinned to the code, docs only. An earlier version of this note, merged as 04080ed22, had a `helper_drone` chassis reusing the Drone's parts. That cannot work: a core section names its chassis (`SectionStats.chassis`), so the Drone Hull always means the Drone, and a second chassis would need a hull item and art of its own. Now:
- The drone body is the Drone chassis's own basic body less the Tool Claw.
- Its limits are rules on the link, read while the body worn is a drone's: one open slot in `InventoryLock` (not a `BodyStats` field, since that public `api` record would break for addons), no tools (`BodyRules`), and the drone's top speed.
- The PRs are now: drones on the list, the takeover (reviewer), the body's limits, then the client.
Not seen in a client: docs only, nothing in the game changes.
