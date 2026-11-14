package com.voidreclaimer.core;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.registry.ModCodecs;
import io.netty.buffer.ByteBuf;
import java.util.Optional;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Where the player last died, so the HUD can point back. A marker with a wreck stays until that wreck has been emptied, and follows it as
 * it drifts; one without clears on arrival, within {@code arrive} blocks.
 *
 * @param pos    death position, empty when there is nothing to recover
 * @param wreck  the main body's wreck, if it left one
 * @param cause  what took the main body when it left nothing behind (a damage type's id, such as {@code void_reclaimer:black_hole}), which
 *               the HUD names; empty for an ordinary death. Kept as saved when its mod is gone, and then shown as a plain loss
 * @param arrive how close the body comes before a marker without a wreck clears: {@link #ARRIVE_DISTANCE}, or a black hole's reach
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID)
public record DeathMarker(Optional<GlobalPos> pos, Optional<UUID> wreck, Optional<ResourceLocation> cause, double arrive) {
    /** Within this distance an ordinary marker clears. */
    public static final double ARRIVE_DISTANCE = 8.0;
    /** The farthest a marker may clear from: a saved one past it reads as {@link #ARRIVE_DISTANCE}. */
    public static final double MOST_ARRIVE = 1_000_000.0;
    public static final DeathMarker NONE = new DeathMarker(Optional.empty(), Optional.empty());
    private static final int CHECK_TICKS = 20;
    /** The loss {@link #losing} is running the death for, if any: the server thread's only. */
    @Nullable
    private static Loss losing;

    // "cause" and "arrive" came with the black hole's marker (2026-11-14): a save from before reads as an ordinary marker.
    public static final Codec<DeathMarker> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            GlobalPos.CODEC.lenientOptionalFieldOf("pos").forGetter(DeathMarker::pos),
            UUIDUtil.CODEC.lenientOptionalFieldOf("wreck").forGetter(DeathMarker::wreck),
            ModCodecs.ID.lenientOptionalFieldOf("cause").forGetter(DeathMarker::cause),
            Codec.doubleRange(0.0, MOST_ARRIVE).lenientOptionalFieldOf("arrive", ARRIVE_DISTANCE).forGetter(DeathMarker::arrive)
    ).apply(instance, DeathMarker::new));
    public static final StreamCodec<ByteBuf, DeathMarker> STREAM_CODEC = StreamCodec.composite(
            GlobalPos.STREAM_CODEC.apply(ByteBufCodecs::optional), DeathMarker::pos,
            UUIDUtil.STREAM_CODEC.apply(ByteBufCodecs::optional), DeathMarker::wreck,
            ResourceLocation.STREAM_CODEC.apply(ByteBufCodecs::optional), DeathMarker::cause,
            ByteBufCodecs.DOUBLE, DeathMarker::arrive,
            DeathMarker::new);

    /** An {@code arrive} out of range, or not a number, is {@link #ARRIVE_DISTANCE}, so every marker can be saved. */
    public DeathMarker {
        if (!(arrive >= 0.0 && arrive <= MOST_ARRIVE)) {
            arrive = ARRIVE_DISTANCE;
        }
    }

    /** An ordinary marker: no cause, clearing within {@link #ARRIVE_DISTANCE}. */
    public DeathMarker(Optional<GlobalPos> pos, Optional<UUID> wreck) {
        this(pos, wreck, Optional.empty(), ARRIVE_DISTANCE);
    }

    /** The marker for {@code wreck}, at {@code pos}. */
    public static void point(ServerPlayer player, UUID wreck, GlobalPos pos) {
        store(player, new DeathMarker(Optional.of(pos), Optional.of(wreck)));
    }

    /** {@code wreck} has moved. Only a block's worth of change is worth telling the client. */
    public static void follow(ServerPlayer player, UUID wreck, GlobalPos pos) {
        DeathMarker marker = player.getData(ModAttachments.DEATH_MARKER);
        if (marker.wreck().filter(wreck::equals).isPresent() && !marker.pos().filter(pos::equals).isPresent()) {
            store(player, new DeathMarker(Optional.of(pos), marker.wreck(), marker.cause(), marker.arrive()));
        }
    }

    /** {@code wreck} has gone, emptied or destroyed. */
    public static void clear(ServerPlayer player, UUID wreck) {
        if (player.getData(ModAttachments.DEATH_MARKER).wreck().filter(wreck::equals).isPresent()) {
            store(player, NONE);
        }
    }

    private static void store(ServerPlayer player, DeathMarker marker) {
        player.setData(ModAttachments.DEATH_MARKER, marker);
        player.syncData(ModAttachments.DEATH_MARKER);
    }

    /**
     * Runs {@code death}, which takes {@code player}'s body at {@code pos} by {@code cause} and leaves nothing to come back for (a black
     * hole's edge, {@code blackhole/BlackHoleEdge}): if it kills the main body, its marker points at {@code pos}, named for what took it, and
     * clears once the body comes within {@code arrive} blocks. The marker is set in the death itself ({@link #onDeath}), so it is in the
     * save that makes the death safe from a crash ({@code link/Links.loseForGood}). A death a mod cancels gets none, nor does a shell being
     * flown ({@code Links.onDeath} cancels it first), a spectator, or a death with the game rule that keeps inventories. It takes the place
     * of a marker from before, as any death's does.
     */
    public static void losing(ServerPlayer player, GlobalPos pos, ResourceLocation cause, double arrive, Runnable death) {
        Loss before = losing;
        losing = new Loss(player.getUUID(), pos, cause, Math.clamp(arrive, 0.0, MOST_ARRIVE));
        try {
            death.run();
        } finally {
            losing = before;
        }
    }

    private record Loss(UUID player, GlobalPos pos, ResourceLocation cause, double arrive) {}

    /** Whether a death of {@code player}'s marks anything: not a spectator's, and not with the game rule that keeps inventories. */
    private static boolean marks(ServerPlayer player) {
        return !player.isSpectator() && !player.serverLevel().getGameRules().getBoolean(GameRules.RULE_KEEPINVENTORY);
    }

    /**
     * A body gone for good ({@code #void_reclaimer:leaves_no_wreck}) left nothing to come back for: no ordinary marker. One from before
     * stays, unless what took it marks the place itself ({@link #losing}). Before {@code Links.onMainBodyDeath}, which saves.
     */
    @SubscribeEvent
    static void onDeath(LivingDeathEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !marks(player)) {
            return;
        }
        if (!event.getSource().is(com.voidreclaimer.registry.ModTags.LEAVES_NO_WRECK)) {
            store(player, new DeathMarker(Optional.of(GlobalPos.of(player.level().dimension(), player.blockPosition())), Optional.empty()));
        } else if (losing != null && losing.player().equals(player.getUUID())) {
            store(player, new DeathMarker(Optional.of(losing.pos()), Optional.empty(), Optional.of(losing.cause()), losing.arrive()));
        }
    }

    @SubscribeEvent
    static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player.tickCount % CHECK_TICKS != 0 || !player.isAlive()) {
            return;
        }
        DeathMarker marker = player.getData(ModAttachments.DEATH_MARKER);
        Optional<GlobalPos> pos = marker.pos();
        if (marker.wreck().isEmpty() && pos.isPresent() && pos.get().dimension() == player.level().dimension()
                && arrived(player.position(), Vec3.atCenterOf(pos.get().pos()), marker.arrive())) {
            store(player, NONE);
        }
    }

    /** Whether a body at {@code at} has come back to a marker at {@code marked} that clears within {@code arrive} blocks. Pure. */
    public static boolean arrived(Vec3 at, Vec3 marked, double arrive) {
        return at.distanceToSqr(marked) <= arrive * arrive;
    }
}
