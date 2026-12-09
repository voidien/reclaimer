## Machines: each satellite past 51 adds solar and reach (2026-12-08, swarm-bonus-past-51)

- The owner's answers of 2026-12-06 (rows n1206d-swarm-past-51 and n1206f-swarm-bonus-numbers): at 500 live satellites, +25% solar and +16,384 blocks of reach, rising evenly from 51. `DysonTiers.swarmBonus(live)` is 0 at 51 and below and 1 at 500 and above, by the live count, so it falls as satellites wear out (satellite-wear) while the tier stays.
- Solar: `EnergyRules.solarMultiplier(dysonSolar, tier, swarmSolar)` multiplies a Solar Core's charge, its tiers included, by 1 + `dyson.swarmSolarBonus` (0.25) x the bonus; a body whose cores take no Dyson light gains nothing, as it gains nothing from the tiers. `EnergyTicker` passes the sphere's bonus.
- Reach: every seat and relay reaches `dyson.swarmRangeBonus` (16,384) x the bonus further, on top of the tiers (`SignalMath.seatRange` and `relayRange` with the swarm's blocks; `Signal.swarmBlocks`), a station seat's perk multiplying it too. A link still needs a Relay block (row n1206e-swarm-relays). What reads `Signal.relayRange` (the Cargo Railgun's range, the network map) gains it too; the Jump Drive's least range does not.
- Tests: `SwarmBonusTest` (unit: the curve at 0, 51, 52, 275, 500 and past; worn satellites give none; a Solar Core at tier 2 with 51, 275 and 500 live; no Solar Core, no gain; relay and seat at 51, 275 and 500, with a station's perk); `DysonGameTests.pastFiftyOneTheSwarmAddsSolarAndReach` (a Solar Core charges a quarter more in a tick at 500 than at 51, and a relay reaches 16,384 blocks further).
- Seen to fail (`tools/fault.py`): unit, 5 of 5 (the curve shifted by one satellite; the bonus read from every satellite launched, worn ones too; the solar share dropped; the relay's and the seat's swarm blocks dropped; a first try, 0 below 41 in place of 51, changed nothing, as the clamp to 0 hides it, and was replaced); GameTest, 2 of 2 on `pastFiftyOneTheSwarmAddsSolarAndReach` (`EnergyTicker` passing no swarm share; `Signal.relayRange` dropping the swarm's blocks).
- Not seen in a client: no new text a player reads but the two config options' names.
- Known issues: none.

## Decisions pending (for the owner)

- (n1208j-swarm-solar-how, OPEN) How the +25% solar is applied. Default taken: a Solar Core's whole Dyson-raised charge times 1.25 at 500 (tier 2 with 500 live: 1.5 x 1.25 = 1.875 times its sunlight), and nothing for a body without a Solar Core. Other options: +25% for every body, Solar Core or not; or +0.25 added to the tier multiplier (1.5 + 0.25 = 1.75 at tier 2).
- (n1208j-da-swarm-bonus-jump) The Jump Drive's least range keeps the tiers alone (`JumpMath` calls `relayRange(tier)`): the answer named seats and relays. Implementation; decided alone.
