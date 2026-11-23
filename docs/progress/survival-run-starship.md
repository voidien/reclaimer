## A survival run from the Mech to the Starship, played in the test client (2026-11-22, the Omen)
Docs only: no code. The run of 2026-11-21 took a new player to the Mech; this one carries the same world (`vrstar1`) on through all four Starship items with real recipes and real machines, in deep space, on Solar Trackers. The card "Log: The Starship, +64 new designs" showed at 18:41 and the objective moved to "First Launches".

**What was played by hand or by a real machine**
- **Coolant Frame Plate:** andesite mined with the Matter Harvester; Fabricator: iron (4 Metallic an ingot), nuggets, Andesite Alloy, Shafts, an Iron Axe, a Solar Tracker; an oak log stripped and alloyed by hand into Andesite Casing; Mechanical Press, Depot, Basin. Four Raw Ice Shards compacted in the Basin under the press (about 25 s), the Packed Ice pressed on the Depot (about 10 s).
- **Carbon Composite Plate:** two Crushing Wheels, one straight on a tracker and the other through a cog pair from a second tracker (trackers all turn one way, and there are no belts without kelp), with a Hopper over the gap and a Depot under it: Raw Ice Shards to crushed cryo ice, Carbon Flakes to Fine Carbon Powder (the wheels run the milling recipe, so no Millstone). A Heater lit by hand with Carbon Flakes under a Basin, a Mechanical Mixer at 32 RPM (one tracker on a Large Cogwheel beside it): 3 crushed ice to 750 mB of water in about 15 s, then powder to Carbon Paste using that water where it lay; the paste pressed on the Depot.
- **Micro-Alloy Sheet:** an Encased Fan on a tracker blowing through the lit Heater onto a Depot: 4 Metallic Grains to 4 Refined Metal Nodules in under 10 s; pressed in about 25 s.
- **High-Efficiency Solar Cell:** water taken from the Basin with a bucket and set against the fan's front; 4 Silicon Grit washed to Pure Silicon Dust; melted to 1,000 mB of Liquid Silicon; piped (Fluid Pipe, Mechanical Pump meshing with the Mixer's cog) into a Spout that cast four Quartz Wafers on a Depot; powder pressed to High-Purity Graphite; a Spinner at 16 RPM fed by a Hopper made Carbon Thread; a Deployer over the Depot, given the thread by hand, made the cell.

**What a command stood in for** (so nobody reads this as an unbroken run)
- Machines were set in place with `/setblock`, their items taken from the inventory, and trackers, the hopper and the Depot moved between rigs the same way. Hoppers were filled and Depots emptied by command in most steps.
- Time skips: 38 andesite in all (after one real mining pass of 13 in 12 minutes), dust top-ups that stand for cloud time, a second Andesite Casing and iron sheets (both made by hand once first), and for the last item the brass sheets, copper casing, copper ingot and sheets, quartz and redstone.
- **Not played:** finding redstone (large Metallic and Carbon rocks; none visited), mixing brass itself, and finding ore by eye. The ore is there: counted in place, the large Silicate rock the andesite came from (about 96,000 blocks) holds 5,968 copper ore, 3,447 zinc ore, 4,518 quartz ore and 3,168 andesite.

**What the run found**
- **Items cannot be dropped with a key in space.** Q and E roll the body while it flies, and a body in deep space always flies, so the drop key never fires. An item leaves the inventory only by dragging it out of the screen. (Row `n1122a-drop-while-flying`.)
- **Nothing dropped is taken by a machine.** A stack let go over Crushing Wheels or a Basin floats or rests on top; machines are fed by Hopper, funnel or their own right-click, as the rigs and the showcase are. Nothing tells a player so.
- **A full hotbar silently stops the fitted tool** (no empty hand), and **a full inventory silently stops "Collect output"** in the Replicator and a shift-click in the Fabricator. A Mech has 27 slots, and the Drone's old parts fill a third of them. Things dragged out drift back and are picked up again.
- **A Spout takes no bucket** (Create's rule), and a Basin's input tank, where a bucket pours, cannot be piped out. So Liquid Silicon must be piped from the Basin it was melted in: a pump, pipes and copper sheets the game never mentions.
- **The Spinner takes nothing from a hand and gives nothing to one,** unlike the Heater and the Steam Turbine.
- **Create's own face rules bite harder in zero-g,** where a machine is met from any side: a Depot takes an item on its top face only, a Deployer on its hand face only. Jade names the block either way.
- **A hand-fed Heater takes the whole stack** and burns it piece after piece (40 s each) whether or not anything cooks.
- **Andesite is the pace of this whole stretch:** every Create machine and every tracker (2 alloy) wants it, about 50 for the four items with trackers reused, and in a rock's shade it reads like the rock around it.
- **Water set down in deep space falls "down" for ever,** a column hanging in space. Washing works through it.
- Seen once in a shot: the Ice and Carbon dust numbers at the top left drawn over each other.

Fine and seen: every recipe of the four chains ran on the first try once fed the right way; one tracker (16 RPM, 256 stress) carries a press or two wheels or a mixer with a pump; the Heater heats a Basin and a fan's air; the Basin uses water where a recipe left it.

### Known issues
- A survival run with nothing stood in by command: hand-placed rigs, the brass chain mixed and pressed, redstone found.

## Ideas for the owner
- (n1122b-collect-full-says-so) **"Collect output" could say when there is no room** (2026-11-22, the Omen, the survival run): with a full inventory the button does nothing, and I took it for a missed click twice. "No room: 5 stacks stay in the output" on the screen would say it. The Fabricator's output slots could say the same.
- (n1122b-hand-full-hint) **A fitted tool could say why it does nothing with a full hotbar** (2026-11-22, the Omen, the survival run): holding attack on rock for 160 s mined nothing, with only the tool's name dimmed by the hotbar to show it. An action bar line ("Empty your hand to use the Matter Harvester") the first time attack is held on rock with no free hand.
- (n1122b-spinner-by-hand) **The Spinner could take graphite from a hand and give its thread to an empty one** (2026-11-22, the Omen, the survival run), as the Heater and the Steam Turbine take what a hand holds. Today it needs a Hopper on it and another under it for one item.
- (n1122b-spout-bucket) **Say that a Spout fills by pipe, or let a bucket fill it** (2026-11-22, the Omen, the survival run): the Quartz Wafer is the one step of the four chains that needs fluid moved, and a bucket of Liquid Silicon is a dead end. A line on the bucket and in the casting scene, or our own right-click on a Spout.
- (n1122b-feed-by-hopper-hint) **A first-machine hint: "nothing falls out here"** (2026-11-22, the Omen, the survival run): one line when the first Create machine is made, saying machines are fed by Hopper, funnel or hand and that a Depot takes items on its top. It would have saved the hour I spent dropping shards on Crushing Wheels.
- (n1122b-andesite-findable) **Andesite could be easier to tell from the rock** (2026-11-22, the Omen, the survival run): a lighter texture, or the Dust Sensor's markers showing the nearest andesite. The count is fine (3,168 blocks in one large rock); finding it in the dark took most of the mining time.
- (n1122b-tab-strip-fit) **The Replicator's top tabs could fit longer words** (2026-11-22, the Omen, seen with the pseudo-locale): at +40% the four labels run over their tabs.
- (n1122b-chest-sooner) **Point at a chest once the inventory first fills** (2026-11-22, the Omen, the survival run): a hint card the first time a pick-up or a Collect finds no room, naming the Chest in the Fabricator (8 planks).
