## UI: the death screen's cards in kit 3 (2026-12-11, death-cards-kit3)

- The UI redo's small screens, first PR: `client/screen/DeathScreenCores` now draws its respawn cards and the "+N more" row in kit 3's thin look (`Kit.thin` with `ThinLook.of(active, chosen, lit)`), the same as a thin `KitButton`. Before, each was an opaque `fill` with an outline. A chosen card is cyan, a card under the mouse gets a cyan edge, and the rest have an andesite edge. The face is as solid as `hud.screenOpacityPercent` says. The name takes the look's text colour; the detail line stays dim.
- `docs/design/ui.md`'s plan line now marks the Backup Core built (`ui-backup-core`, 8ace13bee). It was already on the machine standard but not marked.
- Tests: none new. This is a look change with no layout math; `ThinLook.of` and `Kit.thin` are covered where they were written.
- Client look: in the test client (`vrtest`, w86) I placed a Backup Core with `debug use`, charged it twice through its screen, then killed the player in survival. The cards "Deep space spawn (free)" (chosen, cyan) and "Core 1" (●●○, 2 blocks) show at GUI scale 2 and 3, and the hovered card's edge lights. `quick.sh gui` found no overlaps.
- Known issues: none.
- Ref: `death-cards-kit3`.

## Ideas for the owner
- (n1211d-idea-death-twin) A `/vrphoto screen death_cards` twin with made-up cores and shells. Today, looking at the death screen's cards takes 6 steps: place a core with `debug use`, right-click its screen, charge it twice, switch to survival and die. A twin would also show the "+N more" pages, which need 4 or more charged cores. (section: tooling)
