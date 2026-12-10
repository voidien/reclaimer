## Tools: the gone-mod Body Blueprint /give line (blueprint-gone-give)

2026-12-10, docs and a unit test, under the standing yes (backlog row n1201f-blueprint-gone-give-line).

- Closes: n1201f-blueprint-gone-give-line

## What was built
- `docs/debug-commands.md`: a row with the `/give @s void_reclaimer:body_blueprint[void_reclaimer:blueprint={...}]` line for a blueprint naming `gone_mod:hull` and `gone_mod:thruster`.
- `BlueprintKeptIdsTest.theListedGoneModGiveLineReadsAsABlueprint`: reads that listed line with the blueprint codec, so it keeps working.

## Decisions pending (for the owner)
- None.

Not seen in a client: the line is read by the test through the same codec the game uses; no player text.
