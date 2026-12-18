## Local runs and the play-test pack on a machine's own Sable (2026-12-17)

The owner, after the Sable A/B rounds ("we'll call the sable patches here. Move forward with the best test candidate"; answer "Play-test pack too"):
the best jar of the rounds, `sable-neoforge-1.21.1-2.0.7-localpatch-S05-S06-S07.jar` (all 16 patches; a big split's worst tick 424 → 77 ms,
plain assembly −70%), is what this machine's runs load and what its play-test pack carries.

- `build.gradle`: `sable_jar` in `~/.gradle/gradle.properties` puts that jar on `localRuntime` in place of Modrinth's Sable (all four runs);
  a path that is not a file warns and falls back. Compiling, the unit tests and CI are unchanged (2.0.6 from Modrinth).
- `tools/pack/cf_pack.py`: `build` and `server` read the same setting (or `--sable-jar`); the jar goes into `overrides/mods/` (the server's
  `mods/`), Sable leaves the manifest, and the mod list names it a patched build under PolyForm Shield with a link to Sable's source. The jar
  is refused unless it says `modId="sable"` and carries a `LICENSE` file (the licence asks that a copy goes with it). `--stock-sable` opts out.
- Tests: `tools/test_cf_pack.py` reads no machine's settings now; three new tests (the jar takes Sable's place; the setting is read and
  `--stock-sable` wins; a jar that is not Sable, has no licence or is missing is refused), each seen to fail with `tools/fault.py`.
- Docs: `docs/toolchain.md` (the setting, and the 2.0.6 / 2.0.7 gap), `docs/machine.md`.
- The Omen's runs and its packs are on Sable 2.0.7 (patched); CI, other machines and a `--stock-sable` pack are on 2.0.6. A bug seen only
  on one side may be the version, not the patches.

## Decisions pending
- Decided alone (row n1217k-da-sable-patched-local): the setting lives in `~/.gradle/gradle.properties`, not the repo, so CI and other
  machines stay on stock; the pack carries the jar inside it rather than a download link (it is the owner's private build).
