## Full CI green on 4a787913 (2026-11-13)
- `tools/ci-local.sh` on 4a787913 (i036's merge: the Holo Projector's saved `pin`, and `ReadoutKinds` reading a pinned block through its chunk) was green in 855 s on the Omen (restart tests in two lanes). It covers the T14's 6af5de31 (i072 slice 1) too. The T14's 18dea863 (i072 slice 2) landed after it, so `HANDOFF.md`'s counter reads 1.

## Ideas for the owner
- **Approved ideas that are already built** (2026-11-13): `docs/approved-ideas.md` still listed i161 two days after it was built (1b11437e, 2026-11-11). A check that greps merged commit subjects for each listed id and prints the matches (today: i036, i072, i112 and i189, all with work left) would catch a forgotten removal.
- **`ci_due.py` and debug files** (2026-11-13, the T14 and the Omen both): it said "Full CI due: DebugMenus.java: CompoundTag" for i072's debug command, which only fills a placed block. Leaving `debug/` out of its saved-data words, as it already leaves out `gametest/`, would stop that false alarm; not changed, since the rule is yours.
- **An in-world way to pin a Holo Projector's readout** (i036): today only CC and the debug command pin it. A wrench click on the projector, then on the block, would let a player without a computer do it; on the Running page as `n1113k-i036-pin-cc-only`.
