## Docs: the Mech preset's core is a call (2026-11-08)
- Approved idea i022 (the plain Mech preset's Mk I core can't run its tier 2 limbs) matters in play, not only in tests: a built-in Mech Remote Shell unfolds as that preset (`RemoteShellItem.bodyOf` falls back to `Bodies.preset` for a built-in chassis with no basic body in its data), so a shell's arm taken off can't go back on (`TIER_TOO_HIGH`). Not changed unattended, as each fix shifts balance.

## Decisions pending (for the owner)
- **How should the plain Mech preset, and so a Mech Remote Shell, be fixed?** (made without the owner, 2026-11-08) (a) a Mk II core in the Mech preset: its arms go back on, but scrapping a Mech shell gives back a Mk II core; (b) tier 1 basic limbs for the Mech; (c) the Mech chassis declares its basic body in data, core and all, as a datapack's can. Default taken: none, the preset is left as it is until you pick; the body tests fit a Mk IV core first.
