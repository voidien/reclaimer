package com.voidreclaimer.debug;

import com.voidreclaimer.monolith.MonolithBlockEntity;
import com.voidreclaimer.monolith.MonolithList;
import com.voidreclaimer.monolith.Monoliths;
import com.voidreclaimer.monolith.Village;
import com.voidreclaimer.earth.Sectors;
import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

/** A sector's Data Monolith and village, for {@code /void_reclaimer debug village}: what it is doing and when it next will, and ways to hurry it. */
public final class VillageReadout {
    private VillageReadout() {}

    /** The Monolith of the sector {@code pos} is in, if its chunk is there. */
    @Nullable
    public static MonolithBlockEntity monolith(ServerLevel level, BlockPos pos) {
        return Monoliths.in(level, Sectors.at(pos.getX(), pos.getZ())).map(MonolithList.Entry::pos).filter(level::isLoaded)
                .map(level::getBlockEntity).filter(MonolithBlockEntity.class::isInstance).map(MonolithBlockEntity.class::cast).orElse(null);
    }

    public static List<String> lines(ServerLevel level, MonolithBlockEntity monolith) {
        long now = level.getGameTime();
        Village village = monolith.village();
        List<String> lines = new ArrayList<>();
        lines.add("Monolith at " + monolith.getBlockPos().toShortString() + ", sector " + monolith.sector() + ": "
                + (monolith.raised() ? (monolith.isLit() ? "raised, lit" : "raised, dark") : Monoliths.left(level, monolith.getBlockPos()).size() + " blocks left to fill"));
        if (!monolith.raised()) {
            List<BlockPos> blocked = Monoliths.blocked(level, monolith.getBlockPos(), monolith.shapeKey());
            lines.add(blocked.size() + " cells have something in the way" + (blocked.isEmpty() ? "" : ", such as " + blocked.stream().limit(5).map(BlockPos::toShortString).toList()));
        }
        lines.add("Power " + monolith.storedEnergy() + " of " + monolith.energyCapacity() + " FE, trust " + monolith.trust());
        lines.add("Houses " + village.finished() + " finished of " + village.houses().size() + " begun, " + monolith.housesAllowed() + " allowed, next in " + Math.max(0L, village.nextHouseAt() - now) + " ticks");
        lines.add("Villagers " + monolith.villagers() + " at the last look, " + village.arrivals() + " have come" + (village.replaceAt() == 0L ? "" : ", another in " + Math.max(0L, village.replaceAt() - now) + " ticks"));
        lines.add("Next tribute in " + Math.max(0L, village.nextTributeAt() - now) + " ticks");
        var archive = com.voidreclaimer.relic.Archives.of(level.getServer());
        lines.add("Archive: " + archive.total() + " of " + com.voidreclaimer.relic.Archives.logs(level.registryAccess()).size() + " logs " + archive.decoded() + ", "
                + com.voidreclaimer.relic.Archives.state(level, monolith) + (monolith.decodedAt() == 0L ? "" : ", done in " + Math.max(0L, monolith.decodedAt() - now) + " ticks"));
        return lines;
    }

    /** Fills what is left of the shape, as the Nanite Swarm would, so a Monolith rises within a second. */
    public static int raise(ServerLevel level, MonolithBlockEntity monolith) {
        List<BlockPos> left = Monoliths.left(level, monolith.getBlockPos());
        var stone = Monoliths.fill(Monoliths.shape(level)).defaultBlockState();
        left.forEach(cell -> level.setBlock(monolith.getBlockPos().offset(cell), stone, 3));
        return left.size();
    }

    /** Makes the next house, the next tribute and any waiting villager due now. */
    public static void hurry(ServerLevel level, MonolithBlockEntity monolith) {
        long now = level.getGameTime();
        Village village = monolith.village().nextAt(now).tributeAt(now);
        monolith.setVillage(village.replaceAt() == 0L ? village : village.replacingAt(now));
        if (monolith.decodedAt() != 0L) {
            monolith.setDecodedAt(now);
        }
    }

    /** Fills the buffer, for a look without a generator. */
    public static void power(MonolithBlockEntity monolith) {
        monolith.energy().receiveEnergy(monolith.energyCapacity(), false);
    }
}
