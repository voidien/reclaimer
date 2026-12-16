## Tests: the clamp let-go test gets its own X (2026-12-16, station-clamp-x)
- `StationGameTests.aPoweredClampLetGoByHandDoesNotTakeTheShipBack` and `aPoweredClampDocksATouchingShipAndReleasesItWhenUnpowered` both stood at X 103_000 (Z 7_000 and 3_000), and each names its ship `vr_test_<X>`, so a run that started both together failed with "another ship is already named vr_test_103000" (seen in the test-recorder builder's aero run). The let-go test now stands at X 103_700, which no other test uses.
- Checked: `tools/gametest.sh aero aPoweredClamp` passed 2 of 2. No fault run: the clash depends on the order the server starts the tests in, so putting the old X back does not fail reliably.
- Not seen in a client: a test change.

## Decisions pending (for the owner)
- None.
