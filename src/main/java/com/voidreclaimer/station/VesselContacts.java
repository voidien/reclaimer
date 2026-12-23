package com.voidreclaimer.station;

import com.voidreclaimer.Config;
import com.voidreclaimer.ship.Ships;
import com.voidreclaimer.ship.balance.ShipBalances;
import dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3d;

/**
 * The vessels a Vessel Sensor sees, with no CC class: what its peripheral lists ({@code compat/cc/VesselSensorPeripheral}), what a listening
 * sensor checks ({@code compat/cc/VesselSensorWatch}), and, without CC installed, what a Holo Projector can draw and what a sensor aboard adds to a
 * HUD Link Mk II's contacts ({@link SensorContacts}).
 */
public final class VesselContacts {
    /**
     * One vessel as the sensor sees it: Sable's id for it, its name (empty if it has none), where it is, how fast it goes, how big it is, and
     * the names of the vessels docked at its Docking Clamps (empty when none; a docked vessel with no name is an empty name), and its centre
     * of mass in the world (null while Sable has no mass worked out for it; {@code ShipBalances.centreWorld}).
     */
    public record Contact(String id, String name, Vec3 at, Vec3 velocity, Vec3 size, double mass, List<String> docked, @Nullable Vec3 centre) {
        public Contact {
            docked = List.copyOf(docked);
        }

        /** A contact with no centre of mass known. */
        public Contact(String id, String name, Vec3 at, Vec3 velocity, Vec3 size, double mass, List<String> docked) {
            this(id, name, at, velocity, size, mass, docked, null);
        }

        /** A contact with nothing docked at it and no centre of mass known. */
        public Contact(String id, String name, Vec3 at, Vec3 velocity, Vec3 size, double mass) {
            this(id, name, at, velocity, size, mass, List.of());
        }
    }

    private VesselContacts() {}

    /**
     * The vessels of {@code server}'s dimension within {@link Config#VESSEL_SENSOR_RANGE} blocks of {@code from}, the world place of the
     * sensor at {@code pos}, less the vessel the sensor is built into, in no set order. It takes no energy: whoever reads it pays the scan.
     */
    public static List<Contact> inReach(ServerLevel server, BlockPos pos, Vec3 from) {
        SubLevelContainer container = SubLevelContainer.getContainer(server);
        if (container == null) {
            return List.of();
        }
        int range = Config.VESSEL_SENSOR_RANGE.get();
        ServerSubLevel own = Ships.shipAt(server, pos);
        // What each vessel has docked, from the clamps aboard it: a clamp knows the name of the vessel it took in.
        Map<ServerSubLevel, List<String>> docked = new HashMap<>();
        for (DockingClampBlockEntity clamp : DockingClampBlockEntity.loaded(server)) {
            ServerSubLevel holder = clamp.isDocked() ? Ships.shipAt(server, clamp.getBlockPos()) : null;
            if (holder != null) {
                docked.computeIfAbsent(holder, ship -> new ArrayList<>()).add(clamp.dockedName());
            }
        }
        List<Contact> contacts = new ArrayList<>();
        for (var sub : container.getAllSubLevels()) {
            if (sub instanceof ServerSubLevel ship && !ship.isRemoved() && ship != own) {
                var at = ship.logicalPose().position();
                Vec3 where = new Vec3(at.x(), at.y(), at.z());
                if (where.distanceTo(from) <= range) {
                    RigidBodyHandle body = RigidBodyHandle.of(ship);
                    Vector3d speed = body == null || !body.isValid() ? new Vector3d() : body.getLinearVelocity(new Vector3d());
                    var box = ship.boundingBox();
                    contacts.add(new Contact(ship.getUniqueId().toString(), ship.getName() == null ? "" : ship.getName(), where,
                            new Vec3(speed.x, speed.y, speed.z), new Vec3(box.maxX() - box.minX(), box.maxY() - box.minY(), box.maxZ() - box.minZ()),
                            ship.getMassTracker() == null ? 0.0 : ship.getMassTracker().getMass(), docked.getOrDefault(ship, List.of()),
                            ShipBalances.centreWorld(ship)));
                }
            }
        }
        return contacts;
    }
}
