package com.voidreclaimer.api.body;

import com.voidreclaimer.api.relic.ArtifactStat;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;

/**
 * What a tool module does. Tool modules are items with the {@code void_reclaimer:tool_module} component naming an
 * entry of the code registry {@code void_reclaimer:tool_module_type}. The active tool module (picked on the module
 * wheel) works whenever the main hand is empty.
 */
public interface ToolModuleType {
    /**
     * Right-click with an empty hand (server side; {@link com.voidreclaimer.api.event.ModuleUseEvent} has already
     * passed). {@code onBlock} is true when the player is looking at a block within reach: on a fast ship, the block
     * its client aimed at, which the server's own look can miss (the packet arrives ticks later and the ship has moved on).
     *
     * @return whether the module acted
     */
    default boolean use(ServerPlayer player, ItemStack module, boolean onBlock) {
        return false;
    }

    /**
     * As {@link #use(ServerPlayer, ItemStack, boolean)}, with whether the player is holding sneak. Thruster flight
     * clears the vanilla sneak flag (Shift is "thrust down"), so the client reports its sneak key; read this, not
     * {@code player.isShiftKeyDown()}. Defaults to the three-argument method.
     */
    default boolean use(ServerPlayer player, ItemStack module, boolean onBlock, boolean sneak) {
        return use(player, module, onBlock);
    }

    /**
     * Whether a plain right-click with an empty hand on {@code state} is this tool's and not the block's (both sides: the client asks
     * before it sends the use, and a block with a use of its own then does not get the click). The Matter Harvester takes a log it can
     * strip. Without it, a tool is used on a block only with sneak held.
     */
    default boolean takesPlainUse(Player player, ItemStack module, BlockPos pos, BlockState state) {
        return false;
    }

    /** How much each use wears its section, as a share of the usual. */
    default float wear() {
        return 1f;
    }

    /** Whether {@code stat} means anything on this tool: an artifact's traits only roll on stats that do. */
    default boolean takes(ArtifactStat stat) {
        return true;
    }

    /**
     * Whether this tool works on its own while it is the active tool, with no key held (the Tractor Beam draws loose items in). With the main
     * hand busy it does nothing at all then, and the HUD says so as soon as it is chosen ("EMPTY HAND NEEDED"), not only while the mining key is
     * down, which a tool that works with no key never gets pressed. Its empty hand is also never filled by an item picked up or given, even
     * when it is the only slot free ({@code InventoryLock.keepsHandEmpty}): the item stays out and "PACK FULL" shows.
     */
    default boolean worksOnItsOwn() {
        return false;
    }

    /**
     * Whether this tool cuts heavy parts free: the blocks in {@code #void_reclaimer:heavy_salvage}, which no other tool, and no hand, breaks
     * ({@code salvage/HeavySalvage}). The Heavy Salvage Tool's does.
     */
    default boolean cutsHeavyParts() {
        return false;
    }

    /** Whether this tool breaks asteroid ore free, so it drops; any other tool grinds ore to dust. */
    default boolean takesOreWhole() {
        return false;
    }

    /**
     * Whether this tool grinds asteroid rock to dust as our Mechanical Drill and Mining Laser do (n1201a-x-addon-drill): plain rock is
     * removed and refunds a little dust of its kind, where another tool lets it drop whole.
     * Ore is ground by any tool that does not take it whole ({@link #takesOreWhole}). A tool that grinds can dig asteroid rock.
     */
    default boolean grindsRock() {
        return false;
    }

    /**
     * The energy this tool spends for each block of asteroid rock it breaks (n1201a-x-addon-drill). {@code drillEnergy} is the
     * Mechanical Drill's, the config {@code asteroids.drillEnergy}, and the default keeps it; the Mining Laser returns its own. A value
     * below 0, or NaN, is taken as 0: the break costs nothing.
     */
    default float energyPerBreak(float drillEnergy) {
        return drillEnergy;
    }

    /** Mining speed while this module is active and the hand is empty; return {@code speed} to leave it unchanged. */
    default float breakSpeed(Player player, ItemStack module, BlockState state, float speed) {
        return speed;
    }
}
