package com.voidreclaimer.compat.cc;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.control.NamedBlock;
import com.voidreclaimer.control.BlockNames;
import dan200.computercraft.api.lua.LuaException;
import dan200.computercraft.api.lua.LuaFunction;
import dan200.computercraft.api.peripheral.GenericPeripheral;
import net.minecraft.world.level.block.entity.BlockEntity;

/**
 * A block's name through the one path every rename takes ({@link BlockNames}), for a CC: Tweaked computer: bound to {@link NamedBlock}
 * only (our stations and Backup Core, and an addon's block that owns its name), never to block entities at large, which would put a
 * peripheral on every block of the game.
 */
public final class BlockLabelPeripheral implements GenericPeripheral {
    @Override
    public String id() {
        return VoidReclaimer.id("block_label").toString();
    }

    /** The block's name. */
    @LuaFunction(mainThread = true)
    public final String getLabel(NamedBlock block) {
        return BlockNames.name((BlockEntity) block);
    }

    /**
     * Renames the block (an empty name restores its default); a name over 32 characters is refused. Returns false when an addon refused it,
     * and always for a Backup Core, which only its owner renames, at its screen ({@code n1205d-block-names-api-q5}).
     */
    @LuaFunction(mainThread = true)
    public final boolean setLabel(NamedBlock block, String name) throws LuaException {
        if (block instanceof com.voidreclaimer.core.BackupCoreBlockEntity) {
            return false;
        }
        if (name.strip().length() > BlockNames.MAX_LENGTH) {
            throw new LuaException("A name is at most " + BlockNames.MAX_LENGTH + " characters");
        }
        return BlockNames.rename((BlockEntity) block, name, null);
    }
}
