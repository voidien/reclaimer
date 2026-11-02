## Two relic tests shared a wreck
- CI went red at #462: `breakingACorePutsItsWreckOut` wrote and cleared a block near the wreck that `aFreshChunkHoldsItsWreck` reads block for block. The new design pick put an ark there, with a block in that cell, and on CI's timing the two met. A test that writes near its wreck now has a row of regions of its own. No game code changed.
