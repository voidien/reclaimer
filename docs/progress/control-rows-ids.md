## Control rows carry a block's id (control-rows-ids)

Control Panel plan PR 62, 2026-12-09. Networking, server side only; no screen reads the id yet.

## What was built
- `network/ControlRowsPayload.Row` gains a ninth field, `Optional<UUID> id` (last, after `lines`), with its own codec (`ByteBufCodecs.optional(UUIDUtil.STREAM_CODEC)`).
- `control/ControlRows.row` fills it from `BlockIdentity.existing` for a loaded block row of ours (the same rows that carry a name and lines): only an id the block entity already holds. Reading the rows never gives one (`idOf` is not called), so asking for the rows marks no block.
- `network/ModPayloads.PROTOCOL_VERSION` goes from "1" to "2": an existing codec changed (`cp-protocol`).
- The callers that build rows by hand pass `Optional.empty()` (`client/debug/DebugScreens`, `ControlLayoutTest`).
- `docs/design/ui.md`, the rows' payload bullet, says so.

## Tests
- `ControlRowsGameTests.aRowCarriesItsBlocksIdOnlyWhenItHasOne` (aero): the deck's chest, given an id through `BlockIdentity.idOf` (as a pin does), carries it in its row; the Relay, with none, carries none and still has none after the ask.
- `EveryPayloadRoundTripsTest`: the at-the-caps sample carries an id on every row but one (17 more bytes a row, still far under 1 MB).
- `tools/fault.py`, 3 of 3 caught: the read giving an id (`idOf` for `existing`: "the Relay's row carries an id"); no id filled ("the chest's row does not carry its id"); the codec dropping the id on decode (the round trip fails).

## Where the plan differed
- The plan's file `gametest/ControlRowsGameTests.java` is now `gametest/control/ControlRowsGameTests.java`.
- The plan says "a pinned block's row"; no pins exist on main yet, so the test gives the id as a pin would (`BlockIdentity.idOf`).

- Review (xhigh, `reclaimer-audit/solo-1210/review-control-rows-ids.md`): no must-fix. SHOULD 1, two rows can carry the same id after a `/clone` or a schematic print: `ui.md` now says a reader matches by id and place (for PR 63, control-live-rows); SHOULD 2, control-setting-rows also bumps PROTOCOL_VERSION to "2": whichever lands second sets "3"; NIT, ui.md's "no screen asks for it yet" is fixed.

## Decisions pending (for the owner)
- The id is the row's last field, after `lines` (decided alone: implementation detail, no effect a player sees).

Not seen in a client: no player text and no screen change; the id is not shown.
