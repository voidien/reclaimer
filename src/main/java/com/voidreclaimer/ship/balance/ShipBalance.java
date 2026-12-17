package com.voidreclaimer.ship.balance;

import io.netty.buffer.ByteBuf;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.phys.Vec3;

/**
 * One ship's balance, as the HUD Link Mk II's balance view shows it and a computer reads it (docs/design/ui.md, "The balance view"): the
 * ship's mass, its centre of mass in the world and in the ship's own blocks, and each thruster's push line with how far that line passes
 * from the centre ({@link Thruster#miss}). A line that misses the centre by more than {@link #OFF_CENTRE} blocks turns the ship as it
 * pushes, and is off centre. Pure: {@link ShipBalances} reads it from a ship on the server, {@code network/ShipBalancePayload} carries it.
 *
 * @param ship        Sable's id for the ship, as the Vessel Sensor gives it
 * @param mass        the ship's mass, as Sable's mass tracker has it (the "kg" of the ship readouts)
 * @param centreLocal the centre of mass in the ship's own block coordinates (its plot), the frame a vessel layer draws in
 * @param centreWorld the same point in the world, at the moment it was read
 * @param thrusters   one entry for each thruster aboard, in the order the ship's block entities were walked
 */
public record ShipBalance(UUID ship, double mass, Vec3 centreLocal, Vec3 centreWorld, List<Thruster> thrusters) {
    /** How far a push line may pass from the centre of mass, in blocks, and still count as through it (the owner, 2026-12-16). */
    public static final double OFF_CENTRE = 0.5;

    public ShipBalance {
        thrusters = List.copyOf(thrusters);
    }

    /**
     * One thruster's push line.
     *
     * @param pos       its block, in the ship's own coordinates; a multiblock's is its controller's, the cube's lowest corner block
     * @param at        where it pushes from, in the ship's own blocks: its block's middle, or a multiblock cube's middle; the line runs through it
     * @param push      the way it pushes the ship, a unit vector in the ship's own frame
     * @param force     what it pushes with now, 0 when not firing
     * @param maxForce  what it pushes with at full throttle, with what it holds now (fuel, power, spin)
     * @param miss      the shortest distance from the centre of mass to the push line, in blocks ({@link ShipBalance#miss})
     * @param offCentre whether {@code miss} is over {@link ShipBalance#OFF_CENTRE}
     */
    public record Thruster(BlockPos pos, Vec3 at, Vec3 push, double force, double maxForce, double miss, boolean offCentre) {
        /**
         * Doubles: a ship's plot lies far out, where a float keeps only whole blocks or worse. Kept here, not in the outer record, so
         * neither class's start waits on the other's.
         */
        static final StreamCodec<ByteBuf, Vec3> VEC3 = StreamCodec.composite(
                ByteBufCodecs.DOUBLE, Vec3::x,
                ByteBufCodecs.DOUBLE, Vec3::y,
                ByteBufCodecs.DOUBLE, Vec3::z,
                Vec3::new);

        /** Seven fields, one past what {@code StreamCodec.composite} takes, so written out in order. */
        public static final StreamCodec<ByteBuf, Thruster> STREAM_CODEC = StreamCodec.of((buf, thruster) -> {
            BlockPos.STREAM_CODEC.encode(buf, thruster.pos());
            VEC3.encode(buf, thruster.at());
            VEC3.encode(buf, thruster.push());
            buf.writeDouble(thruster.force());
            buf.writeDouble(thruster.maxForce());
            buf.writeDouble(thruster.miss());
            buf.writeBoolean(thruster.offCentre());
        }, buf -> new Thruster(BlockPos.STREAM_CODEC.decode(buf), VEC3.decode(buf), VEC3.decode(buf), buf.readDouble(), buf.readDouble(),
                buf.readDouble(), buf.readBoolean()));
    }

    /**
     * A thruster as read from its block, before its line is set against the centre: its block, the point it pushes from in the ship's
     * own blocks ({@link Thruster#at}), its push (any length) and its forces.
     */
    public record Read(BlockPos pos, Vec3 at, Vec3 push, double force, double maxForce) {
        /** A single block's read: it pushes from its block's middle. */
        public static Read ofBlock(BlockPos pos, Vec3 push, double force, double maxForce) {
            return new Read(pos, Vec3.atCenterOf(pos), push, force, maxForce);
        }
    }

    public static final StreamCodec<ByteBuf, ShipBalance> STREAM_CODEC = StreamCodec.composite(
            UUIDUtil.STREAM_CODEC, ShipBalance::ship,
            ByteBufCodecs.DOUBLE, ShipBalance::mass,
            Thruster.VEC3, ShipBalance::centreLocal,
            Thruster.VEC3, ShipBalance::centreWorld,
            Thruster.STREAM_CODEC.apply(ByteBufCodecs.list()), ShipBalance::thrusters,
            ShipBalance::new);

    /**
     * The balance of a ship of {@code mass} whose centre of mass is at {@code centreLocal} in its own blocks ({@code centreWorld} in the
     * world), with {@code thrusters} aboard: each one's line set against the centre. A thruster with no way to push (a zero vector) is
     * left out: it has no line.
     */
    public static ShipBalance of(UUID ship, double mass, Vec3 centreLocal, Vec3 centreWorld, List<Read> thrusters) {
        List<Thruster> lines = new ArrayList<>(thrusters.size());
        for (Read read : thrusters) {
            double length = read.push().length();
            if (length < 1.0e-9) {
                continue;
            }
            Vec3 way = read.push().scale(1.0 / length);
            double miss = miss(centreLocal, read.at(), way);
            lines.add(new Thruster(read.pos(), read.at(), way, read.force(), read.maxForce(), miss, offCentre(miss)));
        }
        return new ShipBalance(ship, mass, centreLocal, centreWorld, lines);
    }

    /**
     * The shortest distance from {@code centre} to the whole line through {@code from} along {@code way} (both ways: a push turns the
     * ship by the arm from the centre to its line, wherever along it the push acts). {@code way} need not be a unit vector, but must not
     * be zero.
     */
    public static double miss(Vec3 centre, Vec3 from, Vec3 way) {
        Vec3 unit = way.normalize();
        Vec3 toCentre = centre.subtract(from);
        return toCentre.subtract(unit.scale(toCentre.dot(unit))).length();
    }

    /** Whether a line that misses the centre by {@code miss} blocks is off centre: more than {@link #OFF_CENTRE}. */
    public static boolean offCentre(double miss) {
        return miss > OFF_CENTRE;
    }

    /**
     * The combined line of every thruster pushing one way (the owner's answer of 2026-12-16): the way is the face nearest a thruster's
     * push, the line runs through {@code at} along it, where the pushes' moment over their sum puts it (sum of r x F over sum of F), and
     * {@code offCentre} says the ship turns when it pushes that way. Each push is weighed by its full force; a way whose thrusters have
     * none learned yet weighs them all alike.
     */
    public record Combined(net.minecraft.core.Direction way, Vec3 at, double maxForce, double miss, boolean offCentre) {}

    /** {@link Combined} for each way at least one of {@link #thrusters} pushes, in {@code Direction}'s order. Pure. */
    public List<Combined> combined() {
        List<Combined> out = new ArrayList<>();
        for (net.minecraft.core.Direction way : net.minecraft.core.Direction.values()) {
            List<Thruster> group = thrusters.stream()
                    .filter(t -> net.minecraft.core.Direction.getNearest(t.push().x, t.push().y, t.push().z) == way).toList();
            if (group.isEmpty()) {
                continue;
            }
            double total = group.stream().mapToDouble(t -> Math.max(0.0, t.maxForce())).sum();
            Vec3 at = Vec3.ZERO;
            for (Thruster t : group) {
                // Parallel pushes: sum of r x F over sum of F is the weighted mean point crossed with the way, so the line runs through it.
                double weight = total > 0.0 ? Math.max(0.0, t.maxForce()) / total : 1.0 / group.size();
                at = at.add(t.at().scale(weight));
            }
            double miss = miss(centreLocal, at, new Vec3(way.getStepX(), way.getStepY(), way.getStepZ()));
            out.add(new Combined(way, at, total, miss, offCentre(miss)));
        }
        return out;
    }

    /** Whether any thruster's line is off centre. */
    public boolean anyOffCentre() {
        return thrusters.stream().anyMatch(Thruster::offCentre);
    }
}
