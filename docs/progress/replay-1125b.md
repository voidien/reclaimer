## replay-1125b: the ore leg with the Mining Laser (2026-11-25)

Docs only: the last leg of the day's replay of `vrfirst6`, 15:49 to 16:24, after the note `replay-1125`. The full log is `run/p19-notes.md` in the client worktree (section "2026-11-25", findings 47 and 48).

**Where the world stands.** Starship 3 of 4 still; the Starship is not built. For the High-Efficiency Solar Cell the ore is now in the pack: Quartz x2, Raw Zinc x4, Raw Copper x7, Raw Iron x4, Redstone x7, beside the Carbon Thread x10 and the Liquid Silicon in the Basin. Made from it: Electron Tube x2, and a Propeller for a new Encased Fan (four Iron Sheets pressed on the rig). The Mech is free at the rig, its energy full, the Mining Laser, the Tractor Beam and the Ore Prospector fitted. Next: an Andesite Casing and a Shaft make the fan; the fan over the lit Heater turns the raw ore to ingots (untested in this pack); then brass, the Brass Hand, the casings, Dried Kelp, the Spout and the Deployer.

**What the leg found** (nothing is built):

- **The Mining Laser did in eight minutes what the Harvester could not do all day.** Fitted in the left hand in place of the Harvester (one click on the Body tab), it took a redstone ore whole from 8.7 blocks outside the rock by the rig, then on the giant Silicate rock two copper ores, three zinc ores and a quartz ore from one stand, through up to 7 blocks of rock. The drops hang where the ore was and the Tractor Beam draws them in through the cut. The Ore Prospector's marks made the aiming a glance.
- **The Laser turns plain rock to dust of its kind and takes ore whole.** Silicate dust went 29 to 77 while the cover was burned off, and 20 s on Metallic rock gave 10 Metallic dust; no rock items came. A good rule (no pack full of rock, and a second way to dust besides clouds); nothing on the tool says so.
- **A full store of energy did not free the Mech from the giant rock.** In the pit its own Laser had cut, with 249 of 250 energy, Space gave a hop of two or three ticks and the pull took the body back, every time, over four minutes (Space held, Space tapped, the thruster toggle, W at open sky, the look-up-mine-Space trick five times). No "Held by the rock: Space lets go" line showed. So the empty store of the earlier sitting was not the whole cause of that stranding. Ended by a `/tp`.
- **Pinned once more on the small rock by the rig**: after 20 s of the Laser into the rock underfoot the Mech read "standing no ... in the air" for 1,710 ticks with its feet the same to a thousandth and a speed line of 0.63 blocks a tick. The known pinned Mech (`RoughRockWalkTest`'s three of twenty). Ended by a `/tp`.
- Smaller: a new kind of item still lands in the hotbar's empty slot, the one a tool needs empty (twice in five minutes); a Prospector mark for a mined ore stays a few seconds before the next ore of the kind takes its place.

**Not by a player's means, logged in the notes as checks:** two more `/tp` (one off the giant rock, one off the small rock by the rig), which makes six for the day; `debug prospect` as a faster way to read the fitted Prospector's list; and, from my own tools, three minutes lost to a stray press of the thruster toggle that left the Mech in HOVER.

**Known issues** (a line added to `docs/known-issues.md`):

- A Mech standing in a pit on a giant rock is not let go by Space even with its energy full: the hop lasts two or three ticks and the pull takes it back.

## Ideas for the owner

- (n1125c-laser-dust-word) **The Mining Laser's tooltip says that plain rock becomes dust and ore comes whole.** A wording change. Not built.

## Decisions pending (for the owner)

- (n1125c-space-no-lift) **Space does not lift a Mech out of a pit on a giant rock, with full energy.** Default taken: a known-issues line, nothing changed. I would look into it as a bug first thing next stretch, with a GameTest of a Mech in a three-deep pit on a rock that has a pull; it also bears on `n1125b-stranded-dark-side`, whose words alone would not have got the Mech off.
