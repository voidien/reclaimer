area: Body (`body/`, rendering, G-force, wear)
checked: 2026-12-22
reachable: unchecked

A Runner checks that the blocks within 2 of its home are loaded (`Runners.LOADED_ROUND`), but the storage of a Fabricator can reach further along a cable run, so a double chest whose other half lies over the edge of the loaded chunks may load that chunk or be seen as a single one while the bot is there. Found by reading the code, not seen in the game. (`runner-cable-far-half`, 2026-12-22)
