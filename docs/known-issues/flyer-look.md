area: Earth (`earth/`, `terraform/`)
status: open
checked: 2026-12-18
reachable: yes

`debug portal why` can say a body is "in the pane ...: sent on alone" when the game never sends it: its pane line (`ShipPortalTravel.whyLines`, the loop over `BlockPos.betweenClosed` of the player's whole box) counts a block the box only touches at its face, while vanilla's `Entity.checkInsideBlocks`, which calls `AtmosphericPortalBlock.entityInside`, shrinks the box by a hair first. Seen in the test client on 2026-12-18 under `scene portal_flyer`: a Mech (box 0.72 wide) pushed below the opening came to rest against the frame's bottom beam at z 19999.64, its box's face flush on the pane's plane at z 20000 and its top 0.15 into the pane's row; it sat there at 0 b/s in deep_space for over a minute while the readout said "in the pane at 29736, 200, 20000: sent on alone". The readout should take the same shrunk box (`getBoundingBox().deflate(1.0E-5)` or vanilla's own 1.0E-7 inset) so it says what the pane will do. Not game logic: a body flush on the plane is not in the portal, and it was not sent, rightly. (`flyer-look`, 2026-12-18)
