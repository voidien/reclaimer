# Block names

On every block that owns its name (`api.control.NamedBlock`): the Station Core, the Station Anchor and the Backup Core, and an addon's block that implements it. It is bound to that interface only, never to block entities at large, which would put a peripheral on every block of the game. Both go through `control/BlockNames`, the one path every rename takes, so the name is cleaned as any rename is and `BlockRenameEvent` may refuse it. A station has both pairs: `getName`/`setName` is the station's name, and `getLabel`/`setLabel` the same name through the generic path.

- `getLabel()`: the block's name: its given name, or its default (a station's own, a Backup Core's "Core N")
- `setLabel(name)`: renames the block, the name cleaned (control characters out, stripped); empty restores the default; a name over 32 characters is an error ("A name is at most 32 characters") and changes nothing. Returns `false` when an addon refused the rename (`BlockRenameEvent`), else `true`. A Backup Core is never renamed by a computer (only its owner renames it, at its screen): `setLabel` on one returns `false` and changes nothing
