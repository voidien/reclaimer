## Jade Sable Compat in the dev runs (2026-11-20)

The approved idea `n1119v-jade-sable-dev` (the owner, 2026-11-20, the stretch briefing): Jade sees a block on a Sable vessel only with the separate Jade Sable Compat add-on (MIT, by its own author), so the dev runs now have it, and a vessel's machine and wear lines can be looked at there. Never a dependency: not in `neoforge.mods.toml`, never bundled; a player who wants it adds it.

- `build.gradle`: `localRuntime "maven.modrinth:jade-sable-compat:${jade_sable_version}"`, version 1.3.0 (2026-08-19, the newest for NeoForge 1.21.1; it asks for NeoForge 21.1.228 or newer and any Sable, Jade 15.10 and Create 6.0.10 optional, all met). Being `localRuntime`, it is in the GameTest runs too, where it loads and does nothing without a client.
- Docs: `docs/toolchain.md` (its row), `docs/design/ships-and-stations.md` (Jade "On a ship"), `docs/PLAYTEST.md` (Jade), `docs/approved-ideas.md` (the row marked built).

Client look: (2026-11-20, in the jump look session) Jade names a Helm on a vessel block: "Helm, Void Reclaimer".
