## 2026-12-23: `link status` says how far the link carries (`link-status-reach`)
- The approved idea `n1222z-idea-link-status-reach` (and `n1222z-q-crew-pack-idea-status`, the same one): a link through the Crew pack ends at 64 blocks, and one through a seat or an Uplink Module at its own range, but `/void_reclaimer link status` printed the same lines for both.
- It has one more line now: how many blocks the link carries, whether Relays take it on, how far off the body you fly is, and the signal there, by the rule the link is kept by (`debug/LinkReachReadout`). None with no link, or for one made by `link force`, which no signal ends.
- Read-only; no gameplay, saves or networking.
- Tests: `LinkReachReadoutTest` (the lines), `CrewPackGameTests.aLinkPast64BlocksCountsDownAndEndsAtTheDiver` and `aSeatKeepsItsRangeForADiverWithAPack` read the command.
- Seen to fail: 2 of 2 faults (the line left out of the command; a pack's link read as a seat's).
- Not seen in a client: a command's chat only.
- Known issues: none.
- Closes: n1222z-idea-link-status-reach, n1222z-q-crew-pack-idea-status
