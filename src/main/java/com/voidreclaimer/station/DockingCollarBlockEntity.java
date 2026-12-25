package com.voidreclaimer.station;

import com.voidreclaimer.registry.ModBlockEntities;
import com.voidreclaimer.ship.Ships;
import dev.ryanhcode.sable.api.SubLevelAssemblyHelper;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaterniond;
import org.joml.Vector3d;

/**
 * A Docking Collar's work: a Docking Clamp whose face is a ring. A ship that touches any block of the ring is docked as at a clamp, and by the same
 * code. One that comes with a collar of its own, facing this one and no more than {@link #MEET} off, is set down with the two openings on one line, so a
 * body can fly from one tube to the other and nothing leaks. Of two collars that meet, the one on the station, or
 * else on the ship of more blocks, does the holding, and either lets go.
 */
public class DockingCollarBlockEntity extends DockingClampBlockEntity {
    /** How far apart two openings may be, in blocks, to be brought together. */
    public static final double MEET = 1.0;
    /** How far apart two collars may be to be meant for each other: so near and not within {@link #MEET}, they are misaligned, not docked askew. */
    private static final double NEAR = 2.5;

    /** The collar that took this one's ship as this one was asked to dock, until its power has said so ({@link #tookByPower}). */
    @Nullable
    private DockingCollarBlockEntity took;

    public DockingCollarBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.DOCKING_COLLAR.get(), pos, state);
    }

    private DockingCollarBlock block() {
        return (DockingCollarBlock) getBlockState().getBlock();
    }

    @Override
    public Direction facing() {
        return block().facing(getBlockState());
    }

    /** The block of its way through, in the middle of the ring. */
    public BlockPos opening() {
        return block().start(worldPosition, getBlockState());
    }

    /** The cell before the opening. */
    @Override
    public BlockPos front() {
        return opening().relative(facing());
    }

    @Override
    public List<BlockPos> cells() {
        return block().ring(worldPosition, getBlockState());
    }

    @Override
    protected List<BlockPos> face() {
        return cells().stream().map(cell -> cell.relative(facing())).toList();
    }

    @Override
    public boolean faceClear() {
        return level != null && level.getBlockState(front()).isAir() && super.faceClear();
    }

    public boolean isWhole() {
        return level != null && block().isWhole(level, worldPosition, getBlockState());
    }

    @Override
    public Status dock() {
        if (!isHolding() && level instanceof ServerLevel server && Ships.shipAt(server, worldPosition) != null) {
            if (!isWhole()) {
                return set(Status.FAILED);
            }
            DockingCollarBlockEntity other = meeting(server);
            if (other != null && !other.isHolding() && other.outweighs(server, this)) {
                Status status = other.dock();
                took = status == Status.DOCKED ? other : null;
                return set(status);
            }
        }
        return super.dock();
    }

    /** By power it takes only what is the lighter of two, or a ship with no powered collar of its own: the other collar takes this one's ship. */
    @Override
    protected Status dockByPower() {
        if (isHeld()) {
            return set(Status.IDLE);
        }
        if (level instanceof ServerLevel server && Ships.shipAt(server, worldPosition) != null) {
            DockingCollarBlockEntity other = meeting(server);
            if (other != null && other.powered() && !other.isHolding() && other.outweighs(server, this)) {
                return set(Status.NO_VISITOR);
            }
        }
        return super.dockByPower();
    }

    /** What took the ship may be this one's power while the other collar does the holding: the word goes to the one that holds. */
    @Override
    protected void tookByPower() {
        DockingCollarBlockEntity holder = took;
        took = null;
        if (holder != null) {
            holder.tookByPower();
        } else {
            super.tookByPower();
        }
    }

    /** Of two docked collars a signal at either holds, whichever of them took the other. */
    @Override
    protected boolean powerHolds() {
        DockingCollarBlockEntity other = met();
        return powered() || other != null && other.powered();
    }

    /**
     * Holding nothing itself, it asks the collar that holds its ship to let go. A signal at either of the two is held off, as a clamp's own is, or the
     * other one would dock again at its next look.
     */
    @Override
    public Status release() {
        DockingCollarBlockEntity other = isHolding() ? null : holder();
        if (other != null) {
            return set(other.release());
        }
        // Before it goes: the other collar leaves with its ship, and what it keeps goes along.
        DockingCollarBlockEntity visitor = isHolding() ? met() : null;
        boolean off = visitor != null && visitor.powered() && !visitor.heldOff();
        if (off) {
            visitor.holdOff(true);
        }
        Status status = super.release();
        if (off && status != Status.RELEASED) {
            visitor.holdOff(false);
        }
        return status;
    }

    @Override
    public boolean isHeld() {
        return holder() != null;
    }

    /** The collar this one is docked to, ring to ring, that holds its ship; null when there is none. */
    @Nullable
    private DockingCollarBlockEntity holder() {
        DockingCollarBlockEntity other = met();
        return other != null && other.holds(worldPosition) ? other : null;
    }

    /** The collar of its own ship, or of one docked, that faces this one opening to opening. A client knows this much too. */
    @Nullable
    public DockingCollarBlockEntity met() {
        if (level == null) {
            return null;
        }
        // The other may be turned any way round, so its box may be across from any of the eight.
        DockingCollarBlockEntity other = DockingCollarBlock.at(level, worldPosition.relative(facing()));
        return other != null && other.opening().equals(front()) && other.facing() == facing().getOpposite() ? other : null;
    }

    /** Whether its ship is the one to hold that of {@code other}: a station before a ship, then more blocks before fewer; of two alike, the lower id. */
    private boolean outweighs(ServerLevel server, DockingCollarBlockEntity other) {
        ServerSubLevel mine = Ships.shipAt(server, worldPosition);
        ServerSubLevel theirs = Ships.shipAt(server, other.worldPosition);
        if (mine == null || theirs == null) {
            return false;
        }
        if (StationAssembly.isStation(mine) != StationAssembly.isStation(theirs)) {
            return StationAssembly.isStation(mine);
        }
        int more = Integer.compare(StationAssembly.blocksOf(server, mine).size(), StationAssembly.blocksOf(server, theirs).size());
        return more != 0 ? more > 0 : mine.getUniqueId().compareTo(theirs.getUniqueId()) < 0;
    }

    /** The whole collar of another ship that faces this one, its opening within {@link #MEET} of where it goes; null for none. */
    @Nullable
    private DockingCollarBlockEntity meeting(ServerLevel server) {
        ServerSubLevel station = Ships.shipAt(server, worldPosition);
        DockingCollarBlockEntity near = station == null ? null : near(server, station);
        return near != null && apart(station, near) <= MEET ? near : null;
    }

    /** From where a collar's opening would go to where {@code other}'s is, in blocks. */
    private double apart(ServerSubLevel station, DockingCollarBlockEntity other) {
        ServerSubLevel ship = Ships.shipAt((ServerLevel) level, other.worldPosition);
        return ship == null ? Double.MAX_VALUE : station.logicalPose().transformPosition(Vec3.atCenterOf(front()))
                .distanceTo(ship.logicalPose().transformPosition(Vec3.atCenterOf(other.opening())));
    }

    @Nullable
    private DockingCollarBlockEntity near(ServerLevel server, ServerSubLevel station) {
        return near(server, station, null, NEAR);
    }

    /** The opening of the whole collar aboard {@code visitor} that faces this one, the nearest of several; null when it has none that does. */
    @Nullable
    public BlockPos openingAboard(ServerLevel server, ServerSubLevel visitor) {
        ServerSubLevel station = Ships.shipAt(server, worldPosition);
        DockingCollarBlockEntity own = station == null ? null : near(server, station, visitor, Double.MAX_VALUE);
        return own == null ? null : own.opening();
    }

    /** The nearest whole collar within {@code most} blocks that faces this one, aboard {@code only}, or any other ship if that is null. */
    @Nullable
    private DockingCollarBlockEntity near(ServerLevel server, ServerSubLevel station, @Nullable ServerSubLevel only, double most) {
        DockingCollarBlockEntity best = null;
        double nearest = most;
        for (DockingClampBlockEntity each : loaded(server)) {
            if (each == this || !(each instanceof DockingCollarBlockEntity other) || !other.isWhole()) {
                continue;
            }
            ServerSubLevel ship = Ships.shipAt(server, other.worldPosition);
            if (ship == null || ship == station || ship.isRemoved() || only != null && ship != only) {
                continue;
            }
            double apart = apart(station, other);
            if (apart > nearest) {
                continue;
            }
            Vector3d out = station.logicalPose().orientation().transform(normal(facing()), new Vector3d());
            Vector3d in = ship.logicalPose().orientation().transform(normal(other.facing()), new Vector3d());
            if (out.dot(in) < -0.7) {
                best = other;
                nearest = apart;
            }
        }
        return best;
    }

    private static Vector3d normal(Direction way) {
        return new Vector3d(way.getStepX(), way.getStepY(), way.getStepZ());
    }

    /** A collar that meets this one goes ring to ring; anything else as at a clamp, by the first block of the ring it touches. */
    @Nullable
    @Override
    protected Touching touching(ServerLevel server, ServerSubLevel station) {
        DockingCollarBlockEntity other = near(server, station);
        if (other == null) {
            return super.touching(server, station);
        }
        ServerSubLevel ship = Ships.shipAt(server, other.worldPosition);
        double apart = apart(station, other);
        if (apart > MEET) {
            // Too far off to be brought in: say so once it touches, rather than hold it with the openings past each other.
            Touching any = super.touching(server, station);
            return any == null || any.ship() != ship ? any : new Touching(ship, any.block(), any.cell(), false);
        }
        Quaterniond relative = new Quaterniond(station.logicalPose().orientation()).conjugate().mul(new Quaterniond(ship.logicalPose().orientation()));
        int turns = StationMath.quarterTurns(relative);
        BlockPos to = face().get(0);
        for (BlockPos from : other.cells()) {
            var laid = new SubLevelAssemblyHelper.AssemblyTransform(from, to, turns, StationMath.blockRotation(turns), server);
            if (laid.apply(other.opening()).equals(front())) {
                return new Touching(ship, from, to, true);
            }
        }
        // It faces this one only roughly, and would not once laid square: a ship on its side.
        return new Touching(ship, other.worldPosition, to, false);
    }

    @Override
    public void addMachineLines(List<Component> lines) {
        if (met() != null && !showsHeld()) {
            com.voidreclaimer.machine.MachineGoggles.say(lines, ChatFormatting.AQUA, "collar.met");
        } else {
            super.addMachineLines(lines);
        }
        if (!isWhole()) {
            com.voidreclaimer.machine.MachineGoggles.say(lines, ChatFormatting.GOLD, "collar.broken");
        }
    }
}
