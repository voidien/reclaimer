## 2026-12-25: JEI shows the Galley Counter as a place to craft (`galley-jei`)
The owner's "Build it" of 2026-12-25 on the board (`q-nd2cj`).
- A crafting recipe in JEI shows the Galley Counter beside the crafting table and the Fabricator, and looking up the counter's uses opens the crafting recipes.
- JEI's "+" (move the items onto the grid) should work on the counter with nothing built. JEI finds its handler by the exact class and type of the client's menu, and the client is told the counter's is a crafting table's, so it has a plain `CraftingMenu`. On the server JEI works on the open menu's slots by number and asks nothing of its class, so `hull/GalleyMenu` being a subclass does not matter. Read in JEI 19.70.0.464, not tried in a game.
- Test: `CraftingPlacesTest` (reads the plugin's source; JEI is not there in a unit test).
- Not seen in a client: the counter in JEI's crafting category, and "+" on its grid.
