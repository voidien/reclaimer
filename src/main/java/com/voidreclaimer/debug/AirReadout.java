package com.voidreclaimer.debug;

import com.voidreclaimer.hull.air.AirVentBlockEntity;
import com.voidreclaimer.hull.air.RoomGas;
import com.voidreclaimer.ship.Ships;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Stream;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.Vec3;

/** The air of the closed rooms nearby, for {@code /void_reclaimer debug air}: a line a room, then a line for each Air Vent's own share of it. Read only: it makes no look of its own. */
public final class AirReadout {
    /** How far round the asker it lists, in blocks. */
    public static final int REACH = 64;

    private AirReadout() {}

    /** The loaded vents within {@link #REACH} of {@code from}, in the world and aboard vessels. */
    public static List<AirVentBlockEntity> vents(ServerLevel level, Vec3 from) {
        List<AirVentBlockEntity> vents = new ArrayList<>();
        BlockPos middle = BlockPos.containing(from);
        for (int x = SectionPos.blockToSectionCoord(middle.getX() - REACH); x <= SectionPos.blockToSectionCoord(middle.getX() + REACH); x++) {
            for (int z = SectionPos.blockToSectionCoord(middle.getZ() - REACH); z <= SectionPos.blockToSectionCoord(middle.getZ() + REACH); z++) {
                LevelChunk chunk = level.getChunkSource().getChunkNow(x, z);
                if (chunk != null) {
                    vents(chunk.getBlockEntities().values().stream(), vents);
                }
            }
        }
        for (var ship : SubLevelContainer.getContainer(level).getAllSubLevels()) {
            if (ship instanceof ServerSubLevel server && !ship.isRemoved()) {
                vents(Ships.entitiesOf(level, server).stream(), vents);
            }
        }
        vents.removeIf(vent -> {
            Vec3 at = Ships.worldCentre(level, vent.getBlockPos());
            return at == null || at.distanceToSqr(from) > (double) REACH * REACH;
        });
        return vents;
    }

    private static void vents(Stream<?> entities, List<AirVentBlockEntity> into) {
        entities.filter(AirVentBlockEntity.class::isInstance).map(AirVentBlockEntity.class::cast).forEach(into::add);
    }

    public static List<String> lines(ServerLevel level, Vec3 from) {
        List<AirVentBlockEntity> vents = vents(level, from);
        List<String> lines = new ArrayList<>();
        Set<AirVentBlockEntity> told = new LinkedHashSet<>();
        for (AirVentBlockEntity first : vents) {
            if (told.contains(first)) {
                continue;
            }
            AirVentBlockEntity.Air air = first.air();
            List<AirVentBlockEntity> room = air.closed() ? vents.stream().filter(vent -> first.sharesWith(vent.getBlockPos())).toList() : List.of(first);
            lines.add(switch (air.status()) {
                case AirVentBlockEntity.CLOSED -> "Closed room, size " + air.size() + ": " + air.oxygen() + " mB oxygen and " + air.carbonDioxide() + " mB carbon dioxide of " + air.full() + ", vents " + air.vents();
                case AirVentBlockEntity.OPEN -> "Not closed" + (first.holeInWorld() instanceof Vec3 hole ? ", a hole near " + BlockPos.containing(hole).toShortString() : ", no one hole found");
                case AirVentBlockEntity.UNLOADED -> "Not all loaded";
                default -> "Not looked at yet";
            });
            for (AirVentBlockEntity vent : room) {
                told.add(vent);
                Vec3 at = Ships.worldCentre(level, vent.getBlockPos());
                lines.add("  vent " + (at == null ? vent.getBlockPos() : BlockPos.containing(at)).toShortString() + ", " + vent.mode().getSerializedName() + ": holds " + vent.held(RoomGas.OXYGEN) + " oxygen, "
                        + vent.held(RoomGas.CARBON_DIOXIDE) + " carbon dioxide; looks in " + vent.untilLook() + " ticks, its last look took "
                        + String.format(Locale.ROOT, "%.3f", vent.lookNanos() / 1e6) + " ms");
            }
        }
        if (lines.isEmpty()) {
            lines.add("No Air Vent loaded within " + REACH + " blocks");
        }
        return lines;
    }

    public static int command(CommandSourceStack source) {
        lines(source.getLevel(), source.getPosition()).forEach(line -> source.sendSuccess(() -> Component.literal(line), false));
        return 1;
    }
}
