## Plan: more of the CC: Tweaked track (owner, 2026-11-08; docs only)
- **The owner approved eight more CC ideas and made scripting a main pillar:** "I want to implement cc and scripting as much as possible". They are items 10 to 18 in `docs/design/ships-and-stations.md`, "CC: Tweaked track": a vessel sensor, old scripts found in wrecks, a survey scanner, programs shipped with the mod, orbit telemetry, a railgun cargo network, scripted shells, a CC showcase exhibit and Create Display Link sources.
- **The owner's favourite is old scripts in wrecks:** "I really like your idea of finding old scripts that function well". Working programs written by the earlier AIs, with the lore in their comments, tiered by wreck, and each tested so it keeps working.

## Decisions pending (for the owner)
- **Old scripts:** what carries them? Our own data cores and shards, through CC's media API (lean), or CC's own treasure disks?
- **Old scripts:** do all of them work as found (lean, the owner's words), or are a few broken on purpose to fix (that puzzle is the wreck-puzzles addon idea)?
- **Old scripts' tests:** run each shipped Lua script in a test with stand-in peripherals (lean: a GameTest with a real CC computer if CC's API allows it, otherwise a unit test on CC's Lua VM). A spike decides.
- **The order of the whole CC track** (items 1 to 18): the owner places it.
