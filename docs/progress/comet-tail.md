## Exploration: comet-tail, the comet's tail (2026-12-20)
Item 7 of `docs/design/world-and-dust.md`, "Exploration: discoveries": behind each comet's head, away from the sun, a moving volume of Comet Dust that is gathered and drags as a cloud does.

- **The tail** (`discovery/comet/CometTail`, a comet entry's `tail`: `length` 160, `head_radius` 6, `end_radius` 30, each optional; an end narrower than the head is read as the head's). A cone from the head away from the sun (`DeepSpaceSun.direction()`): density 1 on its axis at the head, falling with the square root of the way along and the square of the way out, 0 outside it and on the sun's side of the head. The built-in `comet.json` and the GameTest pack's copy name the same tail.
- **Where it is** (`discovery/comet/CometTails`): read from the level's synced discoveries (`DiscoverySky`), each comet run under way having its tail behind where its head is now; both sides read the same data, so the client's drag and the server's gathering agree. The densest tail wins where two meet; an entry that is not a comet, or no longer loaded, has none.
- **Gathering** (`dust/DustTicker`): a tail gives Comet Dust by the same trickle and scoop as a cloud at its density (`gain`, shared with clouds now), on top of any cloud at that place. **Drag** (`flight/ThrusterFlight.cloudDrag`): the denser of the cloud and the tail.
- **Docs:** item 7 marked built in `world-and-dust.md`; the comet's `tail` field in `extension-points.md`.

Tests: `CometTailTest` (unit: away from the sun, thinning along and out, ending at its length and rim, its reach covering it, a pack leaving out any field), `CometTailsTest` (unit: no comet no tail, a notice or a gone entry none, the tail behind the head and none on the sun's side or past its length, the densest of two, each run its own entry's tail), `CometHeadTest` (the `tail` field's default and round trip). `CometTailGameTests.behindTheHeadABodyGathersCometDust` (main suite, batch `comet_tail`): a started comet, a body 40 blocks behind its head gathers Comet Dust in a tick, one 40 blocks on the sun's side none, and after the comet ends the one behind none.

Seen to fail: all 7 faults caught (tools/fault.py, run before the ship): a non-comet entry given a tail, the first tail wins, not the densest, the entry's own tail ignored, the tail field not read from the entry, a tail gives no dust, a tail gives the cloud kind, not Comet Dust, the tail on the sun's side.

Known issues: none. The head's place is sent once a second, so the tail keeps to where the head was up to a second ago (6 blocks at the default speed).

Not seen in a client: the drag in a tail and the Comet Dust meter row filling; to look at with the comet's first client look (`debug discovery start void_reclaimer:comet`).

CC: none (no block or item).

Old wording: none.

## Decisions pending (for the owner)
- (n1219d-q-comet-tail-shape) The tail is 160 blocks long, 6 blocks round at the head widening to 30, densest on its axis at the head and thinning along and out; it points away from the sun (`tail` in the comet entry) (`comet-tail`).
- (n1219d-q-comet-tail-yield) A tail gives Comet Dust as a cloud of the same density would, by the same trickle and scoop and the body's dust intake, with the cloud's drag (the denser of the two where a tail crosses a cloud); nothing more for a comet than for a cloud (`comet-tail`).
- (n1219d-da-comet-tail-sync) The tail is placed from the comet's place as the level's synced discoveries say (sent once a second), so client and server agree without a new payload (`comet-tail`).
