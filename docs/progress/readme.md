## 2026-11-13: a README (the audit's answer: write it)
`README.md` at the root, for a player or a pack maker: what the mod is, the Minecraft and NeoForge versions, the required and optional mods with the version ranges the generated `neoforge.mods.toml` asks for (checked against it on 2026-11-13), the performance mods it is tested with (and Iris not), recommended settings (Jade's box), how to build from source, and the licence (`mod_license` in `gradle.properties`: All Rights Reserved).

The version table is copied by hand. When a dependency range changes in `build.gradle`, the README's table changes in the same PR (`docs/toolchain.md` already has to).

## Decisions pending (for the owner)
- **The README's burner line (2026-11-13):** the owner asked for the Aeronautics hot-air number (i040) under "Recommended settings" and in `docs/pack/defaultconfigs/aeronautics-server.toml`. The T14 has not measured it yet, so the README names the setting (`hotAirStrength`, checked in Aeronautics 1.3.2's server config) and says a value will follow. The number, and the pack's default config file, go in when the T14 sends it, in their own small PR.
