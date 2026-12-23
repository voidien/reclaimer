## 2026-12-22: The Crew pack, a short-range Uplink on the Diver's back (`crew-pack`)
- The Diver's Uplink key opens the list of shells and helper drones, as an Uplink Module's does for a Mech, and links to one within 64 blocks. The Diver waits where it stands. It opens at First Structure. The design is in `docs/design/body.md`, "The Crew pack".
- The range is the pack's own (`uplink` component, `range`) and nothing adds to it: no Relay, Range Module, Dyson tier or station. With an Uplink Module as well, the module wins.
- At the edge the rules are any link's: static from 48 blocks out, past 64 a count of 5 seconds, then the player wakes in the Diver and the shell stays where it was. Back in reach in time keeps the link.
- The lamp is lit while a body is in reach. On the Diver left behind it blinks and the ring aerial turns.
- For addons: any section with the component is an Uplink. `ShellLinkEvent` fires as for every link (`Pre` can be cancelled), so there is no new event. No CC peripheral (the owner).

### For a reviewer: what is kept where
| What | Where | Saved |
|---|---|---|
| The pack's range | the component `uplink` of the item | with the body |
| The range a link was made with | `LinkState.Link.reach`, on the player | with the player's file. Missing or unreadable reads as a seat's range, and the link still loads |
| The Diver itself while its player is away | `LinkState.Link.home`, as for every link | with the player's file |
| The Diver that is seen standing there | a mirror (`BodyHost`, role `MIRROR`) | never; made again within a second where its chunk is loaded |
| The lamp | attachment `uplink_lamp`: 0 dark, 1 lit, 2 left behind | never |

- **As a link starts** (`BodyUplink.connect`): the rows of loaded bodies are brought up to date, the row is read against the range (`ShellReach`), the body's chunks are loaded, then the Uplink and the body's real place are asked again (`BodyUplink.unheard`). An Uplink that came off or wore out in between gives the new `Result.NO_UPLINK`. That last check holds for the Uplink Module too, which went through without its module before.
- **While it runs:** `Signal.check` reads the link's own `reach` once a second. The pack is not asked again, since it is on the body in `home`.
- **As it ends:** `Links.wake`, unchanged. It reads `home`, so a mirror stripped or killed, or a Diver in a chunk that is not loaded, changes nothing.
- **Network:** no new payload and nothing new from the client. The lamp is a synced attachment sent only when it changes, drawn wherever the section has a model of its own (`BodyPartsLayer.drawUplink`). The plan was to light it from what the client has, but the client gets the list of shells only when the picker opens and does not know whose a shell is.
- **What no test shows:** a crash between the two writes of a link (as for every link); two players' Divers side by side; a storm on a pack's link, which goes through the code a seat's does.

- Tests: `CrewPackGameTests` (20, and one restart pair), `ItemTooltipGameTests.aCrewPackSaysHowFarItsLinksCarry`, and the unit tests `LinkStateTest`, `ComponentPricesTest` and `UplinkPoseTest`.
- Seen to fail: 35 faults in the game and 7 in the unit tests, all caught. The 35 ran in five groups, each test's message read against its own fault. The 8 whose message was missing or could have come from another fault of the group ran again alone. That showed two early reach checks (a link's, a hop's) hidden behind the later one, so those tests now ask that no search starts at all.
- Not run yet: the restart pair `aPacksReachOutlivesARestart` and its fault (both heavy slots are needed). `LinkStateTest` covers the save itself: the reach goes through the codec and back, and one that can't be read leaves the link whole.
- Not seen in a client: the pack at work. The look is written and waits for both heavy slots (`~/Projects/reclaimer-audit/packs-1222/crew/look.sh`). Look at three things, in the salvaged and the clean look: the shutter over the middle lamp, there with no body in reach and gone with one; the ring aerial turning alone, with no other part of the pack turning or drawn twice; and the Diver left behind, its lamp blinking and its ring turning.
- Left: the item's icon is a placeholder drawn from its model (`textures/item/crew_pack.png`).
- Left: the lamp says whether a body is in reach, not which: only the middle one of the model's lamps has a shutter.
- Known issues: none.

## Decisions pending (for the owner)
- (n1222z-q-crew-pack-numbers) **The Crew pack's numbers.** 64 blocks (yours). No energy for a link, as with the Uplink Module. It weighs 0.15 and is tier 1. Options: (1, recommended) keep them; (2) a link through it costs energy.
- (n1222z-q-crew-pack-price) **Its price: 21 metallic, 13 silicate, 1 carbon and 1 ice in dust alone, or 17, 5, 1, 1 and a circuit; 45 seconds, at First Structure.** The sum: the locker as a Diver's tank (8, 3, 1, 1), the mast as a Rotor Arm (5, 2), the lamps and the ring aerial as a Sensor Dome each (8, 8). Options: (1, recommended) keep it; (2) twice the dust.
- (n1222z-q-crew-pack-charge) **The Diver charges while you are away,** at an Uplink Seat's rate, as a body left through an Uplink Module does. Options: (1, recommended) keep it; (2) no charge through the pack.
- (n1222z-q-crew-pack-far-machines) **A pack's link carries no signal to far machines.** An Uplink Seat or Module you are linked from also lets the shell reach your far machines' screens; the pack does not. Options: (1, recommended) keep it; (2) it does, within 64 blocks.
- (n1222z-q-crew-pack-both) **Pack and Uplink Module on one body: the module wins.** Only a datapack's body can wear both. Options: (1, recommended) keep it; (2) the pack wins.
- (n1222z-q-crew-pack-ids) **Saved names and the API:** component `uplink` (`range`), the link's saved field `reach`, attachment `uplink_lamp`. The pack joins the artifact bases, as every tier 1 section does. Options: (1, recommended) keep them; (2) other names, before a save holds them.
- (n1222z-q-crew-pack-lamps) **One lamp, not one for each body.** It shows whether a body is in reach. Which one is in the list. Options: (1, recommended) keep it; (2) a lamp for each of the nearest three, which needs a change to the model.
- (n1222z-q-crew-pack-name) **Its name: "Crew Pack".** The first pack is "Runner", without "Pack". Options: (1, recommended) keep it; (2) "Crew".
- (n1222z-q-crew-pack-icon) **Its icon** is drawn from the model for now. Options: (1, recommended) one from Retro Diffusion with the next batch; (2) keep this one.
- (n1222z-q-crew-pack-idea-status) **An idea from the review: the link's status says how far the link carries,** so a pack's 64 blocks can be read while away. Options: (1, recommended) later; (2) build it; (3) no.
- (n1222z-da-crew-pack-words) **Its words:** the tooltip, the Replicator's line, "The Uplink on this body is worn out. Repair it first" and "this body has no working Uplink now". Yours to undo.
