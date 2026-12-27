package com.voidreclaimer.compat.functions;

import com.voidreclaimer.api.control.NamedBlock;
import com.voidreclaimer.control.BlockNames;
import dan200.computercraft.api.lua.LuaFunction;
import net.minecraft.world.level.block.entity.BlockEntity;

/**
 * A block's name through the one path every rename takes ({@link BlockNames}), for a CC: Tweaked computer: bound to {@link NamedBlock}
 * only (our stations and Backup Core, and an addon's block that owns its name), never to block entities at large, which would put a
 * peripheral on every block of the game.
 */
public class BlockLabelFunctions {
    /** The block's name. */
    @LuaFunction(mainThread = true)
    public final String getLabel(NamedBlock block) {
        return BlockNames.name((BlockEntity) block);
    }
}
