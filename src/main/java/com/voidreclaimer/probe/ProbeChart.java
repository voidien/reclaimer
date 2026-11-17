package com.voidreclaimer.probe;

import com.voidreclaimer.link.LinkState;
import com.voidreclaimer.link.Links;
import com.voidreclaimer.link.RelayList;
import com.voidreclaimer.link.Relays;
import com.voidreclaimer.network.ProbeChartPayload;
import com.voidreclaimer.relic.RelicBeacons;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

/** What a Probe Launcher's map shows: what the player already knows of, round the launcher. */
public final class ProbeChart {
    public static final int RELAY_LIT = 0;
    public static final int RELAY_DARK = 1;
    public static final int SHELL = 2;
    public static final int WRECK = 3;
    /** A map shows a little past the range, so the edge of it can be seen. */
    public static final double VIEW = 1.1;
    /** Enough for any real base, and a limit on one packet. */
    private static final int MOST_POINTS = 512;

    /** One thing on the map. */
    public record Point(int x, int z, int kind) {}

    private ProbeChart() {}

    /** Sends {@code player} the map of {@code launcher}. */
    public static void send(ServerPlayer player, ProbeLauncherBlockEntity launcher) {
        Vec3 from = launcher.place();
        double reach = launcher.range() * VIEW;
        ServerLevel level = launcher.getLevel() instanceof ServerLevel found ? found : player.serverLevel();
        PacketDistributor.sendToPlayer(player, ProbeChartPayload.of(from, points(player, level, from, reach)));
    }

    /** Everything {@code player} knows of within {@code reach} of {@code from} in their own level, by the square. */
    public static List<Point> points(ServerPlayer player, Vec3 from, double reach) {
        return points(player, player.serverLevel(), from, reach);
    }

    /**
     * Everything {@code player} knows of within {@code reach} of {@code from} in {@code level}, by the square, which is what a map shows:
     * the launcher's level, which from afar need not be the player's.
     */
    public static List<Point> points(ServerPlayer player, ServerLevel level, Vec3 from, double reach) {
        List<Point> points = new ArrayList<>();
        for (RelayList.Entry relay : Relays.of(level).relays()) {
            add(points, relay.position(), from, reach, relay.lit() ? RELAY_LIT : RELAY_DARK);
        }
        for (LinkState.KnownShell shell : Links.state(player).shells()) {
            if (!shell.drone() && shell.at().dimension() == level.dimension()) {
                add(points, shell.at().position(), from, reach, SHELL);
            }
        }
        for (BlockPos wreck : RelicBeacons.lit(level, BlockPos.containing(from))) {
            add(points, Vec3.atCenterOf(wreck), from, reach, WRECK);
        }
        return points;
    }

    private static void add(List<Point> points, Vec3 at, Vec3 from, double reach, int kind) {
        if (points.size() < MOST_POINTS && Math.abs(at.x - from.x) <= reach && Math.abs(at.z - from.z) <= reach) {
            points.add(new Point((int) Math.floor(at.x), (int) Math.floor(at.z), kind));
        }
    }
}
