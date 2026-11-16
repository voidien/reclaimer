## 2026-11-16: CC track, item 3: the Dust Collecting Turtle
The second of item 3's last two turtle upgrades (the Salvage Tool follows): a turtle that carries the **Cloud Collector** scoops the dust cloud it sits in. The owner had not ruled on it; the design below is mine.

- **A tool, used by `turtle.attack()`** (`attackUp()` and `attackDown()` too), type `void_reclaimer:dust_collector` in CC's registry of turtle upgrade types, the datapack entry `computercraft/turtle_upgrade/dust_collector.json` on the existing Cloud Collector module (`compat/cc/DustCollectorTurtleUpgrade`). A tool takes the turtle's own action time and its own side, with no new peripheral to learn. `turtle.dig()` does nothing with it, so a pickaxe on the other side still digs.
- **The dust goes into the Dust Tank the call faces,** through the block capability `DustSources.BLOCK` (`give`, all or nothing), the one a Fabricator draws from, so a tank beside the turtle is the store and the factory is a turtle, a tank and a Fabricator. A turtle has no dust of its own to hold it.
- **How much:** the cloud's density at the turtle's place (a vessel's place in the world, `Ships.worldCentre`) times the config `dustCollectorTurtleScoop` (0.2), of the cloud's own kind. An attack takes a turtle about 0.4 seconds, so a full-density scoop is half a dust a second: between a body holding still (0.1) and one flying at 10 blocks a second (1).
- **Fuel:** the config `dustCollectorTurtleFuel` (1) a scoop, none for a turtle that needs no fuel, as the Drilling and Prospecting Turtles do it.
- **A failed scoop says why and costs nothing:** `Not in a dust cloud`, `No Dust Tank there`, `The tank has no room for it`, `Out of fuel`, `Nothing to scoop here` (the config set to 0).
- **Tests:** `CCDustCollectorTurtleGameTests`, a real CC turtle: the scoop in front and above into the right tank, the amount, the fuel, a dig, each way to fail; and a turtle outside every cloud.
- **Not built:** an event for a scoop (`DustGainEvent` is a player's), and a record in the gathered-dust ledger (`DustLedger` is a body's).

## Decisions pending (for the owner)
Defaults taken alone while the owner is away (each is on the Running Decisions page):
- **The action is `turtle.attack()`, the dust goes into a Dust Tank block.** Other ways: a peripheral with a `collect()` function that fills a Dust Tank item in the turtle's inventory; or `turtle.dig()`.
- **The numbers:** 0.2 dust a scoop at full density, 1 fuel. Other ways: faster and dearer, or a scoop that scales with the turtle's speed.
- **The Cloud Collector is the upgrade's item,** though its module raises raw items from a body's dust. Other ways: the Dust Sensor, or a new item.

## Ideas for the owner
- **A `DustGainEvent` for a turtle's scoop** (a variant with the turtle in place of a player), so an addon can cancel or scale it as it can a body's. Not built without a yes.
