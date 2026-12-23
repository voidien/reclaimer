package com.voidreclaimer.relic;

import com.voidreclaimer.api.event.WreckWokenEvent;
import com.voidreclaimer.registry.ModAttachments;
import java.util.List;
import java.util.function.Predicate;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.chunk.LevelChunk;
import net.neoforged.neoforge.common.NeoForge;

/**
 * Waking a wreck (wreck-locked-room): once for good, and the doors of its {@link LockedRoom} open. Which wrecks are awake is saved on the
 * level ({@link WrecksAwake}); a wreck is its region's, so a graveyard's hulls wake together. No chunk is ever loaded for it: a door in one
 * that is not loaded opens as it loads ({@link WreckDoorBlockEntity}). On the server thread.
 */
public final class WreckWake {
    private WreckWake() {}

    /**
     * @param wreck the wreck that was there, or null if none was, and then nothing happened
     * @param first whether this call woke it; false if it was awake already, and then nothing happened
     * @param doors how many doors opened, in the chunks loaded now
     */
    public record Wake(@Nullable Relics.Entry wreck, boolean first, int doors) {}

    /** Wakes the wreck that {@code pos} is at, by the same reach as its beacon's ({@link RelicBeacons#wreckAt}). */
    public static Wake wake(ServerLevel level, BlockPos pos) {
        RelicField field = Relics.fieldOf(level);
        RelicField.Spot spot = field == null ? null : RelicBeacons.wreckAt(field, pos);
        Relics.Entry entry = spot == null ? null : Relics.designOf(spot, field.distance(spot.at()), Relics.designs(level));
        if (entry == null) {
            return new Wake(null, false, 0);
        }
        WrecksAwake awake = level.getData(ModAttachments.WRECKS_AWAKE);
        if (awake.has(spot.regionX(), spot.regionZ())) {
            return new Wake(entry, false, 0);
        }
        // Saved first: a door that opens and is lost with a crash opens again as it loads.
        level.setData(ModAttachments.WRECKS_AWAKE, awake.with(spot.regionX(), spot.regionZ()));
        int doors = openDoors(level, spot.at(), RelicBeacons.WRECK_REACH, door -> spot.equals(RelicBeacons.wreckAt(field, door)));
        WokenLights.hang(level, spot, entry);
        NeoForge.EVENT_BUS.post(new WreckWokenEvent(level, spot.at(), entry.id()));
        return new Wake(entry, true, doors);
    }

    /** Whether {@code pos} is at a wreck that has been woken. */
    public static boolean awake(ServerLevel level, BlockPos pos) {
        WrecksAwake awake = level.getData(ModAttachments.WRECKS_AWAKE);
        if (awake.regions().isEmpty()) {
            return false;
        }
        RelicField field = Relics.fieldOf(level);
        return field != null && awake.has(field.regionOf(pos.getX()), field.regionOf(pos.getZ())) && RelicBeacons.wreckAt(field, pos) != null;
    }

    /**
     * Opens the wreck doors that {@code which} takes in the loaded chunks within {@code reach} blocks of {@code centre} across the plane.
     *
     * @return how many opened, a door of two blocks as one
     */
    public static int openDoors(ServerLevel level, BlockPos centre, int reach, Predicate<BlockPos> which) {
        int opened = 0;
        for (int x = (centre.getX() - reach) >> 4; x <= (centre.getX() + reach) >> 4; x++) {
            for (int z = (centre.getZ() - reach) >> 4; z <= (centre.getZ() + reach) >> 4; z++) {
                LevelChunk chunk = level.getChunkSource().getChunkNow(x, z);
                if (chunk == null) {
                    continue;
                }
                List<BlockPos> doors = chunk.getBlockEntities().entrySet().stream().filter(entry -> entry.getValue() instanceof WreckDoorBlockEntity)
                        .map(java.util.Map.Entry::getKey).filter(which).toList();
                for (BlockPos door : doors) {
                    opened += WreckDoorBlock.open(level, door, true) ? 1 : 0;
                }
            }
        }
        return opened;
    }
}
