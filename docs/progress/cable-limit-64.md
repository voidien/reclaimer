## 2026-11-17: a run of Storage Link Cables may be 64 long (`t1116a-cable-rule`)
The owner answered the Running page's row `t1116a-cable-rule` ("how a run links", the T14's default of 32 cables a run) with the change "More cables in a run (say 64)". The other cable rows stand: `t1116a-cable-price` Keep, `t1116a-cable-reach-line` Later.

- **The change:** `fabricator.cableBlocks` defaults to 64 (it was 32; its range is still 1 to 512, and a world that has set it keeps its own number). Nothing else about the rule moves: faces only, nearest cables kept past the limit, the same walk (`StorageLinks.cablesAt`) for a Fabricator and a Blueprint Printer.
- **Docs:** the number in `docs/design/replicator-and-tools.md` ("The Storage Link Cable"), in `docs/CC_PERIPHERALS.md` ("Storage Link Cable", where `getNetwork()` reports `limit`) and in the approved-ideas entry that says it is built.
- **Test:** `FabricatorCableGameTests.aRunOfSixtyFiveCablesCarriesTheLinkAsFarAsTheSixtyFourth` builds a run of 65 straight up from a Fabricator at the default limit: the walk keeps 64 and says it was cut, the chest beside the 64th cable counts and the one beside the 65th does not; it also asserts the default is 64. The earlier limit test (`aRunPastTheLimitKeepsTheNearestCables`) sets the limit to 3 and is unchanged.
- **Cost:** a run is walked on each read of `StorageLinks.around`: at most 64 cables and their six faces each, and no walk at all when no cable touches the Fabricator.
- **Lang:** the config's tooltip carries its default, so `en_us.json` is regenerated (`ConfigNamesTest` fails until it is). The tooltip text itself is the same.
- **Client look:** none needed; no other player text changed.

### Decisions pending (for the owner)
- None.

### Ideas for the owner
- None.
