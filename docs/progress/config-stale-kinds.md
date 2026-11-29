## config-stale-kinds: a config option the stale-default check can't hold fails a test (2026-11-29)
Test only; closes known issue L219. `ConfigStale` warns at load about an option an old config file kept at its old default, and `config_defaults.txt` holds every default against the code, but both cover numbers, yes-or-no and named choices only. A string or list option would be in neither, so an old file keeping its old value would get no warning, and nothing said so. The common config has no such option today, so nothing can go stale this way yet; the gap would open silently with the first one.

- **`ConfigStaleTest.everyOptionIsOfAKindTheSnapshotHolds` (new).** It walks `Config.SPEC` and fails for every option whose default is not a number, a yes-or-no or a named choice, naming its path and type, and says what to add first: a `Changed` kind in `ConfigStale` with its list, its warning at load and its line in `config_defaults.txt`. The client config is left out, as `ConfigStale` leaves it (the owner's Later on `n1127d-client-config-snapshot`).
- `docs/known-issues/L219.md` is deleted and the list rebuilt.
- Fault check: a string option put into `Config` (`BUILDER.define("faultName", "x")` beside the spawn numbers) is caught by the new test.

## Decided alone, yours to undo
- `t1129a-da-config-kind-guard`: a known issue that can't happen yet (no string or list option exists) is closed by a test that fails the day one is added, rather than kept open on the list; the test is a guard, not the missing feature, so a first string option still needs its kind written then.

## Decisions pending (for the owner)
- None.

## Ideas for the owner
- None.
