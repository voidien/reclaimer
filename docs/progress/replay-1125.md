## replay-1125: the replay to Starship 3 of 4, and half of the Solar Cell (2026-11-25)

The owner's briefing of 2026-11-25: play survival world `vrfirst6` with no stand-ins, make Starship items 3 and 4, build the Starship. Docs only: what the sittings of the day found. The full log, minute by minute, is `run/p19-notes.md` in the client worktree (section "2026-11-25", findings 29 to 46).

**Where the world stands.** Starship 3 of 4: the Carbon Composite Plate is made (Raw Ice Shards to Crushed Cryo-Ice to Water, with Fine Carbon Powder to Carbon Paste, pressed). For the last item, the High-Efficiency Solar Cell: Carbon Thread x10 is in the pack (Carbon Flakes crushed, pressed to High-Purity Graphite, spun by hand-feeding the Spinner), Liquid Silicon 1,000 mB stands in the Basin (Silicon Grit fan-washed to Pure Silicon Dust, melted on the Heater), an Ore Prospector is fitted and a Mining Laser is made and in the pack. Not got: copper, zinc, quartz and redstone, which the Spout and the Deployer need. The Starship is not built.

**Checks of the day's merged fixes, all seen in play:** the Harvester strips a log with a plain use; a piece of fuel burns 80 s; a rock used on a Heater is set against it; Shift held with a rock places it against the Fabricator and opens no screen; hand-feeding the Spinner works (`n1122b-spinner-by-hand`).

**What the play found** (each is a row on the Running Decisions page; nothing is built):

- **Ore ground with no word.** The Matter Harvester turned three Quartz Asteroid Ores, the first met after 4,000 blocks of searching, into 2 Silicate dust each. Only the Mining Laser takes ore whole; the Harvester's tooltip says so and nothing at the rock does.
- **Stranded on a big rock's night side.** A giant rock's pull took hold of the Mech while it flew past under thrust; W then walked. On the night side the energy fell to 25 of 250 and there was no thrust to leave with. Nothing on the HUD said thrust was gone or why. Sixteen minutes, ended by a `/tp`.
- **No way to find a rock of a kind.** Copper, zinc and quartz are in Silicate rock only and the base stands among Metallic rock. The Prospector reaches 128 blocks, rocks lie about a thousand apart, the far shapes say neither distance nor kind: 2,300 blocks searched by a player's means met no rock. The giant Silicate rock was found with `asteroid locate`.
- **The Heater burns its whole stack idle.** Five flakes went in for one ten-second melt and all burnt, 400 s of fuel, with nothing above asking for heat.
- **A Depot takes items on its top only** and a use on a side says nothing; in zero-G with the view rolled the top is hard to tell.
- **A full pack says nothing** when a pickup fails, and the two give-only slots (27 and 28) do not say what they are.
- **The Tractor Beam shows no cue** when it is off because the hand holds an item.
- **A Solar Tracker turns one way and carries two machines.** Crushing Wheels need a three-cog reverse, a Mixer a gear-up, and the Mixer was mined off and set back three times to make room for the Spinner and the fan. The crusher rig has no Ponder scene.
- **The last Starship item is far deeper than the other three** and the objective line names only the item.
- **Water poured in deep space falls** and its flow pushes a hovering Mech; a pulling fan with water on its face washes in zero-G with no Depot and no stop block.
- Smaller: setting a block where the Mech's own body hangs fails silently (the "own body" line was removed this morning by the owner's answer; it would have named the cause once today); near a rock short taps of thrust stall 5.5 blocks off and a long press overshoots; the Fabricator's rows cut their needs short and the tooltip shows them whole.

**Not by a player's means, all logged in the notes as checks:** four `/tp` (three out of the andesite hollow by the rig, one off the giant rock), one age reset on a dropped Andesite Alloy, `debug use` once on the Depot (it changed nothing), `debug prospect` before the Prospector was made, `asteroid locate` once, and the vein table read in the code.

**Known issues** (lines added to `docs/known-issues.md`):

- An Encased Fan mined with the Harvester just after its water was bucketed back never reached the pack and was nowhere within 400 blocks three minutes later; the Spinner and the Mixer mined the same way came straight in. Cause not found.
- A giant rock's pull takes hold of a Mech flying past under thrust, and with its energy gone in the rock's shadow the body cannot leave.

## Ideas for the owner

- (n1125b-ore-ground-word) **The Harvester says so when it is aimed at ore it will grind.** A HUD word by the tool's name, as "EMPTY HAND NEEDED" is shown. Not built.
- (n1125b-find-a-rock) **A way to find a rock of the kind you need.** The dust pulse answering for rock, or the Survey Scanner listing the nearest rock of each kind. Not built.
- (n1125b-depot-top-word) **Say that a Depot takes items on its top only**, on a Codex page or in the press scene. Not built.
- (n1125b-full-pack-cue) **"PACK FULL" when a pickup is refused for want of room.** Not built.
- (n1125b-give-only-slots) **The two give-only pack slots say why**, by a tooltip and a dimmer frame. Not built.
- (n1125b-beam-hand-cue) **The Tractor Beam shows "EMPTY HAND NEEDED"** as the Harvester does. Not built.
- (n1125b-tracker-one-way) **A crusher Ponder scene showing the three-cog reverse**, or a wrench that flips a Solar Tracker. Not built.
- (n1125b-last-item-deep) **The Journal lists what each Starship item needs**, or the Solar Cell's depth is looked at as balance. Not built.

## Decisions pending (for the owner)

- (n1125b-stranded-dark-side) **A word when energy is too low to thrust, and when a big rock's pull takes hold.** Default taken: nothing built. I would build the words only ("LOW POWER: no thrust. Find sunlight", and "Held by the rock: Space lets go" when the hold first takes a flying body); whether a rock should take a body under thrust at all is the bigger question.
- (n1125b-heater-idle-burn) **The Heater burns its whole stack with nothing to heat.** Default taken: left as it is. I would light the next piece only when heat is asked for; the other way is one piece per use.
- (n1125b-water-falls) **Water in deep space falls and pushes the Mech.** Default taken: left as it is.
- (n1125a-pocket-boxed-in) **Still open from this morning**, and met three more times today in the same hollow.
- (n1124f-fan-rig-pulling) **Answered "Later"; the T14 says its `FanLineGameTests` is the rig that idea asks for.** Not closed by me: say whether it counts as built.
