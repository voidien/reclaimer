## Goggles on the Terraforming Spire
- With goggles on, or in Jade, a Spire says what it is doing (a Genesis Pulse sweeping out, or charging, with how far along), that it is ready, or why it can't start, in a short line of its own for each reason; then its catalysts, Purified Water and Bio-Nutrient Slurry against what a pulse costs. A client is told those amounts, never the slot or tanks themselves.
- `tryStart`'s checks moved into `blocked()`, which starts nothing, so the goggles and a start share one set of rules. The 24 Spire tests pass unchanged.
- Four goggle lines from earlier PRs are shorter: a line over about 52 characters runs off a 720p window at GUI scale 3, as the Spire's first try did with its chat messages.
- `GogglesGameTests.theGogglesReadTheSpire`, fault-checked on the sync. Checked in the client.
