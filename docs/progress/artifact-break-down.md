## Breaking an artifact down: three faults from the T14's review
- The Void Alloy could vanish. Breaking a part down freed its hand slot, the alloy landed there, and vanilla then cleared the hand because the part's stack was empty. It lost every alloy with slot 1 in hand and nothing else carried, and with a full pack.
- One long press could break a part: a held button repeats every 4 ticks and each repeat counted as the second use. Uses within 8 ticks are now one press, so a hold never confirms.
- The ask carried to the next part in the hand. It's now about that part alone, and it is no longer saved.
- `TestPlayers.use` runs vanilla's whole `useItem`: the old test called `Item.use` and couldn't see the first fault.
