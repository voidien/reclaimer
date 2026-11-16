## 2026-11-16: a Shift-click on Replicate pays dust alone
The owner answered the Running page's row `n1115e-reprice-component-wins` ("The price with components is paid whenever the body can pay it") as recommended: "A held Shift on Replicate pays dust alone". Before it, a recipe with two prices took the cheaper one the body could pay, so a body that held a rare part (a superconductor saved from a Huge asteroid) spent it on an Ion Drive it could have paid for in dust.

- **Server** (`Replicator.queueDustAlone`, `ReplicatorPrices.dustAlone`): for a recipe that has a dust-only price, queues it at that price whatever the body holds: the items are never looked at, so they stay. A body short of the dust alone is refused (`NOT_ENOUGH_DUST`), though it could have paid the component price: Shift is "keep my parts", not "pay what you can". A recipe with one price has no dust alone, and Shift on it is a plain Replicate.
- **Network** (`ReplicatorActionPayload.Action.QUEUE_DUST_ONLY`, `queueDustOnly(recipe)`): a new action at the end of the enum, so the ids of the others stay. The server decides everything from the recipe id, as it does for `QUEUE`; the client asks, never says what it pays.
- **Screen** (`ReplicatorScreen`): Replicate sends the new action while Shift is held (the button and the key), and the screen prices the recipe at the dust alone while it is held, so the cost row, the "can't queue" reason and the Replicate button's enabled state all show what the click will pay. A recipe whose price is the components shows a dim line, "Shift-click Replicate to pay dust alone." (`replicator.void_reclaimer.shift_dust`; the text names the GUI's own modifier, as `BoundKeysInTextTest` asks). The assembly view's own Replicate buttons (`BodyPanel`) are unchanged.
- **Tests:** `ReplicatorPricesTest` (a recipe with two prices has a dust alone that takes no items; one with one price has none); `ComponentGameTests.aHeldShiftPaysTheDustAloneAndKeepsTheComponents` (through the real payload: Shift takes 30 Metallic and keeps the 2 iron where a plain Replicate takes the iron and 10; short of the 30 it is refused with the iron untouched; one price queues as a plain Replicate).

## Known issues
- The Shift line takes one of the detail box's lines from the description when a recipe has two prices and the body pays the components: a description of the longest length loses its last line. It has not been looked at in the client.

## Decisions pending (for the owner)
- **A Shift on a recipe with two prices that the body cannot afford in dust is refused, though it could have paid the components.** I took this alone, as the owner's words are "pays dust alone". The alternative is to fall back to the component price. Default: as built, so a held Shift never spends a part.

## Ideas for the owner
- The same Shift could keep a part in the Fabricator's Keep panel: a held Shift on a Fabricator order might skip the stored components. Not built; nothing asks for it.
