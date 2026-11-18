package com.voidreclaimer.api.link;

import java.util.function.Predicate;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.entity.BlockEntity;

/**
 * What a menu opened from afar keeps: where its machine is, and what the network last said of it, read once a second. A
 * {@link FarScreenMenu} gets one from {@link FarScreenMenu#opening} on the server and {@link FarScreenMenu#read} on the client, and
 * from nowhere else: an addon keeps the one it is given and does not implement this.
 */
public interface FarScreenCheck {
    /**
     * For the menu's {@code stillValid}: whether it stays open. On the server, while the machine's block is loaded and still
     * {@code there} (the block entity the menu was made for, not removed) and the network reached it when last read; reading it also
     * keeps the machine's chunk loaded. {@code there} is asked only of a block entity that is there, never of null. On the client,
     * always.
     */
    boolean stillValid(Player player, Predicate<BlockEntity> there);
}
