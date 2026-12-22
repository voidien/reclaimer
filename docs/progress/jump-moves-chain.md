## 2026-12-22: A jump takes along every hull joined to the vessel (`jump-moves-chain`)
- A Jump Drive's jump moved one hull and left what a swivel bearing, a rope, a spring or a docking connector joined to it, with the joint stretched over the whole way (seen in a GameTest: the roped hull 542 blocks behind and dragged at 200 blocks a second, the docked pair gone within a second). It now moves the whole chain in one go, each hull turned and moving as it was (the owner's yes, row `n1221j-q-jump-joined-hulls`; `ship/jump/JoinedHulls`, from Sable's `getConnectedChain`). A rope is taken out of the physics, moved point by point and put back; it starts at rest there, which cost two small decks 1.2 of their 58 blocks a second.
- The landing room fits the whole chain and its ropes, and every hull arrives out of a black hole's pull. The far end is held as far as the chain reaches, up to 8 chunks each way.
- What refused the vessel refuses it for any hull of the chain: a clamp, a tug, a Repair Bay, a spool, a pull, an orbit catch-up. The price, the drives and the range stay the vessel's own.
- New refusal `tied` (`JumpRefusal.TIED`): a joint aboard that ends on a block of the world, or on a hull not loaded, can't come along, so the jump is refused with a line of its own.
- What floats round a joined hull rides along. `debug shipjump` moves the chain too.
- The known issue `jump-leaves-joined-hulls` is closed.
@@TESTS@@
- Not seen in a client: the jump list's short reason (`tied to something fixed`) and the refusal's line on the action bar were not looked at, nor how a rope or a turret looks as it arrives.
- Left: a hull joined by a Create sticker or a launched plunger is not in Sable's chain and is still left behind (known issue `jump-leaves-stuck-hulls`).
- Left: the orbit catch-up still moves one hull of a roped or sprung pair alone (known issue `catchup-leaves-roped-hulls`).
- Left: a chain that reaches past about 110 blocks from its vessel's middle finds no loaded room at the far end and is refused as `no_clear_spot`.

## Decisions pending (for the owner)
- (n1222z-q-jump-chain-price) A jump's price counts only the vessel's own mass, so a light tug with a Jump Drive takes a heavy docked barge along for its own small price. Default taken: the vessel's own, as told. The other choice: the mass of the whole chain.
- (n1222z-q-jump-takes-docked-station) A station or another player's vessel docked by a docking connector is taken along by the jump like any joined hull. Default taken: it goes, as the approved rule says "the whole chain". The other choice: refuse while a station is in the chain.
- (n1222z-q-jump-tied-refusal) A jump is refused while a joint ends on a block of the world or on a hull not loaded, with its own line ("Jump refused: a bearing, rope, spring or connector ties this vessel to something that can't come along") and the reason `tied` for computers. Default taken: refuse. The other choice: let the joint break and jump.
- (n1222z-da-jump-far-chunks) The far end of a long vessel's or chain's jump is held up to 8 chunks each way instead of the config's 3. Default taken: as far as it reaches. The other choice: always the config's number, and a long chain is refused.
