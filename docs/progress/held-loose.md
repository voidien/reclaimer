## Held bodies, Phase 1.7 and 1.10: items, XP and shells
- **Done:**
  - The hold rule now takes loose items and XP orbs, and parked shells and wrecks (`BodyHost`), as well as mobs.
  - A linked player's own body (a mirror) is never held: it stays where the player left it.
  - `Holds.tickLoose` moves a held item or orb in the frame at the start of its tick: the pull, grip on the ground, knocks, the sweep. Its own move that tick is then skipped (`Hold.movedThisTick`), so it moves once.
  - Held mobs keep their goals but go nowhere, since the frame ignores their walking and jumping (the plan's default: held mobs idle).
- **Tests:** `HeldRuleGameTests.itemsXpAndShellsAreHeldButNotAMirror` (on a 45° deck with a generator aboard, an item, an orb and a drone shell come to rest on the deck held; a mirror is not). Two faults checked: no frame tick for items, and mirrors not kept out.
- **Not yet:** falling blocks stay out, since they would place their block in the world rather than on the ship.
