## 2026-12-25: the Powered Press moves, lights up and is heard (`press-look`)
The second PR of the owner's Powered Press: its look. What it makes, takes and costs is unchanged.
- **The ram** comes down with the stroke, is down from 0.7 to 0.8 of it, and is up again as the results come. It is a part of its own (`PoweredPressRenderer`, a `PartialModel`, timed as `render/PoweredPressRenderer`); its rod is longer in the model, so it stays in the head all the way down.
- **What lies on the four pads** is drawn there, pressed flat as the ram lands. What it made lies on the empty pads, one thing a pad, until it is taken out (the owner's answer of 2026-12-25, `n1225y-press-made`; `PressMotion.lying`).
- **The lights** are cyan while it works and dark while it waits: a new block state `lit`, as the Relay's, with a second model (`powered_press_off`, the same spec) and light 3. They stay on for 20 ticks after the last work, so a slow feed does not flicker. The item keeps its lights on.
- **Sound:** a low, heavy metal thud as the ram hits: our own sound event `powered_press_hit`, vanilla's heavy core behind it for now. The owner asked for another sound than Create's (`n1225y-press-sound`); which one is asked again.
- **No new synced field.** The client already gets the whole block entity (slots, progress, status). It counts the stroke on by itself between two tellings; they are now also sent at each stroke's end, and when one thing on a pad is swapped for another.
- No new saved field in the block entity; the block state `lit` is new, and a press placed before it loads dark.
- Tests: `PressMotionTest` (the ram's place, the client's count, short of power, a new or broken stroke, the flattening, the lights), `PoweredPressGameTests.aPoweredPressIsLitWhileItWorks`.
- Seen to fail (`tools/fault.py`): 15 of 15 faults in `PressMotion` (unit) and 3 of 3 in the game: the lights never set, never out, and what it made not counted for the pads.
- Client look (2026-12-25): dark lamps and the ram up while it waits, cyan at work; the ram goes down and up through a whole stroke with no gap at its rod; ingots lie flat and an iron block is pressed flat, neither comes through the ram; four sheets lie on the empty pads after the stroke, a waiting ingot keeps its own pad, and taken out they are gone; short of power the ram waits where it is; emptied in mid-stroke it goes back up; the same aboard a vessel under way; whole and lit in the hand and beside JEI's Pressing recipes. Not seen: the ram on a turning bearing (in the look neither a press nor a plain stone began to turn, so the set-up was at fault; the cause was not found).
- Not seen or heard: the sound (the test client has none), and the press in a Ponder scene (it has none yet).
- Looks changed: none (the look set has screens and two arena scenes, none with a Powered Press).

## Decisions pending (for the owner)
- (n1226y-press-which-sound) **Which sound should the Powered Press make?** A low, heavy metal thud (taken) / a hammer on metal, as the Smithing Table / a piston's hiss.
