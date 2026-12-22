## 2026-12-22: A body stays the frame it was built on, and a bigger one is its Remote Shell (`shell-only-frames`, the overhaul)
- A core section of another frame is refused on a body, up and down, whatever its core (`BodyRules.otherFrame`, `Check.OTHER_FRAME`): "Another body's frame. Build that body's Remote Shell, set it down and climb in." It is refused before the tier is looked at, so nobody is sent after a stronger core for nothing. A section of the body's own frame still replaces a worn one.
- The swap that made a Drone a Mech and left the old Drone as a shell is gone (`Bodies.leavesTheDrone`, `BodyRules.leftBehind` and its chat lines). A climb leaves the old body parked, issued parts and all (`climb-in`).
- Who still may: a body with no core section, or whose chassis isn't loaded, takes any; and a datapack's chassis with no `basic_body` has no shell, so its core section still switches the layout (`Bodies.hasShell`). Without that a pack made before this would lose its body.
- A Body Blueprint of another frame builds and queues nothing and says to climb into such a body first (`Blueprints.otherFrame`). Before, building one here would have fitted what parts it could, or spent dust on parts this body can't wear.
- The Body tab no longer offers to queue another frame's core section for the core socket; one in the inventory shows dimmed with the reason.
- Nothing falls out of reach. A job's dust is paid in full when it starts: the Mech's shell takes 215 Metallic, 150 Silicate, 40 Ice and 70 Carbon, and a starter Drone holds 200 of each. So: make a Storage Mk I (8 Metallic and 8 Silicate in dust alone, from First Dust) and fit it in the hull's free storage mount (300), or set a Dust Tank within 8 blocks; gather; make the shell; use it; fly up to the Mech and right-click it. The Colossus's takes 445 Metallic, which a Mech holds with two Storage Mk II. Back to a Drone: climb into the old one, or build a Drone's shell (115).
- What it costs now: the Mech used to be paid in pieces, from 88 Metallic for the Core Kit and a Core Mk II, and stood without limbs until they were made. Its shell is one payment for a whole Mech.
- The Core Kits and the torsos are spares now, and their words say so. The Replicator's shell lines say "right-click it to climb in". The Expansion advancement's icon is the Mech's Remote Shell.
- `ModLangProvider`'s Codex page on the body, the wiki, `docs/progression.md` and the design docs say the same. No objective, hint, milestone text or story line told of the swap.
- The branch stands on `old-save-code-out` and `climb-in-hand`, joined here.
- Tests: `FirstMechGameTests` (a starter Drone at Expansion, given only dust, to a Mech climbed into, the Drone left whole and in the shell list, and a linked shell refusing too), `BodyGameTests.anotherFramesCoreSectionIsRefusedBothWays`, `aCoreSectionOfTheSameFrameReplacesAWornOne` and `aSwapThatSendsAModuleBackNamesIt`, `SectionCareGameTests.aDesignOfAnotherFrameBuildsAndQueuesNothing`, `BodyPresetGameTests.aColossusTakesItsHeavyPiecesAndAMechsLimbs`, `ExtensionGameTests.datapackChassisSetsTheLayout`, `ObtainabilityGameTests.everyBodyCanBeBoughtInASmallerOne`; unit tests `ShellPricesInReachTest` (every price setting) and `BodyRefusalWordsTest`. Gone with the swap: `OldDroneShellGameTests`, `OldDronePartsTest`.
- Seen to fail: FAULTS_RESULT
- CLIENT_PENDING
- Old wording: "installing it sets the layout"; "A bigger frame takes over the parts"
- Left: `CLAUDE.md` still says an upgrade to a bigger frame transfers compatible parts, and names the Ship, Shuttle and Titan; not edited here.

## Decisions pending (for the owner)
- (n1222z-q-shell-core-kits) The Mech's and the Colossus's Core Kits make only spares now, since the shell comes whole. Default taken: both stay as they are, same price and milestone, with words that say so.
- (n1222z-q-shell-linked) A shell you are linked into refuses another frame's core section too, as your own body does. Default taken: that.
- (n1222z-q-shell-datapack) A datapack's chassis with no `basic_body` has no Remote Shell, so its core section still turns a body into it. Default taken: that, so no pack loses its body.
- (n1222z-da-shell-blueprint) A Body Blueprint of another frame builds and queues nothing, and the chat says which body to climb into first. Default taken: that.
- (n1222z-da-shell-words) The words of the refusal, the shells' and spares' descriptions and the Codex page, and the Expansion advancement's icon (the Mech's shell, was its torso). Default taken: these.
