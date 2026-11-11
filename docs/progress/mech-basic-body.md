## The Mech's basic body is in its data, with a Mk II core (2026-11-11)

The owner's answer on the running decisions page (`h-mech-preset`, option c): the plain Mech preset's Mk I core could not run its
own tier 2 limbs, so a limb taken off would not go back on, in a Mech Remote Shell too.

- `Chassis.withBasicBody`; datagen (`ModDatapackProvider.mechBasicBody`) gives the Mech chassis a `basic_body`: its basic sections,
  the rotor arm on `back`, and a Mk II core. A Mech shell unfolds from that data (`RemoteShellItem.bodyOf`), so a datapack can
  change it. `BuiltinBodies` stays free of item stacks (unit tests load it without registries).
- `Bodies.presetCore` gives the Mech a Mk II core, so `body preset mech` and the data agree.
- GameTest `RemoteShellGameTests.theMechsBasicBodyIsInItsDataAndTakesItsLimbsBack`: the data's body, the shell's body and the preset
  are the same, and every limb taken off may go back on.
- The Mech shell's price went up by the difference between a Mk II and a Mk I core, so scrapping a shell gives no gain:
  parts 190/130/30/55 to 215/150/40/70, reduced 140/95/20/40 to 160/110/30/50, premium 235/160/35/65 to 265/185/50/85; cheap unchanged.

## Decisions pending (for the owner)

- **The Mech shell's price rose with its core** (numbers above). Default taken: raise it, since a shell scrapped gives its parts back.
  The other choice is to leave the old price and accept a small discount on a Mk II core.
