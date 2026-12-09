## Tooling: debug railguns says which Cargo Relays have failed or are past their warning, and the crates on their way through each (2026-12-09, relays-readout-wear)

Built under the standing yes for read-only debug commands (owner, 2026-11-16), when every item of the stretch's queue was merged or claimed.

- `debug railguns`' relay lines now say "failed: it refuses shots, and a crate on its way through it drifts in deep space" for a relay at 0 life, add ", past its warning" once its life is at or under `railgun.relayWarnTicks`, and end with how many crates are on their way through it, counted from every world's flight list (a relay's flight is kept with its Catcher's world). Read-only.
- Tests: `RelayReadoutTest.aFailedRelayARelayPastItsWarningAndCratesOnTheWay`.
- Seen to fail: 3 of 3 faults caught, on the failed words, the warning's bound and the crate count (`tools/fault.py`, unit).
- Not seen in a client: a debug command's chat lines, read by the unit test word for word.
- Docs: `docs/debug-commands.md`, the `debug railguns` row.

## Decisions pending (for the owner)

- n1209m-da-relays-readout-wear (decided alone): the readout's words for a failed relay, one past its warning and the crates through it. Keep or Undo it.
