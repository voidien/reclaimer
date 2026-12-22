## 2026-12-22: The Diver's back takes a pack (`pack-socket`)
- The Diver's chassis has a socket `pack` on the hatch of its back. One pack goes on at a time: a second takes its place and the first comes back to the inventory (the owner's answers of 2026-12-21 and 22). With none on, the pump wheel shuts the hatch and the cut air line hangs beside it, as `pack-rig` drew it.
- A pack is any section of the socket type `void_reclaimer:pack`, so an addon or a datapack can make one. It has mass, wears, is mended, comes back when it is taken off, and stays on through a new suit, as every section does. What a pack does is a component of its own on the item: no new module kind, no check for an item.
- A socket can say `"extra": true`: a body is whole without it, so the Body tab still says "Body complete" on a Diver with an empty back. Every chassis file made before reads as it did.
- No pack is in the game yet; the Runner is next (`runner-pack`).
- Tests: `ExtraSocketTest`, `BodyStatsTest`, `SocketNamesTest` and `BodyRigSpecTest` (the rigs name no socket the chassis lacks any more: `SOCKETS_TO_COME` is gone); `DiverPackGameTests` with a pack from the test pack's loot table: `aDiversBackTakesOnePackAtATimeAndNothingElse`, `aPackStaysThroughANewSuitAndAMechTakesNone`.
- Seen to fail: three unit faults (the socket not extra, the flag lost in a copy, its key misread) and three GameTest faults (the socket counted as missing, a tank taken on the hatch, a new suit that clears the back), 6 of 6 caught.
- Run on `d110307c6` (with `diver-shell` at `1cdcf0299`): `fastTest`; the 80 GameTests of the body, the Diver, its presets, its recipes and the stand-ins; `runData`, no difference. Left: the whole suites, which `tools/verify.sh` runs before the merge.
- Not seen in a client: there is no pack item yet, and the empty hatch looks as it did in `pack-rig`; `runner-pack` looks at both.
- Known issues: none.

## Decisions pending (for the owner)
- (n1222z-q-pack-socket-extra) **An empty pack socket is not a missing section.** Before: the Body tab counts every empty socket as missing, so each Diver without a pack would have read "1 section missing" for good. Taken: a socket can say `"extra": true` in the chassis's data (a new field of the API's `Socket`), and the Diver's back does. Options: (1, recommended) keep it; (2) count it as missing, as a reminder that there is room for a pack.
- (n1222z-q-pack-socket-ids) **The ids: socket `pack`, socket type `void_reclaimer:pack`.** The rig named the socket; the type is new and may be used by any chassis, an addon's too. Saves hold the socket's name. Options: (1, recommended) keep them; (2) `diver_pack`, if packs should stay the Diver's alone.
- (n1222z-da-pack-socket-words) **Its words: "Pack" in the Body tab's list, "Diver pack section" in a pack's tooltip.** Yours to undo.
