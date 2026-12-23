package com.voidreclaimer.relic;

import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.relic.RelicShape;
import com.voidreclaimer.network.RelicBeaconsPayload;
import com.voidreclaimer.registry.ModAttachments;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.resources.ResourceKey;

/**
 * A wreck's dim beacon, seen from far beyond the render distance. Every few seconds each body is told which wrecks in range still blink,
 * worked out from the field, so nothing has to be loaded. A wreck goes dark when its core is out, or for one with no core, when a locker is opened.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID)
public final class RelicBeacons {
    private static final int EVERY_TICKS = 60;
    private static final int MOST_SHOWN = 8;
    /** A block further than this from a region's wreck is no part of it. */
    static final int WRECK_REACH = 190;

    private RelicBeacons() {}

    /** A wreck that still blinks, and the kind of signal it sends ({@link com.voidreclaimer.api.relic.RelicSignal}). */
    public record Beacon(BlockPos at, net.minecraft.resources.ResourceLocation signal) {}

    /** The wrecks of {@code level} that still blink within the beacon range of {@code from}, nearest first. */
    public static List<BlockPos> lit(ServerLevel level, BlockPos from) {
        return beacons(level, from).stream().map(Beacon::at).toList();
    }

    /** The beacons of {@code level} that still blink within the beacon range of {@code from}, nearest first, with their signals. */
    public static List<Beacon> beacons(ServerLevel level, BlockPos from) {
        RelicField field = Relics.fieldOf(level);
        if (field == null) {
            return List.of();
        }
        RelicsCleared cleared = level.getData(ModAttachments.RELICS_CLEARED);
        List<Relics.Entry> designs = Relics.designs(level);
        List<Beacon> found = new java.util.ArrayList<>();
        for (RelicField.Spot spot : field.near(from.getX(), from.getZ(), Config.RELIC_BEACON_RANGE.get())) {
            Relics.Entry entry = cleared.has(spot.regionX(), spot.regionZ()) ? null : Relics.designOf(spot, field.distance(spot.at()), designs);
            if (entry != null) {
                found.add(new Beacon(spot.at(), entry.design().signal()));
                if (found.size() == MOST_SHOWN) {
                    break;
                }
            }
        }
        return found;
    }

    /** The wreck {@code pos} is part of, or null. */
    @Nullable
    static RelicField.Spot wreckAt(RelicField field, BlockPos pos) {
        RelicField.Spot spot = field.in(field.regionOf(pos.getX()), field.regionOf(pos.getZ()));
        return spot == null || Math.abs(spot.at().getX() - pos.getX()) > WRECK_REACH || Math.abs(spot.at().getZ() - pos.getZ()) > WRECK_REACH ? null : spot;
    }

    /** The wreck {@code pos} is part of has given up its core. */
    public static void coreTaken(ServerLevel level, BlockPos pos) {
        RelicField field = Relics.fieldOf(level);
        RelicField.Spot spot = field == null ? null : wreckAt(field, pos);
        if (spot != null) {
            level.setData(ModAttachments.RELICS_CLEARED, level.getData(ModAttachments.RELICS_CLEARED).with(spot.regionX(), spot.regionZ()));
        }
    }

    /**
     * A locker at {@code pos} holding loot table {@code table} has been looked in: if its wreck has no core, that was the last of what it
     * had to show for itself. Only a locker of that wreck's own (its design's loot, prize, or crawlspace's or locked room's cache): a derelict satellite come
     * down beside a small wreck has its own table and leaves the wreck lit (derelict-locker-darkens-near-wreck).
     */
    public static void lockerOpened(ServerLevel level, BlockPos pos, ResourceKey<LootTable> table) {
        RelicField field = Relics.fieldOf(level);
        RelicField.Spot spot = field == null ? null : wreckAt(field, pos);
        Relics.Entry entry = spot == null ? null : Relics.designOf(spot, field.distance(spot.at()), Relics.designs(level));
        if (entry != null && !entry.design().palette().containsKey(RelicShape.CORE) && ownTable(entry.design(), table)) {
            level.setData(ModAttachments.RELICS_CLEARED, level.getData(ModAttachments.RELICS_CLEARED).with(spot.regionX(), spot.regionZ()));
        }
    }

    /** Whether {@code table} is one {@code design} puts in its lockers. */
    private static boolean ownTable(com.voidreclaimer.api.relic.RelicDesign design, ResourceKey<LootTable> table) {
        return table.equals(design.loot()) || design.prize().filter(table::equals).isPresent() || design.crawlspace().filter(table::equals).isPresent()
                || design.lockedRoom().filter(table::equals).isPresent();
    }

    @SubscribeEvent
    static void onServerTick(ServerTickEvent.Post event) {
        if (event.getServer().getTickCount() % EVERY_TICKS == 0) {
            for (ServerPlayer player : event.getServer().getPlayerList().getPlayers()) {
                PacketDistributor.sendToPlayer(player, new RelicBeaconsPayload(beacons(player.serverLevel(), player.blockPosition())));
            }
        }
    }
}
