## Tools: ship.sh warns about fault lines with no "--" between them (faults-file-joined-warn)

2026-12-10, tools, under the standing yes. This stretch's first two `--faults` files put each fault on a line of its own with no `--`, so `tools/fault.py` ran each pair as one fault with both edits, and half of each check proved nothing (both were run alone after: caught).

## What was built
- `tools/ship.sh --faults FILE`: a warning when FILE has more than one fault line (not a comment, a blank or the `same-test:` header) and no `--` word; it still ships, since one fault may span lines.
- `tools/test_ship.sh`: such a file is warned about and still ships; one with `--` is not warned about.

## Decisions pending (for the owner)
- (Decided alone: tools; row `faults-file-joined-warn`.) A warning, not a refusal.

Not seen in a client: a tool, no player text.
