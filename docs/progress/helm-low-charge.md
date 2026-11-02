## The Helm warns before a ship runs dry: done
- RCS Jets stay as they are, as the owner chose: a ship needs a power source. The Helm's ENERGY and FUEL rows now turn amber and say LOW under a quarter full (`helmLowSupply` in the client config), and red at empty as before.
- **Tests:** `PilotHudLayerTest`. **Seen in a client:** at a `helmLowSupply` of 1.0 the rows read LOW FUEL and LOW ENERGY 8.6k/12k FE in amber.
