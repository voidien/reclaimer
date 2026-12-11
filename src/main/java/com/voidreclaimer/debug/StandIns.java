package com.voidreclaimer.debug;

import com.mojang.authlib.GameProfile;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.blackhole.CrewAway;
import com.voidreclaimer.body.Bodies;
import com.voidreclaimer.body.BodyData;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import javax.annotation.Nullable;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.nbt.NbtOps;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.RegistryOps;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * {@code debug standin add|follow|stop|remove}: a stand-in second player beside its caller, so one person can check how another player
 * looks and syncs (tracking, bodies drawn, spawns that overlap, a rider on a deck) on a singleplayer, LAN or dedicated server (the owner's
 * yes of 2026-12-11, n1211w-idea-fake-remote-player). It is a real {@link ServerPlayer} on a connection with no client
 * ({@link FakeConnections}), in creative so nothing hurts it, wearing a copy of its caller's body. Server side only: it never ticks as a
 * player; following, it is put each server tick where its caller was {@link #DELAY_TICKS} ticks before. One per caller; it goes on the tick after its
 * caller leaves (the tick finds no caller) and when the server stops. Nothing of it is saved: {@code PlayerListSaveMixin} skips its player file (and its stats and
 * advancements), and a line of the crew-away ledger its leaving wrote is taken out again.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID)
public final class StandIns {
    private StandIns() {}

    /** How far behind its caller a following stand-in goes: 2 s. */
    public static final int DELAY_TICKS = 40;
    /** How far beside its caller a stand-in is put. */
    public static final double BESIDE = 2.0;
    static final String PREFIX = "standin_";

    /** Where a player was: what a following stand-in is moved to. */
    public record Pose(ResourceKey<Level> level, Vec3 at, float yaw, float pitch) {
        static Pose of(ServerPlayer player) {
            return new Pose(player.level().dimension(), player.position(), player.getYRot(), player.getXRot());
        }
    }

    private static final class StandIn {
        final ServerPlayer player;
        @Nullable
        DelayRing<Pose> path;

        StandIn(ServerPlayer player) {
            this.player = player;
        }
    }

    /** Each caller's stand-in. */
    private static final Map<UUID, StandIn> BY_CALLER = new ConcurrentHashMap<>();
    /** Every stand-in's account this run, kept after it goes: its logout saves it after the logout event. */
    private static final Set<UUID> ACCOUNTS = ConcurrentHashMap.newKeySet();

    /** Whether {@code account} is a stand-in's, whose player file must never be written. */
    public static boolean isStandIn(UUID account) {
        return ACCOUNTS.contains(account);
    }

    /** {@code caller}'s stand-in, if it has one online. */
    public static Optional<ServerPlayer> of(ServerPlayer caller) {
        StandIn standIn = BY_CALLER.get(caller.getUUID());
        return standIn != null && online(standIn.player) ? Optional.of(standIn.player) : Optional.empty();
    }

    /** Whether {@code caller}'s stand-in is following it. */
    public static boolean following(ServerPlayer caller) {
        StandIn standIn = BY_CALLER.get(caller.getUUID());
        return standIn != null && standIn.path != null;
    }

    /** The stand-in's name for {@code caller}: {@code standin_} and as much of the caller's name as fits in 16 characters. */
    public static String nameFor(String caller) {
        String name = PREFIX + caller;
        return name.length() > 16 ? name.substring(0, 16) : name;
    }

    public static int add(CommandSourceStack source, ServerPlayer caller) {
        StandIn had = BY_CALLER.get(caller.getUUID());
        if (had != null) {
            source.sendFailure(Component.literal("You already have a stand-in, " + had.player.getGameProfile().getName()
                    + ": `debug standin remove` first"));
            return 0;
        }
        MinecraftServer server = caller.getServer();
        String name = nameFor(caller.getGameProfile().getName());
        if (server.getPlayerList().getPlayerByName(name) != null) {
            source.sendFailure(Component.literal("A player named " + name + " is already online"));
            return 0;
        }
        GameProfile profile = new GameProfile(UUID.randomUUID(), name);
        ACCOUNTS.add(profile.getId());
        ServerPlayer standIn = FakeConnections.join(server, caller.serverLevel(), profile, message -> {});
        BY_CALLER.put(caller.getUUID(), new StandIn(standIn));
        standIn.setGameMode(GameType.CREATIVE);
        Bodies.store(standIn, copy(server, Bodies.data(caller)));
        Vec3 at = besidePos(caller);
        standIn.teleportTo(caller.serverLevel(), at.x, at.y, at.z, caller.getYRot(), caller.getXRot());
        standIn.setYHeadRot(caller.getYRot());
        source.sendSuccess(() -> Component.literal("Stand-in " + name + " added beside you: a second player with no client behind it, in"
                + " creative, wearing a copy of your body. Nothing of it is saved. `debug standin follow` has it trail you "
                + DELAY_TICKS / 20 + " s behind, `debug standin remove` takes it away"), false);
        return 1;
    }

    public static int follow(CommandSourceStack source, ServerPlayer caller, boolean on) {
        StandIn standIn = BY_CALLER.get(caller.getUUID());
        if (standIn == null) {
            source.sendFailure(Component.literal("You have no stand-in: `debug standin add` first"));
            return 0;
        }
        standIn.path = on ? new DelayRing<>(DELAY_TICKS) : null;
        String name = standIn.player.getGameProfile().getName();
        source.sendSuccess(() -> Component.literal(on
                ? "Stand-in " + name + " follows your path " + DELAY_TICKS / 20 + " s behind you (`debug standin stop` to hold it)"
                : "Stand-in " + name + " stays where it is"), false);
        return 1;
    }

    public static int remove(CommandSourceStack source, ServerPlayer caller) {
        StandIn standIn = BY_CALLER.get(caller.getUUID());
        if (standIn == null) {
            source.sendFailure(Component.literal("You have no stand-in"));
            return 0;
        }
        String name = standIn.player.getGameProfile().getName();
        remove(caller.getUUID());
        source.sendSuccess(() -> Component.literal("Stand-in " + name + " removed"), false);
        return 1;
    }

    /** Takes {@code caller}'s stand-in out of the game, and any line its leaving wrote. */
    static void remove(UUID caller) {
        StandIn standIn = BY_CALLER.remove(caller);
        if (standIn == null) {
            return;
        }
        ServerPlayer player = standIn.player;
        MinecraftServer server = player.getServer();
        if (server == null) {
            return;
        }
        if (online(player)) {
            server.getPlayerList().remove(player);
        }
        if (CrewAway.of(server, player.getUUID()).isPresent()) {
            CrewAway.take(server, player.getUUID());
        }
    }

    private static boolean online(ServerPlayer player) {
        MinecraftServer server = player.getServer();
        return server != null && server.getPlayerList().getPlayer(player.getUUID()) == player;
    }

    /** A deep copy, through the save codec: a body holds item stacks, which two players must not share. */
    private static BodyData copy(MinecraftServer server, BodyData body) {
        RegistryOps<net.minecraft.nbt.Tag> ops = RegistryOps.create(NbtOps.INSTANCE, server.registryAccess());
        return BodyData.CODEC.encodeStart(ops, body).flatMap(tag -> BodyData.CODEC.parse(ops, tag))
                .getOrThrow(error -> new IllegalStateException("Can't copy the body: " + error));
    }

    /** {@link #BESIDE} blocks to the caller's right, level with it. */
    static Vec3 besidePos(ServerPlayer caller) {
        return caller.position().add(Vec3.directionFromRotation(0f, caller.getYRot() + 90f).scale(BESIDE));
    }

    private static void moveTo(ServerPlayer standIn, Pose pose, MinecraftServer server) {
        if (pose.level() == standIn.level().dimension()) {
            standIn.moveTo(pose.at().x, pose.at().y, pose.at().z, pose.yaw(), pose.pitch());
        } else {
            ServerLevel level = server.getLevel(pose.level());
            if (level == null) {
                return;
            }
            standIn.teleportTo(level, pose.at().x, pose.at().y, pose.at().z, pose.yaw(), pose.pitch());
        }
        standIn.setYHeadRot(pose.yaw());
        standIn.setDeltaMovement(Vec3.ZERO);
    }

    @SubscribeEvent
    static void onTick(ServerTickEvent.Post event) {
        if (BY_CALLER.isEmpty()) {
            return;
        }
        MinecraftServer server = event.getServer();
        for (Map.Entry<UUID, StandIn> entry : List.copyOf(BY_CALLER.entrySet())) {
            StandIn standIn = entry.getValue();
            ServerPlayer caller = server.getPlayerList().getPlayer(entry.getKey());
            if (caller == null || !online(standIn.player)) {
                remove(entry.getKey());
                continue;
            }
            DelayRing<Pose> path = standIn.path;
            if (path != null) {
                Pose then = path.push(Pose.of(caller));
                if (then != null) {
                    moveTo(standIn.player, then, server);
                }
            }
        }
    }

    @SubscribeEvent
    static void onServerStopping(ServerStoppingEvent event) {
        for (UUID caller : List.copyOf(BY_CALLER.keySet())) {
            remove(caller);
        }
    }

    @SubscribeEvent
    static void onServerStopped(ServerStoppedEvent event) {
        BY_CALLER.clear();
        ACCOUNTS.clear();
    }
}
