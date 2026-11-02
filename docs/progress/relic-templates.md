## Wrecks from structure templates: done
- A design's shape can now be a structure template, an ordinary `.nbt` from a Structure Block, as well as a shape built from parts. Designs from before read as they did: `src/generated` didn't change but for the three new ones.
- It doesn't use `placeInWorld`. A template turns into the same list of blocks a built shape does, so damage, clipping to a chunk and the prize work the same way, from one list worked out from the wreck's seed, and no two chunks can disagree.
- Three drawn by hand: the escape pod, the comms buoy and the cargo section. They are text in `tools/relic_templates/`, and `python3 tools/relic_templates.py` writes the files. `tools/verify.sh` checks they are up to date.
- **Tests:** `aFreshChunkHoldsItsTemplateWreck`, `aTemplateIsTurnedAndWritten`, `damageGoesOverATemplate`, `RelicShapeCodecTest`, six faults caught.
- **Seen in a client:** all three from `relic build`, damaged, and they read as what they are. The fresh chunk case is the GameTest's; `relic build` only ever makes them unturned.
- **Left out:** a template's entities.
