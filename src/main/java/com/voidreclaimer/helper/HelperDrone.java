package com.voidreclaimer.helper;

import com.voidreclaimer.Config;
import com.voidreclaimer.api.dust.DustSource;
import com.voidreclaimer.api.dust.DustSources;
import com.voidreclaimer.api.event.HelperChargeEvent;
import com.voidreclaimer.dust.DustData;
import com.voidreclaimer.dust.DustField;
import com.voidreclaimer.dust.DustLedger;
import com.voidreclaimer.dust.DustTicker;
import com.voidreclaimer.energy.EnergyTicker;
import com.voidreclaimer.link.DroneRows;
import com.voidreclaimer.link.LinkState;
import com.voidreclaimer.link.Outboxes;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.registry.ModDataComponents;
import com.voidreclaimer.registry.ModEntities;
import com.voidreclaimer.registry.ModItems;
import com.voidreclaimer.ship.Ships;
import com.voidreclaimer.station.DockFill;
import java.util.List;
import com.voidreclaimer.station.Stations;
import dev.ryanhcode.sable.companion.SableCompanion;
import dev.ryanhcode.sable.companion.SubLevelAccess;
import dev.ryanhcode.sable.companion.math.BoundingBox3d;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import java.util.ArrayList;
import java.util.Optional;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemHandlerHelper;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.PlayState;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

/**
 * A helper drone: a small flying worker with four fans, a claw and a tank. Its jobs, chosen by its links:
 * <ul>
 * <li>the ferry ({@link Ferry}): it carries items from its source inventory to its destination inventory, up to
 * {@code helper.carry} at a time;</li>
 * <li>mining ({@link Mining}): it flies to the nearest asteroid block within {@code helper.mineRadius} of its mine
 * point, digs it for {@code helper.digTicks}, and carries the block to its destination;</li>
 * <li>collecting ({@link Collecting}): it hovers at its collect point gathering the cloud's dust into a tank of
 * {@code helper.tank}, and when full flies to its owner (online, within {@code helper.ownerRange}) and hands it over.</li>
 * </ul>
 * It flies at {@code helper.speed} blocks per tick, round blocks ({@link HelperSteering}), and hovers at a free face of what
 * it works on, the top if it can. With no way there it holds still and says so. It has no gravity. Sneak-use with an empty
 * hand takes it back as an item with its links; a hit breaks it into that item as well. Right-click reports what it is doing.
 * <p>It runs on a small battery ({@link HelperBattery}): flying and working spend it, sunlight and a Station Core in range fill
 * it, and an empty one only slows the drone down.
 */
public class HelperDrone extends Entity implements GeoEntity, com.voidreclaimer.api.body.HandUsable {
    private static final org.slf4j.Logger LOGGER = com.mojang.logging.LogUtils.getLogger();
    /** How often a drone looks at whether it is an old copy, as a shell does. */
    private static final int STALE_CHECK_TICKS = 20;
    private static final int BIG_BODY_LOOK_TICKS = 10;
    /** Further than a drone flies between looks, and as far as a search goes. */
    private static final double BIG_BODY_LOOK_BLOCKS = 32.0;
    private static final EntityDataAccessor<Byte> PHASE = SynchedEntityData.defineId(HelperDrone.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Byte> MINE_PHASE = SynchedEntityData.defineId(HelperDrone.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Byte> COLLECT_PHASE = SynchedEntityData.defineId(HelperDrone.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Byte> REPAIR_PHASE = SynchedEntityData.defineId(HelperDrone.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Byte> WATCH_PHASE = SynchedEntityData.defineId(HelperDrone.class, EntityDataSerializers.BYTE);
    /** What a repair drone's nearest work wants that its pad's storage lacks ({@link RepairWork.Lack#synced}), or empty (block wear PR 8c). */
    private static final EntityDataAccessor<String> REPAIR_WANTS = SynchedEntityData.defineId(HelperDrone.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<Boolean> HOLDING = SynchedEntityData.defineId(HelperDrone.class, EntityDataSerializers.BOOLEAN);
    /** The links and the status, for the marks a held Helper Drone item shows (UI 6.2); the client knows nothing else of the job. */
    private static final EntityDataAccessor<Optional<BlockPos>> LINK_SOURCE = SynchedEntityData.defineId(HelperDrone.class, EntityDataSerializers.OPTIONAL_BLOCK_POS);
    private static final EntityDataAccessor<Optional<BlockPos>> LINK_DESTINATION = SynchedEntityData.defineId(HelperDrone.class, EntityDataSerializers.OPTIONAL_BLOCK_POS);
    private static final EntityDataAccessor<Optional<BlockPos>> LINK_MINE = SynchedEntityData.defineId(HelperDrone.class, EntityDataSerializers.OPTIONAL_BLOCK_POS);
    private static final EntityDataAccessor<Optional<BlockPos>> LINK_COLLECT = SynchedEntityData.defineId(HelperDrone.class, EntityDataSerializers.OPTIONAL_BLOCK_POS);
    private static final EntityDataAccessor<Optional<BlockPos>> LINK_REPAIR = SynchedEntityData.defineId(HelperDrone.class, EntityDataSerializers.OPTIONAL_BLOCK_POS);
    private static final EntityDataAccessor<Optional<BlockPos>> LINK_WATCH = SynchedEntityData.defineId(HelperDrone.class, EntityDataSerializers.OPTIONAL_BLOCK_POS);
    /** Whether its load is fluid, read or not: a client draws its tank for it, not the crate (ferry-tank). */
    private static final EntityDataAccessor<Boolean> FLUID_ABOARD = SynchedEntityData.defineId(HelperDrone.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Byte> STATUS = SynchedEntityData.defineId(HelperDrone.class, EntityDataSerializers.BYTE);
    /** Its owner, so the owner's client can mark the rocks on course for the pad it watches (the watch drone, PR 4, 2026-11-19). */
    private static final EntityDataAccessor<Optional<UUID>> OWNER_SEEN = SynchedEntityData.defineId(HelperDrone.class, EntityDataSerializers.OPTIONAL_UUID);
    private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("animation.void_reclaimer.helper_drone.idle");
    private static final RawAnimation THRUST = RawAnimation.begin().thenLoop("animation.void_reclaimer.helper_drone.thrust");
    /** The claw on its way to a load, and round one: it closes and the crate sways in it. */
    private static final RawAnimation CLAW_OPEN = RawAnimation.begin().thenPlayAndHold("animation.void_reclaimer.helper_drone.claw_open");
    private static final RawAnimation CLAW_HOLDS = RawAnimation.begin().thenPlay("animation.void_reclaimer.helper_drone.claw_close")
            .thenLoop("animation.void_reclaimer.helper_drone.carry");
    /** Ticks a fan pod or the claw takes back to rest once nothing moves it. */
    private static final double REST_TICKS = 6;
    /** Ticks between two looks at what charges the battery. */
    private static final int CHARGE_LOOK = 20;
    /** How far inside a charger's reach a drone stops, as a share of it. */
    private static final double HOME_INSIDE = 0.75;
    /** The drone hovers this far above the block it works on. */
    public static final double HOVER = 1.0;

    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    private HelperLinks links = HelperLinks.EMPTY;
    private ItemStack carried = ItemStack.EMPTY;
    /**
     * A carried stack that can't be read (an item from a mod that has gone), kept as it was saved: the drone counts as loaded, so it takes
     * nothing more and waits at its destination, and the stack rides on the drone's item when it is taken back (extensibility rule 9).
     */
    @Nullable
    private CompoundTag unreadCargo;
    /** The fluid aboard, from the ferry (n1221d-ferry-fluid-drone); one kind, at most {@code helper.fluidCarry} mB. */
    private FluidStack fluid = FluidStack.EMPTY;
    /** Fluid aboard that can't be read (a fluid of a mod that has gone), as it was saved; nothing unloads it. */
    @Nullable
    private CompoundTag unreadFluid;
    private int wait;
    /** The repair job's work in hand (block wear PR 7b), server side, not saved: a drone loaded again looks for its work afresh. */
    @Nullable
    private RepairWork.Job repairJob;
    /** Ticks worked on {@link #repairJob}, and ticks until a repair drone with no work looks again. */
    private int repairWorked;
    private int repairLookIn;
    /** Places a repair drone could not work on (refused, or no way to them), each with until when and why; not saved. */
    private final java.util.Map<BlockPos, Skip> repairSkipped = new java.util.HashMap<>();
    /**
     * The id of the ship at each link in a ship's plot, server side: the ship there when the link was made ({@link #assign}), else the first
     * one found at it. A link whose plot holds another ship now has lost its ship. Saved with the drone ({@code link_ships}, the owner's answer
     * {@code n1209n-q-drone-ship-id-saved}), so a drone loaded again after its ship went and a new one took the plot does not take the new
     * one for its own. Its item and its wreck carry them on their links ({@link HelperLinks#ships}, the owner's answer
     * {@code n1210n-q-drone-ship-ids-on-item}), and a drone made from the item starts with them; the drone's own save keeps {@code link_ships}
     * as before, and its saved {@code links} carry none.
     */
    private final java.util.Map<BlockPos, UUID> linkShips = new java.util.HashMap<>();
    /** Which docked vessel the block at a link came with, and where that one had it ({@link HelperLinks.Berth}); saved with {@code links}. */
    private java.util.Map<BlockPos, HelperLinks.Berth> linkBerths = java.util.Map.of();
    /**
     * The ship that took this drone from the dimension its links are in, and its spot there in the ship's own coordinates: it keeps that spot
     * while its links are away ({@link #tick}), so its ship brings it back. Null for any other drone. Saved as {@code ride}.
     */
    @Nullable
    private Ride ride;
    @Nullable
    private UUID owner;
    /** What the watch job last told ({@link WatchWarnings}); not saved. */
    private Optional<com.voidreclaimer.api.event.WatchDroneWarningEvent.Kind> watchSeen = Optional.empty();
    private Optional<net.minecraft.resources.ResourceLocation> watchWeather = Optional.empty();
    private WatchSight.Rocks watchRocks = WatchSight.Rocks.NONE;
    /** Mining: the rock being worked, how long it has been dug, and when to look for a rock again. */
    @Nullable
    private BlockPos rock;
    private float dug;
    private int scanIn;
    /** Collecting: the dust gathered and not yet handed over. */
    private DustData tank = DustData.EMPTY;
    /** Whether the owner has been told that their store has no room for this full tank: said once, and again only after the tank has been given from or the store had room. */
    private boolean toldOwnerFull;
    /** The way to the current target. Not saved: a drone works it out again after a load. */
    private final HelperSteering.Route route = new HelperSteering.Route();
    /** The chest on a ship followed last tick, and where its spot was then, for how far the ship has carried it since; not saved. */
    private BlockPos followed;
    private Vec3 followedAt;
    /** The ships near the drone, looked up with the big bodies; where each one is, is read as each cell is looked at. Not saved. */
    private List<SubLevelAccess> ships = List.of();
    /** The cell the drone is flying to, which a ship's block never closes: see {@link #outsideShips}. */
    private long targetCell = Long.MIN_VALUE;
    private final BlockPos.MutableBlockPos shipProbe = new BlockPos.MutableBlockPos();
    /** The battery as a share of full, 0 to 1. A drone from a save older than the battery has none on file and starts full. */
    private float battery = 1f;
    /** What the battery takes in per tick, worked out about once a second. */
    private float charging;
    /** Where the drone has gone to charge, or null when it is at its job. Not saved: a drone that loads low sets off again. */
    @Nullable
    private HomeTrip.Home home;
    /** What a Charging Pad gives, and until when: a pad says so once a second, and a drone that hears nothing stops. Neither is saved. */
    private float padCharge;
    private long padUntil;
    private final BlockPos.MutableBlockPos probe = new BlockPos.MutableBlockPos();
    private final HelperSteering.Cells cells = this::canFlyThrough;
    /** The boxes of the big bodies near this drone, kept clear of like blocks. */
    private List<AABB> bigBodies = List.of();
    /** Ticks to the next look for big bodies and ships; 0 at first, so a drone just made or loaded looks on its first tick. */
    private int lookIn;
    /**
     * The drone's link number (drone takeover): one more each time its owner takes it over, as a shell's epoch is. A copy of the drone
     * with an older number than its owner's link, outbox or list says is one a crash left on disk ({@link DroneRows#stale}). 0 for a drone
     * never flown, and for a save from before the field.
     */
    private long linkEpoch;
    /** Ticks to the next look at whether this is an old copy; 0 at first, so a drone just loaded looks before it does anything. Not saved. */
    private int staleCheckIn;
    /** Whether the last look found this an old copy, which does no work and gives nothing up. Not saved: a load looks again first. */
    private boolean oldCopy;
    /** On a client: whether the crate is drawn in the claw, and what the claw does (null: shut); worked out when a phase or link comes ({@link #seeLoad}). */
    private boolean cargoSeen;
    @Nullable
    private RawAnimation clawSeen;

    public HelperDrone(EntityType<? extends HelperDrone> type, Level level) {
        super(type, level);
        noPhysics = true;
        setNoGravity(true);
    }

    /** Spawns a drone at {@code pos} with {@code links}, owned by {@code owner} (may be null). */
    public static HelperDrone spawn(ServerLevel level, Vec3 pos, HelperLinks links, @Nullable UUID owner) {
        HelperDrone drone = new HelperDrone(ModEntities.HELPER_DRONE.get(), level);
        drone.setPos(pos.x, pos.y, pos.z);
        drone.setLinks(links);
        drone.setOwner(owner);
        drone.startJob();
        level.addFreshEntity(drone);
        return drone;
    }

    /**
     * Makes drone {@code id} again at {@code at} from {@code tag}, its whole saved tag, with link number {@code epoch}: a drone flown and put
     * back, or rebuilt from its outbox after a crash. Any copy of it still in the level goes first. Empty when the level will not take it yet.
     */
    public static Optional<HelperDrone> restore(ServerLevel level, LinkState.Place at, UUID id, long epoch, CompoundTag tag) {
        if (level.getEntity(id) instanceof HelperDrone stale) {
            stale.discard();
        }
        HelperDrone drone = new HelperDrone(ModEntities.HELPER_DRONE.get(), level);
        drone.load(tag);
        drone.setUUID(id);
        drone.moveTo(at.position().x, at.position().y, at.position().z, at.yaw(), at.pitch());
        drone.setDeltaMovement(Vec3.ZERO);
        drone.linkEpoch = epoch;
        return level.addFreshEntity(drone) ? Optional.of(drone) : Optional.empty();
    }

    /**
     * This drone's whole saved tag with {@code links}, their ships in them, for a ship's crossing into another level ({@code link/Crossings}):
     * what {@link #restore} makes it again from there. The rock it was digging stays behind; it looks for one anew. {@code ride} is its spot on
     * the ship there, null for a hull that came out as loose blocks.
     */
    public CompoundTag tagWith(HelperLinks links, @Nullable Ride ride) {
        CompoundTag tag = saveWithoutId(new CompoundTag());
        tag.put("links", (Tag) HelperLinks.CODEC.encodeStart(NbtOps.INSTANCE, links).getOrThrow());
        tag.remove("link_ships");
        tag.remove("rock");
        tag.remove("dug");
        Ride.write(tag, ride);
        return tag;
    }

    /** A spot aboard ship {@code ship}, in its own coordinates. */
    public record Ride(UUID ship, Vec3 spot) {
        /** Writes {@code ride} into a drone's saved tag, or takes the tag's own out for null. */
        static void write(CompoundTag drone, @Nullable Ride ride) {
            drone.remove("ride");
            if (ride != null) {
                CompoundTag tag = new CompoundTag();
                tag.putUUID("ship", ride.ship);
                tag.putDouble("spot_x", ride.spot.x);
                tag.putDouble("spot_y", ride.spot.y);
                tag.putDouble("spot_z", ride.spot.z);
                drone.put("ride", tag);
            }
        }

        @Nullable
        static Ride read(CompoundTag drone) {
            CompoundTag tag = drone.getCompound("ride");
            return tag.hasUUID("ship") ? new Ride(tag.getUUID("ship"), new Vec3(tag.getDouble("spot_x"), tag.getDouble("spot_y"), tag.getDouble("spot_z"))) : null;
        }
    }

    /** Holds still, on its spot aboard the ship that took it from its links' dimension while that ship is loaded here. */
    private void rideAlong(ServerLevel server) {
        fly(Optional.empty());
        var ships = ride == null ? null : dev.ryanhcode.sable.api.sublevel.SubLevelContainer.getContainer(server);
        if (ships != null && ships.getSubLevel(ride.ship()) instanceof ServerSubLevel ship && !ship.isRemoved()) {
            Vec3 at = ship.logicalPose().transformPosition(ride.spot());
            setPos(at.x, at.y, at.z);
        }
    }

    /** The drone's link number: see {@link #linkEpoch}. */
    public long linkEpoch() {
        return linkEpoch;
    }

    /** The phase of the job the links name, as a drone starts it: idle until it has what it needs, then at work. */
    private void startJob() {
        if (links.watching()) {
            setWatchPhase(Watching.Phase.TO_PAD);
        } else if (links.repairing()) {
            setRepairPhase(Repairing.Phase.TO_PAD);
        } else if (links.collecting()) {
            setCollectPhase(Collecting.after(Collecting.Phase.IDLE, Collecting.Action.NONE, links.complete(), false, false, false, false, false));
        } else if (links.mining()) {
            setMinePhase(Mining.after(Mining.Phase.IDLE, Mining.Action.NONE, links.complete(), false, false, false, false));
        } else {
            setPhase(Ferry.after(Ferry.Phase.IDLE, Ferry.Action.NONE, links.complete(), false, false));
        }
    }

    /**
     * Gives a drone that is already flying a new job (a computer at a Charging Pad does: {@link DroneJobs}), as releasing it with those links
     * would: the rock it was digging, the way it had found and the phase of the old job are dropped, and the links are made in the drone's own dimension.
     * What it carries stays with it, and {@link DroneJobs} refuses a new job to a drone that carries something.
     */
    public void assign(HelperLinks links) {
        setLinks(links.madeIn(level().dimension()));
        rock = null;
        dug = 0f;
        scanIn = 0;
        route.clear();
        repairJob = null;
        repairWorked = 0;
        repairLookIn = 0;
        repairSkipped.clear();
        noteLinkShips();
        startJob();
        DroneIndex.note(this);
    }

    /** Keeps the id of the ship at each link in a ship's plot now, server side: the ship the link was made on. */
    private void noteLinkShips() {
        if (!(level() instanceof ServerLevel server)) {
            return;
        }
        for (BlockPos pos : linkPlaces(links)) {
            if (!linkShips.containsKey(pos) && Ships.inPlots(server, pos)) {
                UUID ship = Ships.idAt(server, pos);
                if (ship != null) {
                    linkShips.putIfAbsent(pos.immutable(), ship);
                }
            }
        }
    }

    /**
     * A ship that went through the Atmospheric Portal and back while this drone was away from it is a new ship, and so is one a Docking Clamp
     * let go; one that is docked is a part of its station. The links go where the ship's blocks are now.
     * The ship of every link is kept first, while it is here: of a stop the drone has not looked at yet, nothing else would say which ship it was on.
     */
    private void findShipAgain(ServerLevel server) {
        if (links.fitDimension(server.dimension())) {
            noteLinkShips();
            com.voidreclaimer.earth.FormerShips.follow(server, linksWithShips()).ifPresent(found -> {
                setLinks(found);
                DroneIndex.note(this);
            });
        }
    }

    /** Every place {@code links} names. */
    static java.util.List<BlockPos> linkPlaces(HelperLinks links) {
        return links.places();
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(PHASE, (byte) Ferry.Phase.IDLE.ordinal());
        builder.define(MINE_PHASE, (byte) Mining.Phase.IDLE.ordinal());
        builder.define(COLLECT_PHASE, (byte) Collecting.Phase.IDLE.ordinal());
        builder.define(REPAIR_PHASE, (byte) Repairing.Phase.IDLE.ordinal());
        builder.define(WATCH_PHASE, (byte) Watching.Phase.IDLE.ordinal());
        builder.define(REPAIR_WANTS, "");
        builder.define(HOLDING, false);
        builder.define(LINK_SOURCE, Optional.empty());
        builder.define(LINK_DESTINATION, Optional.empty());
        builder.define(LINK_MINE, Optional.empty());
        builder.define(LINK_COLLECT, Optional.empty());
        builder.define(LINK_REPAIR, Optional.empty());
        builder.define(LINK_WATCH, Optional.empty());
        builder.define(STATUS, (byte) HelperStatus.IDLE.ordinal());
        builder.define(OWNER_SEEN, Optional.empty());
        builder.define(FLUID_ABOARD, false);
    }

    /** Its owner as the client knows it: empty for none, and on the server the same as {@link #owner}. */
    public Optional<UUID> syncedOwner() {
        return entityData.get(OWNER_SEEN);
    }

    private void setOwner(@Nullable UUID id) {
        owner = id;
        entityData.set(OWNER_SEEN, Optional.ofNullable(id));
    }

    /** Sets the links and syncs them, so the client can show them and animate the right job. */
    private void setLinks(HelperLinks links) {
        // The ships ride on the item's links; the drone keeps them in linkShips, so its own links hold none (synced links never do).
        this.links = links.withoutShips();
        linkShips.clear();
        linkShips.putAll(links.withShips(links.ships()).ships());
        linkBerths = links.berths();
        entityData.set(LINK_SOURCE, links.source());
        entityData.set(LINK_DESTINATION, links.destination());
        entityData.set(LINK_MINE, links.mine());
        entityData.set(LINK_COLLECT, links.collect());
        entityData.set(LINK_REPAIR, links.repair());
        entityData.set(LINK_WATCH, links.watch());
        if (!links.repairing()) {
            entityData.set(REPAIR_WANTS, "");
        }
    }

    /** The links as synced: the same as {@link #links()} on the server, and the only copy on the client. */
    public HelperLinks syncedLinks() {
        return new HelperLinks(entityData.get(LINK_SOURCE), entityData.get(LINK_DESTINATION), entityData.get(LINK_MINE), entityData.get(LINK_COLLECT),
                Optional.empty(), entityData.get(LINK_REPAIR), entityData.get(LINK_WATCH));
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> accessor) {
        super.onSyncedDataUpdated(accessor);
        if (level().isClientSide && (accessor == LINK_SOURCE || accessor == LINK_DESTINATION || accessor == LINK_MINE || accessor == LINK_COLLECT
                || accessor == LINK_REPAIR || accessor == LINK_WATCH)) {
            links = syncedLinks();
            seeLoad();
        } else if (level().isClientSide && (accessor == PHASE || accessor == MINE_PHASE)) {
            seeLoad();
        }
    }

    /**
     * What a client draws in the claw. The load itself is not synced, so it is read from the phase of a ferry or a miner; one first seen waiting
     * is drawn empty until it flies on, and a miner whose rock ran out keeps its last crate while it waits. A load of fluid shows as the crate too, for a client can't tell.
     */
    private void seeLoad() {
        boolean mining = links.mining();
        boolean hauls = !links.watching() && !links.repairing() && !links.collecting()
                && (mining ? minePhase() != Mining.Phase.IDLE : phase() != Ferry.Phase.IDLE);
        cargoSeen = hauls && (mining ? Mining.carrying(minePhase(), cargoSeen) : Ferry.carrying(phase(), cargoSeen));
        clawSeen = !hauls ? null : cargoSeen ? CLAW_HOLDS : CLAW_OPEN;
    }

    /** On a client: whether it is drawn with a crate in its claw. */
    public boolean showsCargo() {
        return cargoSeen;
    }

    /** Whether it is drawn with its tank: a drone that collects dust fills one. */
    public boolean showsTank() {
        return links.collecting();
    }

    /** What the drone's mark says, as synced from the server's last tick. */
    public HelperStatus mark() {
        return HelperStatus.byId(entityData.get(STATUS));
    }

    private HelperStatus markNow() {
        boolean waiting = links.watching() ? Watching.waiting(watchPhase()) : links.repairing() ? Repairing.waiting(repairPhase()) : links.collecting() ? collectPhase() == Collecting.Phase.WAITING
                : links.mining() ? minePhase() == Mining.Phase.WAITING : phase() == Ferry.Phase.WAITING;
        boolean low = battery < Config.HELPER_HOME_BELOW.get().floatValue();
        return HelperStatus.of(links.complete(), waiting, route.blocked(), home != null, home != null && home.reachedFrom(position()), low, nextReach());
    }

    /** The watch job's phase (the watch drone, 2026-11-19), as synced. */
    public Watching.Phase watchPhase() {
        byte phase = entityData.get(WATCH_PHASE);
        return phase >= 0 && phase < Watching.Phase.values().length ? Watching.Phase.values()[phase] : Watching.Phase.IDLE;
    }

    private void setWatchPhase(Watching.Phase phase) {
        entityData.set(WATCH_PHASE, (byte) phase.ordinal());
    }

    /** The repair job's phase (block wear PR 7), as synced. */
    public Repairing.Phase repairPhase() {
        byte phase = entityData.get(REPAIR_PHASE);
        return phase >= 0 && phase < Repairing.Phase.values().length ? Repairing.Phase.values()[phase] : Repairing.Phase.IDLE;
    }

    private void setRepairPhase(Repairing.Phase phase) {
        entityData.set(REPAIR_PHASE, (byte) phase.ordinal());
    }

    /** What its pad's storage lacks for the nearest repair work, as last looked (block wear PR 8c), synced: none while it has work it can pay for. */
    public Optional<RepairWork.Lack> repairWants() {
        return RepairWork.Lack.read(entityData.get(REPAIR_WANTS));
    }

    /** A place a repair drone leaves alone until the game time {@code until}, and why, as {@code debug drone} says it. */
    public record Skip(long until, String why) {}

    /** What a repair drone is doing, as the server has it, for {@code debug drone} (block wear PR 8d). */
    public record RepairView(Repairing.Phase phase, Optional<RepairWork.Job> job, int worked, Optional<RepairWork.Lack> wants,
            java.util.Map<BlockPos, Skip> skipped) {}

    /** This drone's repair work as the server has it: its phase, the work in hand, the ticks worked on it, its lack and the places it leaves alone. */
    public RepairView repairView() {
        return new RepairView(repairPhase(), Optional.ofNullable(repairJob), repairWorked, repairWants(), java.util.Map.copyOf(repairSkipped));
    }

    /** Takes a look's result: the work found, and what is lacked when there is none. */
    @Nullable
    private RepairWork.Job took(RepairWork.Look look) {
        entityData.set(REPAIR_WANTS, look.wants().map(RepairWork.Lack::synced).orElse(""));
        return look.job().orElse(null);
    }

    public Collecting.Phase collectPhase() {
        return Collecting.Phase.values()[entityData.get(COLLECT_PHASE)];
    }

    private void setCollectPhase(Collecting.Phase phase) {
        entityData.set(COLLECT_PHASE, (byte) phase.ordinal());
    }

    /** The dust a collector holds. */
    public DustData tank() {
        return tank;
    }

    /** Sets the tank: what a Helper Drone item kept (the {@code helper_tank} component), or a test's. */
    public void setTank(DustData dust) {
        tank = dust;
    }

    public Ferry.Phase phase() {
        return Ferry.Phase.values()[entityData.get(PHASE)];
    }

    private void setPhase(Ferry.Phase phase) {
        entityData.set(PHASE, (byte) phase.ordinal());
    }

    public Mining.Phase minePhase() {
        return Mining.Phase.values()[entityData.get(MINE_PHASE)];
    }

    private void setMinePhase(Mining.Phase phase) {
        entityData.set(MINE_PHASE, (byte) phase.ordinal());
    }

    public HelperLinks links() {
        return links;
    }

    public ItemStack carried() {
        return carried;
    }

    /** For tests: what the drone holds. */
    public void setCarried(ItemStack stack) {
        carried = stack;
        unreadCargo = null;
    }

    /** The carried stack that can't be read, as it was saved, if there is one. */
    public Optional<CompoundTag> unreadCargo() {
        return Optional.ofNullable(unreadCargo).map(CompoundTag::copy);
    }

    /** Carries {@code saved}: as an item when it reads, else kept as saved. */
    public void setCargo(CompoundTag saved) {
        carried = ItemStack.EMPTY;
        unreadCargo = null;
        if (saved.isEmpty()) {
            return;
        }
        Optional<ItemStack> read = ItemStack.CODEC.parse(registryAccess().createSerializationContext(NbtOps.INSTANCE), saved).result();
        if (read.isPresent()) {
            carried = read.get();
        } else {
            LOGGER.warn("A Helper Drone carries {} that can't be read (a missing mod?): it is kept as saved", saved.getString("id"));
            unreadCargo = saved.copy();
        }
    }

    /** Whether it has a load aboard, read or not, items or fluid. */
    private boolean loaded() {
        return !carried.isEmpty() || unreadCargo != null || !fluid.isEmpty() || unreadFluid != null;
    }

    /** The fluid aboard. */
    public FluidStack fluid() {
        return fluid.copy();
    }

    /** For tests: the fluid aboard. */
    public void setFluid(FluidStack stack) {
        holdFluid(stack.copy(), null);
    }

    /** Every change of the fluid aboard goes through here, so a client always knows whether there is any. */
    private void holdFluid(FluidStack stack, @Nullable CompoundTag unread) {
        fluid = stack;
        unreadFluid = unread;
        entityData.set(FLUID_ABOARD, !stack.isEmpty() || unread != null);
    }

    /** Whether it carries fluid, on a client too: it is then drawn with its tank and without the crate. */
    public boolean carriesFluid() {
        return entityData.get(FLUID_ABOARD);
    }

    /** The fluid aboard as saved (read or not), or null for none: on the item and in the save. */
    @Nullable
    public CompoundTag fluidTag() {
        if (unreadFluid != null) {
            return unreadFluid.copy();
        }
        return fluid.isEmpty() ? null : (CompoundTag) fluid.save(registryAccess());
    }

    /** Carries the fluid {@code saved}: read when it reads, else kept as saved. */
    public void setFluidTag(@Nullable CompoundTag saved) {
        holdFluid(FluidStack.EMPTY, null);
        if (saved == null || saved.isEmpty()) {
            return;
        }
        Optional<FluidStack> read = FluidStack.CODEC.parse(registryAccess().createSerializationContext(NbtOps.INSTANCE), saved).result();
        if (read.isPresent()) {
            holdFluid(read.get(), null);
        } else {
            LOGGER.warn("A Helper Drone carries fluid {} that can't be read (a missing mod?): it is kept as saved", saved.getString("id"));
            holdFluid(FluidStack.EMPTY, saved.copy());
        }
    }

    @Nullable
    public UUID owner() {
        return owner;
    }

    /** The rock a mining drone is heading for or digging, or null. */
    @Nullable
    public BlockPos rock() {
        return rock;
    }

    /** The battery as a share of full, 0 to 1. */
    public float battery() {
        return battery;
    }

    /** Sets the battery: a released drone keeps its item's charge. */
    public void setBattery(float share) {
        battery = Mth.clamp(share, 0f, 1f);
    }

    /** The share of full speed and work the battery gives now. */
    public float power() {
        return HelperBattery.power(battery, Config.HELPER_BATTERY_LOW.get().floatValue(), Config.HELPER_FLAT_POWER.get().floatValue());
    }

    /** Whether the drone found no way to its target and is holding still until its next try. */
    public boolean blocked() {
        return route.blocked();
    }

    /** The waypoints of a detour still ahead. */
    public List<Vec3> waypoints() {
        return route.waypoints();
    }

    /** Whether the drone has left its job to charge. */
    public boolean goingHome() {
        return home != null;
    }

    /**
     * Whether the drone is flying somewhere (the thrust animation). The client has no trip to charge (that is the server's), only the
     * synced mark, so it reads the trip from the mark; the job's links and phases are synced to both sides.
     */
    public boolean moving() {
        if (entityData.get(HOLDING) || mark().holdsForShip()) {
            return false;
        }
        if (home != null) {
            return !home.reachedFrom(position());
        }
        if (level().isClientSide && mark().onTripToCharge()) {
            return mark() == HelperStatus.GOING_HOME;
        }
        if (links.watching()) {
            return Watching.moving(watchPhase());
        }
        if (links.repairing()) {
            return Repairing.moving(repairPhase());
        }
        if (links.collecting()) {
            return Collecting.moving(collectPhase());
        }
        return links.mining() ? Mining.moving(minePhase()) : Ferry.moving(phase());
    }

    /**
     * Where the drone is heading in its current phase, or empty when it is idle, waiting or digging, or when its next stop is a chest on a ship it
     * cannot fly to (not loaded, or too fast): it holds still then, and its mark says why.
     */
    public Optional<Vec3> target() {
        if (home != null) {
            return Optional.of(home.at());
        }
        return targetLink().flatMap(this::spotFor);
    }

    /** The block the drone is flying to in its current phase, if it is flying to one. */
    private Optional<BlockPos> targetLink() {
        if (links.watching()) {
            return watchPhase() == Watching.Phase.TO_PAD ? links.watch() : Optional.empty();
        }
        if (links.repairing()) {
            if (repairJob != null) {
                return Optional.of(repairJob.pos());
            }
            return repairPhase() == Repairing.Phase.TO_PAD ? links.repair() : Optional.empty();
        }
        if (links.mining()) {
            return switch (minePhase()) {
                case TO_ROCK -> Optional.ofNullable(rock);
                case TO_DESTINATION -> links.destination();
                default -> Optional.empty();
            };
        }
        if (links.collecting()) {
            // A collector's Dust Tank is a block, maybe on a ship: its collect point is a place in the open.
            return collectPhase() == Collecting.Phase.TO_OWNER ? links.destination() : Optional.empty();
        }
        return switch (phase()) {
            case TO_SOURCE -> links.source();
            case TO_DESTINATION -> links.destination();
            default -> Optional.empty();
        };
    }

    /**
     * How its next stop can be reached now, as its status says it: in the world on a trip to charge, else {@link #nextReach}. For the
     * Control Panel's drone rows ({@code control/GridDrones}). Server side.
     */
    public ShipLink.Reach nextStopReach() {
        return home == null ? nextReach() : ShipLink.Reach.WORLD;
    }

    /** How the next stop can be reached: a chest on a ship is, while the ship is loaded and no faster than {@code helper.vesselSpeed}. */
    private ShipLink.Reach nextReach() {
        if (!links.fitDimension(level().dimension())) {
            return ShipLink.Reach.ELSEWHERE;
        }
        return targetLink().map(this::reachOf).orElse(ShipLink.Reach.WORLD);
    }

    private ShipLink.Reach reachOf(BlockPos pos) {
        Level level = level();
        if (!Ships.inPlots(level, pos)) {
            return ShipLink.Reach.WORLD;
        }
        var ship = Ships.shipAt(level, pos);
        // The speed is the server's: a client has the ship's pose but only draws, so it takes a loaded ship as followable.
        double speed = ship instanceof ServerSubLevel server ? ShipLink.speed(server) : 0.0;
        boolean same = true;
        if (ship instanceof ServerSubLevel server && linkPlaces(links).contains(pos)) {
            // The first ship found at a link is its ship: a new one given the plot after it has gone is not (Sable hands plots out again).
            // Only a link's place: a rock or a repair job's block is not kept, so the saved list stays one entry a link.
            UUID seen = linkShips.putIfAbsent(pos.immutable(), server.getUniqueId());
            same = ShipLink.sameShip(seen, server.getUniqueId());
        }
        return ShipLink.reach(true, ship != null, same, speed, Config.HELPER_SHIP_SPEED.get());
    }

    /** Where to hover to work on {@code pos}: beside the block, or beside where a ship has it, which moves with the ship. */
    private Optional<Vec3> spotFor(BlockPos pos) {
        ShipLink.Reach reach = reachOf(pos);
        if (!reach.flyable()) {
            return Optional.empty();
        }
        Vec3 spot = spot(pos);
        return reach == ShipLink.Reach.FOLLOW ? Optional.ofNullable(Ships.inWorld(level(), pos, spot)) : Optional.of(spot);
    }

    private Vec3 spot(BlockPos pos) {
        return HelperSteering.workSpot(pos, cells);
    }

    /** Whether the drone can fly through a cell. A chunk that is not loaded counts as closed and is never loaded for this. */
    public boolean canFlyThrough(int x, int y, int z) {
        Level level = level();
        probe.set(x, y, z);
        if (level.isOutsideBuildHeight(y) || !level.isLoaded(probe)) {
            return false;
        }
        return level.getBlockState(probe).getCollisionShape(level, probe).isEmpty() && outsideBigBodies(x, y, z) && outsideShips(x, y, z);
    }

    /**
     * Whether no ship near the drone has a solid block where the cell's middle is (the owner's answer, 2026-11-14: drones route round a hull).
     * A ship's blocks are in its plot, so the middle is carried into each ship's own coordinates to look there; a plot chunk that is not loaded
     * has none of the ship's blocks and is never loaded for this. The cell the drone is flying to is left out: it is the free face of a block on
     * the ship, and on a turned ship, or one that has moved since, the world's cell round it can reach into that block.
     */
    private boolean outsideShips(int x, int y, int z) {
        if (ships.isEmpty() || BlockPos.asLong(x, y, z) == targetCell) {
            return true;
        }
        Level level = level();
        Vec3 middle = new Vec3(x + 0.5, y + 0.5, z + 0.5);
        for (SubLevelAccess ship : ships) {
            Vec3 local = ship.logicalPose().transformPositionInverse(middle);
            shipProbe.set(Mth.floor(local.x), Mth.floor(local.y), Mth.floor(local.z));
            if (level.isLoaded(shipProbe) && !level.getBlockState(shipProbe).getCollisionShape(level, shipProbe).isEmpty()) {
                return false;
            }
        }
        return true;
    }

    private boolean outsideBigBodies(int x, int y, int z) {
        for (AABB box : bigBodies) {
            if (box.intersects(x, y, z, x + 1.0, y + 1.0, z + 1.0)) {
                return false;
            }
        }
        return true;
    }

    /**
     * Where the big bodies are, and which ships are near, is looked up now and then, as a body in flight moves little in that time and most of
     * the time there is none, and once as the drone first ticks: one that waited for its first look could fly into a hull before it saw
     * it, and from inside a block a drone leaves straight for its target. A ship's pose is read live, so its blocks are where it is now.
     */
    private void lookForBigBodies() {
        if (--lookIn <= 0) {
            lookIn = BIG_BODY_LOOK_TICKS;
            AABB near = getBoundingBox().inflate(BIG_BODY_LOOK_BLOCKS);
            bigBodies = com.voidreclaimer.body.BoxCollision.bigBodiesNear(level(), near);
            List<SubLevelAccess> found = new ArrayList<>();
            SableCompanion.INSTANCE.getAllIntersecting(level(), new BoundingBox3d(near)).forEach(found::add);
            ships = found.isEmpty() ? List.of() : found;
        }
    }

    /**
     * Removes this copy if its owner's list holds a newer body of it, and says whether it did. Its tick asks once a second; a test asks at
     * once, to fix what comes first.
     */
    public boolean goIfReplaced() {
        if (!(level() instanceof ServerLevel) || !DroneRows.replaced(this)) {
            return false;
        }
        LOGGER.info("Helper Drone {} was an old copy and has been removed", getUUID());
        Outboxes.oldDroneGoes(getUUID());
        discard();
        return true;
    }

    @Override
    public void tick() {
        super.tick();
        if (!(level() instanceof ServerLevel server)) {
            return;
        }
        if (--staleCheckIn <= 0) {
            staleCheckIn = STALE_CHECK_TICKS;
            if (goIfReplaced()) {
                return;
            }
            oldCopy = DroneRows.stale(this);
            if (!oldCopy) {
                findShipAgain(server);
                DroneRows.moved(this);
                DroneIndex.moved(this);
            }
        }
        if (oldCopy) {
            return;
        }
        lookForBigBodies();
        boolean away = !links.fitDimension(server.dimension());
        if (!away) {
            ride = null;
        }
        if (tickCount % CHARGE_LOOK == 0) {
            charging = chargePerTick(server);
            // One riding with its links away stays aboard: gone to charge, it would miss its ship back.
            if (ride == null) {
                lookForHome(server);
            }
        }
        if (home != null) {
            tickHome();
        } else if (away) {
            // Its ship took it through the Atmospheric Portal and left a link behind: the same numbers here are other blocks.
            rideAlong(server);
        } else if (links.watching()) {
            tickWatching(server);
        } else if (links.repairing()) {
            tickRepairing(server);
        } else if (links.collecting()) {
            tickCollecting(server);
        } else if (links.mining()) {
            tickMining(server);
        } else {
            tickFerry(server);
        }
        battery = HelperBattery.next(battery, charging, 0f, Config.HELPER_BATTERY_CAPACITY.get().floatValue());
        entityData.set(STATUS, (byte) markNow().ordinal());
    }

    /**
     * A Charging Pad has this drone in reach, giving {@code charge} per tick until game time {@code until}. Pads look at the same moment, so a
     * second pad in reach finds {@code until} already set, and is told no: it doesn't pay for what it wouldn't add.
     */
    boolean chargeFromPad(float charge, long until) {
        if (padUntil >= until) {
            return false;
        }
        padCharge = charge;
        padUntil = until;
        return true;
    }

    /** Whether a Charging Pad is charging this drone at game time {@code now}. */
    boolean onPad(long now) {
        return padUntil > now;
    }

    /** What sunlight, a station (all of a Station Core's charging, half of it at an Anchor) and a Charging Pad give here, after any addon has had its say. */
    private float chargePerTick(ServerLevel server) {
        float sun = EnergyTicker.sunExposure(this, position());
        float coreShare = (float) server.getData(ModAttachments.STATIONS).droneChargeShare(position(), Config.HELPER_CORE_RANGE.get());
        float gain = HelperBattery.gain(sun, coreShare, Config.HELPER_SUN_CHARGE.get().floatValue(), Config.HELPER_CORE_CHARGE.get().floatValue());
        gain += server.getGameTime() < padUntil ? padCharge : 0f;
        return NeoForge.EVENT_BUS.post(new HelperChargeEvent(this, gain)).getCharge();
    }

    private void spend(float drain) {
        battery = HelperBattery.next(battery, 0f, drain, Config.HELPER_BATTERY_CAPACITY.get().floatValue());
    }

    /** Flies one step towards {@code target}; returns whether the drone is now within reach of it. */
    private boolean fly(Optional<Vec3> target) {
        if (target.isEmpty()) {
            route.clear();
            entityData.set(HOLDING, false);
            return false;
        }
        double reach = Config.HELPER_REACH.get();
        float power = power();
        double speed = Config.HELPER_SPEED.get() * power + carry(target.get());
        targetCell = BlockPos.asLong(Mth.floor(target.get().x), Mth.floor(target.get().y), Mth.floor(target.get().z));
        Vec3 next = route.advance(position(), target.get(), speed, reach, Config.HELPER_SEARCH_NODES.get(), Config.HELPER_BLOCKED_RETRY.get(), cells);
        setYRot(HelperSteering.yaw(position(), next, getYRot()));
        if (!next.equals(position())) {
            spend(Config.HELPER_FLIGHT_DRAIN.get().floatValue() * power);
        }
        setPos(next.x, next.y, next.z);
        entityData.set(HOLDING, route.blocked());
        return HelperSteering.reached(next, target.get(), reach, cells);
    }

    /**
     * How far the ship moved the spot of the chest the drone is following since the last tick, which the drone goes on top of its own speed;
     * nothing for a block in the world, the first tick on a chest, or a trip home.
     */
    private double carry(Vec3 spot) {
        BlockPos link = home == null && !links.collecting() ? targetLink().orElse(null) : null;
        boolean following = link != null && reachOf(link) == ShipLink.Reach.FOLLOW;
        double moved = following && link.equals(followed) && followedAt != null ? spot.distanceTo(followedAt) : 0.0;
        followed = following ? link : null;
        followedAt = following ? spot : null;
        return ShipLink.carry(moved, Config.HELPER_SHIP_SPEED.get() / 20.0);
    }

    /** Sets off for the nearest place to charge when low, keeps up with one that moves, and goes back to work when charged or if it has gone. */
    private void lookForHome(ServerLevel server) {
        boolean wanted = HomeTrip.wanted(battery, home != null, Config.HELPER_HOME_BELOW.get().floatValue(), Config.HELPER_HOME_FULL.get().floatValue());
        HomeTrip.Home found = wanted ? nearestHome(server).orElse(null) : null;
        if ((home == null) != (found == null)) {
            route.clear();
        }
        home = found;
    }

    /** A drone stops a little inside a charger's reach, so a small drift doesn't take it out again. */
    private Optional<HomeTrip.Home> nearestHome(ServerLevel server) {
        double range = Config.HELPER_HOME_RANGE.get();
        // A station listed while its chunk is unloaded isn't somewhere a drone can get to and charge: it would stop at the edge.
        Optional<HomeTrip.Home> core = server.getData(ModAttachments.STATIONS).nearest(position(), range, station -> Stations.loaded(server, station.position()))
                .map(station -> new HomeTrip.Home(station.position(), Config.HELPER_CORE_RANGE.get() * HOME_INSIDE));
        Optional<HomeTrip.Home> pad = ChargingPads.nearest(server, position(), range).map(place -> new HomeTrip.Home(place, Config.HELPER_PAD_RANGE.get() * HOME_INSIDE));
        return HomeTrip.nearer(position(), core, pad);
    }

    private void tickHome() {
        if (home.reachedFrom(position())) {
            route.clear();
            entityData.set(HOLDING, false);
        } else {
            fly(Optional.of(home.at()));
        }
    }

    /**
     * The watch job (the watch drone, 2026-11-19): it flies to its Charging Pad and watches from there. A pad is looked for only in a loaded
     * chunk ({@code helper/CLAUDE.md}): one broken, or not loaded, holds the drone still where it is.
     */
    private void tickWatching(ServerLevel server) {
        BlockPos pad = links.watch().orElse(null);
        boolean padThere = pad != null && server.isLoaded(pad) && server.getBlockEntity(pad) instanceof ChargingPadBlockEntity;
        boolean atPad = false;
        if (!padThere) {
            fly(Optional.empty());
        } else if (watchPhase() == Watching.Phase.WATCHING) {
            // At the pad it holds still, and goes back if something pushed it out of reach.
            Optional<Vec3> spot = spotFor(pad);
            atPad = spot.isPresent() && HelperSteering.reached(position(), spot.get(), Config.HELPER_REACH.get(), cells);
            if (atPad) {
                fly(Optional.empty());
            } else {
                atPad = fly(spot);
            }
        } else {
            atPad = fly(spotFor(pad));
        }
        setWatchPhase(Watching.after(links.complete(), padThere, atPad));
        if (watchPhase() != Watching.Phase.WATCHING) {
            // Back at the pad it tells what is going on again.
            watchSeen = Optional.empty();
            watchWeather = Optional.empty();
            watchRocks = WatchSight.Rocks.NONE;
        } else if (tickCount % 20 == 0) {
            WatchWarnings.second(server, this, pad);
        }
    }

    /** The weather stage the watch last told of (not saved: a drone loaded again tells what is going on). */
    Optional<com.voidreclaimer.api.event.WatchDroneWarningEvent.Kind> watchSeen() {
        return watchSeen;
    }

    /** The weather the watch last named, kept so it can say which storm is over. */
    Optional<net.minecraft.resources.ResourceLocation> watchWeather() {
        return watchWeather;
    }

    void watchSaw(Optional<com.voidreclaimer.api.event.WatchDroneWarningEvent.Kind> stage, Optional<net.minecraft.resources.ResourceLocation> weather) {
        watchSeen = stage;
        watchWeather = weather;
    }

    WatchSight.Rocks watchRocks() {
        return watchRocks;
    }

    void watchRocks(WatchSight.Rocks rocks) {
        watchRocks = rocks;
    }

    /**
     * The repair job (block wear PR 7): the nearest work on the vessels round its Charging Pad that the pad's storage can pay for
     * ({@link RepairWork}), flown to and worked on for {@code helper.repairTicks}, then mended a stage (and on, while it stays worn and paid
     * for) or put back; then the next, and with none, back to the pad to wait, looking again every {@code helper.pause}. A pad is looked for
     * only in a loaded chunk ({@code helper/CLAUDE.md}): one broken, or not loaded, holds the drone still where it is. Work it can't get to
     * (a vessel not loaded or too fast, or no way round to its spot, as inside a closed hull) and work refused is left alone for
     * {@link RepairWork#SKIP_TICKS}, so other work goes first and nothing is tried every second.
     */
    private void tickRepairing(ServerLevel server) {
        BlockPos pad = links.repair().orElse(null);
        boolean padThere = pad != null && server.isLoaded(pad) && server.getBlockEntity(pad) instanceof ChargingPadBlockEntity;
        if (!padThere) {
            repairJob = null;
            entityData.set(REPAIR_WANTS, "");
            fly(Optional.empty());
            setRepairPhase(Repairing.after(links.complete(), false, false, false, false));
            return;
        }
        // Once a second the work in hand is looked at again: another hand may have done it, or the storage run out.
        if (repairJob != null && tickCount % 20 == 0 && !RepairWork.stillToDo(server, pad, repairJob)) {
            repairJob = null;
        }
        if (repairJob == null && --repairLookIn <= 0) {
            // A little apart, so drones loaded together don't all look on one tick.
            repairLookIn = Config.HELPER_PAUSE.get() + getRandom().nextInt(10);
            long now = server.getGameTime();
            repairSkipped.values().removeIf(skip -> skip.until() <= now);
            repairJob = took(RepairWork.next(server, pad, position(), place -> repairSkipped.containsKey(place)));
            repairWorked = 0;
        }
        boolean atJob = false;
        boolean atPad = repairJob == null && repairPhase() == Repairing.Phase.AT_PAD;
        if (repairJob != null) {
            Optional<Vec3> spot = spotFor(repairJob.pos());
            if (spot.isEmpty()) {
                skipRepair(server, "can't fly to its vessel"); // not loaded, or too fast: other work first
            } else {
                atJob = fly(spot);
                if (!atJob && route.blocked()) {
                    skipRepair(server, "no way round to it"); // as to the inside of a closed hull: other work first
                }
            }
        } else if (!atPad) {
            atPad = fly(spotFor(pad));
        } else {
            fly(Optional.empty());
        }
        if (atJob) {
            spend(Config.HELPER_WORK_DRAIN.get().floatValue() * power());
            if (++repairWorked >= Config.HELPER_REPAIR_TICKS.get()) {
                RepairWork.Job done = repairJob;
                boolean did = done.ghost() ? RepairWork.fill(server, pad, done.pos(), this) : RepairWork.mend(server, pad, done.pos());
                repairWorked = 0;
                if (!did) {
                    // Refused (an addon, a guarded place) or no longer paid: left alone a while, so the drone doesn't try it every second.
                    repairSkipped.put(done.pos(), new Skip(server.getGameTime() + RepairWork.SKIP_TICKS, "refused"));
                }
                // A block mended a stage and still worn is worked on again while the pad can pay; anything else, the next work.
                if (!did || done.ghost() || !RepairWork.stillToDo(server, pad, done)) {
                    repairJob = took(RepairWork.next(server, pad, position(), place -> repairSkipped.containsKey(place)));
                    repairLookIn = Config.HELPER_PAUSE.get();
                }
            }
        }
        setRepairPhase(Repairing.after(links.complete(), true, repairJob != null, atJob && repairJob != null, atPad));
    }

    /** Leaves the work in hand for a while ({@link RepairWork#SKIP_TICKS}) and looks for other work on the next tick. */
    private void skipRepair(ServerLevel server, String why) {
        repairSkipped.put(repairJob.pos(), new Skip(server.getGameTime() + RepairWork.SKIP_TICKS, why));
        repairJob = null;
        repairWorked = 0;
        repairLookIn = 1;
        route.clear();
    }

    private void tickFerry(ServerLevel server) {
        Ferry.Phase phase = phase();
        boolean arrived = fly(target());
        Ferry.Action action = Ferry.actionOn(phase, arrived);
        switch (action) {
            case LOAD -> links.source().ifPresent(pos -> load(server, pos));
            case UNLOAD -> links.destination().ifPresent(pos -> unload(server, pos));
            default -> { }
        }
        boolean waitOver = phase == Ferry.Phase.WAITING && --wait <= 0;
        Ferry.Phase next = Ferry.after(phase, action, links.complete(), loaded(), waitOver);
        if (next == Ferry.Phase.WAITING && phase != Ferry.Phase.WAITING) {
            wait = Config.HELPER_PAUSE.get();
        }
        if (next != phase) {
            setPhase(next);
        }
    }

    private void tickMining(ServerLevel server) {
        Mining.Phase phase = minePhase();
        boolean rockFound = rock != null && isRock(server, rock);
        if (!rockFound && --scanIn <= 0 && links.mine().isPresent()) {
            rock = findRock(server, links.mine().get());
            scanIn = Config.HELPER_PAUSE.get();
            rockFound = rock != null;
        }
        boolean arrived = fly(target());
        boolean digDone = false;
        if (phase == Mining.Phase.DIGGING && rockFound) {
            float power = power();
            dug += power;
            spend(Config.HELPER_WORK_DRAIN.get().floatValue() * power);
            digDone = dug >= Config.HELPER_DIG_TICKS.get();
        }
        Mining.Action action = Mining.actionOn(phase, arrived, digDone);
        switch (action) {
            case DIG -> {
                if (rockFound && tickCount % 10 == 0) {
                    BlockState state = server.getBlockState(rock);
                    server.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, state), rock.getX() + 0.5, rock.getY() + 1.1, rock.getZ() + 0.5, 6, 0.2, 0.1, 0.2, 0.05);
                }
            }
            case BREAK -> breakRock(server);
            case UNLOAD -> links.destination().ifPresent(pos -> unload(server, pos));
            default -> { }
        }
        boolean waitOver = phase == Mining.Phase.WAITING && --wait <= 0;
        Mining.Phase next = Mining.after(phase, action, links.complete(), rockFound, arrived, loaded(), waitOver);
        if (next == Mining.Phase.WAITING && phase != Mining.Phase.WAITING) {
            wait = Config.HELPER_PAUSE.get();
        }
        if (next == Mining.Phase.TO_ROCK && phase != Mining.Phase.TO_ROCK) {
            dug = 0f;
        }
        if (next != phase) {
            setMinePhase(next);
        }
    }

    private void tickCollecting(ServerLevel server) {
        Collecting.Phase phase = collectPhase();
        ServerPlayer player = owner == null ? null : server.getServer().getPlayerList().getPlayer(owner);
        // A Dust Tank set as its destination takes the dust, and its owner never does (row n1221b-drone-tank-or-owner): where the dust goes
        // never depends on where the owner stands. A destination that is loaded and no tank (broken, or a chest kept from an older ferry
        // job) is none, so the owner gets the dust as before.
        boolean toTank = links.destination().filter(pos -> !server.isLoaded(pos) || dustTankAt(server, pos) != null).isPresent();
        double range = Config.HELPER_OWNER_RANGE.get();
        boolean ownerNear = player != null && player.level() == server && player.distanceToSqr(this) <= range * range;
        // An owner with no room for any of the tank's dust is not flown to (replay finding 77: the drone stayed on a full owner for good,
        // 290 blocks from its point): it waits at its collect point, and tells the owner once. A full Dust Tank the same.
        boolean canGive = toTank ? roomInTank(server) : ownerNear && roomFor(player);
        Optional<Vec3> target = switch (phase) {
            case TO_POINT, WAITING -> links.collect().map(this::spot);
            case TO_OWNER -> !canGive ? Optional.empty() : toTank ? links.destination().flatMap(this::spotFor) : Optional.of(spot(player.blockPosition()));
            default -> Optional.empty();
        };
        boolean arrived = fly(target);
        Collecting.Action action = Collecting.actionOn(phase, arrived);
        switch (action) {
            case GATHER -> gather(server);
            case DELIVER -> {
                if (toTank) {
                    deliverToTank(server);
                } else if (player != null) {
                    deliver(player);
                }
            }
            default -> { }
        }
        boolean full = tank.total() >= Config.HELPER_TANK.get().floatValue() - 1.0e-4f;
        boolean waitOver = phase == Collecting.Phase.WAITING && --wait <= 0;
        Collecting.Phase next = Collecting.after(phase, action, links.complete(), full, tank.total() > 0f, canGive, arrived, waitOver);
        if (next == Collecting.Phase.WAITING && phase != Collecting.Phase.WAITING) {
            wait = Config.HELPER_PAUSE.get();
        }
        boolean cantGive = full && !canGive && (toTank || ownerNear);
        if (cantGive && !toldOwnerFull && player != null) {
            player.displayClientMessage(Component.translatable(toTank ? "message.void_reclaimer.helper.tank_full" : "message.void_reclaimer.helper.owner_full"), true);
        }
        toldOwnerFull = cantGive && player != null || toldOwnerFull && full && !canGive;
        if (next != phase) {
            setCollectPhase(next);
        }
    }

    /**
     * The Dust Tank (any block offering {@link DustSources#BLOCK}) at {@code pos}, or null: none there, or its chunk is not loaded, which is
     * never loaded for this.
     */
    @org.jetbrains.annotations.Nullable
    public static DustSource dustTankAt(ServerLevel level, BlockPos pos) {
        return level.isLoaded(pos) ? level.getCapability(DustSources.BLOCK, pos, null) : null;
    }

    /** Whether the drone's Dust Tank is there and has room for some of each kind it holds any of, or of one kind at least. */
    private boolean roomInTank(ServerLevel server) {
        DustSource dustTank = links.destination().map(pos -> dustTankAt(server, pos)).orElse(null);
        if (dustTank == null) {
            return false;
        }
        return tank.amounts().entrySet().stream()
                .anyMatch(entry -> entry.getValue() > 0f && dustTank.give(java.util.Map.of(entry.getKey(), Math.min(entry.getValue(), ROOM_PROBE)), true));
    }

    /** How much of a kind room is asked for: a drone with less than this of a kind asks for what it holds. */
    private static final float ROOM_PROBE = 1.0e-3f;

    /** Gives its Dust Tank what fits of each kind it holds; the rest stays aboard. */
    private void deliverToTank(ServerLevel server) {
        DustSource dustTank = links.destination().map(pos -> dustTankAt(server, pos)).orElse(null);
        if (dustTank == null) {
            return;
        }
        DustData left = tank;
        for (var entry : tank.amounts().entrySet()) {
            net.minecraft.resources.ResourceLocation kind = entry.getKey();
            float given = TankDelivery.mostThatFits(entry.getValue(), amount -> dustTank.give(java.util.Map.of(kind, amount), true));
            if (given > 0f && dustTank.give(java.util.Map.of(kind, given), false)) {
                left = left.with(kind, Math.max(0f, entry.getValue() - given));
            }
        }
        tank = left;
    }

    /** Gathers the cloud's dust where the drone hovers, as a still body would, times {@code helper.collectRate}. */
    private void gather(ServerLevel server) {
        DustField field = DustField.of(server);
        if (field == null) {
            return;
        }
        DustField.Sample sample = field.sample(position());
        if (!sample.inCloud() || sample.cloud() == null) {
            return;
        }
        float power = power();
        float gain = DustTicker.gainPerTick(sample.density(), 0.0, Config.DUST_TRICKLE.get(), Config.DUST_SCOOP.get())
                * Config.HELPER_COLLECT_RATE.get().floatValue() * power;
        spend(Config.HELPER_WORK_DRAIN.get().floatValue() * power);
        tank = tank.add(sample.cloud().kind(), gain, Config.HELPER_TANK.get().floatValue());
    }

    /** Whether {@code player}'s store has room for any of the dust in the tank. */
    private boolean roomFor(ServerPlayer player) {
        DustData dust = player.getData(ModAttachments.DUST);
        float capacity = DustData.capacity(player);
        return tank.amounts().entrySet().stream().anyMatch(entry -> entry.getValue() > 0f && dust.get(entry.getKey()) < capacity - 1.0e-4f);
    }

    /** Hands the tank's dust to the owner, as much as fits; the rest stays aboard. */
    private void deliver(ServerPlayer player) {
        DustData dust = player.getData(ModAttachments.DUST);
        float capacity = DustData.capacity(player);
        DustData left = tank;
        for (var entry : tank.amounts().entrySet()) {
            DustData after = dust.add(entry.getKey(), entry.getValue(), capacity);
            float moved = after.get(entry.getKey()) - dust.get(entry.getKey());
            dust = after;
            left = left.with(entry.getKey(), Math.max(0f, entry.getValue() - moved));
            DustLedger.record(player, entry.getKey(), moved);
        }
        player.setData(ModAttachments.DUST, dust);
        tank = left;
    }

    /**
     * What a drone digs: asteroid rock, but not ore, which comes out only under a tool that takes it whole. A block in an unloaded chunk
     * is none: reading it would load (or generate) the chunk, and a drone never loads one.
     */
    private static boolean isRock(ServerLevel level, BlockPos pos) {
        if (!level.isLoaded(pos)) {
            return false;
        }
        BlockState state = level.getBlockState(pos);
        return state.is(ModBlocks.ASTEROID_BLOCKS) && !state.is(ModBlocks.ASTEROID_ORES);
    }

    /** The asteroid block nearest to {@code centre} within {@code helper.mineRadius} with an open face, or null. */
    @Nullable
    private BlockPos findRock(ServerLevel level, BlockPos centre) {
        LinkMarks.Reach reach = LinkMarks.mineReach(centre, Config.HELPER_MINE_RADIUS.get());
        BlockPos best = null;
        double bestDistance = Double.MAX_VALUE;
        for (BlockPos pos : BlockPos.betweenClosed(reach.min(), reach.max())) {
            if (isRock(level, pos)) {
                double distance = pos.distSqr(centre);
                if (distance < bestDistance && HelperSteering.exposed(pos, cells)) {
                    bestDistance = distance;
                    best = pos.immutable();
                }
            }
        }
        return best;
    }

    /** Takes the rock as a block item (as the Matter Harvester lets it drop) and clears it. */
    private void breakRock(ServerLevel server) {
        if (rock == null || !isRock(server, rock)) {
            rock = null;
            return;
        }
        ItemStack mined = new ItemStack(server.getBlockState(rock).getBlock().asItem());
        server.destroyBlock(rock, false);
        if (!loaded()) {
            carried = mined;
        } else if (ItemStack.isSameItemSameComponents(carried, mined) && carried.getCount() < Config.HELPER_CARRY.get()) {
            carried.grow(1);
        } else {
            level().addFreshEntity(new ItemEntity(level(), rock.getX() + 0.5, rock.getY() + 0.5, rock.getZ() + 0.5, mined));
        }
        rock = null;
        dug = 0f;
    }

    /**
     * The inventory at {@code pos}, or null when there is none or its chunk is not loaded: reading a block in a chunk that is not loaded
     * loads it, or generates it, and a drone never loads a chunk ({@code helper/CLAUDE.md}).
     */
    @Nullable
    public static IItemHandler inventoryAt(ServerLevel level, BlockPos pos) {
        return level.isLoaded(pos) ? level.getCapability(Capabilities.ItemHandler.BLOCK, pos, null) : null;
    }

    /**
     * The fluid handler at {@code pos}, or null when there is none or its chunk is not loaded (a drone never loads a chunk,
     * {@code helper/CLAUDE.md}).
     */
    @Nullable
    public static IFluidHandler fluidsAt(ServerLevel level, BlockPos pos) {
        return level.isLoaded(pos) ? level.getCapability(Capabilities.FluidHandler.BLOCK, pos, null) : null;
    }

    /** Loads items at the source; a load that took none takes one fluid instead ({@link Ferry#takesFluid}). */
    private void load(ServerLevel server, BlockPos pos) {
        boolean before = loaded();
        loadItems(server, pos);
        boolean tookItems = !before && loaded();
        int fluidCarry = Config.HELPER_FLUID_CARRY.get();
        if (!Ferry.takesFluid(tookItems, before || loaded(), fluidCarry, false)) {
            return;
        }
        IFluidHandler from = fluidsAt(server, pos);
        // A Docking Clamp turned round shows its ship's tanks: they are for its pipes, not for a drone (Goods.from).
        if (from == null || DockFill.isDock(from)) {
            return;
        }
        Optional<BlockPos> destination = links.destination();
        IFluidHandler to = destination.map(at -> fluidsAt(server, at)).orElse(null);
        boolean known = destination.isPresent() && server.isLoaded(destination.get());
        for (int tank = 0; tank < from.getTanks(); tank++) {
            FluidStack held = from.getFluidInTank(tank);
            if (held.isEmpty()) {
                continue;
            }
            FluidStack offer = held.copyWithAmount(fluidCarry);
            boolean refuses = known && (to == null || to.fill(offer, IFluidHandler.FluidAction.SIMULATE) <= 0);
            if (!Ferry.takesFluid(false, false, fluidCarry, refuses)) {
                continue;
            }
            FluidStack taken = from.drain(offer, IFluidHandler.FluidAction.EXECUTE);
            if (!taken.isEmpty()) {
                holdFluid(taken, null);
                return;
            }
        }
    }

    /** Takes up to {@code helper.carry} items of the first non-empty slot of the inventory at {@code pos}. */
    private void loadItems(ServerLevel server, BlockPos pos) {
        IItemHandler handler = inventoryAt(server, pos);
        if (handler == null || unreadCargo != null) {
            return;
        }
        int carry = Config.HELPER_CARRY.get();
        for (int slot = 0; slot < handler.getSlots() && carried.getCount() < carry; slot++) {
            ItemStack inSlot = handler.getStackInSlot(slot);
            if (inSlot.isEmpty() || (!carried.isEmpty() && !ItemStack.isSameItemSameComponents(carried, inSlot))) {
                continue;
            }
            ItemStack taken = handler.extractItem(slot, carry - carried.getCount(), false);
            if (taken.isEmpty()) {
                continue;
            }
            if (carried.isEmpty()) {
                carried = taken;
            } else {
                carried.grow(taken.getCount());
            }
        }
    }

    /** Gives what it carries to the inventory, or the fluid to the tanks, at {@code pos}; what does not fit stays aboard. */
    private void unload(ServerLevel server, BlockPos pos) {
        if (!fluid.isEmpty()) {
            IFluidHandler tanks = fluidsAt(server, pos);
            if (tanks != null) {
                int filled = tanks.fill(fluid.copy(), IFluidHandler.FluidAction.EXECUTE);
                holdFluid(fluid.copyWithAmount(fluid.getAmount() - filled), null);
            }
        }
        IItemHandler handler = inventoryAt(server, pos);
        if (handler == null || carried.isEmpty()) {
            return;
        }
        carried = ItemHandlerHelper.insertItem(handler, carried, false);
    }

    /** A click on a drone is the drone's: its status line, or with a sneak (thrust down, flying) the drone taken back. Never the tool's. */
    @Override
    public boolean usedByHand(Player player) {
        return true;
    }

    @Override
    public InteractionResult interact(Player player, InteractionHand hand) {
        if (level().isClientSide) {
            return InteractionResult.SUCCESS;
        }
        // An old copy a crash left gives nothing up: the drone and its stack are in the link or the outbox.
        if (com.voidreclaimer.flight.FlightSneakUse.sneaking(player) && player.getItemInHand(hand).isEmpty() && !DroneRows.stale(this)) {
            // The taker gets what fits of the tank's dust, and the item keeps the rest (replay finding 78: 50 Metallic were lost with no word).
            if (player instanceof ServerPlayer taker && tank.total() > 0f) {
                deliver(taker);
            }
            ItemStack item = toItem();
            if (!player.getInventory().add(item)) {
                player.drop(item, false);
            }
            dropCarried();
            DroneIndex.forget(this);
            discard();
            HelperDroneItem.takenBack(player);
            player.displayClientMessage(Component.translatable("message.void_reclaimer.helper.picked_up"), true);
            return InteractionResult.CONSUME;
        }
        player.displayClientMessage(status(), true);
        return InteractionResult.CONSUME;
    }

    /** One line about the job: the phase, what is carried, and the links. */
    public Component status() {
        ShipLink.Reach next = home == null ? nextReach() : ShipLink.Reach.WORLD;
        String phase = route.blocked() ? "blocked"
                : home != null ? (home.reachedFrom(position()) ? "charging" : "going_home")
                : next == ShipLink.Reach.GONE ? "ship_gone"
                : next == ShipLink.Reach.TOO_FAST ? "ship_fast"
                : next == ShipLink.Reach.ELSEWHERE && links.complete() ? "links_away"
                : LinkMarks.phaseWord(links, phase(), minePhase(), collectPhase(), repairPhase(), watchPhase());
        return Component.translatable("message.void_reclaimer.helper.status." + phase, load())
                .append(" ").append(Component.translatable("message.void_reclaimer.helper.battery", Math.round(battery * 100f)));
    }

    private Component load() {
        return links.collecting() ? Component.translatable("message.void_reclaimer.helper.dust", String.format(java.util.Locale.ROOT, "%.1f", tank.total()))
                : unreadCargo != null ? Component.translatable("message.void_reclaimer.helper.carrying", Math.max(1, unreadCargo.getInt("count")),
                        Component.literal(unreadCargo.getString("id")))
                : unreadFluid != null ? Component.translatable("message.void_reclaimer.helper.carrying_fluid", Math.max(1, unreadFluid.getInt("amount")),
                        Component.literal(unreadFluid.getString("id")))
                : !fluid.isEmpty() ? Component.translatable("message.void_reclaimer.helper.carrying_fluid", fluid.getAmount(), fluid.getHoverName())
                : carried.isEmpty() ? Component.translatable("message.void_reclaimer.helper.empty")
                : Component.translatable("message.void_reclaimer.helper.carrying", carried.getCount(), carried.getHoverName());
    }

    /** The drone as an item, with its links, its battery and what its tank holds. */
    public ItemStack toItem() {
        ItemStack item = new ItemStack(ModItems.HELPER_DRONE.get());
        item.set(ModDataComponents.HELPER_LINKS.get(), linksWithShips());
        if (battery < 1f) {
            item.set(ModDataComponents.HELPER_BATTERY.get(), battery);
        }
        if (tank.total() > 0f) {
            item.set(ModDataComponents.HELPER_TANK.get(), tank);
        }
        if (unreadCargo != null) {
            item.set(ModDataComponents.HELPER_CARGO.get(), net.minecraft.world.item.component.CustomData.of(unreadCargo));
        }
        CompoundTag fluidAboard = fluidTag();
        if (fluidAboard != null) {
            item.set(ModDataComponents.HELPER_FLUID.get(), net.minecraft.world.item.component.CustomData.of(fluidAboard));
        }
        return item;
    }

    private void dropCarried() {
        if (!carried.isEmpty()) {
            level().addFreshEntity(new ItemEntity(level(), getX(), getY(), getZ(), carried.copy()));
            carried = ItemStack.EMPTY;
        }
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (isInvulnerableTo(source) || !level().isClientSide && DroneRows.stale(this)) {
            return false;
        }
        if (!level().isClientSide && !isRemoved()) {
            level().addFreshEntity(new ItemEntity(level(), getX(), getY(), getZ(), toItem()));
            dropCarried();
            DroneIndex.forget(this);
            discard();
        }
        return true;
    }

    @Override
    public boolean isPickable() {
        return !isRemoved();
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        setLinks(tag.contains("links") ? HelperLinks.CODEC.parse(NbtOps.INSTANCE, tag.get("links")).result().orElse(HelperLinks.EMPTY) : HelperLinks.EMPTY);
        setCargo(tag.getCompound("carried"));
        setFluidTag(tag.getCompound("fluid"));
        wait = tag.getInt("wait");
        setOwner(tag.hasUUID("owner") ? tag.getUUID("owner") : null);
        int phase = tag.getInt("phase");
        setPhase(phase >= 0 && phase < Ferry.Phase.values().length ? Ferry.Phase.values()[phase] : Ferry.Phase.IDLE);
        int minePhase = tag.getInt("minePhase");
        setMinePhase(minePhase >= 0 && minePhase < Mining.Phase.values().length ? Mining.Phase.values()[minePhase] : Mining.Phase.IDLE);
        rock = tag.contains("rock") ? NbtUtils.readBlockPos(tag, "rock").orElse(null) : null;
        dug = tag.getFloat("dug");
        int collectPhase = tag.getInt("collectPhase");
        setCollectPhase(collectPhase >= 0 && collectPhase < Collecting.Phase.values().length ? Collecting.Phase.values()[collectPhase] : Collecting.Phase.IDLE);
        tank = tag.contains("tank") ? DustData.CODEC.parse(NbtOps.INSTANCE, tag.get("tank")).result().orElse(DustData.EMPTY) : DustData.EMPTY;
        battery = tag.contains("battery") ? Mth.clamp(tag.getFloat("battery"), 0f, 1f) : 1f;
        linkEpoch = tag.getLong("link_epoch");
        readLinkShips(tag.getList("link_ships", Tag.TAG_COMPOUND));
        ride = Ride.read(tag);
    }

    /** The saved ships of the links: only of a place a link still names, and an entry that can't be read is left out. */
    private void readLinkShips(ListTag saved) {
        java.util.List<BlockPos> places = linkPlaces(links);
        for (int i = 0; i < saved.size(); i++) {
            CompoundTag entry = saved.getCompound(i);
            java.util.Optional<BlockPos> pos = NbtUtils.readBlockPos(entry, "pos");
            if (pos.isPresent() && entry.hasUUID("ship") && places.contains(pos.get())) {
                linkShips.put(pos.get().immutable(), entry.getUUID("ship"));
            }
        }
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        HelperLinks.CODEC.encodeStart(NbtOps.INSTANCE, links.withBerths(linkBerths)).result().ifPresent(encoded -> tag.put("links", (Tag) encoded));
        if (unreadCargo != null) {
            tag.put("carried", unreadCargo.copy());
        } else if (!carried.isEmpty()) {
            tag.put("carried", carried.save(registryAccess()));
        }
        CompoundTag fluidAboard = fluidTag();
        if (fluidAboard != null) {
            tag.put("fluid", fluidAboard);
        }
        tag.putInt("wait", wait);
        if (owner != null) {
            tag.putUUID("owner", owner);
        }
        tag.putInt("phase", phase().ordinal());
        tag.putInt("minePhase", minePhase().ordinal());
        if (rock != null) {
            tag.put("rock", NbtUtils.writeBlockPos(rock));
        }
        tag.putFloat("dug", dug);
        tag.putInt("collectPhase", collectPhase().ordinal());
        DustData.CODEC.encodeStart(NbtOps.INSTANCE, tank).result().ifPresent(encoded -> tag.put("tank", (Tag) encoded));
        tag.putFloat("battery", battery);
        if (linkEpoch > 0L) {
            tag.putLong("link_epoch", linkEpoch);
        }
        Ride.write(tag, ride);
        java.util.List<BlockPos> places = linkPlaces(links);
        if (!linkShips.isEmpty()) {
            ListTag ships = new ListTag();
            linkShips.forEach((pos, ship) -> {
                if (!places.contains(pos)) {
                    return;
                }
                CompoundTag entry = new CompoundTag();
                entry.put("pos", NbtUtils.writeBlockPos(pos));
                entry.putUUID("ship", ship);
                ships.add(entry);
            });
            tag.put("link_ships", ships);
        }
    }

    /** The ship kept for the link at {@code pos}, if any: for tests and debug readouts. */
    public java.util.Optional<UUID> linkShip(BlockPos pos) {
        return java.util.Optional.ofNullable(linkShips.get(pos));
    }

    /** The drone's links with the ship each was made on, as its item carries them: {@link #links} alone names no ships. */
    public HelperLinks linksWithShips() {
        return links.withShips(linkShips).withBerths(linkBerths);
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "main", 4,
                state -> state.setAndContinue(moving() ? THRUST : IDLE)));
        controllers.add(new AnimationController<>(this, "claw", 0,
                state -> clawSeen == null ? PlayState.STOP : state.setAndContinue(clawSeen)));
    }

    @Override
    public double getBoneResetTime() {
        return REST_TICKS;
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return cache;
    }
}
