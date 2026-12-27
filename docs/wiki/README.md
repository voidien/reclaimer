# Reclaimer's Handbook: the wiki (plan, the owner, 2026-12-14)

A player's wiki for the whole pack, built like the CC wiki (`tools/cc_wiki.py`, https://claude.ai/artifact/Kh4UXunmr61ANo7dHSibZS) and published as its own page.

## The owner's answers (2026-12-14)
- **Scope:** everything in Void Reclaimer in full, plus one short entry per other mod in the pack: what it is for here, and a link to its own wiki.
- **Source:** generated from the repo (registries through the lang file, recipes, tags, progression), with `--check` so it cannot fall behind, and a short hand-written intro per section kept in this folder.
- **Audience:** players (the play-test group). No story: lore, the log, relics and the archive's text, and late-game reveals stay out.
- **Name:** "Reclaimer's Handbook" (the page's title and heading).
- **Pictures:** each entry shows its item or block texture from the mod's assets, pixelated at 32 px beside the name; placeholder art shows as it is in game. A block's picture is its item model's texture (the front face for a cube).

## What a player finds
One page, with the CC wiki's dark contents menu down the side and a search box. Sections, in the order of play:

| Section | What it holds | Generated from |
|---|---|---|
| Getting started | Coming online, flight, dust, the Replicator, the first hour | intro only (`start.md`) |
| Progression | The milestones in order, what each one opens | `docs/progression.md`'s order-of-play table, milestone lang |
| Body and parts | Frames by size class, cores, thrusters, tools, sensors, the HUD Link | lang, `progression.py`'s part facts |
| Replicator and tools | Everything the Replicator makes, its price and milestone | `progression.py`'s Replicator rows |
| Machines and materials | Every machine: what it takes, makes, needs (rotation, power, heat) | `progression.py`'s machine rows, recipes |
| Ships and stations | Vessel parts, the Helm, docking, the Jump Drive, stations | lang, intro |
| The HUD and waypoints | What the HUD shows before and after the Link, waypoints | `HudGate`'s piece table in `docs/design/ui.md`, intro |
| Computers | A short entry and a link to the CC wiki | intro only |
| The other mods | One entry per mod in the pack | the generated `neoforge.mods.toml`, `mods.md` |
| Index | Every block and item A to Z | lang |

**An entry** (each of our 181 items and 163 blocks): its name; the tooltip as the description (133 have one); how to get it (the recipe and its machine, or the Replicator and its price, or where it drops); the milestone that opens it; what it is used in. Entries link to each other.

## How it is built
- `tools/mod_wiki.py`, beside `cc_wiki.py`: `--html OUT` writes the page; `--check` (in `tools/verify.sh` when the lang, recipes, progression or this folder change) fails when a block or item has no entry and no line in `hidden.txt`, when a section has no intro, or when a hidden key's text would reach the page.
- It imports `tools/progression.py`'s model (`load_lang`, `name_of`, `replicator_rows`, `machine_rows`, `part_facts`), not a second recipe parser.
- Tests in `tools/test_mod_wiki.py`, mutation-checked like the other tool tests.
- Republished at a stretch's end beside the CC wiki when game text or recipes changed.

## No story (`hidden.txt`)
One line per lang key prefix or id left out, each with why. About 274 keys are story now: `log.*` (100), relic and archive text, `relic_signal.*`, `codex.*`, Earth and the Spires, story messages and milestones that name a reveal. An item that is itself a reveal (a relic, the Atmospheric Portal's endgame) gets its name only, with no description. The endgame is one line: the Atmospheric Portal leads somewhere new.

## The PRs, in order
1. `mod-wiki-tool`: `tools/mod_wiki.py` with the generated sections, the index and the pictures (inlined as data URIs, so the page is one file), `--check` in verify, tests. Intros start as one placeholder line each.
2. `mod-wiki-intros`: `docs/wiki/*.md`, one short intro per section in the player's voice; `--check` refuses a placeholder.
3. `mod-wiki-mods`: `docs/wiki/mods.md` and the "other mods" section from the generated mod list.
4. `mod-wiki-spoilers`: `hidden.txt` filled, and the check that no hidden text leaks (a test seeds a story key and expects the refusal).
5. Publish the page; add it to the stretch-end rebuild in `HANDOFF.md`.

## Look (wiki-look, 2026-12-26)
Both pages wear the game's own screens, from `tools/wiki_look.py`: Kit's colours (`docs/design/ui.md`, "Style guide"), thin panels with brass studs, item wells, dust colours for dust alone, and drawings made in code, so a page stays one file. `tools/test_wiki_look.py` holds the colours to `Kit.java` and the dust kinds' data. Always dark, as the game is.

## Publish (mod-wiki-publish, 2026-12-15)
- `python3 tools/mod_wiki.py --check`, then `python3 tools/mod_wiki.py --html OUT` (outside the repo, or under `build/`) writes the page: one self-contained file, every picture in one sprite sheet inlined once, so it holds a single data URI and can be looked over before it is shared outside the owner's organization (the play testers).
- Reclaimer's Handbook: https://claude.ai/artifact/DpGg8ZWx4ytengyTSwuLEp (artifact `67c747ed-32cf-4f88-83d2-ee3cd5a3fe6d`). The CC wiki beside it: `python3 tools/cc_wiki.py --html OUT`, https://claude.ai/artifact/Kh4UXunmr61ANo7dHSibZS.
- **At a stretch's end**, when game text, recipes, models, the mod list or `docs/wiki/` changed since the last publish, rebuild both pages and publish each over its own artifact (an update, never a new page).
