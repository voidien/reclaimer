## 2026-12-25: Debug: a command sets down one filled drifting Railgun Crate (`crate-debug`)
The owner's "Build it" of 2026-12-25 on the board (`q-e2vzy`).
- `/void_reclaimer debug crates make [item] [stacks] [pos]`, beside `debug crates`: the crate's name and look can be checked without firing a railgun. It is made by the call a crate knocked off course is made by (`railgun/CargoCrate.make`), and needs the permission every debug command needs.
- Defaults taken: one stack of iron ingots; 4 blocks ahead; it drifts at 0.4 blocks a second the way you look (a knocked one goes about 1), slow enough to look at; it belongs to whoever ran the command.
- Test: `CargoCrateGameTests.theDebugCommandMakesAFilledCrate`.
- Seen to fail: 5 of 5 faults caught (`tools/fault.py`), each for its own reason: one stack for two, no permission asked, no drift, the wrong place, the old name.
- Not seen in a client: the crate the command makes.
