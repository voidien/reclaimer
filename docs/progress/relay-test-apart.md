## 2026-12-23: the far relays test stands out of the other relay tests' reach (`relay-test-apart`)
- `relaysOnShipsNotLoadedGiveHeadersAloneAtMostEightAndLoadNothing` failed once in a full check: "7 far grids, not 8". A test of the same batch lights a relay on a ship 1,000 blocks away, well within a relay's 2,048, and when it was lit at that moment its ship took one of the eight places. The test stands 60,000 blocks away from it now.
- Tests only: nothing in the game changed. The failure itself, with that ship named in the list, is what it was seen to fail by.
