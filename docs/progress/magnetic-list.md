## Mag Boots: Create's doors, ladders and scaffolding are not magnetic (2026-11-10)
The owner's answer on the page "Next Phase Calls 11-10d" (`magnetic-list`: take out doors, ladders and scaffolding).

- **Finished:** `ModBlockTagsProvider` leaves Create's four doors, three ladders and three scaffoldings out of `#void_reclaimer:magnetic`. Create's two trapdoors stay, as the vanilla iron trapdoor does; our own Hull Door and Scaffold stay (asked for earlier).
- **Tests:** `MagBootsGameTests.bootsHoldToMagneticBlocksAndLetGoByTheRules` now checks a door, a ladder and a scaffolding are out and a trapdoor is in.

## Decisions pending (for the owner)
- **Create's trapdoors and our own Hull Door and Scaffold stayed magnetic.** I read "doors, ladders and scaffolding" as Create's own. Say if trapdoors, the Hull Door or our Scaffold should go too.
