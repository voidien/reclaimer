## The Recycler has its own look and is heard (`recycler-model`, 2026-12-26)

PR 4 of the Recycler (the owner's yes of 2026-12-25, `n1226c-recycler-go`): "grey and open like the press, with two rollers you can see turning". What it takes, gives and costs is unchanged.

- **Its model** is made in code (`tools/art/models/specs/block/_recycler.js`): the Powered Press's foot, posts and lamps, an open rim you can see into from above, and two toothed rollers over a tray of light. The rollers' teeth run in each other's gaps.
- **The rollers** turn inwards while the server says it works, and come to a stop in half a second when it does not (`RecyclerRenderer`, two `PartialModel`s, timed as `render/RecyclerRenderer`; `RecyclerMotion`, pure).
- **The item in its slot** stands between the rollers and goes down as it is used up. One it refuses, or that waits for power, room or redstone, stands there whole or as far down as it had got.
- **The lights** are cyan while it works and dark while it waits, with light 3, and stay on for 20 ticks after, as the press's do.
- **Sound:** a low grinding once a second while it works, and a fall of gravel as an item is used up: our own sound events `recycler_grind` and `recycler_done`, vanilla sounds behind both for now.
- **Nothing new in the block entity,** saved or sent: the client already got its slot, progress and status. They are now also sent at once at each item's end. The block state `lit` is new, as the press's is: a Recycler placed before it loads dark, and lights by itself.
- **The handbook:** a machine has no page there, and the press has none either; its text is the line under its name, which already says what it does. **No Ponder scene:** the press has none to follow; both are listed as to come in `docs/ponder-catalog.md`. In the showcase it already stands with the machines (`BlockCategories`), and now wears this model.

Tests: `RecyclerMotionTest` (three), `RecyclerGameTests.aRecyclerIsLitAndHeardWhileItWorks`. Seen to fail (`tools/fault.py`), 6 of 6 faults: the lights never set; the clients not told at an item's end; grinding every tick; rollers that never stop; the next item drawn with the last one's end; the second's wait one tick too long.

Client look: 2026-12-26, beside a Powered Press it is of one family; dark lamps and still rollers while it waits, cyan lamps and turning rollers at work, in the light and in the dark; a pickaxe stands between the rollers and goes down to nothing, a Dust Tank lies on top of them, a refused stone stands there whole; held by redstone the rollers and the half-used item stand still; the same aboard a moving vessel. Whole and lit in the hand. Its drawing takes 42 µs a frame (one Recycler, working). After the first look the rim was made thinner and the rollers higher: the item was hidden behind it.

Not seen in a client: which way the rollers turn (inwards by the sums; the pictures are stills), several items in a row at full speed, the Replicator's icon, the showcase, a Recycler on a turning bearing. Not heard: both sounds (the test client has none).

## Decisions pending (for the owner)
- (n1226m-recycler-sound) **Which sounds should the Recycler make?** A low grindstone while it works and a fall of gravel at each item's end (taken) / breaking metal, as an anvil's / only the end is heard, and the work is silent.
- (n1226m-recycler-lit) **Its lights are a new block state, `lit`,** as the Powered Press's are, so a chunk saves it; it changes nothing it does. The other way: its lights are drawn each frame, with nothing saved and no light given off.
