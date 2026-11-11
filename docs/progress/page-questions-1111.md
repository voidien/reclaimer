## Docs: two questions on the running decisions page (2026-11-11)
- The owner's fifth round on the page is in: the Colossus keeps one box plus boxes for its arms (`docs/design/hit-boxes.md`, "Colossus"), and a vessel that arrives through the portal in loose blocks keeps taking its crew along.
- The review's suspected "a miner may eat a base's rock" is confirmed by reading `HelperDrone.findRock`: any open asteroid rock within `helper.mineRadius` of the mine point is dug, ore excepted. Not changed: what to spare is the owner's call.

## Decisions pending (for the owner)
- **A mining drone may dig the rock a base stands on** (page row `n1111i-miner-base-rock`). Default: leave it, the player chose the mine point. Alternatives: never dig rock that touches a placed block; never dig within a few blocks of a station heart.
- **The far-out warning's distance** (page row `n1111i-far-out-distance`): approved on 2026-11-05 with no number. Not built. My lean: one pilot HUD line from 1,000,000 blocks out (a rounding step of 1/16 block), the number in config.
