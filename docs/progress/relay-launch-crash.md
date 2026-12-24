## 2026-12-24: a crash right after a Cargo Relay's launch gives no spare relay (`relay-launch-crash`)
- A launch wrote the relay's row to the disk at once, but the Launch Complex's own chunk only up to ten seconds later. A crash in between brought the relay back in the controller beside its row in orbit. The launch now writes the controller's chunk too, after the row, so a relay is never lost and no longer doubled.
- Closes the known issue `cargo-relay-payload`.
- Tests: the restart test `aCargoRelayOutlivesACrash` saves the chunk before the launch and no more after it.
- Not seen in a client: nothing a player sees changes.
