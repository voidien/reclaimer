## 2026-11-17: drone takeover, PR 1 made exact
The plan's PR 1 (`docs/design/plans.md`, "Next, drone takeover") is now pinned to the code, docs only. The `helper_drone` chassis is the Drone's sockets less `tool_claw`, with a basic body of the Drone's own section items, so it needs no new art. The one open slot is a rule on the link that `InventoryLock` reads, not a `BodyStats` field: the hotbar is always open there, and `BodyStats` is a public `api` record that a new field would break for addons. That rule ships with PR 3.
Not seen in a client: docs only, nothing in the game changes.
