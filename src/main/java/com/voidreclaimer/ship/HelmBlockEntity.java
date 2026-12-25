package com.voidreclaimer.ship;

import com.voidreclaimer.Config;
import com.voidreclaimer.debug.HelmTrace;
import com.voidreclaimer.debug.PropulsionReadout;
import com.voidreclaimer.flight.FlightSettings;
import com.voidreclaimer.network.HelmReadoutPayload;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.neoforged.neoforge.network.PacketDistributor;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.ship.motion.ShipG;
import com.voidreclaimer.ship.motion.ShipKeeper;
import com.voidreclaimer.station.DockingClampBlockEntity;
import com.voidreclaimer.registry.ModBlockEntities;
import dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaterniond;
import org.joml.Vector3d;
import software.bernie.geckolib.animatable.GeoBlockEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.PlayState;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

/**
 * The Helm's brain. Every tick with a pilot in the chair it looks at the ship, lists its thrusters and sets their throttles
 * from the pilot's keys ({@link PilotInput}, synced from the client) through {@link ThrustAllocator}. The ship's forward is
 * the way the chair faces; right and up follow. Without a ship (the Helm stands in the world) it does nothing.
 */
public class HelmBlockEntity extends BlockEntity implements ShipChair, com.voidreclaimer.ship.identity.VesselBlock, GeoBlockEntity, com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation,
        com.voidreclaimer.machine.MachineGoggles.Readout {
    public static final String CONTROLLER = "helm";
    /** Below this speed (blocks per second) or spin (radians per second) a hold treats the ship as stopped. */
    public static final double HOLD_DEADBAND = 0.05;
    /** The speed or spin at which a hold reaches full throttle; below it the hold eases off in proportion. */
    public static final double HOLD_RAMP = 1.0;
    /**
     * An axis drifting slower than this has its drift taken off outright, in blocks a second. Twice the dead band, so it overlaps the
     * speeds where the holds still push. Just over the dead band they ask a thruster for about {@link ThrustAllocator#DEAD_ZONE}, and
     * a turn asked for at the same time can take that under what a thruster opens for: measured, a ship drifting at 0.0512 on one axis
     * with every thruster shut.
     */
    static final double TAKE_OFF_BAND = 2 * HOLD_DEADBAND;
    /** A speed no vessel has, blocks a second: asked what it could take off this, a ship answers with all its thrusters can give. */
    private static final double FASTER_THAN_ANY = 1.0e9;
    public static final String SIT_ANIMATION = "turn_180";
    /** In the data clients get, never in the save: the chair follows whoever is sitting, and that is worked out every tick. */
    public static final String CHAIR_TURNED = "chair_turned";
    /** Held: the chair rests facing whoever walks up to it, so if it went back when the turn ended, its backrest would stand in front of the pilot. */
    /** Ticks between looks at the block above, for the top of the chair. */
    private static final int TOP_TICKS = 20;
    /** Ticks between looks for the vessel's name and the clamp that holds it: a station can carry thousands of block entities. */
    private static final int NAME_TICKS = 20;
    /** Ticks between looks for the nearest free Docking Clamp; the approach's numbers are worked out every tick. */
    private static final int APPROACH_TICKS = 10;
    /** The longest name the HUD is sent; its row cuts a name to fit anyway. */
    static final int NAME_LIMIT = 64;
    /** What a parked Helm holds with: the dampener and the RCS lock, steered by nothing. */
    private static final FlightSettings PARKED = new FlightSettings(true, false, true, false);
    private static final String PARKED_TAG = "parked";
    private static final String ENERGY_TAG = "energy";
    /** Its vessel's number in the register ({@code ship/identity}). */
    private static final String VESSEL_NUMBER_TAG = "vessel_number";
    /** Saved: the pilot the Helm last told of ({@link com.voidreclaimer.api.event.HelmPilotEvent}), by id and name; absent with none. */
    private static final String TOLD_PILOT_TAG = "told_pilot";
    private static final String TOLD_PILOT_NAME_TAG = "told_pilot_name";
    /** Saved: whether a Helm that lost its script coasts (absent or false: it holds), and whether it is holding after such a loss. */
    private static final String SCRIPT_COAST_TAG = "script_loss_coast";
    private static final String LOSS_HOLD_TAG = "script_loss_hold";
    /** The Create Propulsion thrusters this Helm took from redstone ({@link PropulsionThrusters}), to give back. */
    private static final String PROPULSION_TAG = "propulsion_taken";
    /** Ticks between asking a script's computer whether it is still there: nothing tells the Helm when it goes. */
    static final int SCRIPT_TICKS = 20;
    private static final RawAnimation SIT = RawAnimation.begin().thenPlayAndHold("animation.void_reclaimer.helm." + SIT_ANIMATION);

    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    /**
     * Whether the chair is turned for a pilot. It goes to clients with the block entity, not as a one-off animation, so a client
     * that picks the Helm up while someone is sitting (out of a portal, at a relog) turns the chair as well.
     */
    private boolean chairTurned;
    /**
     * The parking hold (saved): with nobody in the chair the Helm still stops its vessel's drift and spin, as a seated pilot's dampener
     * and RCS lock would. Off by default: a vessel its pilot steps out of coasts, as it always has.
     */
    private boolean parked;
    /**
     * The Create Propulsion thrusters this Helm flies now, each with the mode and input it had: saved, so they go back to them even after a
     * crash ({@link PropulsionThrusters}, i100).
     */
    private final List<PropulsionThrusters.Taken> propulsion = new ArrayList<>();
    /**
     * The script flying this Helm, the hold after its loss and the vessel this Helm matches speed with ({@link HelmScriptState}): the script
     * and the match are server only and not saved; the match's dampener, a pilot's or the parking hold's, stops the drift relative to that
     * vessel, so the two fly together, and is dropped when that vessel goes or gets too far off ({@link SpeedMatch#inRange}).
     */
    private final HelmScriptState state = new HelmScriptState();
    /** Its Forge Energy, which charges its pilot's body, and what it gave them last. */
    private final HelmPower power = new HelmPower(this::setChanged);
    /**
     * The script flying this Helm (server only, not saved), or null: a computer's six axes, its dampener and its RCS lock, used only
     * while nobody sits here and no clamp holds the vessel. Both holds are on for a computer new to the Helm. {@code computer} is whatever the computer side knows its computer by, compared with
     * {@code equals}; this class learns nothing more of it.
     */
    public record Script(Computer computer, PilotAxes axes, boolean dampener, boolean rcsLock, @Nullable Autopilot autopilot) {
        /** {@code computer} new to a Helm: no axis touched, both holds on, no command. */
        static Script fresh(Computer computer) {
            return new Script(computer, PilotAxes.NONE, true, true, null);
        }

        /**
         * What the steering is told for this script: its two holds, never creative thrusters, the nose swung toward a way only
         * while its autopilot names one ({@code facing}), and the dampener on whatever the script set while its autopilot names a
         * velocity ({@code moving}): the dampener is what brings the vessel to it.
         */
        FlightSettings settings(boolean facing, boolean moving) {
            return new FlightSettings(dampener || moving, false, rcsLock, facing);
        }

        /** The same script with nothing asked of the vessel: no axis and no command, its two holds as they were. */
        Script idle() {
            return new Script(computer, PilotAxes.NONE, dampener, rcsLock, null);
        }
    }

    /**
     * A script's computer, as the Helm knows it: something to compare ({@code equals}) and to ask whether it is still attached. A
     * computer that was shut down, moved, broken or cut off says no, and the Helm drops its input ({@link #scriptLost}).
     */
    public interface Computer {
        boolean attached();

        /** How {@code debug helm} names this computer: its id and side, for one CC knows. */
        default String describe() {
            return "a computer";
        }
    }

    /**
     * The pilot the Helm last told the game bus of (saved), or null: a change from it is a {@code HelmPilotEvent}. Saved because a Helm
     * is written out and read back when its vessel docks, with its pilot still seated, and because a pilot seated when the server
     * stops has left by the time the Helm is loaded again.
     */
    @Nullable
    private java.util.UUID toldPilot;
    private String toldPilotName = "";
    /** When a pilot was last told the match was lost to distance (server only, not saved; n1116z-ap-match-end-hud). */
    private long matchLostTold = -1;
    /**
     * The numbers of the commands this Helm's script gave and how the last one ended (server only, not saved;
     * n1116z-ap-command-serial, -last-end and -self-flag).
     */
    private final CommandLog commands = new CommandLog();
    /** The docking phase of the Helm's last tick (server only, not saved; n1116z-ap-autopilot-phase). */
    @Nullable
    private String dockPhase;
    /** Whether the nose is on the way the script's facing command wants it, as of the Helm's last tick; null when none asked (server only, not saved; n1116z-ap-face-reached). */
    @Nullable
    private Boolean faceReached;
    /** Whether the command wanted a way of the nose on the last tick ({@code Situation.faced}); not saved, and not kept past a command. */
    private boolean faceWanted;
    /** What the Helm found last tick, for the HUD and the peripheral. */
    private volatile Readout readout = Readout.EMPTY;
    /**
     * The seat this Helm spawned (server only, not saved). Kept here because an entity added to a chunk that is not yet
     * entity-ticking is invisible to entity lookups until the chunk is, which would lose the pilot for those ticks;
     * {@link HelmSeats} keeps such a seat moving.
     */
    @Nullable
    private HelmSeat seat;
    private final CrewControls controls = new CrewControls(this);
    /** The vessel's name, whether a clamp holds it and the station's name (a name "" when none); looked up every {@link #NAME_TICKS}. */
    private String vessel = "";
    /** Its vessel's number in the register, 0 before it has one: the vessel keeps its name and log by it through a dock, a portal or a set-down. */
    private int vesselNumber;
    private boolean docked;
    /** Parked in a hangar: the vessel is cargo there, so its Helms leave the carrier's thrusters alone ({@code station/DockHolder#idlesHelms}). */
    private boolean parkedInHangar;
    private String dockedTo = "";
    private boolean named;
    /** The thrusters aboard (the station's too while docked), counted with the names, for the goggles. */
    private int thrusters;
    /** The clamp the approach is shown to (server only, not saved), and the game time it was picked; picked again every {@link #APPROACH_TICKS}. */
    @Nullable
    private DockingClampBlockEntity approachClamp;
    private long approachPicked = -APPROACH_TICKS;
    /** A script's {@code approachDock}: the game time it was given, and whether it is sending the hull in to the face (server only, not saved). */
    private long approachSince;
    private boolean approachSeating;
    /** For how many ticks the command's vessel has now waited off its clamp ({@link Autopilot.ApproachDock#waiting}); none once the clamp would take it. */
    private int approachWaited;
    /** The block of the ship that command brings to the clamp's cell, in the ship's plot, and the game time it was picked. */
    @Nullable
    private BlockPos approachHull;
    private long approachHullPicked;
    /** What the goggles said when the client was last told (server), and what it was told (client). */
    private int shown;
    private Goggles seen = Goggles.NONE;

    /**
     * What the goggles say of a Helm: who sits in it, the vessel it stands on and the station holding that vessel, and how many thrusters
     * it can fire, and where the vessel stands round the black hole whose pull reaches it ({@code standing} empty when none does, or
     * before its first look; else {@code none}, {@code orbit} or {@code held}, {@code distance} blocks from its middle, in {@code band},
     * an {@link com.voidreclaimer.space.OrbitRules.Band} in lower case; black holes Phase 5). The client only hears them from the server,
     * in the block's update tag.
     */
    record Goggles(String pilot, boolean onShip, String vessel, boolean docked, String dockedTo, int thrusters, boolean parked, int script,
            String standing, int distance, String band, int power) {
        /**
         * {@code script}: no script, a script at the Helm that flies, the hold after a script's loss, or a script at the Helm that waits
         * because a pilot sits or a clamp holds the vessel (n1116z-ap-goggles-waits).
         */
        static final int NO_SCRIPT = 0, SCRIPT = 1, SCRIPT_LOST = 2, SCRIPT_WAITS = 3;
        /** {@code power}: nothing to say of it, charging the one in the chair now, or none to charge a pilot with ({@link HelmPower#outOfPower()}). */
        static final int POWERED = 0, CHARGING = 1, NO_POWER = 2;
        static final Goggles NONE = new Goggles("", false, "", false, "", 0, false, NO_SCRIPT, "", 0, "", POWERED);

        CompoundTag save() {
            CompoundTag tag = new CompoundTag();
            tag.putString("pilot", pilot);
            tag.putBoolean("on_ship", onShip);
            tag.putString("vessel", vessel);
            tag.putBoolean("docked", docked);
            tag.putString("docked_to", dockedTo);
            tag.putInt("thrusters", thrusters);
            tag.putBoolean("parked", parked);
            tag.putInt("script", script);
            tag.putString("standing", standing);
            tag.putInt("hole_distance", distance);
            tag.putString("band", band);
            tag.putInt("power", power);
            return tag;
        }

        static Goggles read(CompoundTag tag) {
            return new Goggles(tag.getString("pilot"), tag.getBoolean("on_ship"), tag.getString("vessel"), tag.getBoolean("docked"),
                    tag.getString("docked_to"), tag.getInt("thrusters"), tag.getBoolean("parked"), tag.getInt("script"), tag.getString("standing"),
                    tag.getInt("hole_distance"), tag.getString("band"), tag.getInt("power"));
        }

        void lines(List<net.minecraft.network.chat.Component> lines) {
            if (pilot.isEmpty()) {
                say(lines, net.minecraft.ChatFormatting.GRAY, "helm.no_pilot");
            } else {
                say(lines, net.minecraft.ChatFormatting.AQUA, "helm.pilot", pilot);
            }
            if (power == CHARGING) {
                say(lines, net.minecraft.ChatFormatting.AQUA, "helm.charging");
            } else if (power == NO_POWER) {
                say(lines, net.minecraft.ChatFormatting.GRAY, "helm.no_power");
            }
            if (!onShip) {
                say(lines, net.minecraft.ChatFormatting.GOLD, "helm.not_on_vessel");
                // What makes blocks a vessel is another block's work, which nothing else about a Helm says (first-vessel-words).
                say(lines, net.minecraft.ChatFormatting.GRAY, "helm.next_step");
                return;
            }
            if (vessel.isBlank()) {
                say(lines, net.minecraft.ChatFormatting.GRAY, "helm.vessel_unnamed");
            } else {
                say(lines, net.minecraft.ChatFormatting.GRAY, "helm.vessel", vessel);
            }
            if (docked) {
                if (dockedTo.isBlank()) {
                    say(lines, net.minecraft.ChatFormatting.AQUA, "helm.docked_unnamed");
                } else {
                    say(lines, net.minecraft.ChatFormatting.AQUA, "helm.docked", dockedTo);
                }
            }
            if (!standing.isEmpty()) {
                net.minecraft.network.chat.Component where = net.minecraft.network.chat.Component.translatable("goggles.void_reclaimer.helm.band." + band);
                switch (standing) {
                    case "orbit" -> say(lines, net.minecraft.ChatFormatting.AQUA, "helm.orbit", distance, where);
                    case "held" -> say(lines, net.minecraft.ChatFormatting.AQUA, "helm.held", distance, where);
                    default -> say(lines, net.minecraft.ChatFormatting.GOLD, "helm.not_in_orbit", distance, where);
                }
            }
            if (thrusters > 0) {
                say(lines, net.minecraft.ChatFormatting.GRAY, "helm.thrusters", thrusters);
            } else {
                say(lines, net.minecraft.ChatFormatting.GOLD, "helm.no_thrusters");
            }
            if (parked) {
                say(lines, net.minecraft.ChatFormatting.AQUA, "helm.parked");
            }
            if (script == SCRIPT) {
                say(lines, net.minecraft.ChatFormatting.AQUA, "helm.script");
            } else if (script == SCRIPT_LOST) {
                say(lines, net.minecraft.ChatFormatting.GOLD, "helm.script_lost");
            } else if (script == SCRIPT_WAITS) {
                say(lines, net.minecraft.ChatFormatting.GRAY, "helm.script_waits");
            }
        }

        private static void say(List<net.minecraft.network.chat.Component> lines, net.minecraft.ChatFormatting style, String key, Object... args) {
            com.voidreclaimer.machine.MachineGoggles.say(lines, style, key, args);
        }
    }

    /** What the Helm saw last tick: whether it is on a ship, how many thrusters, and what the ship can do. */
    /**
     * What the Helm sees of its ship, for the HUD and the peripheral. {@code move} and {@code turn} are the six-way
     * coverage of the thrusters (see {@link ThrustAllocator#translationCoverage}); {@code velocity} is the ship's speed
     * along the Helm's forward, right and up axes in blocks per second; {@code spin} is its turning rate as the pilot
     * reads it, roll right, nose up and yaw right, in degrees per second. {@code vessel} is the vessel's name, {@code docked} whether
     * a Docking Clamp holds it and {@code dockedTo} that station's name; a name is "" when there is none. {@code approach} is the way in
     * to the nearest free Docking Clamp on another ship within config {@code ship.dockingRange} (64 by default), for docking mode
     * (UI 5.3); null when there is none, or while docked. {@code speedCap} is the Helm's top speed in blocks per second (config
     * {@code ship.helmSpeedCap}), sent so the HUD can say when the cap, not the thrusters, holds the ship back; 0 where there is none.
     * {@code acceleration} is the most the thrusters can speed the ship up one way, in blocks a second squared: their strongest push
     * ({@link ThrustAllocator#strongestPush}) over the ship's mass, 0 when the mass is not known; the pilot's black hole row marks the
     * vessel's own point of no return by it. {@code hullLoad} is the load the vessel's blocks feel, in g ({@link ShipG.Reading#load}, what
     * wears them), and {@code hullLimit} what they hold before they wear (config {@code blockWear.gLimit}, 0 while G-force wear is off):
     * the pilot's hull row warns from 70% of it (n1118c-hud-ship-g). {@code matched} is the name of the vessel the Helm matches speed
     * with ("" for one with none), null while it matches none; {@code parked} whether its parking hold is on (L88: the pilot's speed row
     * and leave row say so). {@code orbit} is the vessel's standing round the black hole whose pull reaches it, with its closest and
     * farthest pass and lap ({@link com.voidreclaimer.space.OrbitReadout}, from the server's once-a-second look), null while it has none
     * (beyond every pull, and for a second or two after it loads or comes in reach; bh5-orbit-readout-sync).
     */
    public record Readout(boolean onShip, int thrusters, double[] move, double[] turn, double fuel, double fuelCapacity,
                          int energy, int energyCapacity, double[] velocity, double[] spin, Attitude attitude, String vessel, boolean docked,
                          String dockedTo, @Nullable DockingApproach approach, double speedCap, double acceleration, double hullLoad, double hullLimit,
                          @Nullable String matched, boolean parked, @Nullable com.voidreclaimer.space.OrbitReadout orbit) {
        public static final Readout EMPTY = new Readout(false, 0, new double[6], new double[6], 0, 0, 0, 0, new double[3], new double[3], Attitude.LEVEL, "", false, "",
                null, 0.0, 0.0, 0.0, 0.0);

        /** A readout matching no vessel, its parking hold off. */
        public Readout(boolean onShip, int thrusters, double[] move, double[] turn, double fuel, double fuelCapacity, int energy, int energyCapacity,
                       double[] velocity, double[] spin, Attitude attitude, String vessel, boolean docked, String dockedTo, @Nullable DockingApproach approach,
                       double speedCap, double acceleration, double hullLoad, double hullLimit) {
            this(onShip, thrusters, move, turn, fuel, fuelCapacity, energy, energyCapacity, velocity, spin, attitude, vessel, docked, dockedTo, approach,
                    speedCap, acceleration, hullLoad, hullLimit, null, false);
        }

        /** A readout with no standing round a black hole. */
        public Readout(boolean onShip, int thrusters, double[] move, double[] turn, double fuel, double fuelCapacity, int energy, int energyCapacity,
                       double[] velocity, double[] spin, Attitude attitude, String vessel, boolean docked, String dockedTo, @Nullable DockingApproach approach,
                       double speedCap, double acceleration, double hullLoad, double hullLimit, @Nullable String matched, boolean parked) {
            this(onShip, thrusters, move, turn, fuel, fuelCapacity, energy, energyCapacity, velocity, spin, attitude, vessel, docked, dockedTo, approach,
                    speedCap, acceleration, hullLoad, hullLimit, matched, parked, null);
        }
        public static final StreamCodec<ByteBuf, Readout> STREAM_CODEC = StreamCodec.of(Readout::write, Readout::read);

        public double speed() {
            return Math.sqrt(velocity[0] * velocity[0] + velocity[1] * velocity[1] + velocity[2] * velocity[2]);
        }

        /** Whether the cap holds the ship: within the last {@link #HOLD_RAMP} blocks a second under it, where the keys ease off, or over it. */
        public boolean atCap() {
            return speedCap > 0.0 && speed() >= speedCap - HOLD_RAMP;
        }

        private static void write(ByteBuf buf, Readout r) {
            buf.writeBoolean(r.onShip);
            buf.writeInt(r.thrusters);
            floats(buf, r.move);
            floats(buf, r.turn);
            buf.writeFloat((float) r.fuel);
            buf.writeFloat((float) r.fuelCapacity);
            buf.writeInt(r.energy);
            buf.writeInt(r.energyCapacity);
            floats(buf, r.velocity);
            floats(buf, r.spin);
            Attitude.STREAM_CODEC.encode(buf, r.attitude);
            ByteBufCodecs.STRING_UTF8.encode(buf, r.vessel);
            buf.writeBoolean(r.docked);
            ByteBufCodecs.STRING_UTF8.encode(buf, r.dockedTo);
            buf.writeBoolean(r.approach != null);
            if (r.approach != null) {
                DockingApproach.STREAM_CODEC.encode(buf, r.approach);
            }
            buf.writeFloat((float) r.speedCap);
            buf.writeFloat((float) r.acceleration);
            buf.writeFloat((float) r.hullLoad);
            buf.writeFloat((float) r.hullLimit);
            buf.writeBoolean(r.matched != null);
            if (r.matched != null) {
                ByteBufCodecs.STRING_UTF8.encode(buf, r.matched);
            }
            buf.writeBoolean(r.parked);
            buf.writeBoolean(r.orbit != null);
            if (r.orbit != null) {
                com.voidreclaimer.space.OrbitReadout.STREAM_CODEC.encode(buf, r.orbit);
            }
        }

        private static Readout read(ByteBuf buf) {
            return new Readout(buf.readBoolean(), buf.readInt(), floats(buf, 6), floats(buf, 6), buf.readFloat(), buf.readFloat(),
                    buf.readInt(), buf.readInt(), floats(buf, 3), floats(buf, 3), Attitude.STREAM_CODEC.decode(buf),
                    ByteBufCodecs.STRING_UTF8.decode(buf), buf.readBoolean(), ByteBufCodecs.STRING_UTF8.decode(buf),
                    buf.readBoolean() ? DockingApproach.STREAM_CODEC.decode(buf) : null, buf.readFloat(), buf.readFloat(), buf.readFloat(), buf.readFloat(),
                    buf.readBoolean() ? ByteBufCodecs.STRING_UTF8.decode(buf) : null, buf.readBoolean(),
                    buf.readBoolean() ? com.voidreclaimer.space.OrbitReadout.STREAM_CODEC.decode(buf) : null);
        }

        private static void floats(ByteBuf buf, double[] values) {
            for (double v : values) {
                buf.writeFloat((float) v);
            }
        }

        private static double[] floats(ByteBuf buf, int count) {
            double[] out = new double[count];
            for (int i = 0; i < count; i++) {
                out[i] = buf.readFloat();
            }
            return out;
        }
    }

    /** Whether the pilot's push runs on empty, and was told of ({@link #sayDry}). */
    private OutOfPower outOfPower = OutOfPower.IDLE;

    public HelmBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.HELM.get(), pos, state);
    }

    public Readout readout() {
        return readout;
    }

    /** Whether the parking hold is on: the Helm holds its vessel still while nobody sits in it. */
    public boolean parked() {
        return parked;
    }

    public void setParked(boolean parked) {
        if (this.parked != parked) {
            this.parked = parked;
            setChanged();
            if (level != null) {
                level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
            }
        }
    }

    /**
     * Whether this Helm is set to hold its vessel with the parking hold: nobody in the chair, no script at it, and its parking switch on
     * or the hold after a script's loss kept (which is the parking hold without its switch). Whether a clamp holds the vessel instead, and
     * whether anything aboard can push, are {@link #parkedAboard}'s: its own tick's {@code docked} is not saved, and is unset before its first tick.
     */
    public boolean parkingHolds() {
        return pilot() == null && state.script() == null && (parked || state.holdsAfterLoss());
    }

    /**
     * Whether a Helm aboard {@code ship} holds it with its parking hold ({@link #parkingHolds}), with no Docking Clamp holding the vessel
     * (read from the clamp's saved list, {@link #holdingClamp}) and a thruster of ours aboard that can push now ({@link ThrusterLike#maxForce}
     * above 0: an ion thruster with energy, a chemical one with fuel and spin), as an Anchor holds only with energy stored: a hold with
     * nothing to push with holds nothing. One a computer holds is not counted (the Helm does not fly it), nor are Create Propulsion's
     * thrusters (their force is learned in flight, not read).
     * An orbit catch-up leaves such a vessel where it woke, as a Station Anchor's (the owner's yes to n1212c-idea-parked-helm-holds-catchup),
     * and {@code debug orbit} names it.
     */
    public static boolean parkedAboard(ServerLevel level, ServerSubLevel ship) {
        List<HelmBlockEntity> parkedHelms = new ArrayList<>();
        boolean canPush = false;
        for (BlockEntity entity : Ships.entitiesOf(level, ship)) {
            if (entity instanceof HelmBlockEntity helm && helm.parkingHolds()) {
                parkedHelms.add(helm);
            } else if (entity instanceof ThrusterLike thruster && !thruster.computerHeld() && thruster.maxForce() > 0.0) {
                canPush = true;
            }
        }
        if (!canPush) {
            return false;
        }
        for (HelmBlockEntity helm : parkedHelms) {
            if (helm.holdingClamp() == null) {
                return true;
            }
        }
        return false;
    }

    /**
     * Ends the hold the Helm keeps after a script was lost, if it keeps one: the Helm is then empty, or parked if the parking switch is on
     * (n1116z-ap-clear-loss-hold). True if there was a hold to end. A pilot's hand or a script that speaks again ends it too.
     */
    public boolean endLossHold() {
        if (!state.endLossHold()) {
            return false;
        }
        setChanged();
        return true;
    }

    /**
     * The phase of the docking a script's {@code approachDock} is in, as of the Helm's last tick: {@link Autopilot.ApproachDock#phase}, or
     * null with no such command or before the Helm has ticked since it was given (n1116z-ap-autopilot-phase).
     */
    @Nullable
    public String dockPhase() {
        return state.command() instanceof Autopilot.ApproachDock ? dockPhase : null;
    }

    /**
     * Whether the nose is on the way the script's {@code faceDirection} or {@code faceVelocity} wants it ({@link Autopilot#onWay}), as of
     * the Helm's last tick; null with no such command, with one that has no wish now (a {@code faceVelocity} going nowhere), and before
     * the Helm has ticked since the command changed (n1116z-ap-face-reached).
     */
    @Nullable
    public Boolean faceReached() {
        return state.command() instanceof Autopilot.FaceDirection || state.command() instanceof Autopilot.FaceVelocity ? faceReached : null;
    }

    /** The script at this Helm, or null. */
    @Nullable
    public Script script() {
        return state.script();
    }

    /** Whether the pilot held a key last tick, for {@link #sayAnchorHolds}. Not saved. */
    private boolean keyHeld;

    /**
     * Tells {@code pilot} on the action bar, as a key goes down, that the vessel's own Station Anchor holds it still: it takes every push
     * off again, and a pilot whose first vessel is joined by one took the dead keys for a fault. Nothing for a docked vessel, which the
     * pilot's lines say.
     */
    private void sayAnchorHolds(net.minecraft.server.level.ServerLevel server, dev.ryanhcode.sable.sublevel.ServerSubLevel ship, @Nullable Player pilot) {
        boolean before = keyHeld;
        keyHeld = pilot != null && pilot.getData(ModAttachments.PILOT_INPUT).isActive();
        if (keyHeld && !before && !docked && com.voidreclaimer.station.AnchorHold.holdsNow(server, ship)) {
            pilot.displayClientMessage(net.minecraft.network.chat.Component.translatable("message.void_reclaimer.helm.anchor_holds")
                    .withStyle(net.minecraft.ChatFormatting.YELLOW), true);
        }
    }

    /**
     * Whether whoever flies this Helm asks it to move or turn now: the seated pilot holds one of the six axes' keys
     * ({@link PilotInput#isActive}; the mouse, a look, does not count), or, with nobody seated, a script's axes are touched. A Repair Bay
     * reads it to let its vessel go ({@code station/BayHolds}).
     */
    public boolean flyingAsked() {
        Player sitting = pilot();
        if (sitting != null) {
            return sitting.getData(ModAttachments.PILOT_INPUT).isActive();
        }
        Script script = state.script();
        return script != null && script.axes().isActive();
    }

    /** The number of the autopilot command that stands, rising with each new command, or 0 with none (n1116z-ap-command-serial). */
    public long commandSerial() {
        return commands.standing();
    }

    /**
     * The Helm's command log ends the command that stands as a clamp takes the vessel (inside {@code ShipDockedEvent}, told by {@link DockingAutopilots}): it
     * is the world's doing, and the log is told here so {@link #lastEnd} reads it. Returns the end, or null for no command.
     */
    @Nullable
    CommandLog.End endByDock(Autopilot command) {
        return commands.end(0, command.name(), Autopilot.DOCKED, false);
    }

    /** How the last autopilot command ended, or null when none has since this Helm was loaded (n1116z-ap-last-end). */
    @Nullable
    public CommandLog.End lastEnd() {
        return commands.last();
    }

    /**
     * {@code computer} takes this Helm with these axes, in place of any other script. Its dampener and RCS lock stay as it set them,
     * and are on for a computer new to the Helm. While a pilot sits or a clamp holds the vessel the axes are not kept
     * ({@link #scriptFlies}).
     */
    public void scriptInput(Computer computer, PilotAxes axes) {
        Autopilot before = command();
        changed(state.input(computer, axes, scriptCanFly(), now()));
        tellTaken(before);
    }

    /** {@code computer} sets its dampener, taking this Helm (with no axis touched) if it was not its script already. */
    public void scriptDampener(Computer computer, boolean dampener) {
        Autopilot before = command();
        changed(state.dampener(computer, dampener, now()));
        tellTaken(before);
    }

    /** {@code computer} sets its RCS lock, taking this Helm (with no axis touched) if it was not its script already. */
    public void scriptRcsLock(Computer computer, boolean rcsLock) {
        Autopilot before = command();
        changed(state.rcsLock(computer, rcsLock, now()));
        tellTaken(before);
    }

    /**
     * {@code computer} gives this Helm a command, taking it (with no axis touched) if it was not its script already; the command takes
     * the place of any before it. False when it is not kept: while a pilot sits or a clamp holds the vessel, as the axes are not.
     *
     * <p>The command before it has then ended, and is told so once this one stands ({@link Autopilot#REPLACED}), unless it was the
     * same computer's command of the same name: that one goes on, given again.
     */
    public boolean scriptAutopilot(Computer computer, Autopilot command) {
        long beforeSerial = commands.standing();
        HelmScriptState.Given given = state.give(computer, command, scriptCanFly(), now());
        changed(given.changed());
        Autopilot before = given.before();
        boolean own = given.own();
        boolean kept = given.kept();
        if (!command.equals(before)) {
            // Another way, or another command: what the last tick found of the old one says nothing of it.
            faceReached = null;
            faceWanted = false;
        }
        if (kept) {
            // The same computer giving the same name again goes on, and keeps its number; any other command is a new one.
            commands.give(before != null && own && before.name().equals(command.name()));
        }
        if (kept && level instanceof ServerLevel server) {
            // A clamp can take the vessel before this Helm ticks again: what tells of that end must know of the command from here.
            java.util.UUID ship = Ships.idAt(server, worldPosition);
            if (ship != null) {
                DockingAutopilots.flying(server, ship, this);
            }
        }
        if (before != null && !(own && kept && before.name().equals(command.name()))) {
            // Not kept, its own computer's command went to what keeps a command from standing; the tick would have said the same.
            tellEnded(before, kept || !own ? Autopilot.REPLACED : pilot() != null ? Autopilot.PILOT : Autopilot.DOCKED, beforeSerial, kept && own);
        }
        return kept;
    }

    /** The command this Helm's script holds, or null. */
    @Nullable
    private Autopilot command() {
        return state.command();
    }

    /** Tells the game bus that {@code command}, no longer this Helm's, ended for {@code reason}; nothing for no command. */
    private void tellEnded(@Nullable Autopilot command, String reason) {
        tellEnded(command, reason, 0, CommandLog.ownByReason(reason));
    }

    /**
     * {@link #tellEnded(Autopilot, String)} for the command numbered {@code serial} (0: the one that stands), noting in the log whether the
     * script caused the end ({@code own}): a command replaced by the same script's own new command did, one replaced by another computer did not.
     */
    private void tellEnded(@Nullable Autopilot command, String reason, long serial, boolean own) {
        CommandLog.End end = command == null ? null : commands.end(serial, command.name(), reason, own);
        // A Helm that is gone tells nothing: a clamp took its vessel (told then, DockingAutopilots) or its block was broken, and a
        // call that still reaches it (a computer's task queued before the dock) must not tell a second end.
        if (end != null && !isRemoved() && level instanceof ServerLevel server) {
            net.neoforged.neoforge.common.NeoForge.EVENT_BUS.post(new com.voidreclaimer.api.event.HelmAutopilotEndedEvent(server, worldPosition,
                    Ships.idAt(server, worldPosition), end.command(), reason, null, end.serial(), end.own()));
        }
    }

    /** Tells of the command {@code before} when a computer that took the Helm without one took it away: the script's own command stands. */
    private void tellTaken(@Nullable Autopilot before) {
        if (before != null && command() != before) {
            tellEnded(before, Autopilot.REPLACED);
        }
    }

    /**
     * {@code computer} tells this Helm to keep pace with the nearest other vessel in range, as {@link #scriptAutopilot} gives any
     * command. False when there is none (a command it had before then stands), on no ship, and when a command would not be kept.
     */
    public boolean scriptMatchVelocity(Computer computer) {
        ServerSubLevel ship = level instanceof ServerLevel server ? Ships.shipAt(server, worldPosition) : null;
        ServerSubLevel nearest = ship == null || !scriptCanFly() ? null : nearestVessel((ServerLevel) level, ship);
        if (nearest == null) {
            // Refused, and nothing is touched: not the match it had, not its command. Its own script has still spoken.
            if (state.owns(computer)) {
                scriptArrives();
            }
            return false;
        }
        return scriptAutopilot(computer, new Autopilot.MatchVelocity(nearest.getUniqueId()));
    }

    /**
     * {@code computer} tells this Helm to fly in to the nearest free Docking Clamp in range, the one the Helm shows the approach to,
     * as {@link #scriptAutopilot} gives any command. False when there is none (a command it had before then stands), on no ship,
     * and when a command would not be kept.
     */
    public boolean scriptApproachDock(Computer computer) {
        if (state.owns(computer) && state.command() instanceof Autopilot.ApproachDock standing) {
            // Given again while it stands: the same command to the same clamp, and the script has spoken.
            return scriptAutopilot(computer, standing);
        }
        ServerSubLevel ship = level instanceof ServerLevel server ? Ships.shipAt(server, worldPosition) : null;
        DockingClampBlockEntity clamp = ship == null || !scriptCanFly() ? null : DockingApproach.nearestClamp((ServerLevel) level, ship, Config.DOCKING_RANGE.get());
        if (clamp == null) {
            if (state.owns(computer)) {
                scriptArrives();
            }
            return false;
        }
        // The clamp the pilot's approach shows from now, and the command flies to: picked again every few ticks, as it always is.
        // The command keeps this clamp until it ends.
        approachClamp = clamp;
        approachPicked = level.getGameTime();
        approachSince = level.getGameTime();
        approachSeating = false;
        approachHull = null;
        approachWaited = 0;
        // A hull already in a powered clamp's cell can be taken before this Helm ticks again: the command says it stands as it is given.
        boolean given = scriptAutopilot(computer, new Autopilot.ApproachDock());
        if (given) {
            // A docking asked for ends a hold from a release by hand: else the hull waits at the face and the power never takes it.
            clamp.dockingAsked();
        }
        return given;
    }

    /** {@code computer} ends its command: true if it had one. It keeps the Helm, with its axes and its holds. */
    public boolean clearAutopilot(Computer computer) {
        if (!state.owns(computer) || state.command() == null) {
            return false;
        }
        scriptArrives();
        Autopilot ended = state.endCommand();
        tellEnded(ended, Autopilot.CLEARED);
        return true;
    }

    /** {@code computer} lets go of this Helm: true if it was its script. The Helm is then empty, or parked. */
    public boolean clearScript(Computer computer) {
        if (!state.owns(computer)) {
            return false;
        }
        Autopilot ended = state.release();
        setChanged();
        tellEnded(ended, Autopilot.CLEARED);
        return true;
    }

    /**
     * A script takes the Helm, or the one that has it speaks again: its time starts anew ({@link Config#HELM_SCRIPT_TIMEOUT}), a hold
     * after an earlier loss ends, and what is saved changes.
     */
    private void scriptArrives() {
        changed(state.arrive(now()));
    }

    /** The game time, or 0 for a Helm in no level. */
    private long now() {
        return level == null ? 0 : level.getGameTime();
    }

    /** Marks the block changed when what is saved did. */
    private void changed(boolean saved) {
        if (saved) {
            setChanged();
        }
    }

    /** The script's computer is gone, or it stopped renewing: its input is dropped, and the Helm holds the vessel or lets it coast, as it was set to. */
    private void scriptLost() {
        Autopilot ended = state.lose();
        setChanged();
        tellEnded(ended, Autopilot.SCRIPT_LOST);
    }

    /** Whether a Helm that loses its script lets the vessel coast; false, the default, it holds it. */
    public boolean coastsOnScriptLoss() {
        return state.coastsOnLoss();
    }

    public void setCoastOnScriptLoss(boolean coast) {
        // A Helm already holding after a loss follows its setting: told to coast, it lets go.
        changed(state.setCoastOnLoss(coast));
    }

    /** Whether the Helm holds its vessel because its script was lost. */
    public boolean holdsAfterScriptLoss() {
        return state.holdsAfterLoss();
    }

    /** Whether {@code computer}'s input flies the vessel now: it is this Helm's script, nobody sits here and no clamp holds the vessel. */
    public boolean scriptFlies(Computer computer) {
        return state.owns(computer) && scriptCanFly() && readout.onShip();
    }

    private boolean scriptCanFly() {
        return pilot() == null && !docked;
    }

    /** What {@link #toggleMatch} did: the vessel now matched, or null with the match off; {@code found} false when none was in range. */
    public record Match(@Nullable ServerSubLevel vessel, boolean found) {}

    /**
     * The {@code pilot} flips the speed match of the Helm they fly by, from its chair or a Crew Station: off if it was on, else on to the nearest other vessel within
     * {@code ship.helmMatchRange}. Null when they fly no vessel.
     */
    @Nullable
    public static Match toggleMatch(Player pilot) {
        HelmBlockEntity helm = CrewControls.flownBy(pilot);
        if (helm == null || !(pilot.level() instanceof ServerLevel server)) {
            return null;
        }
        ServerSubLevel ship = Ships.shipAt(server, helm.worldPosition);
        if (ship == null) {
            return null;
        }
        if (helm.state.matching()) {
            helm.state.unmatch();
            return new Match(null, true);
        }
        ServerSubLevel nearest = helm.matchNearest(server, ship);
        return new Match(nearest, nearest != null);
    }

    /** Matches speed with the nearest other vessel in range, and returns it; null, and no match, when there is none. */
    @Nullable
    public ServerSubLevel matchNearest(ServerLevel server, ServerSubLevel ship) {
        ServerSubLevel nearest = nearestVessel(server, ship);
        state.match(nearest == null ? null : nearest.getUniqueId());
        return nearest;
    }

    /** Matches speed with {@code vessel} unless it matches one already: what a ship let go by a carrier under way does, to go on with it. */
    public void matchWith(java.util.UUID vessel) {
        if (!state.matching()) {
            state.match(vessel);
        }
    }

    /** The nearest other vessel within the range a match is made in, or null; nothing is changed. */
    @Nullable
    private static ServerSubLevel nearestVessel(ServerLevel server, ServerSubLevel ship) {
        ServerSubLevel nearest = null;
        double best = Double.MAX_VALUE;
        for (ServerSubLevel other : dev.ryanhcode.sable.api.sublevel.SubLevelContainer.getContainer(server).getAllSubLevels()) {
            if (other == ship || other.isRemoved()) {
                continue;
            }
            double gap = SpeedMatch.gap(ship.boundingBox(), other.boundingBox());
            if (gap < best && SpeedMatch.inRange(gap, Config.HELM_MATCH_RANGE.get(), false)) {
                best = gap;
                nearest = other;
            }
        }
        return nearest;
    }

    /** Ends the speed match the Helm holds (a pilot's, or a script's {@code matchNearestVessel}); a {@code matchVelocity} command has its own vessel and goes on. */
    public void clearMatch() {
        state.unmatch();
    }

    /** The vessel this Helm matches speed with, or null: the match is dropped here once that vessel is gone or too far off. */
    @Nullable
    public ServerSubLevel matchedVessel() {
        if (!state.matching() || !(level instanceof ServerLevel server)) {
            return null;
        }
        ServerSubLevel ship = Ships.shipAt(server, worldPosition);
        boolean outOfRange = false;
        if (ship != null && com.voidreclaimer.space.hold.Holds.ship(server, state.matched()) instanceof ServerSubLevel other && other != ship) {
            if (SpeedMatch.inRange(SpeedMatch.gap(ship.boundingBox(), other.boundingBox()), Config.HELM_MATCH_RANGE.get(), true)) {
                return other;
            }
            outOfRange = true;
        }
        state.unmatch();
        if (outOfRange) {
            tellMatchLost(server);
        }
        return null;
    }

    /**
     * The vessel a {@code matchVelocity} command keeps pace with, or null when it is gone, is this ship, or is past the range a match is
     * kept in; nothing is changed (the command's end is told by the tick that finds it null). The command owns it: the Helm's own match
     * ({@link #matchedVessel}) is another thing.
     */
    @Nullable
    private static ServerSubLevel commandVessel(ServerLevel server, ServerSubLevel ship, Autopilot.MatchVelocity command) {
        if (com.voidreclaimer.space.hold.Holds.ship(server, command.vessel()) instanceof ServerSubLevel other && other != ship && !other.isRemoved()
                && SpeedMatch.inRange(SpeedMatch.gap(ship.boundingBox(), other.boundingBox()), Config.HELM_MATCH_RANGE.get(), true)) {
            return other;
        }
        return null;
    }

    /** The vessel the script's {@code matchVelocity} command keeps pace with now, or null with no such command or none in range. */
    @Nullable
    public ServerSubLevel commandVessel() {
        if (!(level instanceof ServerLevel server) || !(command() instanceof Autopilot.MatchVelocity match)) {
            return null;
        }
        ServerSubLevel ship = Ships.shipAt(server, worldPosition);
        return ship == null ? null : commandVessel(server, ship, match);
    }

    /**
     * The match was dropped because the vessel drifted past the range it is kept in: the pilot in the chair is told, since the dampener now
     * stops the vessel dead against the world (n1116z-ap-match-end-hud). A script that kept pace is told by {@code vr_autopilot_done}, and a
     * vessel that is gone is told of by nothing: only the distance is the pilot's to act on.
     */
    private void tellMatchLost(ServerLevel server) {
        Player pilot = pilot();
        if (pilot != null) {
            pilot.displayClientMessage(net.minecraft.network.chat.Component.translatable("message.void_reclaimer.match_speed_lost",
                    Math.round(Config.HELM_MATCH_RANGE.get() * SpeedMatch.KEEP)).withStyle(net.minecraft.ChatFormatting.AQUA), true);
            matchLostTold = server.getGameTime();
        }
    }

    /** The game time a pilot was last told a match was lost to distance, or -1 for never (server only, not saved; for tests). */
    public long matchLostTold() {
        return matchLostTold;
    }

    /** The {@code pilot} flips the parking hold of the Helm they fly by. The Helm, or null when they fly none. */
    @Nullable
    public static HelmBlockEntity togglePark(Player pilot) {
        HelmBlockEntity helm = CrewControls.flownBy(pilot);
        if (helm != null) {
            helm.setParked(!helm.parked);
        }
        return helm;
    }

    /** Puts {@code player} in the chair, unless someone is already sitting. True when they are now riding the seat. */
    @Override
    public boolean seat(Player player) {
        if (!(level instanceof ServerLevel server) || sitter() != null) {
            return false;
        }
        HelmSeat seat = HelmSeat.sit(server, worldPosition, player);
        if (seat == null) {
            return false;
        }
        this.seat = seat;
        return true;
    }

    /** Who has the controls of this Helm's vessel, among those in its chairs. */
    public CrewControls controls() {
        return controls;
    }

    /** Tells the game bus when the pilot is not the one last told of: that one has left, and this one, if any, is seated. */
    private void tellOfPilot(ServerLevel server, @Nullable Player pilot) {
        java.util.UUID now = pilot == null ? null : pilot.getUUID();
        if (java.util.Objects.equals(now, toldPilot)) {
            return;
        }
        java.util.UUID ship = Ships.idAt(server, worldPosition);
        if (toldPilot != null) {
            net.neoforged.neoforge.common.NeoForge.EVENT_BUS.post(new com.voidreclaimer.api.event.HelmPilotEvent.Left(server, worldPosition, ship, toldPilot, toldPilotName));
        }
        toldPilot = now;
        toldPilotName = pilot == null ? "" : pilot.getGameProfile().getName();
        setChanged();
        if (pilot != null) {
            net.neoforged.neoforge.common.NeoForge.EVENT_BUS.post(new com.voidreclaimer.api.event.HelmPilotEvent.Seated(server, worldPosition, ship, now, toldPilotName));
        }
    }

    /** Its Forge Energy (input only) and what it gives its pilot's body. */
    public HelmPower power() {
        return power;
    }

    /**
     * Who flies the vessel, or null: whoever has the controls at a Crew Station aboard, else whoever sits in the chair, unless they let go
     * of them ({@link CrewControls}). On a vessel with no Crew Station, whoever sits in the chair.
     */
    @Nullable
    public Player pilot() {
        if (!(level instanceof ServerLevel server)) {
            return sitter();
        }
        Player crew = HelmSeats.flying(server, worldPosition);
        if (crew != null) {
            return crew;
        }
        Player sitter = sitter();
        return sitter != null && seat != null && seat.letGo() ? null : sitter;
    }

    /** Who sits in the chair, whether they fly or not, or null. */
    @Nullable
    public Player sitter() {
        if (level == null) {
            return null;
        }
        if (seat != null && (seat.isRemoved() || !seat.helmPos().equals(worldPosition))) {
            seat = null;
        }
        if (seat != null) {
            return seat.getFirstPassenger() instanceof Player player ? player : null;
        }
        // A seat restored from a save was not spawned here, and an entity lookup may not see it yet: when its pilot logs back
        // in, its chunk has only just loaded. HelmSeats knows every live seat either way.
        seat = HelmSeats.of(level, worldPosition);
        return seat != null && seat.getFirstPassenger() instanceof Player player ? player : null;
    }

    /** The ship's axes in its own coordinates: forward is the chair's facing, up is up, right follows (pure, see {@link #axes}). */
    public ThrustAllocator.Frame frame(@Nullable ServerSubLevel ship) {
        Direction facing = getBlockState().getValue(HelmBlock.FACING);
        Vector3d[] axes = axes(facing);
        Vector3d forward = axes[0], right = axes[1], up = axes[2];
        Vector3d centre = ship != null && ship.getMassTracker() != null ? new Vector3d(ship.getMassTracker().getCenterOfMass())
                : new Vector3d(worldPosition.getX() + 0.5, worldPosition.getY() + 0.5, worldPosition.getZ() + 0.5);
        return new ThrustAllocator.Frame(forward, right, up, centre);
    }

    /**
     * {forward, right, up} for a chair facing {@code facing}. Minecraft's world is left-handed (+X east, +Z south, +Y up),
     * so the pilot's right is {@code forward x up}: north gives east, east gives south.
     */
    public static Vector3d[] axes(Direction facing) {
        Vector3d forward = Ships.unit(facing);
        Vector3d up = new Vector3d(0, 1, 0);
        Vector3d right = new Vector3d(forward).cross(up);
        return new Vector3d[] {forward, right, up};
    }

    /** {@code turn} as pitch, yaw and roll, signed as the pilot names them: nose up, yaw right, roll right. */
    private static double[] axes(Vector3d turn, ThrustAllocator.Frame frame) {
        return new double[] {turn.dot(frame.right()), -turn.dot(frame.up()), turn.dot(frame.forward())};
    }

    private static double[] degrees(double[] radians) {
        return new double[] {Math.toDegrees(radians[0]), Math.toDegrees(radians[1]), Math.toDegrees(radians[2])};
    }

    /** What this Helm's steering has been doing, for {@code /void_reclaimer debug helm}. */
    /**
     * Who flies this Helm now, for {@code debug helm}: the pilot in the chair, a computer's script (its axes, its two holds, its command
     * and what its dead man's switch has left), or nobody (parked, holding after its script was lost, or coasting); and what a lost
     * script leaves.
     */
    public List<String> flyerLines(long gameTime) {
        List<String> lines = new ArrayList<>();
        Player sitting = pilot();
        if (sitting != null) {
            lines.add("Flown by " + sitting.getScoreboardName() + ", in the chair" + (state.script() == null ? "" : "; a computer's script waits for the chair to empty"));
        } else if (state.script() != null) {
            lines.add(docked ? "A clamp holds the vessel: the computer's script waits"
                    : !readout.onShip() ? "A computer's script, on no vessel: nothing flies" : "Flown by a computer's script");
        } else {
            lines.add("Flown by nobody: " + (state.holdsAfterLoss() ? "holding, its script was lost" : parked ? "parked, holding" : "coasting"));
        }
        Script script = state.script();
        if (script != null) {
            PilotAxes axes = script.axes();
            lines.add("Script: " + script.computer().describe() + ", dampener " + (script.dampener() ? "on" : "off") + ", RCS lock "
                    + (script.rcsLock() ? "on" : "off") + ", command " + (script.autopilot() == null ? "none" : script.autopilot().name()));
            lines.add(String.format(java.util.Locale.ROOT, "Script axes, -1 to 1: surge %.2f, sway %.2f, heave %.2f, roll %.2f, pitch %.2f, yaw %.2f",
                    axes.surge(), axes.sway(), axes.heave(), axes.roll(), axes.pitch(), axes.yaw()));
            int timeout = Config.HELM_SCRIPT_TIMEOUT.get();
            lines.add(timeout <= 0 ? "Dead man's switch: off"
                    : "Dead man's switch: " + Math.max(0L, timeout - (gameTime - state.renewed())) + " of " + timeout + " ticks left");
        }
        lines.add("If its script is lost: " + (state.coastsOnLoss() ? "it coasts" : "it holds"));
        return lines;
    }

    public HelmTrace trace() {
        return trace;
    }

    private final HelmTrace trace = new HelmTrace();
    private PilotMouse lastMouse = PilotMouse.NONE;
    private boolean mouseHeld;

    public static void serverTick(Level level, BlockPos pos, BlockState state, HelmBlockEntity helm) {
        long started = com.voidreclaimer.debug.TickCost.start();
        tick(level, pos, state, helm);
        if (level instanceof ServerLevel server) {
            helm.controls.tick(server);
        }
        com.voidreclaimer.debug.TickCost.end(com.voidreclaimer.debug.TickCost.HELM, started);
    }

    private static void tick(Level level, BlockPos pos, BlockState state, HelmBlockEntity helm) {
        if (!(level instanceof ServerLevel server)) {
            return;
        }
        if (level.getGameTime() % TOP_TICKS == 0) {
            HelmBlock.growTop(level, pos);
        }
        Player pilot = helm.pilot();
        Player sitter = helm.sitter();
        helm.tellOfPilot(server, pilot);
        if (level.getGameTime() % com.voidreclaimer.energy.BodyCharge.LOOK_TICKS == 0) {
            helm.power.look(pos, sitter);
        }
        if ((sitter != null) != helm.chairTurned) {
            helm.chairTurned = sitter != null;
            level.sendBlockUpdated(pos, state, state, Block.UPDATE_CLIENTS);
        }
        ServerSubLevel ship = Ships.shipAt(server, pos);
        if (ship != null && (!helm.named || level.getGameTime() % NAME_TICKS == 0)) {
            helm.names(server, ship);
        }
        if (level.getGameTime() % NAME_TICKS == 0) {
            int now = com.voidreclaimer.machine.MachineGoggles.shown(helm::addMachineLines);
            if (now != helm.shown) {
                helm.shown = now;
                level.sendBlockUpdated(pos, state, state, Block.UPDATE_CLIENTS);
            }
        }
        // An empty Helm does nothing, unless its parking hold is on: then it holds as a pilot touching no key would. Not while docked:
        // the Helm then stands on the station, which is not its to fly.
        // A script's input is not kept while it cannot fly: the vessel must not lurch under an old order when the pilot gets up or the
        // clamp lets go. The script is still the Helm's, and sets its input again.
        // Its command goes the same way: a pilot taking the seat ends it, and so does a clamp that holds the vessel.
        if (helm.state.busy() && !helm.scriptCanFly()) {
            helm.tellEnded(helm.state.idle(), pilot != null ? Autopilot.PILOT : Autopilot.DOCKED);
        }
        // Nothing tells the Helm that its script's computer was shut down, moved or cut off, so it asks. And a script that has set
        // nothing for too long is lost too, its computer still on or not: a program that crashed must not fly on.
        if (helm.state.lost(level.getGameTime(), level.getGameTime() % SCRIPT_TICKS == 0, Config.HELM_SCRIPT_TIMEOUT.get())) {
            helm.scriptLost();
        }
        // A pilot's hand ends the hold after a loss: from here the Helm is the pilot's, and theirs to park.
        helm.changed(helm.state.pilotEndsLossHold(pilot != null));
        // A script flies an empty Helm as a pilot would, with its own six axes; the parking hold is for a Helm with neither, and so
        // is the hold after a script's loss, which is the parking hold without its switch.
        Script script = ship != null && helm.scriptCanFly() ? helm.state.script() : null;
        boolean parking = pilot == null && script == null && ship != null && (helm.parked || helm.state.holdsAfterLoss()) && !helm.docked;
        if (pilot == null) {
            // No pilot, no mouse: the next one to sit must not turn by the last one's sweep. An empty and a parked Helm forget it
            // below, as they always did; this is for a Helm its script flies.
            helm.lastMouse = PilotMouse.NONE;
        }
        if (pilot == null) {
            helm.outOfPower = OutOfPower.IDLE;
        }
        // Nor does one whose vessel a hangar pad draws in, or holds parked: it is the pad's to move then, and a key held asks it to let go.
        boolean cargo = ship != null && (helm.parkedInHangar || com.voidreclaimer.station.HangarDraws.isDrawn(level, ship.getUniqueId()));
        if ((pilot == null && !parking && script == null) || cargo || ship == null) {
            helm.givePropulsionBack(server);
            if (pilot != null) {
                pilot.setData(ModAttachments.PILOT_MOUSE, PilotMouse.NONE);
            }
            helm.lastMouse = PilotMouse.NONE;
            if (ship == null) {
                helm.readout = Readout.EMPTY;
            } else {
                // An idle Helm still tells how its vessel drifts and turns (a script reading getVelocity before it takes the Helm).
                Vector3d[] motion = motionInShipFrame(ship);
                helm.readout = helm.look(server, ship, List.of(), motion[0], motion[1]);
            }
            helm.tell(pilot);
            return;
        }
        if (parking) {
            helm.lastMouse = PilotMouse.NONE;
            // A parked vessel at rest costs a look at its speed, not a walk through its thrusters.
            RigidBodyHandle resting = RigidBodyHandle.of(ship);
            if (helm.state.matching() || !MagClampPull.waysOn(server, ship).isEmpty()) {
                // Matching a vessel, or being pulled in by a Mag Clamp, is not resting: it goes on below.
            } else if (resting == null || !resting.isValid() || resting.getLinearVelocity(new Vector3d()).lengthSquared() == 0.0
                    && resting.getAngularVelocity(new Vector3d()).length() < HOLD_DEADBAND) {
                ShipKeeper.letRest(ship, true, true);
                helm.givePropulsionBack(server);
                helm.readout = helm.look(server, ship, List.of(), new Vector3d(), new Vector3d());
                return;
            }
        }
        // One walk through the ship's block entities finds its thrusters and gyroscopes together: it was three, each by place.
        Ships.Parts parts = Ships.partsOf(server, ship);
        List<ThrusterLike> thrusters = flown(parts.thrusters());
        // Create Propulsion's thrusters fly with ours: taken from redstone while the Helm flies, given back when it stops.
        if (PropulsionThrusters.take(server, parts.propulsion(), pos, helm.facing(), helm.propulsion, thrusters)) {
            helm.setChanged();
        }
        // The six axes the steering works from: the pilot's keys, each -1, 0 or 1, or the script's, anywhere between.
        PilotAxes input = script != null ? script.axes() : PilotAxes.of(pilot instanceof ServerPlayer p ? p.getData(ModAttachments.PILOT_INPUT) : PilotInput.NONE);
        helm.sayAnchorHolds(server, ship, pilot);
        List<ThrustAllocator.Thruster> model = new ArrayList<>(thrusters.size());
        for (ThrusterLike t : thrusters) {
            model.add(modelOf(t));
        }
        ThrustAllocator.Frame frame = helm.frame(ship);
        // The ship's velocity and spin are in the world; the frame is the ship's own, so they are turned into it first.
        Vector3d velocity = new Vector3d();
        Vector3d spin = new Vector3d();
        // What the dampener stops: the drift from the velocity the script's command wants, or from the vessel this Helm matches
        // speed with, or with neither, the velocity itself. A command's velocity wins over a matched vessel's.
        Vector3d drift = velocity;
        Vector3d matchedSpeed = null;
        // Where the script's command wants the nose, in the ship's frame; null with no command, or one with no wish this tick.
        Vector3d facing = null;
        // Where it wants the ship's up, in the ship's frame; null when it asks nothing of the roll.
        Vector3d levelTo = null;
        // Whether the command names a velocity this tick: the dampener is then on for it.
        boolean moving = false;
        // That velocity in the ship's frame, or null: toward a speed that is not zero nothing is taken off for nothing.
        Vector3d wantedShip = null;
        // Whether Mag Clamps are pulling the vessel in (ship/MagClampPull): it is not coming to rest.
        boolean pulled = false;
        // Whether the game bus was told this tick that the script's command ended: a listener may have changed the ship's blocks.
        boolean toldOfEnd = false;
        RigidBodyHandle body = RigidBodyHandle.of(ship);
        if (body != null && body.isValid()) {
            Quaterniond toShip = new Quaterniond(Ships.orientation(ship)).conjugate();
            ServerSubLevel other = helm.docked ? null : helm.matchedVessel();
            RigidBodyHandle otherBody = other == null ? null : RigidBodyHandle.of(other);
            if (otherBody != null && !otherBody.isValid()) {
                otherBody = null;
            }
            Autopilot command = script == null ? null : script.autopilot();
            // A matchVelocity command keeps pace with the vessel it was given, not with the one the Helm's own match names (n1116z-ap-match-owns-target).
            RigidBodyHandle commandBody = null;
            if (command instanceof Autopilot.MatchVelocity match && !helm.docked && commandVessel(server, ship, match) instanceof ServerSubLevel own) {
                commandBody = RigidBodyHandle.of(own);
                if (commandBody != null && !commandBody.isValid()) {
                    commandBody = null;
                }
            }
            RigidBodyHandle paceBody = command instanceof Autopilot.MatchVelocity ? commandBody : otherBody;
            Autopilot.Situation vessel = command == null ? null : helm.situation(ship, body, model, paceBody == null ? null : paceBody.getLinearVelocity(new Vector3d()),
                    command instanceof Autopilot.ApproachDock ? helm.dock(server, ship, frame, body) : null);
            if (vessel != null) {
                vessel = vessel.faced(helm.faceWanted);
            }
            helm.dockPhase = vessel == null || vessel.dock() == null ? null : Autopilot.ApproachDock.phase(vessel.dock());
            String ended = vessel == null ? null : command.ended(vessel);
            if (ended != null) {
                // The command's own end: the Helm drops it and says so. The script keeps the Helm, its axes and its holds.
                helm.state.endCommand();
                script = helm.state.script();
                vessel = null;
                CommandLog.End end = helm.commands.end(0, command.name(), ended, false);
                net.neoforged.neoforge.common.NeoForge.EVENT_BUS.post(new com.voidreclaimer.api.event.HelmAutopilotEndedEvent(server, pos, ship.getUniqueId(), command.name(), ended,
                        null, end.serial(), end.own()));
                toldOfEnd = true;
            }
            if (vessel != null) {
                // A clamp that takes the vessel takes this Helm with it, under any command: what tells of that end must know of the
                // Helm from here.
                DockingAutopilots.flying(server, ship.getUniqueId(), helm);
            }
            Vector3d wanted = vessel == null ? null : command.facing(vessel);
            helm.faceReached = null;
            helm.faceWanted = wanted != null;
            if (wanted != null) {
                facing = toShip.transform(wanted);
                helm.faceReached = Autopilot.onWay(frame.forward(), facing);
                Vector3d up = command.level(vessel);
                levelTo = up == null ? null : toShip.transform(up);
            }
            Vector3d wantedSpeed = vessel == null ? null : command.velocity(vessel);
            if (wantedSpeed != null) {
                moving = true;
                matchedSpeed = Autopilot.underCap(wantedSpeed, Config.HELM_SPEED_CAP.get(), HOLD_RAMP);
                wantedShip = command.keepsPace() ? null : toShip.transform(new Vector3d(matchedSpeed));
                drift = toShip.transform(SpeedMatch.drift(body.getLinearVelocity(new Vector3d()), matchedSpeed));
            } else if (otherBody != null) {
                matchedSpeed = otherBody.getLinearVelocity(new Vector3d());
                drift = toShip.transform(SpeedMatch.drift(body.getLinearVelocity(new Vector3d()), matchedSpeed));
            }
            toShip.transform(body.getLinearVelocity(velocity));
            toShip.transform(body.getAngularVelocity(spin));
            // A Mag Clamp pulling the vessel in: the dampener leaves the pull's closing alone, up to the clamp's closing speed, and still
            // holds the rest (the owner's call, row n1116s-mag-clamp-helm).
            List<Vec3> pulls = MagClampPull.waysOn(server, ship);
            if (!pulls.isEmpty()) {
                pulled = true;
                List<Vector3d> ways = new ArrayList<>(pulls.size());
                for (Vec3 way : pulls) {
                    ways.add(toShip.transform(new Vector3d(way.x, way.y, way.z)));
                }
                drift = MagClampPullMath.leaveOut(drift, ways, Config.MAG_CLAMP_CLOSE_SPEED.get());
            }
        }
        FlightSettings settings = parking ? PARKED : script != null ? script.settings(facing != null, moving) : pilot instanceof ServerPlayer p ? p.getData(ModAttachments.FLIGHT_SETTINGS) : FlightSettings.DEFAULT;
        // Holding the ship still. The holds stop pushing inside their dead band, and Sable's sleep used to stop what was left; the
        // ship layer keeps a sleeping slow ship moving, and its corrector keeps a drifting one awake. So the keeper is told this
        // one rests, and each axis slower than the take-off band has its drift taken off here, as far as the ship's working
        // thrusters against it could in a tick: an axis with no jets, or dry ones, keeps its drift. Each axis on its own: waiting
        // for all three left a ship drifting for good when one axis stayed just outside.
        boolean holdDrift = settings.dampener() && !input.moves();
        boolean holdTurn = (settings.rcsLock() || settings.aimSteering()) && !input.turns();
        // A vessel keeping pace with another is not coming to rest.
        ShipKeeper.letRest(ship, holdDrift && matchedSpeed == null && !pulled, holdTurn);
        Vector3d slow = ThrustAllocator.slowAxes(drift, TAKE_OFF_BAND);
        if (wantedShip != null) {
            slow = Autopilot.atRest(slow, wantedShip);
        }
        if (holdDrift && body != null && body.isValid() && ship.getMassTracker() != null && slow.lengthSquared() > 0.0) {
            Vector3d change = ThrustAllocator.stoppable(model, slow, ship.getMassTracker().getMass(), 1.0 / 20.0);
            if (change.equals(new Vector3d(drift).negate())) {
                // All of it: to the matched vessel's speed exactly, or to a dead stop.
                Vector3d to = matchedSpeed == null ? new Vector3d() : new Vector3d(matchedSpeed);
                body.addLinearAndAngularVelocity(to.sub(body.getLinearVelocity(new Vector3d())), new Vector3d());
            } else if (change.lengthSquared() > 0.0) {
                body.addLinearAndAngularVelocity(new Quaterniond(Ships.orientation(ship)).transform(change), new Vector3d());
            }
        }
        // Force and turn go through the allocator together, so a turn can throttle back the engines the keys opened: a ship that
        // steers with its main engines still turns under full thrust. The steering carries the turn keys and stops a spin; the
        // holds keep the force. A key always wins on its axis.
        // The gyroscopes the walk above found, unless a listener told of a command's end has been at the ship since: then they are
        // looked for again here, where they always were.
        // A gyroscope a computer holds (setTurn) is the computer's: the Helm steers with the others (n1214e-q-thr-which).
        List<GyroscopeBlockEntity> gyroscopes = new ArrayList<>(toldOfEnd ? Ships.gyroscopesOf(server, ship) : parts.gyroscopes());
        gyroscopes.removeIf(GyroscopeBlockEntity::computerHeld);
        double shipMass = ship.getMassTracker() == null ? 0.0 : ship.getMassTracker().getMass();
        double gyroTurn = gyroscopes.stream().mapToDouble(gyroscope -> gyroscope.maxTurn(shipMass)).sum();
        Vector3d turn = helm.steer(pilot, ship, model, frame, input, spin, settings, gyroTurn, facing, levelTo);
        int gyroEnergy = gyroscopes.stream().mapToInt(GyroscopeBlockEntity::storedEnergy).sum();
        for (GyroscopeBlockEntity gyroscope : gyroscopes) {
            gyroscope.command(turn, gyroscope.maxTurn(shipMass), spin, gyroEnergy);
        }
        double cap = Config.HELM_SPEED_CAP.get();
        // The holds and the brake: what the keys and the turn may add at the cap depends on what these already give.
        List<Vector3d> holds = new ArrayList<>(2);
        if (settings.dampener()) {
            holds.add(ThrustAllocator.holdRequest(frame, input, drift, spin, settings.dampener(), false, HOLD_DEADBAND, HOLD_RAMP)[0]);
        }
        // The cap holds with the dampener off too. Only a Helm has one: a redstone throttle answers to nobody.
        if (velocity.length() > cap) {
            holds.add(ThrustAllocator.overCap(velocity, cap, HOLD_RAMP));
        }
        double[] throttles;
        if (ship.getMassTracker() == null) {
            throttles = ThrustAllocator.throttles(model, frame, input);
            double[] others = ThrustAllocator.holding(model, frame, holds, turn, ThrustAllocator.TurnHold.NONE);
            for (int i = 0; i < throttles.length; i++) {
                throttles[i] = Math.max(throttles[i], others[i]);
            }
        } else {
            // At the cap the keys only turn the drift, and the turn adds no speed either (L87): what the thrusters could only give as more speed is left out.
            Vector3d keyForce = ThrustAllocator.keyForce(frame, input);
            // What the cap is given, for debug helm's cap line (n1201d-debug-helm-cap): copied and kept, nothing worked out here.
            helm.trace.cap(model, frame, keyForce, turn, holds, velocity, cap, HOLD_RAMP, level.getGameTime());
            throttles = ThrustAllocator.capped(model, frame, keyForce, turn, holds, velocity, cap, HOLD_RAMP);
        }
        for (int i = 0; i < thrusters.size(); i++) {
            thrusters.get(i).setCommandedThrottle(throttles[i]);
        }
        helm.sayDry(pilot, thrusters, frame, input);
        helm.readout = helm.look(server, ship, thrusters, velocity, spin);
        helm.tell(pilot);
    }

    /**
     * This tick's mouse movement. Client and server ticks don't line up, so a smooth sweep can leave one Helm tick with no packet,
     * and steering would read that as stop: one empty tick repeats the last movement.
     */
    private PilotMouse heldMouse(Player pilot) {
        PilotMouse now = pilot.getData(ModAttachments.PILOT_MOUSE);
        pilot.setData(ModAttachments.PILOT_MOUSE, PilotMouse.NONE);
        if (now.equals(PilotMouse.NONE) && !mouseHeld) {
            mouseHeld = true;
            return lastMouse;
        }
        mouseHeld = false;
        lastMouse = now;
        return now;
    }

    /** Where this Helm is in the world: on a ship, where the ship has carried it. Null in a ship's plot with the ship gone. */
    @Nullable
    public Vec3 worldSpot() {
        return level == null ? null : Ships.worldCentre(level, worldPosition);
    }

    /** What a script's command is told of the vessel this tick; null when the Helm has no place in the world, and the command then asks nothing. */
    @Nullable
    private Autopilot.Situation situation(ServerSubLevel ship, RigidBodyHandle body, List<ThrustAllocator.Thruster> model, @Nullable Vector3d matchedSpeed,
                                          @Nullable Autopilot.Dock dock) {
        Vec3 at = worldSpot();
        if (at == null) {
            return null;
        }
        double mass = ship.getMassTracker() == null ? 0.0 : ship.getMassTracker().getMass();
        // What a second of every thruster against a motion takes off it, each axis and each way: more than any real speed, so the
        // answer is the thrusters' limit and not the motion's.
        Vector3d stopsPositive = new Vector3d(), stopsNegative = new Vector3d();
        if (mass > 0.0) {
            stopsPositive = ThrustAllocator.stoppable(model, new Vector3d(FASTER_THAN_ANY), mass, 1.0).negate();
            stopsNegative = ThrustAllocator.stoppable(model, new Vector3d(-FASTER_THAN_ANY), mass, 1.0);
        }
        return new Autopilot.Situation(new Vector3d(at.x, at.y, at.z), body.getLinearVelocity(new Vector3d()),
                new Quaterniond(Ships.orientation(ship)), stopsPositive, stopsNegative, matchedSpeed, dock,
                PositionHold.Rules.of(Config.HELM_HOLD_CLOSING.get(), Config.HELM_HOLD_TOP_SPEED.get(), Config.HELM_HOLD_BRAKING.get(),
                        Config.HELM_HOLD_ARRIVED.get(), Config.HELM_HOLD_DAMPING.get()));
    }

    /** The torque the pilot's steering asks for, in the ship's frame, each axis -1 to 1. */
    private Vector3d steer(@Nullable Player pilot, ServerSubLevel ship, List<ThrustAllocator.Thruster> model, ThrustAllocator.Frame frame, PilotAxes input,
                           Vector3d spin, FlightSettings settings, double gyroTurn, @Nullable Vector3d facing, @Nullable Vector3d levelTo) {
        PilotMouse mouse = pilot == null ? PilotMouse.NONE : heldMouse(pilot);
        // With the RCS lock off and nothing asked of it, a ship keeps spinning: that is what the lock's off position promises.
        boolean idle = mouse.right() == 0f && mouse.up() == 0f && !settings.aimSteering() && !input.turns();
        if (ship.getMassTracker() == null || (idle && !settings.rcsLock())) {
            return new Vector3d();
        }
        // A parked Helm has nobody looking anywhere: it looks along its own nose, and only holds.
        Vec3 look = pilot == null ? null : pilot.getLookAngle();
        // A script's command looks where it wants the nose (nobody sits then).
        Vector3d lookInShip = facing != null ? facing : look == null ? new Vector3d(frame.forward())
                : new Quaterniond(Ships.orientation(ship)).conjugate().transform(new Vector3d(look.x, look.y, look.z));
        AimController steering = settings.aimSteering() ? AimController.Aimed.DEFAULT : AimController.Direct.DEFAULT;
        AimController.Authority authority = AimController.Authority.of(model, frame, ship.getMassTracker().getInverseInertiaTensor(), gyroTurn);
        // The lock holding a ship still, nothing asked of the turn: what is too slow for the jets to answer is taken off here, as the
        // dampener's drift is in the tick above.
        // While the look or a script's command steers the nose, only the roll is held still.
        if (settings.rcsLock() && levelTo == null && !input.turns() && (idle || facing != null || settings.aimSteering())) {
            Vector3d rest = idle && facing == null ? authority.restSpin(spin, frame) : authority.restRoll(spin, frame);
            RigidBodyHandle body = rest.lengthSquared() > 0.0 ? RigidBodyHandle.of(ship) : null;
            if (body != null && body.isValid()) {
                spin = new Vector3d(spin).add(rest);
                body.addLinearAndAngularVelocity(new Vector3d(), new Quaterniond(Ships.orientation(ship)).transform(rest));
            }
        }
        Vector3d torque = steering.torque(frame, new AimController.Request(input, mouse.right(), mouse.up(), lookInShip, spin, settings.rcsLock(), authority, Math.toRadians(Config.HELM_KEY_RATE.get()), levelTo));
        trace.setup(new double[] {Math.toDegrees(authority.pitch()), Math.toDegrees(authority.yaw()), Math.toDegrees(authority.roll())}, authority.oneWays(), settings.aimSteering() ? "aim" : "mouse");
        trace.record(new HelmTrace.Sample(mouse.right(), mouse.up(), axes(torque, frame), degrees(axes(spin, frame))));
        return torque;
    }

    /**
     * Looks up the vessel's name, and whether a Docking Clamp holds it, and counts the thrusters aboard for the goggles. Docking moves the
     * vessel's blocks into the station's plot, so the Helm then stands on the station, and only the clamp whose docked blocks include this
     * Helm still knows the vessel's name.
     */
    private void names(ServerLevel server, ServerSubLevel ship) {
        if (com.voidreclaimer.station.DockedShip.isLeaving(server, worldPosition)) {
            return;
        }
        named = true;
        String own = ship.getName() == null ? "" : ship.getName();
        com.voidreclaimer.station.DockHolder holder = null;
        // By any that holds it: a vessel at a clamp of one that is parked is cargo too.
        boolean cargo = false;
        int count = 0;
        for (BlockEntity entity : Ships.entitiesOf(server, ship)) {
            // Ours and Create Propulsion's, which the Helm flies too (i100); a Propulsion multiblock counts once.
            if (entity instanceof ThrusterLike || PropulsionThrusters.pushes(entity)) {
                count++;
            } else if (entity instanceof com.voidreclaimer.station.DockHolder at && at.dockedShip().holds(worldPosition)) {
                cargo |= at.idlesHelms();
                if (at.dockedShip().holdsCloser(worldPosition, holder)) {
                    holder = at;
                }
            }
        }
        thrusters = count;
        if (holder != null) {
            vessel = limited(holder.dockedShip().name());
            docked = true;
            parkedInHangar = cargo;
            dockedTo = limited(own);
            return;
        }
        var entry = com.voidreclaimer.ship.identity.ShipRegistry.claim(server, ship, vesselNumber);
        if (entry != null) {
            own = entry.name();
            carry(entry);
        }
        vessel = limited(own);
        docked = false;
        parkedInHangar = false;
        dockedTo = "";
    }

    @Override
    public int carriedNumber() {
        return vesselNumber;
    }

    /**
     * Writes down the number of the vessel it stands on. A Helm whose own number is another vessel's that is still about has changed ships
     * (a piece broken off), and one with none is new. A Helm of a vessel docked to this one is not asked ({@link #names}).
     */
    private void carry(com.voidreclaimer.ship.identity.VesselRegister.Entry entry) {
        if (vesselNumber != entry.number()) {
            vesselNumber = entry.number();
            setChanged();
        }
    }

    @Nullable
    @Override
    public com.voidreclaimer.ship.identity.VesselRegister.Entry vesselEntry() {
        if (vesselNumber <= 0 || !(level instanceof ServerLevel server)) {
            return null;
        }
        ServerSubLevel on = docked ? null : Ships.shipAt(server, worldPosition);
        // A vessel made a station keeps its Helm, and with it a number that is no longer its own.
        return on != null && com.voidreclaimer.station.StationAssembly.isStation(on) ? null
                : com.voidreclaimer.ship.identity.ShipRegistry.of(server.getServer()).of(vesselNumber);
    }

    @Override
    public boolean renameVessel(String name) {
        var entry = vesselEntry();
        if (entry == null || !(level instanceof ServerLevel server)) {
            return false;
        }
        com.voidreclaimer.ship.identity.ShipRegistry.rename(server.getServer(), entry, name);
        com.voidreclaimer.station.DockHolder clamp = holdingClamp();
        if (clamp != null) {
            clamp.dockedShip().rename(entry.name());
        }
        named = false;
        return true;
    }

    /**
     * The Docking Clamp or Hangar Cradle that holds this Helm's vessel, or null when none does: the clamp whose docked blocks include this Helm, which
     * {@code names} looks for each second. For the main thread.
     */
    @Nullable
    public com.voidreclaimer.station.DockHolder holdingClamp() {
        return level instanceof ServerLevel server ? com.voidreclaimer.station.DockHolder.holding(server, worldPosition) : null;
    }

    /** A name as the Helm reads it: cut to {@code NAME_LIMIT} characters. */
    public static String limited(String name) {
        return name.length() <= NAME_LIMIT ? name : name.substring(0, NAME_LIMIT);
    }

    /** Sends the readout to the pilot for the HUD. */
    private void tell(@Nullable Player pilot) {
        if (pilot instanceof ServerPlayer player) {
            PacketDistributor.sendToPlayer(player, new HelmReadoutPayload(readout));
        }
    }

    /** {@code velocityShipFrame} and {@code spinShipFrame} are the ship's motion turned into its own frame (zero if unknown). */
    /**
     * The vessel's velocity and spin turned into its own frame, as {@link #look} takes them and as the flown tick reads them: both zero
     * when Sable has no live body for it.
     */
    static Vector3d[] motionInShipFrame(ServerSubLevel ship) {
        Vector3d velocity = new Vector3d();
        Vector3d spin = new Vector3d();
        RigidBodyHandle body = RigidBodyHandle.of(ship);
        if (body != null && body.isValid()) {
            Quaterniond toShip = new Quaterniond(Ships.orientation(ship)).conjugate();
            toShip.transform(body.getLinearVelocity(velocity));
            toShip.transform(body.getAngularVelocity(spin));
        }
        return new Vector3d[] {velocity, spin};
    }

    /**
     * {@code t} as the steering counts it: pushing from its {@link ThrusterLike#pushPoint} (a multiblock Propulsion thruster from its
     * cube's middle, where Propulsion pushes, not its controller's corner block) along its push, at its full force.
     */
    public static ThrustAllocator.Thruster modelOf(ThrusterLike t) {
        Vec3 at = t.pushPoint();
        return new ThrustAllocator.Thruster(new Vector3d(at.x, at.y, at.z), Ships.unit(t.pushDirection()), t.maxForce());
    }

    /** The fuel and energy {@code t} holds, ours or Create Propulsion's, which the Helm flies too (i100). */
    static PropulsionThrusters.Held held(ThrusterLike t) {
        if (t instanceof ChemicalThrusterBlockEntity chemical) {
            return new PropulsionThrusters.Held(chemical.tank().getFluidAmount(), chemical.tank().getCapacity(), 0, 0);
        }
        if (t instanceof ElectricThrusterBlockEntity electric) {
            return new PropulsionThrusters.Held(0, 0, electric.storedEnergy(), electric.energy().getMaxEnergyStored());
        }
        return PropulsionThrusters.held(t);
    }

    /** Tells {@code pilot}, once a press, that the thrusters their push asks for have run dry ({@link OutOfPower}). */
    private void sayDry(@Nullable Player pilot, List<ThrusterLike> thrusters, ThrustAllocator.Frame frame, PilotAxes input) {
        String dry = pilot == null || docked ? null : OutOfPower.dry(thrusters, ThrustAllocator.keyForce(frame, input));
        OutOfPower before = outOfPower;
        outOfPower = before.next(pilot != null && input.moves(), dry != null);
        if (dry != null && outOfPower.told() && !before.told()) {
            pilot.displayClientMessage(net.minecraft.network.chat.Component.translatable("message.void_reclaimer.helm.dry." + dry)
                    .withStyle(net.minecraft.ChatFormatting.YELLOW), true);
        }
    }

    /** Whether the pilot was told in this press that its thrusters ran dry, for tests. */
    public boolean toldDry() {
        return outOfPower.told();
    }

    private Readout look(ServerLevel server, ServerSubLevel ship, List<ThrusterLike> thrusters, Vector3d velocityShipFrame, Vector3d spinShipFrame) {
        List<ThrustAllocator.Thruster> model = new ArrayList<>();
        double fuel = 0, fuelCapacity = 0;
        int energy = 0, energyCapacity = 0;
        for (ThrusterLike t : thrusters) {
            model.add(modelOf(t));
            PropulsionThrusters.Held held = held(t);
            fuel += held.fuel();
            fuelCapacity += held.fuelCapacity();
            energy += held.energy();
            energyCapacity += held.energyCapacity();
        }
        ThrustAllocator.Frame frame = frame(ship);
        double[] velocity = {velocityShipFrame.dot(frame.forward()), velocityShipFrame.dot(frame.right()), velocityShipFrame.dot(frame.up())};
        // As the pilot names them: roll right, nose up, yaw right. Spin about +up is a turn left, so that one is the other way round.
        double[] spin = {Math.toDegrees(spinShipFrame.dot(frame.forward())), Math.toDegrees(spinShipFrame.dot(frame.right())),
                -Math.toDegrees(spinShipFrame.dot(frame.up()))};
        return new Readout(true, thrusters.size(), ThrustAllocator.translationCoverage(model, frame),
                ThrustAllocator.rotationCoverage(model, frame), fuel, fuelCapacity, energy, energyCapacity, velocity, spin,
                Attitude.of(Ships.orientation(ship), frame.forward(), frame.right(), frame.up()), vessel, docked, dockedTo,
                docked ? null : approach(server, ship, frame), Config.HELM_SPEED_CAP.get(), acceleration(ThrustAllocator.strongestPush(model, frame),
                ship.getMassTracker() == null ? 0.0 : ship.getMassTracker().getMass()), hullLoad(server, ship), hullLimit(), matchedName(server),
                parked, com.voidreclaimer.blackhole.BlackHoleOrbits.readout(server, ship.getUniqueId()));
    }

    /**
     * The name of the vessel this Helm matches speed with, for the pilot's speed row: "" for one with none, null while it matches none.
     * Read without {@link #matchedVessel}'s drop, which the tick does.
     */
    @Nullable
    private String matchedName(ServerLevel server) {
        if (!state.matching()) {
            return null;
        }
        return com.voidreclaimer.space.hold.Holds.ship(server, state.matched()) instanceof ServerSubLevel other && other.getName() != null
                ? limited(other.getName()) : "";
    }

    /** The load the vessel's blocks feel now, in g ({@link ShipG.Reading#load}, what wears them), for the pilot's hull row; 0 before it is read. */
    private static double hullLoad(ServerLevel server, ServerSubLevel ship) {
        ShipG.Reading read = ShipG.of(server, ship.getUniqueId());
        return read == null ? 0.0 : read.load();
    }

    /** The load the vessel's blocks hold before they wear ({@code blockWear.gLimit}), or 0 while G-force wear is off. */
    static double hullLimit() {
        return Config.BLOCK_WEAR_ENABLED.get() ? Config.BLOCK_WEAR_G_LIMIT.get() : 0.0;
    }

    /**
     * The most the thrusters can speed the vessel up one way now, in blocks a second squared: their strongest push over the vessel's mass
     * ({@link Readout#acceleration}), 0 on no ship. Worked out when asked, not read off the readout: with no pilot, parking hold or script
     * the Helm's readout looks at no thruster (n1116z-ap-acceleration), and a script asks before it flies, to plan its burn.
     */
    public double acceleration() {
        if (!(level instanceof ServerLevel server)) {
            return 0.0;
        }
        ServerSubLevel ship = Ships.shipAt(server, worldPosition);
        if (ship == null) {
            return 0.0;
        }
        List<ThrustAllocator.Thruster> model = new ArrayList<>();
        for (ThrusterLike t : flown(Ships.thrustersOf(server, ship))) {
            model.add(modelOf(t));
        }
        return acceleration(ThrustAllocator.strongestPush(model, frame(ship)), ship.getMassTracker() == null ? 0.0 : ship.getMassTracker().getMass());
    }

    /**
     * The thrusters of ours a Helm flies with, from {@code aboard}: all but those a computer holds ({@link ThrusterLike#computerHeld}), which
     * are the computer's (the owner's answer {@code n1214e-q-thr-helm}): the Helm never commands them, nor counts on them to push or turn.
     */
    static List<ThrusterLike> flown(List<ThrusterLike> aboard) {
        List<ThrusterLike> out = new ArrayList<>(aboard.size());
        for (ThrusterLike thruster : aboard) {
            if (!thruster.computerHeld()) {
                out.add(thruster);
            }
        }
        return out;
    }

    /** A push of {@code force} over a ship of {@code mass}, in blocks a second squared; 0 when the mass is not known. */
    static double acceleration(double force, double mass) {
        return mass > 0.0 && Double.isFinite(mass) ? force / mass : 0.0;
    }

    /**
     * The way in to the command's clamp, for a script's {@code approachDock}; null once that clamp is gone, taken or out of range.
     * Whether the hull is sent in is kept from tick to tick ({@link DockingApproach#readyToSeat}).
     */
    @Nullable
    private Autopilot.Dock dock(ServerLevel server, ServerSubLevel ship, ThrustAllocator.Frame frame, RigidBodyHandle body) {
        DockingApproach approach = approach(server, ship, frame);
        if (approach == null || approachClamp == null) {
            return null;
        }
        approachSeating = approach.readyToSeat(approachSeating);
        long now = server.getGameTime();
        // The block that goes to the cell: the nearest, looked for again as the ship turns, but kept while it is going in. A collar's opening is air
        // and looked for each tick, among the collars alone.
        if (approachHull == null || server.getBlockState(approachHull).isAir() || !approachSeating && now - approachHullPicked >= APPROACH_TICKS) {
            approachHull = DockingApproach.hullBlock(server, ship, approach, approachClamp);
            approachHullPicked = now;
        }
        if (approachHull == null) {
            return null;
        }
        Autopilot.Dock dock = DockingApproach.dock(server, ship, frame, approachClamp, approach, approachHull, approachSeating, approach.turnedAway(server.getGameTime() - approachSince));
        if (dock == null) {
            return null;
        }
        // The wait is the command's, not a renewal's: the same command given again keeps its count.
        double speed = body.getLinearVelocity(new Vector3d()).sub(dock.faceVelocity()).length();
        approachWaited = Autopilot.ApproachDock.counted(approachWaited, dock, speed);
        return dock.waited(approachWaited);
    }

    /**
     * The way in to the nearest free clamp within range, or null; the clamp is picked again every {@link #APPROACH_TICKS}, or once it
     * goes. Under a script's {@code approachDock} the clamp is the command's: it is not picked again, and none is shown once it goes.
     */
    @Nullable
    private DockingApproach approach(ServerLevel server, ServerSubLevel ship, ThrustAllocator.Frame frame) {
        long now = server.getGameTime();
        if (state.command() instanceof Autopilot.ApproachDock) {
            if (approachClamp != null && (approachClamp.isRemoved() || approachClamp.isHolding())) {
                approachClamp = null;
            }
        } else if (now - approachPicked >= APPROACH_TICKS || approachClamp != null && (approachClamp.isRemoved() || approachClamp.isHolding())) {
            approachClamp = DockingApproach.nearestClamp(server, ship, Config.DOCKING_RANGE.get());
            approachPicked = now;
        }
        if (approachClamp == null) {
            return null;
        }
        DockingApproach approach = DockingApproach.of(server, ship, frame, approachClamp);
        return approach == null || approach.distance() > Config.DOCKING_RANGE.get() ? null : approach;
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, CONTROLLER, 0, state -> chairTurned ? state.setAndContinue(SIT) : PlayState.STOP));
    }

    @Override
    public boolean addToGoggleTooltip(List<net.minecraft.network.chat.Component> tooltip, boolean isPlayerSneaking) {
        com.voidreclaimer.compat.create.GoggleNames.add(tooltip, this);
        return com.voidreclaimer.machine.MachineGoggles.goggles(tooltip, false, getBlockState().getBlock().getName(), this);
    }

    /** Its pilot, its vessel and the station holding it, and its thrusters: on the server as they are, on a client as it was told. */
    @Override
    public void addMachineLines(List<net.minecraft.network.chat.Component> lines) {
        goggles().lines(lines);
    }

    private Goggles goggles() {
        if (!(level instanceof ServerLevel server)) {
            return seen;
        }
        Player pilot = pilot();
        ServerSubLevel ship = Ships.shipAt(server, worldPosition);
        String standing = "";
        int distance = 0;
        String band = "";
        java.util.Optional<com.voidreclaimer.api.blackhole.VesselStanding> now = ship == null ? java.util.Optional.empty()
                : com.voidreclaimer.api.blackhole.VesselStanding.of(server, ship.getUniqueId());
        if (now.isPresent()) {
            Vector3d middle = new Vector3d(ship.logicalPose().position());
            com.voidreclaimer.blackhole.BlackHoles.Hole hole = com.voidreclaimer.blackhole.BlackHolePull.nearest(server, middle.x, middle.z);
            if (hole != null) {
                double out = new Vec3(middle.x, middle.y, middle.z).distanceTo(hole.centre());
                standing = now.get().standing().name().toLowerCase(java.util.Locale.ROOT);
                distance = (int) Math.round(out);
                band = com.voidreclaimer.space.OrbitRules.band(out, hole.edge(), hole.innerBand(), hole.workingBand(), hole.reach()).name()
                        .toLowerCase(java.util.Locale.ROOT);
            }
        }
        return new Goggles(pilot == null ? "" : pilot.getName().getString(), ship != null, vessel, docked, dockedTo, thrusters, parked,
                state.script() != null ? (scriptCanFly() ? Goggles.SCRIPT : Goggles.SCRIPT_WAITS) : state.holdsAfterLoss() ? Goggles.SCRIPT_LOST : Goggles.NO_SCRIPT,
                standing, distance, band, power.charge() > 0f ? Goggles.CHARGING : power.outOfPower() ? Goggles.NO_POWER : Goggles.POWERED);
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = super.getUpdateTag(registries);
        tag.putBoolean(CHAIR_TURNED, chairTurned);
        tag.putBoolean(PARKED_TAG, parked);
        tag.put("goggles", goggles().save());
        return tag;
    }

    /**
     * Gives every Create Propulsion thruster this Helm took back its old mode and input: it no longer flies them, or is going. In the
     * plot of a vessel that is gone (its blocks linger until Sable lets the plot go) it only forgets them: a thruster told anything there
     * would send a block update into a plot with no holder, which Sable throws on, and Propulsion loads each one as {@code NORMAL} anyway.
     */
    public void givePropulsionBack(ServerLevel server) {
        if (propulsion.isEmpty()) {
            return;
        }
        if (Ships.lingering(server, worldPosition)) {
            // Not even setChanged: the plot is going, and nothing of it is saved.
            propulsion.clear();
        } else if (PropulsionThrusters.giveBack(server, worldPosition, facing(), propulsion)) {
            setChanged();
        }
    }

    /** Which way this Helm faces: the frame its list of Propulsion thrusters is kept in. */
    private Direction facing() {
        BlockState state = getBlockState();
        return state.hasProperty(HelmBlock.FACING) ? state.getValue(HelmBlock.FACING) : Direction.NORTH;
    }

    /** How many Create Propulsion thrusters this Helm has taken and not given back. */
    public int propulsionTaken() {
        return propulsion.size();
    }

    /** Where each Propulsion thruster this Helm took stands now, in the order of its list: the rows of {@code debug propulsion}. */
    public List<PropulsionReadout.Row> propulsionRows(ServerLevel server) {
        return PropulsionThrusters.rows(server, worldPosition, facing(), propulsion);
    }

    /**
     * {@code debug propulsion forget}: gives thruster number {@code index} of the list (all of them when it is negative) back to its old
     * mode and input where it is, and forgets it either way. In the plot of a vessel that is gone it only forgets, as
     * {@link #givePropulsionBack} does. Returns how many were given back and how many only forgotten.
     */
    public int[] forgetPropulsion(ServerLevel server, int index) {
        if (index >= propulsion.size()) {
            return new int[] {0, 0};
        }
        if (Ships.lingering(server, worldPosition)) {
            int all = index < 0 ? propulsion.size() : 1;
            if (index < 0) {
                propulsion.clear();
            } else {
                propulsion.remove(index);
            }
            return new int[] {0, all};
        }
        int[] done = PropulsionThrusters.forget(server, worldPosition, facing(), propulsion, index);
        setChanged();
        return done;
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putBoolean(PARKED_TAG, parked);
        tag.putInt(ENERGY_TAG, power.getEnergyStored());
        if (vesselNumber > 0) {
            tag.putInt(VESSEL_NUMBER_TAG, vesselNumber);
        }
        if (state.coastsOnLoss()) {
            tag.putBoolean(SCRIPT_COAST_TAG, true);
        }
        if (toldPilot != null) {
            tag.putUUID(TOLD_PILOT_TAG, toldPilot);
            tag.putString(TOLD_PILOT_NAME_TAG, toldPilotName);
        }
        if (!propulsion.isEmpty()) {
            tag.put(PROPULSION_TAG, PropulsionThrusters.save(propulsion));
        }
        // A script flying now will be gone when this is read: a Helm that holds is saved as holding.
        if (state.savesAsHolding()) {
            tag.putBoolean(LOSS_HOLD_TAG, true);
        }
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        chairTurned = tag.getBoolean(CHAIR_TURNED);
        parked = tag.getBoolean(PARKED_TAG);
        // None in a save from before Helms took power: it loads empty.
        power.load(tag.getInt(ENERGY_TAG));
        vesselNumber = Math.max(0, tag.getInt(VESSEL_NUMBER_TAG));
        // Only the server saves these two; a client's update tag has neither, and a client steers nothing.
        state.loadSaved(tag.getBoolean(SCRIPT_COAST_TAG), tag.getBoolean(LOSS_HOLD_TAG));
        toldPilot = tag.hasUUID(TOLD_PILOT_TAG) ? tag.getUUID(TOLD_PILOT_TAG) : null;
        toldPilotName = tag.getString(TOLD_PILOT_NAME_TAG);
        // Only the server saves it: a client's update tag leaves it empty, and a client flies nothing.
        propulsion.clear();
        propulsion.addAll(PropulsionThrusters.load(tag.getList(PROPULSION_TAG, Tag.TAG_COMPOUND)));
        if (tag.contains("goggles")) {
            seen = Goggles.read(tag.getCompound("goggles"));
        }
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return cache;
    }
}
