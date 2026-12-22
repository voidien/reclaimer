package com.voidreclaimer.tether;

import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.energy.Energy;
import com.voidreclaimer.energy.EnergyData;
import com.voidreclaimer.api.body.FlightStats;
import com.voidreclaimer.flight.Handling;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.ship.Ships;
import java.util.Optional;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Server side of the Tether Anchor.
 *
 * <ul>
 *   <li>Clip: right-click an anchor to leash to it (it also becomes the recall point); again to unclip. The leash
 *       itself is physics, run by the client in {@link com.voidreclaimer.flight.ThrusterFlight}.</li>
 *   <li>Recall (hold the recall key): within {@link Config#RECALL_PULL_RANGE} a hold of {@link #PULL_HOLD_TICKS}
 *       starts the winch, a fast pull toward the anchor that lasts while the key is held; farther away a hold of
 *       {@link #TELEPORT_HOLD_TICKS} teleports to the anchor (energy cost and cooldown). Same dimension only.</li>
 * </ul>
 * Logic lives here rather than in the block so Phase 5a can drive it from a body module.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID)
public final class Tether {
    public static final int PULL_HOLD_TICKS = 20;
    public static final int TELEPORT_HOLD_TICKS = 60;
    /** Within this distance of the anchor the winch stops. */
    public static final double ARRIVE_DISTANCE = 2.5;
    private static final int VALIDATE_TICKS = 20;

    private Tether() {}

    public static TetherData data(Player player) {
        return player.getData(ModAttachments.TETHER);
    }

    private static void store(ServerPlayer player, TetherData data) {
        if (!data.equals(data(player))) {
            player.setData(ModAttachments.TETHER, data);
        }
    }

    public static void toggleClip(ServerPlayer player, BlockPos pos) {
        GlobalPos anchor = GlobalPos.of(player.level().dimension(), pos.immutable());
        TetherData data = data(player);
        if (data.clipped() && data.isAnchoredAt(anchor)) {
            store(player, data.withClipped(false));
            message(player, "message.void_reclaimer.tether.unclipped", ChatFormatting.GRAY);
        } else {
            store(player, data.withClip(anchor));
            message(player, "message.void_reclaimer.tether.clipped", ChatFormatting.AQUA);
        }
    }

    /**
     * Frees everyone tethered to an anchor that was just removed and forgets it as their recall point; the bodies nobody is in that were
     * clipped to it too, loaded shells and docked frames ({@link com.voidreclaimer.link.ClipsFreed}).
     */
    public static void onAnchorRemoved(ServerLevel level, BlockPos pos) {
        GlobalPos anchor = GlobalPos.of(level.dimension(), pos);
        for (ServerPlayer player : level.getServer().getPlayerList().getPlayers()) {
            if (data(player).isAnchoredAt(anchor)) {
                store(player, TetherData.NONE.withTeleportReadyAt(data(player).teleportReadyAt()));
                message(player, "message.void_reclaimer.tether.lost", ChatFormatting.GOLD);
            }
        }
        com.voidreclaimer.link.ClipsFreed.anchorRemoved(level.getServer(), anchor);
    }

    /**
     * The anchor's center in the world if it is in the player's current dimension: through its ship's pose when it is built into one (its
     * place is in the ship's own coordinates, far off in the ship's plot), and null while that ship is unloaded.
     */
    @Nullable
    public static Vec3 anchorPoint(Player player) {
        Optional<GlobalPos> anchor = data(player).anchor();
        if (anchor.isEmpty() || anchor.get().dimension() != player.level().dimension()) {
            return null;
        }
        return Ships.worldCentre(player.level(), anchor.get().pos());
    }

    /**
     * Why a recall has no anchor to go to ({@link #anchorPoint} is null), as the end of its line's key: none registered, one in another
     * dimension, or one built into a ship that is unloaded or gone. Null when there is a point to go to.
     */
    @Nullable
    public static String outOfReach(Player player) {
        Optional<GlobalPos> anchor = data(player).anchor();
        if (anchor.isEmpty()) {
            return "no_anchor";
        }
        if (anchor.get().dimension() != player.level().dimension()) {
            return "other_dimension";
        }
        return anchorPoint(player) == null ? "ship_away" : null;
    }

    public static boolean isRecalling(Player player) {
        return data(player).recalling() && anchorPoint(player) != null;
    }

    /** Recall winch top speed for this player, in blocks/tick. */
    public static double recallSpeed(Player player) {
        return Handling.of(player).maxSpeed() * Config.RECALL_SPEED_FACTOR.get();
    }

    /** Called from the recall key payload. */
    public static void setRecallHeld(ServerPlayer player, boolean held) {
        RecallState state = player.getData(ModAttachments.RECALL_STATE);
        state.holding = held;
        if (!held) {
            state.holdTicks = 0;
            store(player, data(player).withRecalling(false));
        }
    }

    @SubscribeEvent
    static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        if (player.tickCount % VALIDATE_TICKS == 0) {
            validate(player);
        }
        RecallState state = player.getData(ModAttachments.RECALL_STATE);
        if (state.holding) {
            state.holdTicks++;
            tickRecall(player, state);
        }
    }

    private static void tickRecall(ServerPlayer player, RecallState state) {
        TetherData data = data(player);
        Vec3 anchor = anchorPoint(player);
        if (anchor == null) {
            if (state.holdTicks == 1) {
                message(player, "message.void_reclaimer.tether." + outOfReach(player), ChatFormatting.GRAY);
            }
            return;
        }
        if (!Energy.canPowerSystems(player)) {
            if (state.holdTicks == 1 || data.recalling()) {
                message(player, "message.void_reclaimer.tether.no_power", ChatFormatting.RED);
            }
            store(player, data.withRecalling(false));
            return;
        }
        double distance = player.getBoundingBox().getCenter().distanceTo(anchor);
        if (data.recalling()) {
            if (distance <= ARRIVE_DISTANCE) {
                store(player, data.withRecalling(false));
                state.holding = false;
                state.holdTicks = 0;
                return;
            }
            Energy.consume(player, (float) (Config.RECALL_PULL_ENERGY.get() / FlightStats.TICKS_PER_SECOND));
            return;
        }
        if (!TetherPhysics.usesTeleport(distance, Config.RECALL_PULL_RANGE.get())) {
            if (state.holdTicks >= PULL_HOLD_TICKS && distance > ARRIVE_DISTANCE && !lostAnchor(player, data)) {
                store(player, data.withRecalling(true));
            }
        } else if (state.holdTicks == TELEPORT_HOLD_TICKS) {
            teleport(player, data);
        }
    }

    private static void teleport(ServerPlayer player, TetherData data) {
        long now = player.level().getGameTime();
        if (now < data.teleportReadyAt() && !Energy.isExempt(player)) {
            player.displayClientMessage(Component.translatable("message.void_reclaimer.tether.cooldown",
                    (data.teleportReadyAt() - now + 19) / 20).withStyle(ChatFormatting.GRAY), true);
            return;
        }
        float cost = Config.RECALL_TELEPORT_ENERGY.get().floatValue();
        EnergyData energy = player.getData(ModAttachments.ENERGY);
        if (!Energy.isExempt(player) && energy.energy() < cost) {
            message(player, "message.void_reclaimer.tether.no_power", ChatFormatting.RED);
            return;
        }
        if (lostAnchor(player, data)) {
            return;
        }
        BlockPos anchorPos = data.anchor().orElseThrow().pos();
        BlockPos spot = freeSpotNear(player.level(), anchorPos, player);
        // A spot beside an anchor built into a ship is in the ship's own coordinates: this is where the ship has carried it.
        Vec3 feet = spot == null ? null : Ships.inWorld(player.level(), spot, Vec3.atBottomCenterOf(spot));
        if (feet == null) {
            message(player, "message.void_reclaimer.tether.blocked", ChatFormatting.GRAY);
            return;
        }
        Energy.consume(player, cost);
        player.teleportTo(player.serverLevel(), feet.x, feet.y, feet.z, player.getYRot(), player.getXRot());
        player.setDeltaMovement(Vec3.ZERO);
        player.connection.send(new ClientboundSetEntityMotionPacket(player));
        player.getData(ModAttachments.FLIGHT_TRACKER).clear();
        store(player, data.withTeleportReadyAt(now + Config.RECALL_TELEPORT_COOLDOWN.get() * 20L));
        message(player, "message.void_reclaimer.tether.teleported", ChatFormatting.AQUA);
    }

    /**
     * Whether {@code data}'s anchor is gone, looked at where it was (loading its chunk once, since {@link #validate} skips unloaded chunks,
     * so the anchor may have been broken while nobody was near, or its clip woken back from a saved copy); if so the clip is dropped, as
     * a broken anchor drops it, and the player is told. Before a winch starts and before a teleport: neither goes toward empty space.
     */
    private static boolean lostAnchor(ServerPlayer player, TetherData data) {
        GlobalPos anchor = data.anchor().orElseThrow();
        ServerLevel level = player.server.getLevel(anchor.dimension());
        if (level != null && level.getBlockState(anchor.pos()).is(ModBlocks.TETHER_ANCHOR.get())) {
            return false;
        }
        store(player, TetherData.NONE.withTeleportReadyAt(data.teleportReadyAt()));
        message(player, "message.void_reclaimer.tether.lost", ChatFormatting.GOLD);
        return true;
    }

    /**
     * A free spot next to {@code pos} for a body of {@code size} standing up: above first, then the sides, then below, the first where
     * the body's whole box, its feet at the bottom middle of the block, is clear of blocks (the cell under the feet included, a fence's
     * top) and no block it covers holds fire or a fluid but water (relief-when-boxed-2). A body taller than two blocks would otherwise be
     * set into a low ceiling and moved by relief a second later. With no such spot, the two-block-tall one of {@link #freeSpotNear(Level,
     * BlockPos)}, so a tall body is never refused a spot a two-block body would get.
     */
    @Nullable
    public static BlockPos freeSpotNear(Level level, BlockPos pos, EntityDimensions size) {
        int tall = Math.max(2, net.minecraft.util.Mth.ceil(size.height()));
        for (Direction direction : SPOT_ORDER) {
            BlockPos feet = direction == Direction.DOWN ? pos.below(tall) : pos.relative(direction);
            if (fits(level, feet, size)) {
                return feet;
            }
        }
        return freeSpotNear(level, pos);
    }

    /** The spot {@link #freeSpotNear(Level, BlockPos, EntityDimensions)} gives {@code player}'s body standing up. */
    @Nullable
    public static BlockPos freeSpotNear(Level level, BlockPos pos, Player player) {
        return freeSpotNear(level, pos, player.getDimensions(Pose.STANDING));
    }

    /**
     * Whether a body of {@code size} fits with its feet at the bottom middle of {@code feet}: no block in its box, no fire, no fluid but
     * water. Public for {@code debug spotfor}, which says whether a spot fits the body or is the two-block fallback.
     */
    public static boolean fits(Level level, BlockPos feet, EntityDimensions size) {
        AABB box = size.makeBoundingBox(Vec3.atBottomCenterOf(feet));
        if (!level.noBlockCollision(null, box)) {
            return false;
        }
        for (BlockPos cell : BlockPos.betweenClosed(BlockPos.containing(box.minX, box.minY, box.minZ), BlockPos.containing(box.maxX - 1.0E-7, box.maxY - 1.0E-7, box.maxZ - 1.0E-7))) {
            net.minecraft.world.level.block.state.BlockState state = level.getBlockState(cell);
            if (state.is(net.minecraft.tags.BlockTags.FIRE) || !state.getFluidState().isEmpty() && !state.getFluidState().is(net.minecraft.tags.FluidTags.WATER)) {
                return false;
            }
        }
        return true;
    }

    /**
     * A two-block-tall free spot next to {@code pos}: above first, then the sides, then below. A spot in fire, or in any fluid but water
     * (lava, a mod's oil), is not free: a core's respawn, a wake and a recall put a player there (L135, narrowed). It sizes every body as
     * two blocks tall; a body's own spot is {@link #freeSpotNear(Level, BlockPos, Player)}.
     */
    @Nullable
    public static BlockPos freeSpotNear(Level level, BlockPos pos) {
        for (Direction direction : SPOT_ORDER) {
            BlockPos feet = spotFeet(pos, direction);
            if (free(level, feet) && free(level, feet.above())) {
                return feet;
            }
        }
        return null;
    }

    /** The sides {@link #freeSpotNear} tries, in order. */
    private static final Direction[] SPOT_ORDER = {Direction.UP, Direction.NORTH, Direction.SOUTH, Direction.EAST, Direction.WEST, Direction.DOWN};

    /** The feet of the spot on {@code direction}'s side of {@code pos}: below, it is two blocks down, so the head fits under it. */
    private static BlockPos spotFeet(BlockPos pos, Direction direction) {
        return direction == Direction.DOWN ? pos.below(2) : pos.relative(direction);
    }

    /** Whether a player may be put in the block at {@code pos}: nothing to collide with, no fire, and no fluid but water. */
    static boolean free(Level level, BlockPos pos) {
        return refusal(level, pos) == null;
    }

    /** Why {@link #free} refuses the block at {@code pos} ("fire", "fluid ID", "block ID"), or null when it is free. */
    @Nullable
    private static String refusal(Level level, BlockPos pos) {
        net.minecraft.world.level.block.state.BlockState state = level.getBlockState(pos);
        net.minecraft.world.level.material.FluidState fluid = state.getFluidState();
        if (state.is(net.minecraft.tags.BlockTags.FIRE)) {
            return "fire";
        }
        if (!fluid.isEmpty() && !fluid.is(net.minecraft.tags.FluidTags.WATER)) {
            return "fluid " + net.minecraft.core.registries.BuiltInRegistries.FLUID.getKey(fluid.getType());
        }
        if (!state.getCollisionShape(level, pos).isEmpty()) {
            return "block " + net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(state.getBlock());
        }
        return null;
    }

    /**
     * {@code core list}'s line under a core (n1130y-core-list-spot): the spot {@link #freeSpotNear} would put a respawn in beside {@code
     * pos}, and why each side tried before it was refused, feet or head ("respawn spot: 1, 2, 3 (north); refused: above (head: fluid
     * minecraft:lava)"), or that none is free. Read-only.
     */
    public static String spotLine(Level level, BlockPos pos) {
        java.util.List<String> refused = new java.util.ArrayList<>();
        for (Direction direction : SPOT_ORDER) {
            BlockPos feet = spotFeet(pos, direction);
            String side = direction == Direction.UP ? "above" : direction == Direction.DOWN ? "below" : direction.getName();
            String atFeet = refusal(level, feet);
            String atHead = atFeet == null ? refusal(level, feet.above()) : null;
            if (atFeet == null && atHead == null) {
                return "respawn spot: " + feet.toShortString() + " (" + side + "); refused: " + (refused.isEmpty() ? "none" : String.join(", ", refused));
            }
            refused.add(side + (atFeet != null ? " (feet: " + atFeet + ")" : " (head: " + atHead + ")"));
        }
        return "respawn spot: NONE free; refused: " + String.join(", ", refused);
    }

    /** Drops a stale anchor (removed while nobody was around) and unclips across dimensions. */
    private static void validate(ServerPlayer player) {
        TetherData data = data(player);
        if (data.anchor().isEmpty()) {
            return;
        }
        GlobalPos anchor = data.anchor().get();
        ServerLevel level = player.server.getLevel(anchor.dimension());
        if (level == null || (level.isLoaded(anchor.pos()) && !level.getBlockState(anchor.pos()).is(ModBlocks.TETHER_ANCHOR.get()))) {
            store(player, TetherData.NONE.withTeleportReadyAt(data.teleportReadyAt()));
            return;
        }
        if (data.clipped() && anchor.dimension() != player.level().dimension()) {
            store(player, data.withClipped(false).withRecalling(false));
        }
    }

    /** A fresh body isn't clipped to anything, and nothing is mid-recall after a death or a relog. */
    @SubscribeEvent
    static void onRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            store(player, data(player).withClipped(false).withRecalling(false));
        }
    }

    @SubscribeEvent
    static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            store(player, data(player).withRecalling(false));
        }
    }

    private static void message(ServerPlayer player, String key, ChatFormatting color) {
        player.displayClientMessage(Component.translatable(key).withStyle(color), true);
    }
}
