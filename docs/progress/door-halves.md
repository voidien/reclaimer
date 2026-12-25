## 2026-12-25: A door struck on its top is put back whole (`door-halves`)
- Before, a crash that broke the top half of a Hull Door, a Pressure Door or a Suit Rack left a ghost of the top alone. The Swarm, a repair drone or a Repair Bay then built two tops and no door, for a door's item. Found by reading while the Suit Rack was made to ride contraptions; no one had reported it.
- A block of two halves now breaks and comes back from its first half (a door's bottom, a bed's foot), for one item. A repair's count, its bill and the vessel's list of missing blocks name it once, not twice.
- It waits while something stands where its second half goes, where before it wrote over that block. A Repair Bay whose box holds only one half leaves both alone.
- Neither half goes back onto a player: a repair asked only whether one stood where the bottom goes, and closed a door on whoever was at its top.
- A top's ghost already saved with no bottom to come with is dropped at the next look; `debug ghosts` calls it a half block.
- A bed broken by a crash that drops nothing dropped its item all the same, beside the ghost that would bring it back: its head let it fall. Neither half drops anything now.
- The top of a Helm's chair leaves no ghost (`#void_reclaimer:leaves_no_ghost`): the Helm grows it back, and a repair listed it as a missing block no item could pay for.
- Not seen in a client: what a repair places is read back by a GameTest.
