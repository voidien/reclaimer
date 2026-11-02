## Data Monolith, part 2: raising it
- Set a Monolith down and a ghost shows what is left to fill. Fill every cell with Monolith Stone, and it rises and starts to run, as the owner chose. The shape is 5 by 5 by 24 and tapers, 455 blocks, in a data file.
- You need 6 logs in the Logs tab to set one, and none are used up.
- **Decided alone:** "it also needs other resources" means Monolith Stone: 16 for 30/20/10/20 dust and a Micro-Alloy Sheet, 15 s, so about 29 sheets a Monolith, a placeholder price. Nothing forces the Swarm: a hand can place the stone too. A raised Monolith stays raised if a stone is taken out.
- **Known limit:** on a ship a Monolith has no sector, so it frees its sector and calls nobody until set down. `/setblock` can put a second one in a sector.
- **Placeholder:** `block/monolith_stone.png`.
- **Seen in a real client:** the ghost tapers as it should, the next layer is the brightest, and it vanished when the last block went in and the Monolith rose. Filling it with the Swarm block by block wasn't tried: `/fill` did it.
