package com.voidreclaimer.api.link;

import javax.annotation.Nullable;
import net.minecraft.network.chat.Component;
import net.minecraft.world.MenuProvider;

/**
 * A block entity whose screen a player may open from afar, over the network (far machine screens, {@code docs/design/plans.md}). Its
 * block must also be in {@code #void_reclaimer:far_screens}, and the menu it makes a {@link FarScreenMenu}. A screen opened from afar is
 * controls only: no item goes to or from the player's body. Our seven machines with screens are hosts; an addon's block entity opts in
 * the same way.
 */
public interface FarScreenHost extends MenuProvider {
    /** Why its screen can't open now, as a right-click at the block would say it, or null when it can. */
    @Nullable
    default Component farRefusal() {
        return null;
    }
}
