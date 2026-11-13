## 2026-11-13: Docs: the full CI on 424949e0, the merge counter, G-force built, the click rewind plan
- **Full CI #5** (`tools/ci-local.sh 424949e0`, on the Omen, after gforce-crash): green in 847 s (16:55 CST; 32 restart tests in two lanes, 543 s). It covered the Wired Conduit (it shares the wired plate's saved block entity), CC items 6 and 8, and G-force 3c. `HANDOFF.md`'s count of code merges since is set back (the T14's cc-turtle-drill, 0849f145, came after it and counts).
- **`HANDOFF.md`:** "Next" says G-force is built and points at the click rewind plan; a "Built since" bullet for G-force (the dampener setting not built, Running page row `n1113x-gforce-dampener-later`).
- **`docs/design/plans.md`:** "Click rewind on fast ships", the plan in four PRs (drill and laser with hand placing and breaking; nanites; ghost prints aboard ships; fragments fracturing again). Its defaults are Running page rows `n1113y-rewind-ticks`, `n1113y-rewind-who`, `n1113y-rewind-where` and `n1113y-rewind-order`.
- **`docs/approved-ideas.md`:** the lines for i040 (the burner's number, c7e996a6) and i007 (the wired plate aa9ea2ed and the conduit 53e445d6) are gone: both are built.

## Decisions pending (for the owner)
- **Click rewind: a click is checked against the ship's last 10 ticks** (half a second; config `ships.clickRewindTicks`, 0 turns it off). Change: 5 or 20 ticks. Running page row `n1113y-rewind-ticks`.
- **Click rewind: any click the plain reach check refuses gets the second look,** with no test of who the player is (a player aboard moves with the ship and passes the plain check anyway). Change: only players not aboard that ship. Running page row `n1113y-rewind-who`.
- **Click rewind: only breaking, placing and using blocks;** a block's open screen (a chest's) still closes once out of reach, as today. Change: screens too. Running page row `n1113y-rewind-where`.
- **Click rewind's four PRs go in the plan's order** (drill and hand first, then nanites, ghost prints aboard ships, fragments). Change: ghost prints first, since they are a bug today. Running page row `n1113y-rewind-order`.
