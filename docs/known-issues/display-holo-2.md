area: CC: Tweaked

A Holo Projector's scene is sent whole in the block's update on each change, not one change at a time as the world display's `DisplayChange`s are: fine at the default limits, but up to six computers each at `cc.arShapes`' ceiling would make one large update per change. (display-holo, 2026-12-15)
