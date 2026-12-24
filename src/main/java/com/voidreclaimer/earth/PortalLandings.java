package com.voidreclaimer.earth;

import com.voidreclaimer.VoidReclaimer;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Locale;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

/**
 * Where the latest ships through an Atmospheric Portal were set down and why there, or why they were turned back, for
 * {@code debug portal landings}. {@link ShipPortalTravel} writes each down as it decides; nothing reads it but the command, and it is not
 * saved. Server thread.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID)
public final class PortalLandings {
    static final int KEPT = 10;

    /** One ship at a portal: the server tick, and what was decided in words. */
    private record Row(int tick, String what) {}

    /** The newest first. */
    private static final Deque<Row> LATEST = new ArrayDeque<>();

    private PortalLandings() {}

    /** {@code ship} is set down with its middle block at {@code spot}, moved there by {@code beside} (null: before the gate) since {@code inTheWay} was. */
    static void landed(ServerSubLevel ship, ServerLevel to, BlockPos spot, Direction arriving, @Nullable BlockPos beside, @Nullable String inTheWay) {
        add(to.getServer(), name(ship) + ": set down in " + to.dimension().location() + " at " + spot.toShortString() + ", "
                + (beside == null ? "before the gate" : moved(beside, arriving))
                + (inTheWay == null ? "" : beside == null ? ", with no better spot: " + inTheWay : ": " + inTheWay));
    }

    /** {@code ship} is turned back, its crew told {@code told}. */
    static void turnedBack(ServerSubLevel ship, String told, @Nullable String inTheWay) {
        add(ship.getLevel().getServer(), name(ship) + ": turned back in " + ship.getLevel().dimension().location() + ", told \"" + told + "\"" + (inTheWay == null ? "" : ": " + inTheWay));
    }

    /** The first of {@code cells} that a block or the world's end is in, in words. */
    static String blockIn(ServerLevel to, List<BlockPos> cells) {
        return cells.stream().filter(cell -> ShipPortalTravel.blocked(to, cell)).findFirst()
                .map(cell -> (to.isOutsideBuildHeight(cell) ? "the world ends" : BuiltInRegistries.BLOCK.getKey(to.getBlockState(cell).getBlock()).toString()) + " at " + cell.toShortString())
                .orElse("a block") + " is in the way";
    }

    /** How far {@code beside} is from the spot before the gate, to a ship arriving {@code arriving}. */
    static String moved(BlockPos beside, Direction arriving) {
        Direction right = arriving.getClockWise();
        int across = beside.getX() * right.getStepX() + beside.getZ() * right.getStepZ();
        int out = beside.getX() * arriving.getStepX() + beside.getZ() * arriving.getStepZ();
        List<String> parts = new ArrayList<>();
        if (across != 0) {
            parts.add(Math.abs(across) + (across > 0 ? " to the right" : " to the left"));
        }
        if (out != 0) {
            parts.add(out + " further out");
        }
        return String.join(" and ", parts) + " of the spot before the gate";
    }

    static String name(ServerSubLevel ship) {
        return ship.getName() == null || ship.getName().isBlank() ? "a ship with no name" : ship.getName();
    }

    private static void add(MinecraftServer server, String what) {
        LATEST.addFirst(new Row(server.getTickCount(), what));
        while (LATEST.size() > KEPT) {
            LATEST.removeLast();
        }
    }

    /** The latest, the newest first ({@code debug portal landings}). Reads only. */
    public static List<String> lines(MinecraftServer server) {
        if (LATEST.isEmpty()) {
            return List.of("No ship has come to a portal since the server started.");
        }
        return LATEST.stream().map(row -> String.format(Locale.ROOT, "%.1f s ago, %s", (server.getTickCount() - row.tick) / 20.0, row.what)).toList();
    }

    @SubscribeEvent
    static void onServerStopped(ServerStoppedEvent event) {
        LATEST.clear();
    }
}
