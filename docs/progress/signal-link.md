## 2026-12-25: a flat redstone link for hulls (`signal-link`)
The owner's briefing answer of 2026-12-25: "More futuristic redstone links".
- **Hull Redstone Link:** a flat plate for any face of a hull, with two item slots and cyan lines that light with its signal. It is on Create's own network, so it works with Create's Redstone Links and Linked Controllers on the same two items.
- An empty hand beside the slots switches it between sending and receiving; Create's wrench turns it.
- A receiver notices within a second when a vessel flies out of reach or back, which Create's own link does not.
- Computers: read and send a signal, switch it over, and change its two items by name (`isReceiver`, `setReceiver`, `getSignal`, `send`, `getFrequency`, `setFrequency`).
- An item of a gone mod in a slot is kept as saved, and the link stays silent until the slot is set again.
- No far screen (it has no screen). Its price is a placeholder.
- **Fixed after the review (2026-12-25):** a receiver that looked round had Create's network tell every receiver near it what it heard itself, so a vessel far from a sender could put out the links of a base between them. It only reads the network now.
- **Tests:** `HullLinkGameTests` (Create's network, reach, a receiver out of reach beside one in reach, a kept item, from a vessel), `CCPeripheralGameTests.theHullLinkIsAPeripheral`.
- Client look: 2026-12-25, links with an iron ingot and redstone in their slots, sending and receiving, upright, across and in a floor; an empty hand switched one over ("Sends the redstone signal beside it"), and the one that got its signal went dark.

## Decisions pending (for the owner)
- (n1225q-link-network) **Whose links does it talk to?** Create's too, on the same two items (default), or only other Hull Redstone Links.
- (n1225q-link-switch) **How is it switched between sending and receiving?** An empty hand beside the slots (default), or the wrench as Create's, and then nothing turns it.
- (n1225q-link-computer) **May a computer change its two items?** Yes, by name and for free (default), or a hand only.
- (n1225q-link-price) **What does it cost?** What an Airlock Panel costs in the replicator, or a Create Redstone Link and a hull plate by hand (default), or dearer.
