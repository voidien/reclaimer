## Tools: client-config-snapshot, the stale-default warning and its snapshot test cover the client config (2026-12-18, client-config-snapshot)

The owner's Later on `n1127d-client-config-snapshot`, built from the debug-tools backlog: a client default changed with no entry left an old `void_reclaimer-client.toml` on it with no warning, the "my machine looks different" kind of HUD or scanner bug.
- **`client/ClientConfigStale`** (new, `Dist.CLIENT` subscriber): the three lists (`changed`, `changedFlags`, `changedEnums`) for `ClientConfig`, all empty today (the client config's two default changes so far, `backgroundOpacity` and `backgroundOpacityPercent`, were renames), and the warning at load and reload, naming `void_reclaimer-client.toml`. `ConfigStale` gains `warnAll(lists, file)` and `warning(..., file)`, its records go public, its own warning reads as before.
- **`src/test/resources/client_config_defaults.txt`** (new): the 37 numeric, yes-or-no and named-choice client defaults. `ClientConfigStaleTest` holds it against `ClientConfig.SPEC` and the client lists as `ConfigStaleTest` does for the common config (reusing its `defaults`, `unheld` and `snapshot` helpers), writes the corrected file to `build/client_config_defaults.txt` when it fails, and fails on any new string or list option but the two known ones.
- **`tools/config_stale_check.py`** reads both configs (`SETS`); a client entry is written `new ConfigStale.ChangedFlag(ClientConfig.X, OLD, "<today>")`. `tools/verify.sh` runs it when either snapshot changes. Tests in `tools/test_config_stale_check.py` (the client parse, a common entry not counting for the client, the real client files, and the tool on a repository).
- Docs: `docs/debug-commands.md` (the check's row); the backlog line is gone.
- Faults caught: 5 of 5: a client default changed with its line not, the warning naming the common file, the entry pattern without `ConfigStale.`, the tool reading only the common config, and the entry to add written without `ConfigStale.`.
- Not seen in a client: a log line at load, read by its unit test; no client default has an old value listed yet, so no warning shows today.
- Old wording: none.
- Left: nothing.

## Decisions pending (for the owner)
- (n1218h-da-ccfg-class) The client lists live in a new `client/ClientConfigStale` (a `Dist.CLIENT` subscriber), not in `ConfigStale`, so common code never loads `ClientConfig` (whose defaults name client enums) on a dedicated server. Code layout, decided alone.
- (n1218h-da-ccfg-lists) The client's two list options (`hud.clusterScales`, `hud.hiddenLayers`, both empty by default) are left out of the snapshot by name; any other string or list option fails the kind test as in the common config. Test detail, decided alone.
- (n1218h-da-ccfg-empty) The lists start empty: the client config's history has no default changed under the same key (only the two opacity renames). Read from git, decided alone.
