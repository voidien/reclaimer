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

/**
 * A wreck's dim beacon, seen from far beyond the render distance. Every few seconds each body is told which wrecks in range still blink,
 * worked out from the field, so nothing has to be loaded. A wreck goes dark when its core is out, or for one with no core, when a locker is opened.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID)
public final class RelicBeacons {
    private static final int EVERY_TICKS = 60;
    private static final int MOST_SHOWN = 8;
    /** A block further than this from a region's wreck is no part of it. */
    private static final int WRECK_REACH = 190;

    private RelicBeacons() {}

    /** The wrecks of {@code level} that still blink within the beacon range of {@code from}, nearest first. */
    public static List<BlockPos> lit(ServerLevel level, BlockPos from) {
        RelicField field = Relics.fieldOf(level);
        if (field == null) {
            return List.of();
        }
        RelicsCleared cleared = level.getData(ModAttachments.RELICS_CLEARED);
        List<Relics.Entry> designs = Relics.designs(level.registryAccess());
        return field.near(from.getX(), from.getZ(), Config.RELIC_BEACON_RANGE.get()).stream()
                .filter(spot -> !cleared.has(spot.regionX(), spot.regionZ()) && Relics.designOf(spot, field.distance(spot.at()), designs) != null)
                .limit(MOST_SHOWN).map(RelicField.Spot::at).toList();
    }

    /** The wreck {@code pos} is part of, or null. */
    @Nullable
    private static RelicField.Spot wreckAt(RelicField field, BlockPos pos) {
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

    /** A locker at {@code pos} has been looked in: if its wreck has no core, that was the last of what it had to show for itself. */
    public static void lockerOpened(ServerLevel level, BlockPos pos) {
        RelicField field = Relics.fieldOf(level);
        RelicField.Spot spot = field == null ? null : wreckAt(field, pos);
        Relics.Entry entry = spot == null ? null : Relics.designOf(spot, field.distance(spot.at()), Relics.designs(level.registryAccess()));
        if (entry != null && !entry.design().palette().containsKey(RelicShape.CORE)) {
            level.setData(ModAttachments.RELICS_CLEARED, level.getData(ModAttachments.RELICS_CLEARED).with(spot.regionX(), spot.regionZ()));
        }
    }

    @SubscribeEvent
    static void onServerTick(ServerTickEvent.Post event) {
        if (event.getServer().getTickCount() % EVERY_TICKS == 0) {
            for (ServerPlayer player : event.getServer().getPlayerList().getPlayers()) {
                PacketDistributor.sendToPlayer(player, new RelicBeaconsPayload(lit(player.serverLevel(), player.blockPosition())));
            }
        }
    }
}
