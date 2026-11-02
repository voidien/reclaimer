## Client sweep of what nobody had seen
- Went through the features nobody had seen in a real client. It found four faults that no headless test could: the Tractor Beam switching itself off at its first item, a pilot's camera falling behind their ship at speed, the Helm's chair blocking the pilot's view, and the launch scene being unable to fire. The sky eras, hover, the Helm's HUD, cockpit views, the launch complex, helper drones, a real CC computer and propeller blades all worked. Docking and ships through the portal are still unseen.

## Ideas for the owner
- **Answer the calls page:** https://claude.ai/artifact/HpVmL1mtRYJ2oTGufppbro has the ending, the climate shield, the Data Monolith, ore veins, the old Mass Driver order, and most of the small ideas from this run. The ideas below are the ones not on it.
- **Drifting purple specks in deep space:** blotchy particles drift around a body in deep space, seen in many shots, in front of walls too. They are not weather (calm at the time), not a mob effect (none active), not a worn body (a new one has them) and nothing in our code spawns them. Earth's white ones are Acid Drizzle. They may be from a required addon. A small particle census by type would name them, if they bother you.
- **Addons can still fill a tool's hand:** NeoForge's `ItemHandlerHelper.giveItemToPlayer` goes round `Inventory.add`, so it can fill the hand that holds a tool, and locked slots too. Nothing of ours calls it. (T14's review)
- **`ShipMotion`'s map never shrinks:** an entry for a gone ship keeps its last few poses for the session. Small, and only worth clearing on a world unload, if at all. (T14's review)
- **`ModuleStats` is one field off the codec's limit of 16:** the next spec on it has to go somewhere else, as the light pattern did, or the record has to be split.
- **`scene ship` runs dry:** its jets hold 16,000 FE with nothing recharging them, so a long flight tumbles. A small generator on it would make it a better test ship.
- **Ponder scenes are the one approved polish item nobody has picked up.** They need schematics, so they are bigger than the rest.
