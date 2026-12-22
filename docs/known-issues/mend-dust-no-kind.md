area: Block wear
status: open
checked: 2026-12-21

The Nanite Swarm and the Repair Arm say "Not enough dust to mend it." and name no kind (`SwarmMend.mend`, `nanite.mend_dust`), though a stage can cost several kinds (`DustWorth`): the player has to guess which dust to fetch. `replicator/WhyNot.shortOf` already works out what a price is short of, and Scrap names its kind since `scrap-no-room`; the line could do the same. Found by reading the code, not seen in a game. (2026-12-21)
