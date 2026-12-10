## Control Panel: `ControlRowsPayload.Row.of` and its `with` methods (2026-12-10, control-row-of)

The owner's "Build it" on `n1210n-idea-row-of-factory`. A pure refactor: no change to the wire format, saved data or what a player sees.
- `ControlRowsPayload.Row.of(place, block, distance, status, strength)` and `Row.of(FarScreenRow)` give a block row (`GridRow.BLOCK`) with no name, lines, id or settings; `withKind`, `withName`, `withLines`, `withId` and `withSettings` set one field each. A new field now needs a default in `of` and one `with` method, and only the callers that set it change, so two lanes adding fields no longer meet in the same call sites.
- The nine-argument constructor (a row with no settings) is gone: every caller of it uses `Row.of` now (`client/debug/DebugScreens` and `ControlLayoutTest`). `control/ControlRows` (sets every field) and `EveryPayloadRoundTripsTest` (fills every field to exercise the codec) keep the full constructor.
- Tests (fastTest): `ControlRowsPayloadRowTest.ofIsABlockRowWithNoNameLinesIdOrSettings` (both `of`s equal the full constructor with those defaults) and `eachWithSetsOnlyItsOwnField` (each `with` alone changes only its field; all five chained keep each other's). `ControlLayoutTest` and `EveryPayloadRoundTripsTest` pass unchanged in what they check.
- Faults (`tools/fault.py`, 4 of 4 caught): `of`'s distance off by one; `of`'s name default `Optional.of("")`; `of(FarScreenRow)` dropping the strength; `withName` dropping the id.
- Not seen in a client: no text or layout changed (the debug screens build the same rows).
- Closes: n1210n-idea-row-of-factory
