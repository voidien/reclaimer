## Replay vrfirst6: Carbon Paste hands free by the belt line, plates by three clicks, and the replay's first death (2026-11-27, `replay-1127`)
Docs only. The stretch's plate leg, capped at 2.5 hours by the owner; it took 50 minutes over three sittings (11:05 to 11:54). The log is in the Omen's `run/p19-notes.md` ("11:05 on", "11:24 to 11:34", "11:36 to 11:50").

- **Paste is hands free.** The graphite line's belt, one block longer and reversed, ends at the Basin under the Mechanical Mixer (a Basin in the cell past a belt's end takes what the belt carries: `aBasinPastABeltsEndTakesTheItem`, and seen in play). Four Raw Ice Shards and eight Carbon Flakes thrown into the Crushing Wheels came into the Basin as Crushed Cryo-Ice and Fine Carbon Powder within 12 s each; with the Heater fuelled (one click), 1,000 mB Water stood 16 s later and 8 Carbon Paste 47 s after the fuel. No click between the throw and the paste. From dust: 8 Ice and 18 Carbon for 8 paste, about 2.5 minutes.
- **Plates by three clicks.** With the belt running west the press that stands on it presses whatever is put on east of it, and the Basin at the belt's end is the catch: the paste taken out of the Basin with an empty hand, clicked onto the belt past the press, and 8 Carbon Composite Plate taken out of the Basin 80 s later.
- **A hands-free plate is not built.** The Basin gives its output only to a Depot or belt one below and beside it; the Heater is under it, the west Solar Tracker has 6.4 SU to spare and the crusher's none. It wants a second belt under the Basin's side, a press over it and a tracker of its own (andesite; the plan is in the log).
- **The replay's first death, and a restore that is not play.** My flight script, asked to go 0.6 blocks down over the wheels, flew the Mech 3 blocks down into their gap: "Dev was processed by Crushing Wheels". I kept that save (`run/vrfirst6-death-1127`), put the live save back to its backup of 11:03 and built the lost steps again in ten minutes. Row `n1127c-replay-death-restored` asks whether the recovery is to be played.
- **The throw.** Two throws from 4 blocks over the gap landed on a wheel's top and lay there; from 2.5 blocks over the wheels, half a block off the gap's middle and looking down into it, both stacks went in (as the note of 11-24 has it).
- **The Heater's fuel.** It burnt four flakes in a row after the water was made: a Basin "with something in it" asks for heat, and this one kept 125 mB Water and then held the plates. As built (`n1125b-heater-idle-burn`); row `n1127c-heater-asks-by-recipe` has the idea.
- **A check, not play (by command):** `debug blocks` and `data get` reads of the rig; the belt item moved to a hand key by command, which once overwrote a press just drawn in (one press given back by command).
- **What stands in vrfirst6:** Mixer 1723 -277 -3746, Basin 1723 -279 -3746 (125 mB Water), belt 1724..1729 running west, cogs at 1729 -279 -3747 and 1729 -278 -3747 (the upper one off and one back at 1728 -279 -3747 gives the graphite line back); 8 plates in the pack.

Not seen in a client: docs only; everything above was seen in play in the test client.

## Known issues
- A Heater under a Basin that keeps a rest of fluid, or that catches a belt's items, burns its whole fuel stack with nothing to heat: any content in the Basin asks for heat (replay 2026-11-27; row `n1127c-heater-asks-by-recipe`).
- Nothing of ours says that Crushing Wheels kill a body that drifts into their gap (Create's rule; the replay's first death, 2026-11-27).

## Ideas for the owner
- (n1127c-heater-asks-by-recipe) **The Heater lights its next piece only while the Basin holds something a heated recipe takes.** Later by default.
- (n1127c-replay-death-restored) **Play the death and recovery from the kept save in a sitting of its own.** The default.
