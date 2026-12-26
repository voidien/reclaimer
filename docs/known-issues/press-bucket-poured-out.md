area: Machines and materials

A Dust Bucket used on a Powered Press whose tank has no room for all of it is poured out beside the press as a dust block: `FluidUtil.interactWithFluidHandler` moves nothing, `PoweredPressBlock.useItemOn` lets the click fall through, and the bucket then does what it does on any block. The Recycler does it while another item is in its slot. The Greenhouse has the same fall-through with a bucket of water. A sealed click would fix both: hold the click when the item in the hand carries a fluid the tank takes. (found by the review of `powered-press`, 2026-12-25)
