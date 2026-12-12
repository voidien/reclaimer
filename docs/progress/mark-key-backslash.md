## Debug: the play-test mark key is Backslash by default (2026-12-11, mark-key-backslash)

- The owner's note on row `n1211w-da-mark-key` (Keep, with "For now make it tilde or similar key"): "Mark This Moment (play-test recording)" (`ModKeyMappings.MARK_MOMENT`) is bound to Backslash rather than unbound, so every player at the play test has it without a trip to Controls. Not the grave key (tilde) itself: it already opens the Module Wheel away from a Helm and the jump list at one, and the mark key acts in game everywhere, so a press would have done both.
- `docs/PLAYTEST.md` §9d tells players to press Backslash (rebind in Controls); `docs/design/ui.md` and `docs/debug-commands.md` say Backslash.
- Not seen in a client: a key's default, no new text.
- Ref: `mark-key-backslash`.

## Decisions pending (for the owner)
- n1211w-da-mark-key-backslash: the mark key defaults to Backslash, the nearest free key to the one asked for: tilde (grave) opens the Module Wheel and, at a Helm, the jump list (a debug key's default, from the owner's note; decided alone).
