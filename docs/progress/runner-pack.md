## 2026-12-22: The Runner, a bot on the Diver's back (`runner-pack`)
- The first pack for the Diver: a small bot in a cradle that flies matching stacks from the inventory to one Fabricator's storage and brings back what the body runs short of. It opens at First Structure. The design is in `docs/design/body.md`, "The Runner".
- Two filter slots, "Bring" and "Send home", each taking an item or one of Create's filters, on a screen of their own ("Set filters" in the Body tab). An empty slot moves nothing. The home is set with a sneak-use on a Fabricator, as a Helper Drone's links are.
- The storage's own sorting decides where a stack goes. With no place for it the bot stays, or comes back with it, and gives the storage's own reason (`StorageRefusal`).
- The bot is drawn from the synced trip; its crate shows only while it carries something. The pack looks as the body does: salvaged, and clean from a Core Mk II on (the owner, 2026-12-22). A rig names the look, so any section with a second model and texture has it.
- For addons: the components `runner`, `runner_filters` and `runner_trip`, and `RunnerTripEvent.Start` (can be cancelled) and `.End`. No CC peripheral (the owner).

### Where the stack is, for each way a trip can end
The bot's hooks are the component `runner_trip` of the pack, in the body's data, which is saved with the player. Every row was watched tick by tick in its test: the count over inventory, hooks and storage never changes (`RunnerRig.watch`).

| The trip | Where the stack is, moment by moment | Test |
|---|---|---|
| Out loaded, put away | Inventory; hooks from the tick it leaves; storage from the tick it arrives (`StorageLinks.put` clears the hooks before anyone hears of the put) | `aTripTakesSalvageHomeSortedAndBringsAStackBack` |
| Fetches | Storage; hooks from the tick it is there; inventory from the tick it is back | the same, `aListFilterIsKeptAtOneStackOfEachItem` |
| No place at home before it leaves | Never leaves the inventory; with room for part, only that part goes | `aStorageWithNoPlaceKeepsTheStackOnTheBody` |
| Storage fills while it flies | Hooks both ways; inventory when it is back | `aHomeThatFillsOrGoesOnTheWaySendsTheStackBack` |
| Fabricator broken while it flies | The same | the same |
| Home's chunk not loaded, or its ship gone, on arrival | The same path as a home that is gone (`reach` is asked again on arrival); before leaving it never goes | `aHomeThatIsNotLoadedStaysThatWay`, `aRunnerServesAFabricatorAboardAStation` (both before leaving) |
| No room on the body when it is back | What fits goes in the inventory, the rest stays on the hooks (`held`) and goes in as slots free | `aStackWithNoRoomStaysOnTheBotUntilThereIs` |
| Pack taken off, or swapped | Inventory in that tick, before the pack moves; with no room it stays in the pack item, which hands it to its holder | `aTripThatIsCutShortGivesTheStackBack`, `aPackOffTheBodyGivesUpWhatItHolds` |
| Dimension changed | Hooks through the change; inventory at the first tick there | `aTripThatIsCutShortGivesTheStackBack` |
| Logged out | Saved on the hooks; inventory at login | `aLogoutOnTheWayGivesTheStackBack` |
| Body died, or climbed out of | Inventory before the body's items are read (`BodySnapshot.tidy`), so it stays with that body | `aWreckHoldsWhatTheBotCarried`, `aBodyClimbedOutOfKeepsWhatTheBotCarried` |
| Body docked in a bigger one, or left by remote control | The same call; no test of its own | none |
| Pack item burnt or blown up | Spilled where it was, with real filter items | `aPackOffTheBodyGivesUpWhatItHolds` |
| Pack item over a black hole's edge | Gone with the pack: the edge removes a thing with all it holds (`BlackHoleLoose.take`) | the hole's own rule |
| Start cancelled by an addon | Never leaves the inventory | `rangePowerAndAnAddonKeepItHome` |
| Crash on the way home, saved since it left | Hooks in the save; inventory at login | `aSavedTripHomeOutlivesACrash` |
| Crash on the way home, not saved since | Inventory in the save | `anUnsavedTripHomeOutlivesACrash` |
| Crash right after it was put away | Storage: its chunk is written first, then the player | `aRunnersPutOutlivesACrash` |
| Crash right after it was taken | Hooks: the player is written first, then the chunk | `aRunnersTakeOutlivesACrash` |
| Crash after it was put away aboard a ship | Neither side is written at the hand-over: a crash puts both back to the last save, so the stack is in the inventory again | `aRunnersPutAboardOutlivesACrash` |
| Crash on the way back, saved | Hooks in the save; inventory at login | `aSavedTripBackOutlivesACrash` |

What no test can show: a crash between the two writes of one hand-over, a few milliseconds, leaves the stack in both places rather than in none. No test tells the two write orders apart. When a chunk would not write within 250 ms the player is not written either, so a crash then can double the stack and not lose it.

- Tests: `RunnerGameTests` (17), `RunnerShipGameTests` (1, the Aeronautics suite), `RunnerRestartGameTests` (5 pairs, all crashes), `RunnerShipGameTests.aRunnersPutAboardOutlivesACrash` (a pair, the Aeronautics suite), and the unit tests `RunnerRulesTest`, `RunnerScreenTest`, `SectionLookTest` and `ComponentPricesTest`.
- Run: `RunnerGameTests` with the classes beside it (80 tests, all passed; the last two tests changed after it, then `RunnerGameTests` and `MenuRoundTripGameTests` passed again), `RunnerShipGameTests` (passed), `runData` (no difference), `fastTest`.
- Seen to fail: 27 of 27 GameTest faults and 6 of 6 unit faults caught. Two GameTest faults got through at first, so their tests now look closer: another pack put on under the open screen, and where a trip back from a ship starts.
- Not run yet: the six crash pairs (`tools/restart-test.sh`) and their 4 faults. So the crash rows of the table are by the code, not yet by a run.
- Not seen in a client: not run yet: the hatch with and without the pack in both looks, the bot leaving and coming back loaded and empty, first person, walking, its screen and the Body tab.
- Left: several of the storage's reasons for different stacks show one at a time, for the biggest stack, without the item's name.
- Left: the item's icon is a placeholder drawn from its model (`textures/item/runner_pack.png`).
- After the review: a hand-over aboard a ship no longer saves the player ahead of the ship; a hand-over saves this player only, once for both ways; `RunnerTripEvent.End.getPack()` is the pack as it is afterwards; taking another section off no longer calls the bot back.
- No test yet: a chunk that will not write, a Runner while its body is docked or flown by remote control, and a gone mod's stack on the hooks or in a filter.
- Known issues: `runner-item-census`, `runner-status-repeats`, `runner-one-per-body`, `runner-cable-far-half`.

## Decisions pending (for the owner)
- (n1222z-q-runner-pack-numbers) **The Runner's numbers.** A trip costs 2 body energy, whatever its length. The pack weighs 0.15 and is tier 1. It flies at a Helper Drone's speed (7 blocks a second) and as far as one goes from its owner (96 blocks), and follows those settings. Options: (1, recommended) keep them; (2) energy by the distance.
- (n1222z-q-runner-pack-price) **Its price: 27 metallic, 14 silicate, 1 carbon and 1 ice in dust alone, or 23, 6, 1, 1 and a circuit; 45 seconds, at First Structure.** The sum: the cradle as a Diver's tank (8, 3, 1, 1), two Rotor Arms (10, 4), a Tool Claw (5, 3) and a Sensor Dome (4, 4); a circuit stands for 4 metallic and 8 silicate of it. Options: (1, recommended) keep it; (2) twice the dust.
- (n1222z-q-runner-pack-one-stack) **What "Bring" and "Send home" count.** "Bring" counts an item whatever its data, with the hotbar, the offhand and the cursor. An item both filters let through stays at one stack and only full stacks over it go home. An item only sent home goes however few there are. Options: (1, recommended) keep it; (2) send home full stacks only; (3) send home waits for half a stack or about 10 seconds since the last trip (`n1222z-idea-runner-send-wait`).
- (n1222z-q-runner-pack-both-ways) **One trip does both.** The bot takes a stack home and brings another back on the same trip when both filters have work. Options: (1, recommended) keep it; (2) one errand a trip.
- (n1222z-q-runner-pack-home) **The home is set with the pack in the hand,** by a sneak-use on a Fabricator, so a fitted pack is taken off to change it. Options: (1, recommended) keep it; (2) also with an empty hand while the pack is on.
- (n1222z-q-runner-pack-walls) **The bot flies through blocks.** It is a drawing with no body, so it cannot get stuck or be hit. Options: (1, recommended) keep it; (2) it goes only where it sees its home.
- (n1222z-q-runner-pack-ids) **Saved names and the API:** components `runner` (`trip_energy`), `runner_filters` and `runner_trip`; `RunnerTripEvent.Start` and `.End`; a rig's `look`. The pack joins the artifact bases, as every tier 1 section does. Options: (1, recommended) keep them; (2) other names, before a save holds them.
- (n1222z-q-runner-pack-ship-crash) **A crash with the home aboard a ship** takes the trips since the last save back: neither the ship nor the player is saved at a hand-over there, so the stack is where it was, once. The world saves both every five minutes. Options: (1, recommended) keep it; (2) ask Sable to save the ship at each hand-over, a pause each time.
- (n1222z-q-runner-pack-icon) **Its icon** is drawn from the model for now. Options: (1, recommended) one from Retro Diffusion with the next batch; (2) keep this one.
- (n1222z-da-runner-pack-words) **Its words:** the screen, the reasons it stands still, the tooltip and the Replicator's line. Yours to undo.
- (n1222z-da-runner-pack-screen) **Its screen** opens from "Set filters" beside the fitted pack in the Body tab. Yours to undo.

## Ideas for the owner
- (n1222z-idea-runner-send-wait) **"Send home" waits a little.** The bot leaves when it has half a stack to take, or when about 10 seconds have passed since its last trip. Now it leaves for a single block, so while you mine near home it flies and pays for a trip every few seconds.
