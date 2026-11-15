## The reprice's fork: the Replicator screen and JEI show both prices
The owner's answer of 2026-11-15 on the Running page (`t14-components-fork`): "One row with two prices (recommended)", the second PR: the screen and JEI (the format and the server's choice are `docs/progress/replicator-two-prices.md`).

**The Replicator screen** asks `ReplicatorPrices.choose` for the price the server will take (`ReplicatorScreen.pricing`, `priced`), so the three agree: the list row draws that price's dust, the Replicate button and key work when that price can be paid, and the reason under the recipe (`WhyNot`) is about it. When the body pays the dust alone for a recipe that has components, the detail pane says so in one dim line ("Dust alone, or less dust with these:") and draws the components' counts dim instead of red, so a body that holds none is not told it lacks what it did not mean to use. The narrator reads the same price as the row.

**JEI** (`ReplicatorJeiCategory`, `DustCostRow`): a recipe with two prices shows the first price (with the items, the slots below it) and, under it, "or" and the dust alone, each with the kind's icon and name and amount in its tooltip as the first has (`DustCostRow.draw`, `costAt` and `tooltip` take the row's top and the first icon's left); a recipe with one price looks as before. The category is 14 pixels taller for the line.

Lang: `replicator.void_reclaimer.two_prices`, `jei.void_reclaimer.or`.

Checks: a client run (`client-test`) of the Replicator screen and a JEI page, with and without components.
