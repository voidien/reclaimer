## 2026-12-25: the Waker starts on glass, cover frames, markings and painted plates (`waker-painted-plate`)
Fixes the known issue `waker-painted-plate`, which named the painted plate; windows, domes and cover frames had the same.
- Holding the use key with an empty hand on one of them did nothing, as each takes a click with a dye or a cover. They are now in a block tag, `#void_reclaimer:used_with_items_only`, which other mods and packs can fill, and an empty hand on them is the Waker's.
- A click near a Nanite Swarm ghost is as before.
- Test: `WakerGameTests.whatTheUseKeyDoesAlreadyComesFirst`.
- Not seen in a client: the rule is asked by the client as the test asks it.

## Decisions pending (for the owner)
- (n1225q-waker-tag) **Is it a tag other mods can fill?** Yes, `used_with_items_only` (default), or a list of our own blocks in the code.
