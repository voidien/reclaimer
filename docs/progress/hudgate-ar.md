## Debug: /vrclient hudgate says whether AR is drawn (2026-12-15, hudgate-ar)
- `/vrclient hudgate` has a third line, "AR drawn (#void_reclaimer:ar_links): yes/no": whether the Link the synced body's core carries draws AR (`HudLink.drawsAr`, the HUD Link Mk II), the first check when AR shapes do not show. Worked out with the fitted check, only when the body changes. `docs/debug-commands.md` row updated.
- Built ahead of `ar-render` (its brief named it), as a debug aid decided alone (`n1215j-da-arrender-hudgate`).
- Not seen in a client: a chat line of a debug command, the same words `body hudlink status` prints and the Mk II look read.

## Decisions pending (for the owner)
- (n1215j-da-arrender-hudgate) `/vrclient hudgate` names whether AR is drawn, in the words `body hudlink status` uses: decided alone (a debug aid).
