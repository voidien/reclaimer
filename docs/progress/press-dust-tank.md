## 2026-12-26: a Powered Press draws its dust from a Dust Tank touching it (`press-dust-tank`)
The owner's "Build it" on `q-00kww`: each press is saved a pipe.
- **The draw:** short of dust for what lies on its pads, and stopped by nothing else, a press takes Metallic dust from every dust source on its six faces, up to a whole number of dust and no more than its own tank (16) has room for. Nothing goes back. It asks as something changes and then every ten ticks; one with dust enough, with nothing to press, held by redstone or switched off asks nothing.
- **One look for both:** `DustLinks.touching` is the part of the Fabricator's look that finds what touches it, taken out so a press uses it too (`DustLinks.blocksFound` calls it). So a tank on any face counts, a Matter Extractor's dust and an addon's `DustSources.BLOCK` too, and nothing is read in a chunk that is not loaded. A Dust Tank has no lock, filter or redstone stop today; a source that refuses a take is left alone.
- The goggles, while it waits: "Waiting for Metallic dust: a pipe or a Dust Tank touching it". The item's line and the Replicator's say it too. No handbook page or Ponder scene speaks of the press's dust yet.
- Old wording: none.
- Tests: `PressRulesTest.itDrawsWholeDustAndNoMoreThanItHasRoomFor`; `PressDustTankGameTests` (a press with no pipe, across a chunk's edge; a tank that runs dry and is filled again; Ice and Carbon left alone; two presses on one tank; Create's pump and pipe; no chunk loaded by the look).
- Seen to fail (`tools/fault.py`, 9 of 9, each on its own line): a draw past the press's room, or of part of a dust; a take that leaves the tank as it was; a look that loads a chunk; a draw while idle or switched off; no second look at a tank filled later; another kind taken for Metallic; a press that takes no pipe; the goggles' old words. All 33 tests of the press, the Dust Tank and the Fabricator's dust sources pass.
- Client look: a press beside an empty Dust Tank says it waits, and names the tank; with 20 Metallic put in the tank it drew 16 and made two sheets. Not seen in a client: the item's line, within its test's length.
- Left: no test aboard a vessel (the look at the six faces is the Fabricator's, which has tests there).

## Decisions pending (for the owner)
- (n1226p-press-tank-aboard) **Aboard a vessel or station, which Dust Tanks may a Powered Press draw on?** Only one touching it, as you asked for (taken) / every tank aboard, as a Fabricator does.
- (n1226p-press-tank-setting) **Should the setting that turns a Fabricator's storage links off stop a press's draw as well?** No, it is the Fabricator's own (taken) / yes / a setting of its own.
