package com.voidreclaimer.ship;

import com.voidreclaimer.hull.BunkBlock;
import com.voidreclaimer.registry.ModEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import javax.annotation.Nullable;
import net.minecraft.world.phys.Vec3;

/**
 * The invisible entity the pilot sits on, at the Helm. It has no gravity and no size to speak of. It lives in the
 * world, where the pilot's camera is, and on a ship it moves itself every tick to where its Helm is in the world (the
 * Helm's own position is in the ship's plot, far away; an entity kept in the plot would put the pilot's view there). It
 * remembers its Helm by block position and removes itself when the Helm is gone or the pilot leaves.
 */
public class HelmSeat extends Entity {
    private static final EntityDataAccessor<BlockPos> HELM = SynchedEntityData.defineId(HelmSeat.class, EntityDataSerializers.BLOCK_POS);
    /** How far above the Helm's bottom the seat floats. */
    public static final double SEAT_HEIGHT = 0.35;
    /**
     * The ship the seat was taken on, or null off a ship. The Helm's position alone is not enough: Sable gives a removed ship's plot
     * to the next ship, so another ship's Helm can turn up at the very same position, and the seat must not follow it there.
     */
    @Nullable
    private java.util.UUID ship;
    /**
     * Read from a save (with its pilot, a login: a player is never saved in a chunk): while its vessel is not loaded yet, it waits for it
     * ({@link #waitsForVessel}) instead of going at once. Not saved.
     */
    private boolean restored;
    /** The game tick its wait for its vessel began, or -1 before any. Not saved. */
    private long waitingSince = -1;
    /** The chunk of its vessel's last place, held loaded while it waits ({@code space/hold/LoginLoad}), or null. Not saved. */
    @Nullable
    private net.minecraft.world.level.ChunkPos loading;
    /** Whether its chair is a Crew Station's, not a Helm's: read from the block while it stands, and saved, so a seat whose chair is gone still knows. */
    private boolean station;
    /** Whether its rider's client has told the server their keys since they sat down. Not saved: a login starts anew. */
    private boolean heardKeys;
    /** What its chair is, read from the block while it stands. Not saved: a seat back from a save reads it again before anyone asks. */
    private Class<? extends ShipChair> chair = HelmBlockEntity.class;
    /** At a Crew Station: the Helm its sitter flies, or null while they do not ({@link CrewControls}). Not saved: after a restart the Helm's sitter flies. */
    @Nullable
    private BlockPos flies;
    /** At a Helm: its sitter let go of the controls. Not saved. */
    private boolean letGo;

    public HelmSeat(EntityType<?> type, Level level) {
        super(type, level);
        setNoGravity(true);
        noPhysics = true;
    }

    /**
     * Where the Helm at {@code helm} (plot coordinates on a ship) is in the world right now: the bottom centre of its
     * block. Null when the Helm's position is in the plots but no ship is there any more (the ship was removed): such a
     * Helm is nowhere in the world, and a seat must not go to the raw plot position, which would drag the pilot into the
     * plot, millions of blocks away.
     */
    @Nullable
    public static Vec3 worldSpot(Level level, BlockPos helm) {
        Vec3 centre = Vec3.atBottomCenterOf(helm);
        dev.ryanhcode.sable.sublevel.SubLevel ship = Ships.shipAt(level, helm);
        if (ship != null) {
            return ship.logicalPose().transformPosition(centre);
        }
        return Ships.inPlots(level, helm) ? null : centre;
    }

    /** A seat for the Helm at {@code helm}, floating at {@code where} (the Helm's place in the world, see {@link #worldSpot}). */
    public static HelmSeat at(Level level, BlockPos helm, Vec3 where) {
        HelmSeat seat = new HelmSeat(ModEntities.HELM_SEAT.get(), level);
        seat.entityData.set(HELM, helm.immutable());
        dev.ryanhcode.sable.sublevel.SubLevel ship = Ships.shipAt(level, helm);
        seat.ship = ship == null ? null : ship.getUniqueId();
        seat.setPos(where.x, where.y + SEAT_HEIGHT, where.z);
        if (level.getBlockEntity(helm) instanceof ShipChair chair) {
            seat.isOf(chair);
        }
        HelmSeats.track(seat);
        return seat;
    }

    /** Puts {@code player} on a new seat at the chair at {@code chair}, or null where the chair is nowhere in the world or they cannot ride. */
    @Nullable
    static HelmSeat sit(net.minecraft.server.level.ServerLevel server, BlockPos chair, net.minecraft.world.entity.player.Player player) {
        // On a ship the chair's block position is in the ship's plot; the seat floats where the chair is in the world and
        // follows it from there (see tick).
        Vec3 where = worldSpot(server, chair);
        if (where == null) {
            return null;
        }
        HelmSeat seat = at(server, chair, where);
        if (!server.addFreshEntity(seat) || !player.startRiding(seat, true)) {
            seat.discard();
            return null;
        }
        return seat;
    }

    private void isOf(ShipChair now) {
        chair = now.getClass();
        station = !(now instanceof HelmBlockEntity);
    }

    /** What its chair is: a Helm, a Crew Station or a Bunk. A vessel laid anew seats its rider in the nearest of the same kind. Server only. */
    public Class<? extends ShipChair> chair() {
        return chair;
    }

    /** Whether the server has heard the rider's keys since they sat down: until then it takes every key as let go. Server only. */
    boolean heardKeys() {
        return heardKeys;
    }

    /** The rider's client told the server its keys. */
    public void hearKeys() {
        heardKeys = true;
    }

    /** Whether whoever rides this lies in a Bunk: they fly nothing, and their keys, view and screen are as on any seat. On either side. */
    public boolean inBunk() {
        return level().getBlockState(helmPos()).getBlock() instanceof BunkBlock;
    }

    /** Whether its Bunk has become the foot of another set down beside it: that one is the bed's head now, and whoever lay here gets up. */
    private boolean onFoot() {
        var state = level().getBlockState(helmPos());
        return state.getBlock() instanceof BunkBlock && !state.getValue(BunkBlock.HEAD);
    }

    /** Whether this is a seat that is no Helm's: a Crew Station's or a Bunk's. */
    public boolean atStation() {
        return station;
    }

    /** The Helm whoever sits here, at a Crew Station, flies, or null. Server only. */
    @Nullable
    public BlockPos flies() {
        return flies;
    }

    /** At a Crew Station: its sitter flies by the Helm at {@code helm} from now on, or, with null, does not. {@link CrewControls} decides. */
    public void fly(@Nullable BlockPos helm) {
        flies = station && helm != null ? helm.immutable() : null;
    }

    /** At a Helm: whether its sitter let go of the controls. Server only. */
    public boolean letGo() {
        return letGo;
    }

    /** At a Helm: its sitter lets go of the controls, or has them again. */
    public void setLetGo(boolean letGo) {
        this.letGo = !station && letGo;
    }

    /**
     * How far a pilot's eyes are from where vanilla puts them, straight up in the world from the Helm: along the ship's own up instead, so that they stay
     * over the chair however the ship is turned (helm-eye-roll). {@code getEyePosition} adds it, so the crosshair and reach go from there too. Zero for
     * anyone not at a Helm on a ship.
     */
    public static Vec3 eyeShift(Entity rider) {
        if (!(rider.getVehicle() instanceof HelmSeat seat)) {
            return Vec3.ZERO;
        }
        dev.ryanhcode.sable.sublevel.SubLevel on = Ships.shipAt(rider.level(), seat.helmPos());
        if (seat.inBunk()) {
            return seat.lyingEyeShift(on == null ? null : on.logicalPose(), rider, rider.getY() - seat.getY() + rider.getEyeHeight());
        }
        if (on == null) {
            return Vec3.ZERO;
        }
        return eyeShift(on.logicalPose(), rider.getY() - seat.getY() + rider.getEyeHeight());
    }

    /** The same by the ship's {@code pose}, for eyes {@code height} above the seat. */
    public static Vec3 eyeShift(dev.ryanhcode.sable.companion.math.Pose3dc pose, double height) {
        return com.voidreclaimer.space.hold.FrameLook.eyeShift(pose.transformNormal(new Vec3(0.0, 1.0, 0.0)).normalize(), SEAT_HEIGHT + height);
    }

    /** In a Bunk, how far {@code rider}'s eyes, on the pillow, are from {@code height} straight over the seat, where vanilla puts them. {@code pose} is the vessel's, null off one. */
    public Vec3 lyingEyeShift(@Nullable dev.ryanhcode.sable.companion.math.Pose3dc pose, Entity rider, double height) {
        Vec3 base = Vec3.atBottomCenterOf(helmPos());
        Vec3 eyes = base.add(BunkPlace.eyes(BunkBlock.headSide(level().getBlockState(helmPos())), rider.getBbHeight(), rider.getEyeHeight(), rider.getBbWidth()));
        Vec3 turned = pose == null ? eyes.subtract(base) : pose.transformPosition(eyes).subtract(pose.transformPosition(base));
        return turned.subtract(0.0, SEAT_HEIGHT + height, 0.0);
    }

    /** The Helm block this seat belongs to. */
    public BlockPos helmPos() {
        return entityData.get(HELM);
    }

    /**
     * Whether the vessel at this seat's Helm place now is the one the seat was taken on (always, for a seat taken off a ship). A seat
     * restored from a save into a plot Sable has since given another vessel is not that vessel's Helm's, even before its own tick drops it
     * ({@link #follow}): known issue restored-seat-reused-plot.
     */
    boolean onItsVessel() {
        if (ship == null) {
            return true;
        }
        return Ships.sameShipAt(level(), helmPos(), ship);
    }

    /**
     * The id of the ship this seat's Helm stands on, or null off a ship and for a seat whose plot now holds another vessel ({@link #onItsVessel}).
     * Read only (the play-test recorder's vessel column: our code moves the seat, so Sable tracks neither it nor its pilot).
     */
    @Nullable
    public java.util.UUID vesselId() {
        return ship != null && onItsVessel() ? ship : null;
    }

    /** The Helm has moved to {@code helm} on {@code to}, by docking or being released: the pilot stays in the chair. */
    public void moveTo(BlockPos helm, dev.ryanhcode.sable.sublevel.SubLevel to) {
        entityData.set(HELM, helm.immutable());
        ship = to.getUniqueId();
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide()) {
            followHere();
            return;
        }
        follow();
    }

    /**
     * A client keeps the seat at the Helm itself, from its own copy of the ship, the one it draws the hull from. The server only says
     * where a seat is once a second ({@code updateInterval} in {@code ModEntities}), and a seat left to that falls up to a second
     * behind a moving ship, and the pilot's camera with it: 12 blocks at 17 blocks a second, on a client, before this.
     */
    private void followHere() {
        Vec3 spot = worldSpot(level(), helmPos());
        if (spot != null) {
            setPos(spot.x, spot.y + SEAT_HEIGHT, spot.z);
        }
    }

    /** On a ship the client knows better, see {@link #followHere}: what the server says is up to a second old, and would snap the camera back. */
    @Override
    public void lerpTo(double x, double y, double z, float yRot, float xRot, int steps) {
        if (Ships.shipAt(level(), helmPos()) == null) {
            super.lerpTo(x, y, z, yRot, xRot, steps);
        }
    }

    /**
     * Keeps the seat at its Helm, or removes it when the Helm or its ship is gone. Called from the seat's own tick and
     * every server tick from {@link HelmSeats}, since a seat whose chunk is not entity-ticking does not tick on its own.
     */
    /**
     * A Helm that was broken or taken away under its pilot cannot say that the pilot left ({@code HelmPilotEvent.Left} comes from the
     * Helm's tick), so the seat says it. Only where the Helm's place is loaded and holds no Helm: one whose chunk went away tells of
     * its pilot itself when it is loaded again. Not for one who sat there and did not fly: they were not its pilot ({@link #flownHelmGone}).
     */
    private void tellOfLostHelm() {
        if (!station && !letGo && level() instanceof net.minecraft.server.level.ServerLevel server && server.isLoaded(helmPos()) && !(server.getBlockEntity(helmPos()) instanceof HelmBlockEntity)
                && HelmSeats.flying(server, helmPos()) == null && getFirstPassenger() instanceof net.minecraft.world.entity.player.Player pilot) {
            net.neoforged.neoforge.common.NeoForge.EVENT_BUS.post(new com.voidreclaimer.api.event.HelmPilotEvent.Left(server, helmPos(), ship, pilot.getUUID(),
                    pilot.getGameProfile().getName()));
        }
    }

    /**
     * A seat back from a save with its pilot (a login), whose vessel is not loaded yet, neither removed for good nor waited for
     * {@link com.voidreclaimer.space.hold.SavedHold#WAIT_UNLOADED} ticks, stays where it is with its pilot, as a body held on a deck waits
     * for its ship; the vessel's last place is held loaded meanwhile ({@code space/hold/LoginLoad}), so the vessel loads wherever it went
     * and the seat goes to its Helm there (hold-login-load). Before, such a seat went at once and left its pilot floating where they had
     * logged out. True while it waits.
     */
    private boolean waitsForVessel() {
        if (!restored || ship == null || !(getFirstPassenger() instanceof ServerPlayer) || !(level() instanceof net.minecraft.server.level.ServerLevel server)) {
            return false;
        }
        boolean loaded = com.voidreclaimer.space.hold.Holds.ship(server, ship) != null;
        long now = server.getGameTime();
        if (waitingSince < 0) {
            waitingSince = now;
            net.minecraft.world.level.ChunkPos last = com.voidreclaimer.space.hold.LoginLoad.lastPlace(server, ship);
            if (com.voidreclaimer.space.hold.LoginLoad.wants(true, true, loaded, com.voidreclaimer.space.hold.Holds.gone(server, ship), last != null)) {
                loading = last;
            }
        }
        // Loaded with no Helm of its own at this place (broken while away, or in another plot), gone, or waited out: it goes, as before.
        if (loaded || com.voidreclaimer.space.hold.Holds.gone(server, ship) || now - waitingSince >= com.voidreclaimer.space.hold.SavedHold.WAIT_UNLOADED) {
            restored = false;
            return false;
        }
        if (loading != null) {
            com.voidreclaimer.space.hold.LoginLoad.hold(server, loading, getUUID());
        }
        return true;
    }

    /** Takes its wait's ticket off at once: the wait gave up. */
    private void stopLoading() {
        if (loading != null && level() instanceof net.minecraft.server.level.ServerLevel server) {
            com.voidreclaimer.space.hold.LoginLoad.release(server, loading, getUUID());
        }
        loading = null;
    }

    /**
     * At a Crew Station whose sitter flies: the Helm they fly by may be broken under them, or have left with another vessel. Then they fly
     * no more, and the seat tells of it, as {@link #tellOfLostHelm} does for one in the Helm's own chair, whose sitter was not the pilot.
     */
    void flownHelmGone() {
        if (flies == null || !(level() instanceof net.minecraft.server.level.ServerLevel server) || !server.isLoaded(flies)) {
            return;
        }
        boolean stands = server.getBlockEntity(flies) instanceof HelmBlockEntity;
        if (stands && (ship == null || Ships.sameShipAt(server, flies, ship))) {
            return;
        }
        BlockPos gone = flies;
        flies = null;
        if (stands) {
            // It stands on another vessel now, and tells of its pilot itself.
            return;
        }
        HelmSeat inIt = HelmSeats.of(server, gone);
        if (inIt != null) {
            inIt.letGo = true;
        }
        if (getFirstPassenger() instanceof net.minecraft.world.entity.player.Player pilot) {
            net.neoforged.neoforge.common.NeoForge.EVENT_BUS.post(new com.voidreclaimer.api.event.HelmPilotEvent.Left(server, gone, ship, pilot.getUUID(),
                    pilot.getGameProfile().getName()));
        }
    }

    public void follow() {
        if (isRemoved()) {
            return;
        }
        if (getPassengers().isEmpty() || !(level().getBlockEntity(helmPos()) instanceof ShipChair) || onFoot()) {
            if (waitsForVessel()) {
                return;
            }
            stopLoading();
            tellOfLostHelm();
            discard();
            return;
        }
        // At its Helm: a wait is over, and its ticket is left to lapse while the pilot's own chunks take the vessel over.
        boolean back = restored;
        restored = false;
        loading = null;
        if (level().getBlockEntity(helmPos()) instanceof ShipChair now) {
            isOf(now);
        }
        if (!onItsVessel()) {
            discard();
            return;
        }
        // Ride the ship: Sable carries entities that stand on a ship, but not one with no physics, so the seat keeps
        // itself at the Helm (and vanilla keeps the pilot on the seat). A Helm whose ship is gone has no place in the
        // world: the seat goes, and the pilot is left where they are.
        Vec3 spot = worldSpot(level(), helmPos());
        if (spot == null) {
            discard();
            return;
        }
        spot = spot.add(0, SEAT_HEIGHT, 0);
        if (spot.distanceToSqr(position()) > 1.0e-8) {
            setPos(spot.x, spot.y, spot.z);
            carryPassengers();
            if (back) {
                tellPilotsTheirPlace();
            }
        }
    }

    /**
     * A pilot back from a login, carried to the Helm wherever its vessel loaded, is told that place, as a teleport tells it (as
     * {@code Holds.tellResumedPlace} tells a body held again). At the login vanilla seated them by a teleport to the seat's saved place
     * ({@code ServerPlayer.startRiding}), which their client accepts only a second or so later; its accepting put the server's pilot back
     * at the logout spot, far from the seat, and its next move took their chunks there with it, so the vessel was held only by the login's
     * ticket, unloaded when that lapsed, and the seat, finding no Helm, set the pilot down at the logout spot (a real two-player login,
     * hold-login-load). This place replaces the one the server waits for the client to accept, so the login's is never taken. The look is
     * sent as relative and unchanged, as {@code Holds.tellResumedPlace} sends it.
     */
    private void tellPilotsTheirPlace() {
        for (Entity passenger : getPassengers()) {
            if (passenger instanceof ServerPlayer player && player.connection != null) {
                player.connection.teleport(player.getX(), player.getY(), player.getZ(), player.getYRot(), player.getXRot(),
                        java.util.EnumSet.of(net.minecraft.world.entity.RelativeMovement.Y_ROT, net.minecraft.world.entity.RelativeMovement.X_ROT));
            }
        }
    }

    /**
     * A seat's own tick moves its passenger, and a seat in a chunk that isn't ticking has none: a ship at a Helm's top speed can reach one
     * before it is ready. The pilot's tickets are what that chunk is waiting for, so a pilot left behind would part from their ship for good.
     */
    private void carryPassengers() {
        for (Entity passenger : getPassengers()) {
            positionRider(passenger);
            if (passenger instanceof ServerPlayer player) {
                player.serverLevel().getChunkSource().move(player);
            }
        }
    }

    @Override
    protected boolean canRide(Entity vehicle) {
        return false;
    }

    @Override
    protected boolean canAddPassenger(Entity passenger) {
        return getPassengers().isEmpty();
    }

    /**
     * The Helm's dismount spot, in its plot on a ship ({@link #dismountSpot}); but where the Helm is nowhere in the world (its vessel not
     * loaded, a seat waiting for it after a login, {@link #waitsForVessel}), the seat's own place: Sable carries a plot spot to the world
     * only through a vessel it finds there, and with none the pilot would be set down in the plot, millions of blocks out.
     */
    @Override
    public Vec3 getDismountLocationForPassenger(LivingEntity passenger) {
        if (worldSpot(level(), helmPos()) == null) {
            return position();
        }
        return dismountSpot(level(), helmPos(), passenger);
    }

    /**
     * Where a pilot getting up from the Helm at {@code helm} is set down, in the Helm's own coordinates: a ship's plot on a ship, which Sable
     * carries to where the ship is ({@code LivingEntity.dismountTo}), so the room it looks for is among the ship's own blocks, square to its deck.
     * On the chair's base ({@link HelmBlock#BASE_TOP}, 1.25 blocks up: a body set at one block up was a quarter of a block in the base, and relief,
     * which counts a box deep in blocks as stuck, moved it), where its box is clear of blocks; else beside the chair, on the floor it stands on,
     * in vanilla's order for a seat facing the Helm's way ({@code DismountHelper.offsetsForDirection}: right, left, the back corners, the front
     * corners, back, front), the first spot clear; else a block up, the old spot, which keeps the eyes lowest: a cabin three blocks tall leaves a Mech
     * (1.8 tall, from 1.25 up) no room on the base. On a ship a vessel's blocks count at the eyes only ({@code BodyHarm.stuck}), so a Mech in a closed nook three blocks tall
     * stays there with its head clear of the roof, where the base's top put the eyes of a body a little taller (the Mech until 2026-12-22, 2.16) in
     * the roof and relief moved it out of the ship (the fix's review, 2026-12-03); on the world's blocks relief moves it either way. Vanilla's own {@code findSafeDismountLocation} is not used: it wants
     * a floor under the spot and sizes the pilot as an unscaled player.
     */
    public static Vec3 dismountSpot(Level level, BlockPos helm, LivingEntity passenger) {
        var state = level.getBlockState(helm);
        double base = state.getBlock() instanceof BunkBlock ? BunkBlock.BASE_TOP : state.getBlock() instanceof CrewStationBlock ? CrewStationBlock.BASE_TOP : HelmBlock.BASE_TOP;
        Vec3 top = new Vec3(helm.getX() + 0.5, helm.getY() + base, helm.getZ() + 0.5);
        if (fits(level, passenger, top)) {
            return top;
        }
        net.minecraft.core.Direction facing = state.hasProperty(HelmBlock.FACING) ? state.getValue(HelmBlock.FACING) : net.minecraft.core.Direction.NORTH;
        for (int[] offset : net.minecraft.world.entity.vehicle.DismountHelper.offsetsForDirection(facing)) {
            Vec3 beside = new Vec3(helm.getX() + offset[0] + 0.5, helm.getY(), helm.getZ() + offset[1] + 0.5);
            if (fits(level, passenger, beside)) {
                return beside;
            }
        }
        return new Vec3(helm.getX() + 0.5, helm.getY() + 1.0, helm.getZ() + 0.5);
    }

    /**
     * Where {@code body}, its feet at {@code feet} in the Helm's own coordinates (a ship's plot), stands clear of a Helm's chair: where a
     * pilot getting up from that Helm is set ({@link #dismountSpot}) when its box is inside the chair's base, else {@code feet} as it is. A
     * pilot back from a logout whose vessel was not loaded yet loses their seat with it and is left at the seat's own spot, inside the base;
     * the orbit catch-up carries them so, and on their client the moving copy of the hull shoves them out of it, zeroing their speed with the
     * deck on an axis, 12 b/s, and the tide flings them off the deck before the dampener wins it back (rejoin-drift-cause, the third cause).
     */
    public static Vec3 offChair(Level level, Vec3 feet, LivingEntity body) {
        net.minecraft.world.phys.AABB box = net.minecraft.world.entity.EntityDimensions.scalable(body.getBbWidth(), body.getBbHeight())
                .makeBoundingBox(feet).deflate(1.0e-3);
        for (BlockPos pos : BlockPos.betweenClosed(BlockPos.containing(box.minX, box.minY, box.minZ), BlockPos.containing(box.maxX, box.maxY, box.maxZ))) {
            var state = level.getBlockState(pos);
            if (state.getBlock() instanceof HelmBlock || state.getBlock() instanceof CrewStationBlock || state.getBlock() instanceof BunkBlock) {
                for (net.minecraft.world.phys.AABB part : state.getCollisionShape(level, pos).toAabbs()) {
                    if (part.move(pos).intersects(box)) {
                        return dismountSpot(level, pos.immutable(), body);
                    }
                }
            }
        }
        return feet;
    }

    /** Whether {@code passenger}'s box, its feet at {@code feet}, is clear of blocks (touching them is clear). */
    private static boolean fits(Level level, LivingEntity passenger, Vec3 feet) {
        net.minecraft.world.phys.AABB box = net.minecraft.world.entity.EntityDimensions.scalable(passenger.getBbWidth(), passenger.getBbHeight()).makeBoundingBox(feet);
        return level.noBlockCollision(passenger, box);
    }

    @Override
    public boolean isPickable() {
        return false;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(HELM, BlockPos.ZERO);
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        NbtUtils.readBlockPos(tag, "helm").ifPresent(pos -> entityData.set(HELM, pos));
        ship = tag.hasUUID("ship") ? tag.getUUID("ship") : null;
        station = tag.getBoolean("station");
        restored = true;
        HelmSeats.track(this);
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        tag.put("helm", NbtUtils.writeBlockPos(helmPos()));
        if (ship != null) {
            tag.putUUID("ship", ship);
        }
        if (station) {
            tag.putBoolean("station", true);
        }
    }
}
