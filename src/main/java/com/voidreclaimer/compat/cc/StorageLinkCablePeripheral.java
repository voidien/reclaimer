package com.voidreclaimer.compat.cc;

import com.voidreclaimer.Config;
import com.voidreclaimer.fabricator.StorageLinks;
import dan200.computercraft.api.lua.LuaFunction;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.items.IItemHandler;

/**
 * Storage Link Cable (CC: Tweaked): a plain block with no block entity and no power, so it is attached through CC's block capability like
 * the Sky Sensor. Read-only: the run of cables it is in, the containers touching the run and the Fabricators and Blueprint Printers the run
 * ends at, as {@link StorageLinks#reach} finds them, each place as an offset from this cable (a block on a vessel has coordinates millions
 * of blocks off the world's, so a script is told where things are from here, not where).
 */
public final class StorageLinkCablePeripheral extends SpawnTravelPeripherals.AtBlock {
    public StorageLinkCablePeripheral(Level level, BlockPos pos) {
        super(level, pos, "storage_link_cable");
    }

    /**
     * The run this cable is in: {@code cables} (how many, at most {@code limit}), {@code truncated} (true when the run goes on past the
     * limit and the far cables are left out), {@code linking} (false while {@code fabricator.storageLinks} is off, when no Fabricator counts
     * any of this), {@code storage} (each container touching the run: {@code block}, {@code dx}, {@code dy}, {@code dz} from this cable, and
     * {@code slots}; a double chest is two entries) and {@code readers} (each Fabricator or Blueprint Printer touching the run: {@code block},
     * {@code dx}, {@code dy}, {@code dz}), nearest cable first.
     */
    @LuaFunction(mainThread = true)
    public final Map<String, Object> getNetwork() {
        StorageLinks.Reach reach = StorageLinks.reach(level, pos);
        Map<String, Object> table = new HashMap<>();
        table.put("cables", reach.cables().cables().size());
        table.put("limit", Config.FABRICATOR_CABLE_BLOCKS.get());
        table.put("truncated", reach.cables().truncated());
        table.put("linking", Config.FABRICATOR_STORAGE.get());
        List<Map<String, Object>> storage = new ArrayList<>();
        for (BlockPos at : reach.storage()) {
            Map<String, Object> entry = place(at);
            IItemHandler handler = level.getCapability(Capabilities.ItemHandler.BLOCK, at, null);
            entry.put("slots", handler == null ? 0 : handler.getSlots());
            storage.add(entry);
        }
        List<Map<String, Object>> readers = new ArrayList<>();
        for (BlockPos at : reach.readers()) {
            readers.add(place(at));
        }
        table.put("storage", storage);
        table.put("readers", readers);
        return table;
    }

    /** A block of the run's surroundings: its id and its offset from this cable. */
    private Map<String, Object> place(BlockPos at) {
        Map<String, Object> entry = new HashMap<>();
        entry.put("block", BuiltInRegistries.BLOCK.getKey(level.getBlockState(at).getBlock()).toString());
        entry.put("dx", at.getX() - pos.getX());
        entry.put("dy", at.getY() - pos.getY());
        entry.put("dz", at.getZ() - pos.getZ());
        return entry;
    }
}
