## CC: getGravity() on the Cortex (2026-12-09, cc-gravity-cortex)
IDEA-004 (row `n1207a-gravity-readout`; the owner's answer in chat: a CC readout on both the Cortex and the Helm).
- The Cortex's `getGravity()` (`compat/cc/CortexPocketUpgrade`): the pull on the body that holds it, read by `space/GravityAt.on` (gravity-sources): `{ x, y, z, value, sources }` in shares of normal gravity, `sources` a list of `{ kind, from, x, y, z, value }` (`kind` one of `field`, `asteroid`, `spin`, `black_hole`, `boots`; `from` the id of the vessel it comes from, `""` for none). Read only.
- The table is `CortexReadings.gravity` (pure), which the Helm's `getGravity()` will share (cc-gravity-helm).
- Tests: `CortexReadingsTest` (nothing pulling reads 0 and no sources; the total and each source in shares of normal gravity, kinds and ids kept in order); `CCGravityGameTests.theCortexReadsAFieldsPullAndASpinningShips` (a body over a running plane Gravity Generator at half strength reads 0.5 straight down from one `field` source; on a walled deck spun at 2.5 rad/s, two blocks off its axis, one `spin` source from that deck, at `w^2 r` within 5%, pointing outward).
- Seen to fail (`tools/fault.py`): unit 2 of 2 (the value left in blocks a tick squared; the source's vessel id dropped). The GameTest's two faults (the spin source left out of `GravityAt`; a generator's field said to be an asteroid's) run in the landing's own heavy job just before `tools/ship.sh`, which runs only once both are caught (the heavy queue ran 30 to 70 minutes a job that night); their log is in the lane's report.
- Docs: `docs/CC_PERIPHERALS.md` (the Cortex's table), `docs/design/ships-and-stations.md` (CC track item 9), `docs/design/world-and-dust.md` ("Seeing gravity").
- Not seen in a client: no player text; a CC function's table.
- Known issues: none.

## Decisions pending (for the owner)
- (n1208j-cc-gravity-shape) OPEN, the CC surface: what `getGravity()` gives. Default taken: `{ x, y, z, value, sources = { { kind, from, x, y, z, value } } }` in shares of normal gravity, as the Artificial Mass's `getGravity()` gives its `x, y, z`. Other options: the total only (`{ x, y, z, value }`), sources by a separate `getGravitySources()`; or blocks a tick squared instead of shares of g.
