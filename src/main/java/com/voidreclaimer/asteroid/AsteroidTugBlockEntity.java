package com.voidreclaimer.asteroid;

import com.voidreclaimer.Config;
import com.voidreclaimer.api.event.RockTowEvent;
import com.voidreclaimer.registry.ModBlockEntities;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.ship.Ships;
import com.voidreclaimer.station.StationAssembly;
import dev.ryanhcode.sable.api.SubLevelAssemblyHelper;
import dev.ryanhcode.sable.api.physics.constraint.PhysicsConstraintHandle;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.companion.math.BoundingBox3i;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;

/**
 * Grabs a rock and holds it to the ship the tug is built into (`docs/design/plans.md`, the owner's answers on the tug). A rock of the
 * world touching the tug's face becomes a ship of its own, if it is no bigger than {@code tug.mostBlocks}; a rock that is a ship already
 * (a piece that broke off, or one a tug let go) is taken as it is. Either is held by a fixed joint where it was when grabbed, so the
 * tug's ship carries it, and feels its mass. Letting go leaves the rock a ship, moving as it was.
 */
public class AsteroidTugBlockEntity extends BlockEntity {
    /** The name a rock a tug grabbed goes by, as a ship. */
    public static final String ROCK_NAME = "void_reclaimer:towed_rock";
    /** Ticks between looks: for a rock to grab while powered, or to hold again after a load. */
    static final int LOOK_TICKS = 5;
    /**
     * Ticks a powered tug waits after a grab that failed (a rock too big, or one an addon refused) before it tries again: 3 seconds. A try
     * measures the whole rock, up to {@code tug.mostBlocks} + 1 blocks, so trying at every look cost the server dearly for nothing (the
     * audit's row n1201a-g-tug-retry, the owner's answer of 2026-11-30). The player can still chip a rock down and see the tug take it a few
     * seconds later without touching the lever; the power going off ends the wait, so the next power-up tries at once.
     */
    public static final int RETRY_TICKS = 60;

    /** What the tug last did or found, for the peripheral and the message on use. */
    public enum Status { IDLE, NOT_ON_SHIP, NO_ROCK, TOO_BIG, REFUSED, HOLDING, RELEASED, ANCHORED, EMPTY, LOST, FAILED }

    /** The rock held, as a ship, or null. */
    @Nullable
    private UUID rock;
    private int heldBlocks;
    private boolean heldByPower;
    /** Where the joint held the rock, in the rock's plot ({@link RockJoints#anchorOn}): to know after a load that it still lies there. */
    @Nullable
    private Vec3 rockAnchor;
    /**
     * The level the held rock is in. A tug carried to another level (its ship through the Atmospheric Portal, which copies its blocks'
     * data) lets its rock go as lost, rather than wait for a ship that level never has (the review of 2026-11-13).
     */
    @Nullable
    private net.minecraft.resources.ResourceKey<Level> rockLevel;
    /**
     * Anchored at a base while powered: the tug waits for its power to go before it grabs again, so it doesn't take back the rock a clamp
     * just took (the review of 2026-11-13). Not saved: after a load a kept rock is refused anyway, and a docked one is no longer at the face.
     */
    private boolean waitForPowerOff;
    /**
     * The game time before which a powered tug does not try again after a failed grab ({@link #RETRY_TICKS}). Not saved: after a load it
     * simply tries again.
     */
    private long retryAt;
    private Status status = Status.IDLE;
    /** The joint that holds it while both are loaded; made again from where they are after a load. Not saved. */
    @Nullable
    private PhysicsConstraintHandle joint;

    public AsteroidTugBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.ASTEROID_TUG.get(), pos, state);
    }

    public boolean isHolding() {
        return rock != null;
    }

    /** The held rock's ship id, or null. */
    @Nullable
    public UUID rock() {
        return rock;
    }

    /** How many blocks the held rock had when grabbed; 0 when none is held. */
    public int heldBlocks() {
        return heldBlocks;
    }

    /** Whether the joint holds the rock now: false while either is not loaded. */
    public boolean jointHolds() {
        return RockJoints.holds(joint);
    }

    public Status status() {
        return status;
    }

    /** The cell in front of the tug's face, in the tug's own (plot) coordinates. */
    public BlockPos front() {
        return worldPosition.relative(getBlockState().getValue(AsteroidTugBlock.FACING));
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, AsteroidTugBlockEntity tug) {
        if (!(level instanceof ServerLevel server) || level.getGameTime() % LOOK_TICKS != 0) {
            return;
        }
        boolean powered = level.hasNeighborSignal(pos);
        if (tug.isHolding()) {
            if (tug.elsewhere() || TowedRocks.gone(tug.rock)) {
                // Its ship was removed for good, by a command or an addon: it will never load again.
                tug.letGo(RockTowEvent.LetGo.Reason.LOST);
                tug.set(Status.LOST);
            } else if (!powered && tug.heldByPower) {
                tug.release();
            } else if (!tug.jointHolds()) {
                tug.holdAgain(server);
            }
        } else if (!powered) {
            tug.waitForPowerOff = false;
            tug.retryAt = 0;
        } else if (!tug.waitForPowerOff && level.getGameTime() >= tug.retryAt) {
            Status grabbed = tug.grab();
            if (grabbed == Status.HOLDING) {
                tug.heldByPower = true;
                tug.setChanged();
            } else if (grabbed == Status.TOO_BIG || grabbed == Status.REFUSED) {
                tug.retryAt = level.getGameTime() + RETRY_TICKS;
            }
        }
    }

    /** Grabs the rock touching the tug's face, if there is one and it is small enough. */
    public Status grab() {
        if (!(level instanceof ServerLevel server)) {
            return set(Status.FAILED);
        }
        if (isHolding()) {
            return set(Status.HOLDING);
        }
        ServerSubLevel tug = Ships.shipAt(server, worldPosition);
        if (tug == null) {
            return set(Status.NOT_ON_SHIP);
        }
        Vec3 point = tug.logicalPose().transformPosition(Vec3.atCenterOf(front()));
        int most = Config.TUG_MOST_BLOCKS.get();
        ServerSubLevel held = RockJoints.rockAt(server, tug, point);
        if (held != null && TowedRocks.isKept(held.getUniqueId())) {
            // A Docking Clamp keeps it: it is anchored at a base, and no tug takes it back.
            return set(Status.ANCHORED);
        }
        int blocks;
        if (held != null) {
            blocks = StationAssembly.blocksOf(server, held).size();
            if (blocks > most) {
                return set(Status.TOO_BIG);
            }
            BlockPos touched = BlockPos.containing(held.logicalPose().transformPositionInverse(point));
            if (NeoForge.EVENT_BUS.post(new RockTowEvent.Grab(server, worldPosition, tug.getUniqueId(), held.getUniqueId(), touched, blocks)).isCanceled()) {
                return set(Status.REFUSED);
            }
        } else {
            BlockPos touched = BlockPos.containing(point);
            if (Ships.shipAt(server, touched) != null) {
                return set(Status.NO_ROCK);
            }
            RockFill fill = RockFill.of(touched, pos -> server.getBlockState(pos).is(ModBlocks.ASTEROID_BLOCKS), most);
            if (fill.blocks().isEmpty()) {
                return set(Status.NO_ROCK);
            }
            if (!fill.whole()) {
                return set(Status.TOO_BIG);
            }
            if (NeoForge.EVENT_BUS.post(new RockTowEvent.Grab(server, worldPosition, tug.getUniqueId(), null, touched, fill.blocks().size())).isCanceled()) {
                return set(Status.REFUSED);
            }
            held = assemble(server, fill);
            if (held == null) {
                return set(Status.FAILED);
            }
            blocks = fill.blocks().size();
        }
        rock = held.getUniqueId();
        heldBlocks = blocks;
        heldByPower = false;
        TowedRocks.hold(rock, worldPosition);
        hold(server, tug, held);
        setChanged();
        return set(Status.HOLDING);
    }

    /** Lets the held rock go: it stays a ship, moving as it was. */
    public Status release() {
        if (!isHolding()) {
            return set(Status.EMPTY);
        }
        letGo(RockTowEvent.LetGo.Reason.RELEASED);
        return set(Status.RELEASED);
    }

    @Nullable
    private static ServerSubLevel assemble(ServerLevel server, RockFill fill) {
        BlockPos min = fill.blocks().get(0);
        BlockPos max = min;
        for (BlockPos pos : fill.blocks()) {
            min = new BlockPos(Math.min(min.getX(), pos.getX()), Math.min(min.getY(), pos.getY()), Math.min(min.getZ(), pos.getZ()));
            max = new BlockPos(Math.max(max.getX(), pos.getX()), Math.max(max.getY(), pos.getY()), Math.max(max.getZ(), pos.getZ()));
        }
        ServerSubLevel ship = SubLevelAssemblyHelper.assembleBlocks(server, fill.blocks().get(0), fill.blocks(), new BoundingBox3i(min, max));
        if (ship != null) {
            ship.setName(ROCK_NAME);
        }
        return ship;
    }

    /** Joins the rock to the tug's ship as the two lie now: at the middle of the tug's front cell, turned as they are. */
    private void hold(ServerLevel server, ServerSubLevel tug, ServerSubLevel held) {
        dropJoint();
        rockAnchor = RockJoints.anchorOn(tug, front(), held);
        rockLevel = server.dimension();
        joint = RockJoints.join(server, tug, front(), held);
        TowedRocks.hold(held.getUniqueId(), worldPosition);
        setChanged();
    }

    /**
     * After a load, or once the rock's chunk is back: holds it again where it is, if it still touches the tug's face. If it is gone, or
     * drifted off while one of them was not loaded, the tug has lost it; so has a tug set down in the world, its ship's blocks no ship.
     */
    private void holdAgain(ServerLevel server) {
        ServerSubLevel tug = Ships.shipAt(server, worldPosition);
        if (rock == null) {
            return;
        }
        if (tug == null) {
            if (!Ships.inPlots(server, worldPosition)) {
                // Set down in the world with its ship's blocks (a station's Anchor, Aeronautics' disassembly), which copies its data: it is on
                // no ship and never will be, so it lets the rock go rather than wait for one (L115).
                letGo(RockTowEvent.LetGo.Reason.LOST);
                set(Status.NOT_ON_SHIP);
            }
            return;
        }
        if (!(SubLevelContainer.getContainer(server).getSubLevel(rock) instanceof ServerSubLevel held) || held.isRemoved()) {
            // Not loaded yet, or gone; a rock that is gone for good is let go by hand.
            return;
        }
        if (!RockJoints.stillAt(server, tug, front(), held, rockAnchor)) {
            letGo(RockTowEvent.LetGo.Reason.LOST);
            set(Status.LOST);
            return;
        }
        hold(server, tug, held);
    }

    /** A Docking Clamp took the held rock into its station ({@link TowedRocks}): it is anchored at a base, and the tug lets it go. */
    void anchored(UUID anchoredRock) {
        if (!anchoredRock.equals(rock)) {
            return;
        }
        // The status first, so a listener of the let-go reads the tug as anchored.
        set(Status.ANCHORED);
        waitForPowerOff = level != null && level.hasNeighborSignal(worldPosition);
        letGo(RockTowEvent.LetGo.Reason.ANCHORED);
    }

    /** Drops the joint and forgets the rock, and tells the game bus. */
    /** The tug is being broken: it lets its rock go, and says so. */
    void broken() {
        if (isHolding()) {
            letGo(RockTowEvent.LetGo.Reason.BROKEN);
            set(Status.RELEASED);
        }
    }

    private void letGo(RockTowEvent.LetGo.Reason reason) {
        UUID was = rock;
        dropJoint();
        rock = null;
        rockAnchor = null;
        rockLevel = null;
        heldBlocks = 0;
        heldByPower = false;
        setChanged();
        if (was != null) {
            TowedRocks.letGo(was, worldPosition);
            if (level instanceof ServerLevel server) {
                ServerSubLevel tug = Ships.shipAt(server, worldPosition);
                NeoForge.EVENT_BUS.post(new RockTowEvent.LetGo(server, worldPosition, tug == null ? RockTowEvent.NO_SHIP : tug.getUniqueId(), was, reason));
            }
        }
    }

    private void dropJoint() {
        RockJoints.drop(joint);
        joint = null;
    }

    /** Loaded holding a rock: it is towed again (no mining it) at once, before the joint is made again. */
    @Override
    public void onLoad() {
        super.onLoad();
        if (rock != null && level instanceof ServerLevel && !elsewhere()) {
            TowedRocks.hold(rock, worldPosition);
        }
    }

    /** Whether the held rock is in another level than the tug: the tug was carried off without it. */
    private boolean elsewhere() {
        return rock != null && rockLevel != null && level != null && !rockLevel.equals(level.dimension());
    }

    /**
     * For {@code debug tug} ({@link com.voidreclaimer.debug.TugReadout}, idea n1130e-debug-tug): what it holds and why, or what it waits
     * for before it grabs. Read only.
     */
    public java.util.List<String> debugLines(ServerLevel server) {
        boolean on = server.hasNeighborSignal(worldPosition);
        String powered = on ? "yes" : "no";
        if (rock == null) {
            long left = retryAt - server.getGameTime();
            return java.util.List.of("Holds no rock; powered: " + powered
                    + (waitForPowerOff ? "; waits for its power to go before it grabs again (it was anchored at a base)" : "")
                    + (left > 0 && on ? "; tries again in " + left + " ticks (its last try failed)" : ""));
        }
        ServerLevel there = rockLevel == null ? server : server.getServer().getLevel(rockLevel);
        return java.util.List.of(
                String.format(java.util.Locale.ROOT, "Holds rock %s (%d blocks when grabbed) in %s, %s; the joint holds it now: %s",
                        rock.toString().substring(0, 8), heldBlocks, rockLevel == null ? "this level" : rockLevel.location(),
                        there == null ? "a level not loaded" : com.voidreclaimer.debug.TugReadout.loaded(there, rock), jointHolds() ? "yes" : "no"),
                String.format(java.util.Locale.ROOT, "Grabbed by %s; powered: %s; carried to another level: %s; the rock gone for good: %s",
                        heldByPower ? "power (it lets go when the power goes)" : "a computer or an addon", powered, elsewhere() ? "yes" : "no",
                        TowedRocks.gone(rock) ? "yes" : "no"));
    }

    /** The tug is going, unloaded or broken: its joint goes with it, and is made again when it loads. */
    @Override
    public void setRemoved() {
        dropJoint();
        if (rock != null && level instanceof ServerLevel) {
            TowedRocks.letGo(rock, worldPosition);
        }
        super.setRemoved();
    }

    private Status set(Status now) {
        status = now;
        return now;
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        rock = tag.hasUUID("rock_ship") ? tag.getUUID("rock_ship") : null;
        heldBlocks = tag.getInt("held_blocks");
        heldByPower = tag.getBoolean("held_by_power");
        rockAnchor = rock == null ? null : RockJoints.loadAnchor(tag, "rock_anchor");
        rockLevel = rock == null ? null : RockJoints.loadLevel(tag, "rock_level");
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        if (rock != null) {
            tag.putUUID("rock_ship", rock);
        }
        tag.putInt("held_blocks", heldBlocks);
        tag.putBoolean("held_by_power", heldByPower);
        if (rock != null) {
            RockJoints.saveAnchor(tag, "rock_anchor", rockAnchor);
            RockJoints.saveLevel(tag, "rock_level", rockLevel);
        }
    }
}
