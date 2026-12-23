## 2026-12-22: The Waker, a pack that wakes a wreck (`waker-pack`)
- The second pack for the Diver: a coil and a jointed boom. Hold the use key with empty hands within 8 blocks of a wreck and after five seconds and 40 energy it wakes, once for good: its lights come on, its sealed door opens, and one line of its story shows. It opens at First Structure. The design is in `docs/design/body.md`, "The Waker", and `docs/design/relics.md`, "Waking".
- Letting go, moving off, a hand filled or running dry stops it, and only what was drawn is spent. Each says why in one line over the hotbar; letting go says nothing. A player who leaves the game in the middle ends the charge too, so an addon that heard a start always hears an end.
- The server decides all of it: the client says only that the key is held.
- The lights are those the wreck would have had, had it kept any. They hang at once in the loaded chunks and in every other as it loads, each chunk once, so a light that is taken down stays down.
- The line is the first sentence of the log its Data Core would give, or its signal's words when it has no core. No word of story is new, and nothing is decoded by it.
- The boom reaches out, the coil turns, the prongs open and a spark shows while it charges. The sounds are the game's own beacon sounds.
- For addons: the component `waker` (`WakerStats`), and `WakerChargeEvent.Start` (can be cancelled) and `.End`. No CC peripheral (the owner).

### What the use key does first
In this order, and the first click of a press decides for the whole press:

| At the first click | Whose the press is |
|---|---|
| A parked body, or anything else alive or loose, in view | Its own: a parked body is climbed into |
| An AR object in view | Its computer's |
| An item in either hand | The item's |
| A tool picked that has a use of its own (Nanite Swarm, Repair Arm, Tractor Beam, Harvester) | The tool's |
| A block with a use of its own (a door, a locker, a machine), or with one of Create's filters or value boxes (a belt funnel, a Creative Motor) | The block's |
| Another mod's listener took the click | Theirs |
| None of these: open space, hull, a Data Core, with a drill or no tool picked | The Waker's, heard of after a quarter of a second |

A press that began on a locker stays the locker's when the look moves off it, and one the Waker has opens nothing it sweeps over.

- Tests: `WakerGameTests` (9 and a restart pair) and the unit tests `WakerRulesTest`, `WakerPressTest`, `WakerPoseTest`, `WreckWordsTest` and `ComponentPricesTest`.
- Seen to fail: 13 faults in the unit tests, each caught, and 22 of 23 in the GameTests. The other, a Waker that reaches 8 blocks whatever its own number says, got through because `anAddonRefusesAChargeOrMakesItsOwnWaker` stood its body too far off. The test is put right, and run again with that fault and one more: both caught, the first with "it reaches further than its own 3 blocks", the other with "a refused charge went on".
- Not run yet: the restart pair `aWokenWrecksLightsOutliveARestart` and its fault.
- Not seen in a client: the pack at rest and at work in both looks, first person, the lights, the line's card, the refusal lines, its tooltip and its icon.
- Left: the item's icon is a placeholder drawn from its model (`textures/item/waker_pack.png`).
- Left: the client's order above is tested in parts (whose a press is, which blocks and tools have a use); the click itself needs a client.

## Decisions pending (for the owner)
- (n1222z-q-waker-pack-numbers) **The Waker's numbers.** 8 energy a second for 5 seconds, 40 in all, and a reach of 8 blocks from the body's middle to the nearest block of the wreck. The pack weighs 0.15 and is tier 1. Options: (1, recommended) keep them; (2) a reach of 5 blocks, so you must be at the hull.
- (n1222z-q-waker-pack-price) **Its price: 31 metallic, 12 silicate, 1 carbon and 1 ice in dust alone, or 27, 12, 1, 1 and two plates; 45 seconds, at First Structure.** The sum: the frame as a Diver's tank (8, 3, 1, 1), the boom as two Rotor Arms (10, 4) and a Tool Claw (5, 3), and the coil as a motor's worth (8, 2). No motor is asked for: parts this early take only plates and circuits. Options: (1, recommended) keep it; (2) twice the dust.
- (n1222z-q-waker-pack-words) **Which words a wreck gives.** With a Data Core: the first sentence of the next log of its kind you have not decoded, or of its last once you have them all. With none: its signal's words, whole. It decodes nothing, so you may read the same sentence later in the full log. Options: (1, recommended) keep it; (2) the signal's words always, so no log is given away early.
- (n1222z-q-waker-pack-who-hears) **Who sees the line.** Only the player who woke it, on the card the ship's notices use. Options: (1, recommended) keep it; (2) everyone near the wreck.
- (n1222z-q-waker-pack-tool-first) **A picked tool with a use of its own keeps the use key.** With the Nanite Swarm picked, holding the key prints and the Waker does nothing. Pick the drill or no tool to wake a wreck. Options: (1, recommended) keep it; (2) the Waker goes first beside a wreck that sleeps.
- (n1222z-q-waker-pack-rogue) **Should rogue wrecks and derelicts wake too?** Now neither does: a rogue wreck flies and a derelict comes down from the swarm, so no region of space is their own, and waking is saved by region. The Waker says "No wreck it can wake within 8 blocks." there, and its description says a rogue wreck stays dark. Options: (1, recommended) keep it; (2) rogue wrecks wake too, each remembered by its own id; (3) both do.
- (n1222z-q-waker-pack-lights-stay) **A light taken down stays down,** and a wreck that kept its own lights gets no more. The lights are the blocks a lit wreck has, so they can be salvaged as those can. Options: (1, recommended) keep it; (2) lights that drop nothing.
- (n1222z-q-waker-pack-ids) **Saved names and the API:** the component `waker` (`energy_per_second`, `seconds`, `reach`), the chunk mark `woken_lights_hung`, `WakerChargeEvent.Start` and `.End`. The pack joins the artifact bases, as every tier 1 section does. Options: (1, recommended) keep them; (2) other names, before a save holds them.
- (n1222z-q-waker-pack-icon) **Its icon** is drawn from the model for now. Options: (1, recommended) one from Retro Diffusion with the next batch; (2) keep this one.
- (n1222z-da-waker-pack-lines) **Its words:** the seven lines over the hotbar, the tooltip and the Replicator's description. Yours to undo.
- (n1222z-da-waker-pack-sounds) **Its sounds** are vanilla's beacon: power as it begins, a hum each second, higher each time, its start as the wreck wakes and its stop when it is cut short. Yours to undo.
- (n1222z-da-waker-pack-tap) **A tap does nothing:** the key counts as held after a quarter of a second. Yours to undo.
