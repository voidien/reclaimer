## The burner's number: `hotAirStrength = 1.2` in the README and a pack config file (i040, 2026-11-13)
The owner's audit answer to i040: lower the burner in the pack's config, not in code, and put the number in the README and in `docs/pack/defaultconfigs/aeronautics-server.toml`. The T14 measured it with `HotAirBench` (`docs/progress/hot-air-bench.md`: a full burner on the showcase airship climbs 7.4 blocks a second at Aeronautics' default 1.5, 3.1 at 1.2 and 1.6 at 1.1, and 1.0 only just holds it up).

- **`README.md`, "Recommended settings":** the burner line now names 1.2 (`[physics]`), what it does on the showcase airship (about 3 blocks a second), where a pack can put it, and the caveat that it fits that airship's balloon against its weight, so a small balloon on a heavy hull may not rise and the player still trims the burner's signal.
- **`docs/pack/defaultconfigs/aeronautics-server.toml`:** the file a modpack copies into its own `defaultconfigs/`: Aeronautics' `[physics]` table with `hotAirStrength = 1.2` and a header saying where the number comes from. The mod itself does not read or ship it; it changes no code and no saved data.
- The `(i040)` line in `docs/approved-ideas.md` is the Omen's to strike now that the number is in.

### Decisions pending
- **The burner's number (Running Decisions row `n1113u-readme-burner`; the owner's to change):** its default was "the number is added when measured". It is measured: **1.2** (about 3 blocks a second on the showcase airship, a 20% margin over break-even at 1.0). 1.1 is gentler (1.6 blocks a second, 10% margin); 1.3 climbs 4.5. Changing it is one number in the two files above.
