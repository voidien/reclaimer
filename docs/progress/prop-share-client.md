## Ships: an Airship Propeller's goggles show the push a computer allows (2026-12-17)

Known issue `prop-share-client` (the review of `cc-gyro-propeller`, 2026-12-14): a computer's share of a propeller's push (`setPower`, `setPowerNormalized`) was set on the server only, so the client's copy kept a share of 1 and Aeronautics' goggle line (`getThrust()` on the client) showed full thrust, `setPower(0)` included. The push itself was right.

- `ship/AirshipPropellerBlockEntity`: the share goes in the block's client packet (`write`/`read` with `clientPacket`, never saved) and the next server tick after it changes sends it (`sendData`); a client's copy keeps what the server sent instead of working it out from a computer it never holds.
- Tests: `CCPeripheralGameTests.aComputerScalesAPropellersPush` now loads a copy from the propeller's update packet after `setPower(5)` and reads a third; seen to fail with the share left out of the packet and with the client copy refreshing it to full (`tools/fault.py`).
- Docs: `docs/CC_PERIPHERALS.md` (the propeller's row); the known issue's file deleted.

Not seen in a client: the goggles line is Aeronautics' own text, unchanged; only the number it shows follows the share.

## Decisions pending
- None.
