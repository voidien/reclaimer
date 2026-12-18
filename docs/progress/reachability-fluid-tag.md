## Tools: the reachability page reads fluid tag ingredients (2026-12-17)

From the 12-17 stretch's content-gap audit (`~/Projects/reclaimer-audit/solo-1217/content-gaps.md`, gaps 13 and 14).

- `tools/reachability.py`: a NeoForge fluid tag ingredient (`"type": "neoforge:tag"`, Coolant in the Dyson Shell Truss Module and the Sub-Light Quantum Receiver since `heater-coke-coolant`, 2026-12-08) was read as an item tag, found no item, and the page showed "1 of 3" dust payloads since 9f1e80ad7 (2026-12-09), a hole that was not there. It now reads the tag's fluids: "3 of 3" again, as `docs/progression.md` says. `tools/test_reachability.py` checks both kinds of tag ingredient (faulted, caught).
- Docs that called built content planned: `docs/design/machines-and-materials.md` (the Dyson ruins, hollow asteroids), `docs/design/relics.md` (heavy parts and crawlspaces, stories and signals), `docs/progression.md` (Packed Ice: its rock is built), `docs/approved-ideas.md` (n1121b, built as `nanite/OpenSpaceHint`).

Not seen in a client: no player text changed.

## Decisions pending
- Decided alone (row n1217m-da-reachability-fluid): tool and docs fixes only.
