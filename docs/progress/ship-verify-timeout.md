## ship.sh: the verify's time limit is a variable (2026-11-11)

- `tools/ship.sh` gave `tools/verify.sh` 400 s; on the T14 a verify takes about 406 s, so a ship died there with nothing failed. `SHIP_VERIFY_TIMEOUT=N` now sets the limit (default 400), and a run stopped at the limit says so instead of "failed".
- Listed in `docs/debug-commands.md` and the script's header.
