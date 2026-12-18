package com.voidreclaimer.earth;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.ship.HelmSeat;
import com.voidreclaimer.space.hold.Hold;
import com.voidreclaimer.space.hold.Holds;
import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.companion.math.Pose3dc;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import java.util.List;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

/**
 * Fills {@link PortalCrewRecord} as ships cross Atmospheric Portals ({@link ShipPortalTravel#cross}), for {@code debug portal crew}: read only,
 * in memory only, only at a crossing (never each tick), and cleared as the server stops.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID)
public final class PortalCrew {
    static final PortalCrewRecord RECORD = new PortalCrewRecord();

    private PortalCrew() {}

    /** The newest {@code count} crossings, as lines. */
    public static List<String> lines(int count) {
        return PortalCrewRecord.lines(RECORD.newestFirst(), count);
    }

    /** The kept crossings, newest first; for its GameTest. */
    public static List<PortalCrewRecord.Crossing> newestFirst() {
        return RECORD.newestFirst();
    }

    /**
     * A crew member as the crossing takes it: {@code local} is the plot spot the crossing sets it down by, read before it leaves its seat.
     */
    static PortalCrewRecord.Member before(ServerSubLevel ship, ServerPlayer player, Vec3 local) {
        Pose3dc pose = ship.logicalPose();
        return new PortalCrewRecord.Member(player.getGameProfile().getName(), offset(pose, local, 0),
                look(pose, player, 0), ways(player, ship));
    }

    /** Starts a crossing's record, before the far side's settle. */
    static PortalCrewRecord.Crossing crossing(ServerSubLevel ship, ServerLevel from, ServerLevel to, int quarterTurns, List<PortalCrewRecord.Member> crew) {
        String name = ship.getName() == null || ship.getName().isBlank() ? "a ship with no name" : ship.getName();
        PortalCrewRecord.Crossing crossing = new PortalCrewRecord.Crossing(name, from.dimension().location().toString(),
                to.dimension().location().toString(), from.getGameTime(), quarterTurns, crew);
        RECORD.add(crossing);
        return crossing;
    }

    /**
     * The crew once the settle turned it with the hull: each by its spot and look in {@code after} (the arrived hull at its exact orientation,
     * as the settle sets it), its blocks' quarter turns taken back out.
     */
    static void settled(MinecraftServer server, ServerLevel to, PortalCrewRecord.Crossing crossing, List<ServerPlayer> crew, ServerSubLevel arrived,
            Pose3dc after, int quarterTurns) {
        for (int i = 0; i < crew.size() && i < crossing.crew().size(); i++) {
            PortalCrewRecord.Member member = crossing.crew().get(i);
            ServerPlayer now = server.getPlayerList().getPlayer(crew.get(i).getUUID());
            if (now == null || now.level() != to) {
                member.missing("not in " + to.dimension().location() + " at the settle");
                continue;
            }
            member.after(offset(after, after.transformPositionInverse(now.position()), quarterTurns), look(after, now, quarterTurns), ways(now, arrived));
        }
        crossing.settled("settled");
    }

    private static PortalCrewRecord.Vec offset(Pose3dc pose, Vec3 local, int quarterTurns) {
        var middle = pose.rotationPoint();
        return new PortalCrewRecord.Vec(local.x - middle.x(), local.y - middle.y(), local.z - middle.z()).turnedBack(quarterTurns);
    }

    private static PortalCrewRecord.Vec look(Pose3dc pose, ServerPlayer player, int quarterTurns) {
        Vec3 look = pose.transformNormalInverse(Vec3.directionFromRotation(player.getXRot(), player.getYRot()));
        return new PortalCrewRecord.Vec(look.x, look.y, look.z).turnedBack(quarterTurns);
    }

    private static PortalCrewRecord.Ways ways(ServerPlayer player, ServerSubLevel ship) {
        Hold hold = Holds.of(player);
        return new PortalCrewRecord.Ways(hold != null && ship.getUniqueId().equals(hold.ship),
                Sable.HELPER.getTrackingOrVehicleSubLevel(player) == ship, player.getVehicle() instanceof HelmSeat);
    }

    @SubscribeEvent
    static void onServerStopped(ServerStoppedEvent event) {
        RECORD.clear();
    }
}
