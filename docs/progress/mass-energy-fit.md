## The Artificial Mass block's energy line fits a big buffer (2026-11-15)
- The Artificial Mass screen wrote its power as the goggles do, "Energy: 15000 / 20000 FE", and config `station.massFeBuffer` allows 100,000,000, whose line (176 px) ran past the 160 px inside the frame, as the Anchor's reserve once did (a known issue from the screen opener PRs). The two screens now share one helper, `client/screen/EnergyText` (`grouped`, `compact`, `fitted`, moved out of `StationAnchorScreen`): the line is grouped, "15,000 / 20,000 FE", and in millions, "98.8M / 100M FE", when that would not fit.
- Tests: unit `EnergyTextTest` (the default buffer whole; nine digits too wide whole, in millions and inside the frame, by the lang file and the font's glyph widths; the compact and grouped forms, moved from `StationAnchorScreenTest`).
- Docs: `docs/design/ui.md` (the Artificial Mass screen).

## Known issues
- This replaces the known issue "The Artificial Mass block's \"Energy: 15000 / 20000 FE\" line has no room for a buffer of eight or nine digits".
- The goggles' and Jade's energy line for the block is still ungrouped ("15000 / 20000 FE"); a tooltip has room, so it was left.
