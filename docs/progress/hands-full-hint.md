## A one-time hint when a full hotbar leaves a fitted tool no hand (2026-11-22, the Omen)
Found in the survival run: a tool works from an empty hand, and with all nine hotbar slots full there is none to select. The Matter Harvester then mined nothing for 160 s of holding attack, with only its name dimmed by the hotbar to show why.

- **Condition `hands_full`** (`hint/HintConditions.handsFull`): a tool module is in a tool mount and every hotbar slot holds something. A held item with another slot still empty does not count: that is the ordinary state, and the dimmed name covers it.
- **Hint `hands_full`** (`hint/BuiltinHints`, order 70, the usual seconds): "No free hand": "Every hotbar slot is full, so my tool has no hand to work from. Clear one." It comes as the last slot fills, before the first wasted dig, once, and is listed in the Logs tab like the others.
- `docs/design/extension-points.md` (the built-in conditions) and `docs/design/ui.md` ("Hints") say so.

**Tests:** `HintGameTests.aFullHotbarWithAToolFittedBringsItsHint`: a full hotbar with no tool brings nothing, a tool with one slot empty brings nothing, a tool and a full hotbar bring the card and it is remembered. `HintTest` counts eight hint files.

Seen to fail (`tools/fault.py`, three faults, three caught): the condition without its tool check ("a full hotbar with no tool brought Showing[id=void_reclaimer:hands_full...]"), looking at slot 0 only ("a tool with a slot still empty brought ..."), and never true ("a tool and a full hotbar did not bring the hint: Showing[id=null, endsAt=0]").

**Client look (the Omen, 2026-11-22, world `vrstar1`, a Mech with the Matter Harvester fitted):** with the last two hotbar slots filled the card came up within three seconds, two lines above the hotbar, clear of the crosshair and the health bar.

### Decisions taken alone
- The hint waits for the whole hotbar to be full, not for a failed dig: the server sees the full hotbar without a new packet, and the player reads it before wasting time. Row `n1122b-collect-hands-choices`.

Closes: n1122b-hand-full-hint
