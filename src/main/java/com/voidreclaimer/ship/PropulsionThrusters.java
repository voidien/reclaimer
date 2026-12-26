package com.voidreclaimer.ship;

import com.voidreclaimer.debug.PropulsionReadout;
import com.voidreclaimer.mixin.PropulsionThrusterAccessor;
import dev.propulsionteam.propulsionsimulated.PropulsionConfig;
import dev.propulsionteam.propulsionsimulated.content.thruster.AbstractThrusterBlockEntity;
import dev.propulsionteam.propulsionsimulated.content.thruster.AbstractThrusterBlockEntity.ControlMode;
import dev.propulsionteam.propulsionsimulated.content.thruster.ion_thruster.IonThrusterBlockEntity;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.joml.Vector3d;

/**
 * Create Propulsion's thrusters under a Helm (i100, {@code docs/design/ships-and-stations.md}, "The Helm over Propulsion's thrusters").
 * Propulsion (MIT) is flown the way its own CC peripheral flies it: {@code PERIPHERAL} mode and a digital input of 0 to 1. A Helm that took
 * one and stopped flying would leave it on that input, deaf to its redstone; the Helm keeps a saved list of what it took ({@link Taken})
 * and puts each back to its old mode and input when it stops flying or is broken. Propulsion itself puts a thruster back to
 * {@code NORMAL} whenever its block loads on the server (a restart, or Sable moving it by copying its block entity), keeping the input:
 * so each tick it flies, the Helm sets every thruster on its list to {@code PERIPHERAL} again, or one that loaded would hear only redstone
 * while the Helm thought it flew it. The list holds each thruster's place from the Helm in the Helm's own frame (turned with its facing),
 * not its place in the level: blocks that move together (a vessel docked at a quarter turn, taken apart or moved to a new plot) keep it,
 * so the Helm still finds what it took. One a computer already flies ({@code PERIPHERAL} when the Helm comes to it) is the computer's and
 * is left alone (owner's default, {@code n1115f-i100-computer}). These thrusters break {@link ThrusterLike}'s rule that one told nothing
 * goes back to its redstone: while the Helm flies, a taken one told nothing holds its last input. But only while it flies: each tick
 * the Helm stamps every thruster it took, and one whose stamp is more than {@link #DEAD_MAN_TICKS} old stops pushing (the dead-man
 * timeout, {@link #lapsed}).
 */
public final class PropulsionThrusters {
    private static final String TAKEN_OFFSET = "Offset";
    private static final String TAKEN_MODE = "Mode";
    private static final String TAKEN_INPUT = "Input";
    /** Below this share of full throttle a thruster's push says too little about its full force to learn it. */
    private static final float LEARN_FROM = 0.2f;
    /**
     * Ticks a thruster's input must stay put before its push is read for its full force: the push trails the input by about five ticks
     * (the hold spike measured it), so a push read just after a cut from full to a quarter said four times the truth.
     */
    static final int STEADY_TICKS = 10;
    /**
     * The smallest change of input passed on to a thruster, other than to 0 or to full: Propulsion sends a thruster's block entity to
     * clients on every change of its input, and the holds and turns move a throttle a little every tick.
     */
    static final float INPUT_STEP = 0.01f;
    /**
     * The dead-man timeout (the owner's answer of 2026-11-16): ticks a taken thruster may go without its Helm flying it before it stops.
     * A Helm that flies stamps every thruster it took each tick ({@link #take}), so an older stamp means a Helm that no longer ticks
     * while the vessel may still move: after a restart on the GameTest server a vessel's blocks stopped ticking while Sable still moved
     * it, and the thruster the hold had last opened sped it to 200 b/s.
     */
    public static final int DEAD_MAN_TICKS = 5;
    /** The stamp of a thruster no Helm flies ({@link Stamped}). */
    public static final long NOT_TAKEN = Long.MIN_VALUE;
    /**
     * Each thruster's force at full throttle, learned while it fires steadily: Propulsion does not say it while one is at rest. In
     * memory only; a thruster not seen firing steadily since the game started counts as none for a turn's levers and the last of a drift
     * (its throttle for a push does not depend on it). Weak keys, so a broken or unloaded thruster is forgotten.
     */
    private static final Map<AbstractThrusterBlockEntity, Learned> LEARNED = new WeakHashMap<>();

    /** What is learned of one thruster: its input and since when it has held it, and its full force (0 until learned). */
    private static final class Learned {
        float input;
        long since;
        double full;

        Learned(float input, long since) {
            this.input = input;
            this.since = since;
        }
    }

    private PropulsionThrusters() {}

    /**
     * Every Create Propulsion thruster has this, added by {@code mixin/PropulsionDeadManMixin}: the game time a Helm last flew it, or
     * {@link #NOT_TAKEN}. Kept on the thruster itself and not saved: a thruster that loads is a new block entity, {@code NORMAL} and
     * unstamped, and its Helm stamps it again when it takes it again. Read in Sable's physics tick, so it is volatile.
     */
    public interface Stamped {
        long void_reclaimer$flownAt();

        void void_reclaimer$setFlownAt(long gameTime);
    }

    /**
     * Whether {@code thruster} is one a Helm took and has not flown for more than {@link #DEAD_MAN_TICKS}: still in {@code PERIPHERAL}
     * mode, so it hears neither redstone nor anyone else. It pushes nothing (the mixin cancels its physics tick, which goes on while
     * nothing aboard ticks) and, when it ticks itself, goes to input 0 ({@link #deadMan}). It stays on its Helm's list and in
     * {@code PERIPHERAL}: a Helm that ticks again flies it on, or gives it back to its old mode and input. Only a controller lapses: a
     * part of a multiblock pushes nothing, and Propulsion passes a part's setters on to its controller, so a part merged into another's
     * multiblock with its stamp still on (the review of 33b946fda, {@code n1116r-deadman-merged-part}) would hold that controller at 0.
     */
    public static boolean lapsed(AbstractThrusterBlockEntity thruster) {
        long at = ((Stamped) thruster).void_reclaimer$flownAt();
        if (at == NOT_TAKEN || thruster.getLevel() == null || thruster.getLevel().getGameTime() - at <= DEAD_MAN_TICKS
                || !thruster.isController()) {
            return false;
        }
        return ((PropulsionThrusterAccessor) thruster).void_reclaimer$controlMode() == ControlMode.PERIPHERAL;
    }

    /**
     * At the start of {@code thruster}'s own tick: on the server, one {@link #lapsed} goes to input 0, so it fades out and shows it. Not in
     * a removed ship's lingering plot ({@link Ships#lingering}), where the change's block update makes Sable throw (the review of
     * 33b946fda, {@code n1116r-deadman-lingering}); a thruster there is nowhere in the world and pushes nothing.
     */
    public static void deadMan(AbstractThrusterBlockEntity thruster) {
        if (thruster.getLevel() instanceof ServerLevel level && lapsed(thruster)
                && ((PropulsionThrusterAccessor) thruster).void_reclaimer$digitalInput() != 0f
                && !Ships.lingering(level, thruster.getBlockPos())) {
            thruster.setDigitalInput(0f);
        }
    }

    /** A thruster a Helm took: where it is from the Helm in the Helm's frame ({@link #local}), and the mode and digital input to put back. */
    public record Taken(BlockPos offset, int mode, float input) {
        CompoundTag save() {
            CompoundTag tag = new CompoundTag();
            tag.putLong(TAKEN_OFFSET, offset.asLong());
            tag.putInt(TAKEN_MODE, mode);
            tag.putFloat(TAKEN_INPUT, input);
            return tag;
        }

        static Taken load(CompoundTag tag) {
            return new Taken(BlockPos.of(tag.getLong(TAKEN_OFFSET)), tag.getInt(TAKEN_MODE), tag.getFloat(TAKEN_INPUT));
        }
    }

    /** The list as saved with the Helm. */
    public static ListTag save(List<Taken> taken) {
        ListTag list = new ListTag();
        for (Taken one : taken) {
            list.add(one.save());
        }
        return list;
    }

    /** The list saved by {@link #save}; an empty one from a tag without it. */
    public static List<Taken> load(ListTag list) {
        List<Taken> out = new ArrayList<>(list.size());
        for (Tag one : list) {
            if (one instanceof CompoundTag tag) {
                out.add(Taken.load(tag));
            }
        }
        return out;
    }

    /** Whether {@code entity} is a part of a Propulsion multiblock that is not its controller: it hands on what it is asked. */
    public static boolean isPart(@javax.annotation.Nullable BlockEntity entity) {
        return entity instanceof AbstractThrusterBlockEntity thruster && !thruster.isController();
    }

    /** Whether {@code entity} is a Propulsion thruster that pushes: a single one, or a multiblock's controller (its other parts do not). */
    static boolean pushes(BlockEntity entity) {
        return entity instanceof AbstractThrusterBlockEntity thruster && thruster.isController();
    }

    /**
     * The thrusters the Helm at {@code helm}, facing {@code facing}, flies this tick, as {@link ThrusterLike}s, from {@code aboard} (the
     * Propulsion thrusters of its ship that push, {@link Ships.Parts#propulsion}, a multiblock's controller alone): those on
     * {@code taken} already, set to {@code PERIPHERAL} again in case their block loaded since (Propulsion loads every thruster as
     * {@code NORMAL}), and any other not flown by a computer, which is taken now (switched to {@code PERIPHERAL} at 0, its old mode and
     * input added to {@code taken}). A taken one no longer there (broken, merged into another's multiblock, or a block that is no Propulsion
     * thruster now) leaves the list, its stamp cleared ({@link #dropGone}). Each one flown is stamped with this tick, for the dead-man timeout ({@link #lapsed}). Returns
     * whether the list changed.
     */
    static boolean take(ServerLevel level, List<AbstractThrusterBlockEntity> aboard, BlockPos helm, Direction facing, List<Taken> taken, List<ThrusterLike> out) {
        boolean changed = false;
        long now = level.getGameTime();
        Set<BlockPos> listed = new HashSet<>(taken.size() * 2);
        for (Taken one : taken) {
            listed.add(one.offset());
        }
        Set<BlockPos> seen = new HashSet<>();
        for (AbstractThrusterBlockEntity thruster : aboard) {
            BlockPos offset = local(thruster.getBlockPos().subtract(helm), facing);
            seen.add(offset);
            PropulsionThrusterAccessor read = (PropulsionThrusterAccessor) thruster;
            if (!listed.contains(offset)) {
                ControlMode mode = read.void_reclaimer$controlMode();
                if (mode == ControlMode.PERIPHERAL) {
                    // A computer flies it: the Helm leaves it to the computer.
                    continue;
                }
                taken.add(new Taken(offset, mode.ordinal(), read.void_reclaimer$digitalInput()));
                thruster.setDigitalInput(0f);
                changed = true;
            }
            // Nothing when it is PERIPHERAL already; one that loaded since the Helm took it is NORMAL again.
            thruster.setControlMode(ControlMode.PERIPHERAL);
            ((Stamped) thruster).void_reclaimer$setFlownAt(now);
            out.add(new Adapter(thruster));
        }
        return dropGone(level, helm, facing, taken, seen) || changed;
    }

    /**
     * Takes off {@code taken} every thruster not in {@code seen} (the offsets the Helm flies this tick) whose chunk is loaded: broken,
     * merged into another's multiblock, or a block that is no Propulsion thruster now. A Propulsion block still at its place loses its
     * stamp, so a part merged into another's multiblock never counts as taken with no Helm to fly it ({@code n1116r-deadman-merged-part}).
     * Returns whether the list changed.
     */
    public static boolean dropGone(ServerLevel level, BlockPos helm, Direction facing, List<Taken> taken, Set<BlockPos> seen) {
        boolean changed = false;
        Iterator<Taken> each = taken.iterator();
        while (each.hasNext()) {
            Taken one = each.next();
            BlockPos at = helm.offset(world(one.offset(), facing));
            if (!seen.contains(one.offset()) && level.isLoaded(at)) {
                unstamp(level, at);
                each.remove();
                changed = true;
            }
        }
        return changed;
    }

    /** Clears the stamp of a Propulsion thruster at {@code at}, if one stands there: no Helm flies it now. */
    private static void unstamp(ServerLevel level, BlockPos at) {
        if (level.getBlockEntity(at) instanceof AbstractThrusterBlockEntity thruster) {
            ((Stamped) thruster).void_reclaimer$setFlownAt(NOT_TAKEN);
        }
    }

    /**
     * Puts every thruster on {@code taken} by the Helm at {@code helm}, facing {@code facing}, back to its old mode and input, and takes it
     * off the list. One whose chunk is not loaded stays on the list for the next try; one gone from a loaded chunk just leaves it. Returns
     * whether the list changed.
     */
    public static boolean giveBack(ServerLevel level, BlockPos helm, Direction facing, List<Taken> taken) {
        boolean changed = false;
        Iterator<Taken> each = taken.iterator();
        while (each.hasNext()) {
            Taken one = each.next();
            BlockPos at = helm.offset(world(one.offset(), facing));
            if (!level.isLoaded(at)) {
                continue;
            }
            if (level.getBlockEntity(at) instanceof AbstractThrusterBlockEntity thruster && thruster.isController()) {
                ControlMode[] modes = ControlMode.values();
                thruster.setDigitalInput(one.input());
                thruster.setControlMode(modes[Math.max(0, Math.min(modes.length - 1, one.mode()))]);
            }
            // A part merged into another's multiblock gets nothing back, but loses its stamp too.
            unstamp(level, at);
            each.remove();
            changed = true;
        }
        return changed;
    }

    /**
     * Where each thruster on {@code taken} stands now, for {@code debug propulsion}: its place from the Helm in the Helm's frame and in the
     * level, whether it is there, and the mode and input it has now beside the ones the Helm will give back.
     */
    public static List<PropulsionReadout.Row> rows(ServerLevel level, BlockPos helm, Direction facing, List<Taken> taken) {
        ControlMode[] modes = ControlMode.values();
        List<PropulsionReadout.Row> rows = new ArrayList<>(taken.size());
        for (Taken one : taken) {
            BlockPos at = helm.offset(world(one.offset(), facing));
            String old = modes[Math.max(0, Math.min(modes.length - 1, one.mode()))].name().toLowerCase(Locale.ROOT);
            if (!level.isLoaded(at)) {
                rows.add(new PropulsionReadout.Row(one.offset(), at, PropulsionReadout.State.UNLOADED, old, one.input(), "", 0f));
            } else if (level.getBlockEntity(at) instanceof AbstractThrusterBlockEntity thruster && thruster.isController()) {
                PropulsionThrusterAccessor read = (PropulsionThrusterAccessor) thruster;
                rows.add(new PropulsionReadout.Row(one.offset(), at, PropulsionReadout.State.THERE, old, one.input(),
                        read.void_reclaimer$controlMode().name().toLowerCase(Locale.ROOT), read.void_reclaimer$digitalInput()));
            } else {
                rows.add(new PropulsionReadout.Row(one.offset(), at, PropulsionReadout.State.GONE, old, one.input(), "", 0f));
            }
        }
        return rows;
    }

    /**
     * {@code debug propulsion forget}: takes thruster number {@code index} of {@code taken} (all of them when {@code index} is negative)
     * off the list. One that is there goes back to its old mode and input, as {@link #giveBack} does; one in an unloaded chunk, or gone,
     * is only forgotten (Propulsion loads every thruster as {@code NORMAL}). Returns how many were given back and how many only forgotten.
     */
    public static int[] forget(ServerLevel level, BlockPos helm, Direction facing, List<Taken> taken, int index) {
        List<Taken> chosen = new ArrayList<>();
        if (index < 0) {
            chosen.addAll(taken);
        } else if (index < taken.size()) {
            chosen.add(taken.get(index));
        }
        int total = chosen.size();
        int back = 0;
        for (PropulsionReadout.Row row : rows(level, helm, facing, chosen)) {
            if (row.state() == PropulsionReadout.State.THERE) {
                back++;
            }
        }
        giveBack(level, helm, facing, chosen);
        if (index < 0) {
            taken.clear();
        } else if (total > 0) {
            taken.remove(index);
        }
        return new int[] {back, total - back};
    }

    /** {@code offset} (from the Helm, in the level) in the frame of a Helm facing {@code facing}: as it would be from a Helm facing north. */
    static BlockPos local(BlockPos offset, Direction facing) {
        return offset.rotate(inverse(turn(facing)));
    }

    /** The other way from {@link #local}: an offset in the frame of a Helm facing {@code facing} as it lies in the level. */
    static BlockPos world(BlockPos local, Direction facing) {
        return local.rotate(turn(facing));
    }

    /** The turn from north to {@code facing}; none for up or down, which a Helm never faces. */
    private static Rotation turn(Direction facing) {
        return switch (facing) {
            case EAST -> Rotation.CLOCKWISE_90;
            case SOUTH -> Rotation.CLOCKWISE_180;
            case WEST -> Rotation.COUNTERCLOCKWISE_90;
            default -> Rotation.NONE;
        };
    }

    private static Rotation inverse(Rotation rotation) {
        return switch (rotation) {
            case CLOCKWISE_90 -> Rotation.COUNTERCLOCKWISE_90;
            case COUNTERCLOCKWISE_90 -> Rotation.CLOCKWISE_90;
            default -> rotation;
        };
    }

    /** What a thruster holds for the Helm's readout: fuel in mB and energy in FE, with their capacities. */
    record Held(int fuel, int fuelCapacity, int energy, int energyCapacity) {
        static final Held NONE = new Held(0, 0, 0, 0);
    }

    /**
     * What {@code thruster}, one the Helm flies, holds for its readout, or {@link Held#NONE} for one not Propulsion's. A liquid one holds
     * its fuel, an ion one its energy (Propulsion gives an ion thruster's energy as its "fuel" too, so it is read as energy here), a solid
     * fuel or creative one nothing. A multiblock's controller speaks for the whole.
     */
    static Held held(ThrusterLike thruster) {
        if (!(thruster instanceof Adapter adapter)) {
            return Held.NONE;
        }
        if (adapter.thruster() instanceof IonThrusterBlockEntity ion) {
            return new Held(0, 0, ion.getEnergyStoredFe(), ion.getTotalEnergyCapacityForComputer());
        }
        return new Held(adapter.thruster().getFuelAmountMb(), adapter.thruster().getFuelCapacityMb(), 0, 0);
    }

    /**
     * {@code thruster} as the Mk II's balance view reads it ({@code ship/balance/ShipBalances}), changing nothing: it is not taken from
     * redstone, not stamped, and its learned full force is only looked up, never learned here ({@link Adapter#maxForce} learns from what
     * it pushes, and a read just after a redstone change would learn a wrong full force that the Helm then flies by). Its block is the
     * controller's, the cube's lowest corner in a multiblock; it pushes from the cube's middle ({@code width} blocks a side, 1 for a
     * single block), the way Propulsion gives it now (a vector thruster at its current swing, not turned to the nearest face as the Helm
     * flies it), with its force now and its learned full force (0 until a Helm has learned it) in our units, as the Helm counts them.
     */
    public static com.voidreclaimer.ship.balance.ShipBalance.Read balanceRead(AbstractThrusterBlockEntity thruster) {
        BlockPos pos = thruster.getBlockPos();
        net.minecraft.world.phys.Vec3 at = middle(thruster);
        Vector3d push = thruster.getThrustDirectionLocal();
        Learned learned = LEARNED.get(thruster);
        return new com.voidreclaimer.ship.balance.ShipBalance.Read(pos, at, new net.minecraft.world.phys.Vec3(push.x, push.y, push.z),
                new Adapter(thruster).force(), learned == null ? 0.0 : learned.full);
    }

    /** The middle of {@code thruster}'s cube, where Propulsion pushes it from: {@code width} blocks a side from its controller's corner. */
    static net.minecraft.world.phys.Vec3 middle(AbstractThrusterBlockEntity thruster) {
        double side = Math.max(1, thruster.width);
        return net.minecraft.world.phys.Vec3.atLowerCornerOf(thruster.getBlockPos()).add(side * 0.5, side * 0.5, side * 0.5);
    }

    /** {@code thruster} as the Helm flies it, for a test: it takes nothing from redstone and stamps nothing. */
    public static ThrusterLike asFlown(AbstractThrusterBlockEntity thruster) {
        return new Adapter(thruster);
    }

    /** Whether a full force has been learned for {@code thruster}, or one is being learned: for a test that a read learns nothing. */
    public static boolean learning(AbstractThrusterBlockEntity thruster) {
        return LEARNED.containsKey(thruster);
    }

    /** A Propulsion thruster as the Helm sees it: its push in the ship's frame, its force in our units, its throttle its digital input. */
    private record Adapter(AbstractThrusterBlockEntity thruster) implements ThrusterLike {
        @Override
        public BlockPos getBlockPos() {
            return thruster.getBlockPos();
        }

        /** The middle of its whole cube, where Propulsion pushes it from, not its controller's block. */
        @Override
        public net.minecraft.world.phys.Vec3 pushPoint() {
            return middle(thruster);
        }

        /** Where it pushes now: a vector thruster counts at its current swing (owner's default, {@code n1115f-i100-vector}). */
        @Override
        public Direction pushDirection() {
            Vector3d push = thruster.getThrustDirectionLocal();
            return Direction.getNearest(push.x, push.y, push.z);
        }

        /**
         * Its full force, learned from its push once its input has held for {@link #STEADY_TICKS} at a fifth of full or more and it is
         * neither starting up nor fading out; 0 until then.
         */
        @Override
        public double maxForce() {
            float input = ((PropulsionThrusterAccessor) thruster).void_reclaimer$digitalInput();
            long now = thruster.getLevel() == null ? 0L : thruster.getLevel().getGameTime();
            Learned learned = LEARNED.computeIfAbsent(thruster, key -> new Learned(input, now));
            if (Math.abs(input - learned.input) > 1.0e-4f) {
                learned.input = input;
                learned.since = now;
            }
            float share = thruster.getEffectiveThrottle();
            if (now - learned.since >= STEADY_TICKS && share >= LEARN_FROM && !thruster.isStartingUp() && !thruster.isFadingOut()) {
                learned.full = force() / share;
            }
            return learned.full;
        }

        /** Propulsion pushes {@code getCurrentThrust()} over its thrust units per kN each physics tick, as {@code ThrusterPush} pushes {@code force()}. */
        @Override
        public double force() {
            return thruster.getCurrentThrust() / PropulsionConfig.getThrustUnitsPerKnOrDefault();
        }

        /** Passes the throttle on only when it moves by {@link #INPUT_STEP} or more, or goes to 0 or full (see there). */
        @Override
        public void setCommandedThrottle(double throttle) {
            float target = (float) Math.max(0.0, Math.min(1.0, throttle));
            float now = ((PropulsionThrusterAccessor) thruster).void_reclaimer$digitalInput();
            if (target <= 0f || target >= 1f || Math.abs(target - now) >= INPUT_STEP) {
                thruster.setDigitalInput(target);
            }
        }
    }
}
