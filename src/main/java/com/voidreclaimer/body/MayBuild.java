package com.voidreclaimer.body;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

/**
 * Whether a player may change a block, by vanilla's own checks: their game mode lets them build (adventure mode does not), and the level
 * lets them change that place (spawn protection on a server, the world border, and whatever a mod that patches {@code mayInteract} adds).
 * One rule for everything that changes a block on a player's behalf: a body's tools ask it before they change one, and a crash before it
 * breaks one (the owner's answer n1201a-g-crash-protect, 2026-11-30): a body's own crash for its player, a ship's crash for the pilots at
 * its Helms ({@code ShipCrash}). No break event is posted for a claim mod; only what vanilla checks here counts.
 */
public final class MayBuild {
    private MayBuild() {}

    /** Whether {@code player} may change the block at {@code pos} in {@code level}. */
    public static boolean at(Player player, Level level, BlockPos pos) {
        return player.mayBuild() && level.mayInteract(player, pos);
    }
}
