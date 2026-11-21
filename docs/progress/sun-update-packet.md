## sun-update-packet: a Solar Panel and a Greenhouse show their sunlight on a client (2026-11-21)
Found in the survival run's client pass (`docs/progress/survival-run-check.md`): a Solar Panel set down in sight said "No sunlight reaches it: it makes nothing" through the goggles and Jade, with its buffer full. Both blocks sent the light in their update tag, but a client reads each update after the first through `onDataPacket`, which loads the tag as a save (`loadAdditional`) and skipped it; only the first sync went through `handleUpdateTag`. Each now reads its updates through `handleUpdateTag` too, as `RailgunEnd` does. The Greenhouse's share of sun and its oxygen made had the same fault. Tests: `SolarPanelGameTests.sunlightFillsAPanelAndItFeedsWhatItTouches` and `GreenhouseGameTests.aGreenhouseInTheSunTurnsWaterIntoOxygenForAPump` hand a client's copy the update packet and read it back.

Not seen in a client after the fix: the GameTests read the client's copy of each block from the packet a client gets. Faults: 2 of 2 caught (each block's `onDataPacket` back to the default).

The branch also writes the survival run's client pass into `docs/progress/survival-run-check.md`. It also withdraws the survival check's "first circuit" gap: each of those designs has a dust-only price, which the paper trace missed.

## Decisions pending

## Ideas for the owner
