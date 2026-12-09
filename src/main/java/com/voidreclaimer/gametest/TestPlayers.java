package com.voidreclaimer.gametest;

import com.mojang.authlib.GameProfile;
import com.voidreclaimer.body.Bodies;
import com.voidreclaimer.api.body.ModuleKind;
import com.voidreclaimer.body.BodyData;
import com.voidreclaimer.body.BodyView;
import com.voidreclaimer.network.SensorEchoPayload;
import com.voidreclaimer.space.ModDimensions;
import io.netty.channel.embedded.EmbeddedChannel;
import java.lang.reflect.Field;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicInteger;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.Connection;
import net.minecraft.network.ConnectionProtocol;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.network.protocol.game.ClientboundBundlePacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameType;
import net.neoforged.neoforge.network.payload.SyncAttachmentsPayload;
import net.neoforged.neoforge.network.registration.ChannelAttributes;
import net.neoforged.neoforge.network.registration.NetworkRegistry;

/**
 * Real {@link ServerPlayer}s on a fake connection for GameTests. Unlike vanilla's mock player they use the real game
 * mode, so survival rules apply. Their connection is not ticked by the server: call {@link ServerPlayer#doTick()}
 * to run a player tick (which fires {@code PlayerTickEvent}).
 */
public final class TestPlayers {
    private static final int SPAWN_PROTECTION_TICKS = 60;
    private static final AtomicInteger COUNTER = new AtomicInteger();
    /** The test that joined each test player still online, for {@link LeftPlayers}' line after a batch. */
    private static final Map<UUID, String> MADE_BY = new ConcurrentHashMap<>();

    private TestPlayers() {}

    /** Joins a player through the normal login path (game test worlds default to creative). */
    /** Uses what is in {@code hand} as a click does, with vanilla's last step, which is what keeps or empties the hand. */
    public static net.minecraft.world.InteractionResult use(ServerPlayer player, net.minecraft.world.InteractionHand hand) {
        return player.gameMode.useItem(player, player.level(), player.getItemInHand(hand), hand);
    }

    /** The test that joined {@code player}, or null for one no test here joined. */
    public static String madeBy(ServerPlayer player) {
        return MADE_BY.get(player.getUUID());
    }

    public static ServerPlayer join(GameTestHelper helper) {
        return join(helper, new GameProfile(UUID.randomUUID(), "vr_test_" + COUNTER.incrementAndGet()));
    }

    /**
     * Logs {@code player} out and back in through the real save: the same account, a new {@code ServerPlayer} read from its
     * player file. The old object must not be used after this.
     */
    public static ServerPlayer rejoin(GameTestHelper helper, ServerPlayer player) {
        GameProfile profile = player.getGameProfile();
        remove(player);
        return join(helper, profile);
    }

    /** The same account every time, for a test that spans a restart: its player file is what is being checked. */
    public static ServerPlayer joinAs(GameTestHelper helper, UUID id) {
        return join(helper, new GameProfile(id, "vr_test_restart"));
    }

    /** The same, under {@code name}: for tests of one batch that each log a player back in at once, so no two share a name. */
    public static ServerPlayer joinAs(GameTestHelper helper, UUID id, String name) {
        return join(helper, new GameProfile(id, name));
    }

    private static ServerPlayer join(GameTestHelper helper, GameProfile profile) {
        MinecraftServer server = helper.getLevel().getServer();
        CommonListenerCookie cookie = CommonListenerCookie.createInitial(profile, false);
        ServerPlayer player = new ServerPlayer(server, helper.getLevel(), cookie.gameProfile(), cookie.clientInformation());
        Connection connection = new Connection(PacketFlow.SERVERBOUND);
        EmbeddedChannel channel = new EmbeddedChannel(connection);
        // An EmbeddedChannel keeps every outbound message until something reads it, so each packet the server sends a
        // test player (every chunk, every sync) would stay in memory for the whole run; CI ran out of heap that way.
        // Nothing reads them: drop them at the head of the pipeline.
        UUID id = profile.getId();
        channel.pipeline().addFirst("drop_outbound", new io.netty.channel.ChannelOutboundHandlerAdapter() {
            @Override
            public void write(io.netty.channel.ChannelHandlerContext context, Object message, io.netty.channel.ChannelPromise promise) {
                noteSent(id, message);
                io.netty.util.ReferenceCountUtil.release(message);
                promise.setSuccess();
            }
        });
        // The fake connection skips NeoForge's channel negotiation; declare every registered play payload, ours and
        // other mods' (Create sends its own on login). Internal NeoForge API, used only by tests.
        ChannelAttributes.getOrCreateAdHocChannels(connection).addAll(playPayloadIds());
        server.getPlayerList().placeNewPlayer(connection, player, cookie);
        MADE_BY.put(id, helper.testInfo.getTestName());
        // Awakening grants the starter dust. A Dyson tier change checks every online player's milestones, so a player who had
        // not reached it would get dust at a moment set by whichever test changes the tier: that made exact dust checks flaky.
        com.voidreclaimer.replicator.Replicator.store(player,
                com.voidreclaimer.replicator.Replicator.data(player).withUnlocked(com.voidreclaimer.replicator.Milestones.AWAKENING));
        return player;
    }

    /** What a test asked to see of the payloads sent to a test player: see {@link #record}. */
    private record Recording(Set<CustomPacketPayload.Type<?>> types, List<CustomPacketPayload> got) {}

    private static final Map<UUID, Recording> RECORDINGS = new ConcurrentHashMap<>();

    /**
     * From now on, keeps every payload of {@code types} the server sends {@code player}, oldest first, in the list returned, until {@link
     * #stopRecording}. Everything else a test player is sent is still dropped.
     */
    public static List<CustomPacketPayload> record(ServerPlayer player, CustomPacketPayload.Type<?>... types) {
        return record(player.getUUID(), types);
    }

    /** The same for an account that has not joined yet: what it is sent as it logs in ({@link #joinAs}) is kept too. */
    public static List<CustomPacketPayload> record(UUID account, CustomPacketPayload.Type<?>... types) {
        Recording recording = new Recording(Set.of(types), new CopyOnWriteArrayList<>());
        RECORDINGS.put(account, recording);
        return recording.got();
    }

    /** What a test asked to see of the game's own packets sent to a test player: see {@link #recordPackets}. */
    private record PacketRecording(Set<Class<?>> kinds, List<Packet<?>> got) {}

    private static final Map<UUID, PacketRecording> PACKET_RECORDINGS = new ConcurrentHashMap<>();

    /**
     * From now on, keeps every packet of exactly these classes (titles, sounds) the server sends {@code player}, oldest first, in the list returned,
     * until {@link #stopRecording}. A bundle's packets count one by one.
     */
    public static List<Packet<?>> recordPackets(ServerPlayer player, Class<?>... kinds) {
        PacketRecording recording = new PacketRecording(Set.of(kinds), new CopyOnWriteArrayList<>());
        PACKET_RECORDINGS.put(player.getUUID(), recording);
        return recording.got();
    }

    public static void stopRecording(ServerPlayer player) {
        stopRecording(player.getUUID());
    }

    public static void stopRecording(UUID account) {
        RECORDINGS.remove(account);
        PACKET_RECORDINGS.remove(account);
        UPDATE_RECORDINGS.remove(account);
    }

    /** What a test asked to see of the block-entity updates sent to a test player: see {@link #blockEntityUpdates}. */
    private record UpdateRecording(BlockPos pos, List<CompoundTag> got) {}

    private static final Map<UUID, UpdateRecording> UPDATE_RECORDINGS = new ConcurrentHashMap<>();

    /**
     * From now on, keeps the tag of every block-entity update ({@link ClientboundBlockEntityDataPacket}) the server sends {@code player}
     * for the block at {@code pos}, oldest first, in the list returned, until {@link #stopRecording} (test-sent-updates): so a test sees
     * that an update really goes out when the block changes, not only what one would hold ({@code getUpdateTag}). Works beside {@link
     * #record} and {@link #recordPackets}.
     *
     * <p>The server sends a chunk's changes only to players it has sent the chunk, and a test player acknowledges no chunk batch, so every
     * chunk after its first batch would wait to be sent for good. The chunk at {@code pos} is taken off the player's waiting list, as if
     * sent, so it hears the chunk's changes from the next tick on (they go out once a tick, as the chunk ticks). The player must stand
     * within the view distance of {@code pos} (3 chunks on the GameTest server) and the chunk must be loaded; it throws otherwise.
     */
    public static List<CompoundTag> blockEntityUpdates(ServerPlayer player, BlockPos pos) {
        ChunkPos chunk = new ChunkPos(pos);
        if (!player.getChunkTrackingView().contains(chunk.x, chunk.z)) {
            throw new IllegalStateException("test player " + player.getGameProfile().getName() + " at " + player.chunkPosition()
                    + " is too far from chunk " + chunk + " to be sent its updates");
        }
        if (player.serverLevel().getChunkSource().getChunkNow(chunk.x, chunk.z) == null) {
            throw new IllegalStateException("chunk " + chunk + " is not loaded, so it sends no updates");
        }
        if (player.connection.chunkSender.isPending(chunk.toLong())) {
            // Off the waiting list, unsent: a chunk not waiting counts as the player's (ChunkMap.isChunkTracked).
            player.connection.chunkSender.dropChunk(player, chunk);
        }
        UpdateRecording recording = new UpdateRecording(pos.immutable(), new CopyOnWriteArrayList<>());
        UPDATE_RECORDINGS.put(player.getUUID(), recording);
        return recording.got();
    }

    private static void noteSent(UUID player, Object message) {
        Recording recording = RECORDINGS.get(player);
        PacketRecording packets = PACKET_RECORDINGS.get(player);
        UpdateRecording updates = UPDATE_RECORDINGS.get(player);
        if (recording == null && packets == null && updates == null) {
            return;
        }
        if (message instanceof ClientboundBundlePacket bundle) {
            bundle.subPackets().forEach(packet -> noteSent(player, packet));
            return;
        }
        if (recording != null && message instanceof ClientboundCustomPayloadPacket packet && recording.types().contains(packet.payload().type())) {
            recording.got().add(packet.payload());
        }
        if (packets != null && message instanceof Packet<?> packet && packets.kinds().contains(packet.getClass())) {
            packets.got().add(packet);
        }
        if (updates != null && message instanceof ClientboundBlockEntityDataPacket update && update.getPos().equals(updates.pos())) {
            updates.got().add(update.getTag().copy());
        }
    }

    /** For a test about the first moments of a game: the player has not reached Awakening yet. Tests start past it, see {@link #join}. */
    public static void notYetAwake(ServerPlayer player) {
        com.voidreclaimer.replicator.Replicator.store(player,
                com.voidreclaimer.replicator.Replicator.data(player).withoutUnlocked(com.voidreclaimer.replicator.Milestones.AWAKENING));
    }

    @SuppressWarnings("unchecked")
    private static Set<ResourceLocation> playPayloadIds() {
        try {
            Field field = NetworkRegistry.class.getDeclaredField("PAYLOAD_REGISTRATIONS");
            field.setAccessible(true);
            Map<ConnectionProtocol, Map<ResourceLocation, ?>> registrations = (Map<ConnectionProtocol, Map<ResourceLocation, ?>>) field.get(null);
            Set<ResourceLocation> ids = new HashSet<>(registrations.getOrDefault(ConnectionProtocol.PLAY, Map.of()).keySet());
            ids.add(SyncAttachmentsPayload.TYPE.id());
            ids.add(SensorEchoPayload.TYPE.id());
            return ids;
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("Can't read NeoForge payload registrations", e);
        }
    }

    /** A new player can't be hurt for three seconds, and a test doesn't wait that long: runs those ticks of the player's own clock at once. */
    public static void endSpawnProtection(ServerPlayer player) {
        for (int tick = 0; tick < SPAWN_PROTECTION_TICKS; tick++) {
            player.tick();
        }
    }

    /** A survival player floating in deep space at the given position. */
    public static ServerPlayer survivalInDeepSpace(GameTestHelper helper, double x, double y, double z) {
        ServerPlayer player = join(helper);
        player.teleportTo(deepSpace(helper), x, y, z, 0f, 0f);
        // A real client acknowledges the dimension change; until then the player can't be hurt.
        player.hasChangedDimension();
        // Bypass the game mode event so nothing else reacts; the player is already where the test wants it.
        player.gameMode.changeGameModeForPlayer(GameType.SURVIVAL);
        return player;
    }

    /**
     * Answers every teleport the server is waiting for the player to confirm, as a client would, so the next move packet is read. A test
     * player has no client, and the server ignores its moves until then.
     */
    public static void acceptTeleports(ServerPlayer player) {
        ((com.voidreclaimer.mixin.ServerGamePacketListenerImplAccessor) player.connection).void_reclaimer$setAwaitingPosition(null);
    }

    /** Whether the server has pulled the player back since the last {@link #acceptTeleports}: it teleports it and waits for a confirmation. */
    public static boolean pulledBack(ServerPlayer player) {
        return ((com.voidreclaimer.mixin.ServerGamePacketListenerImplAccessor) player.connection).void_reclaimer$awaitingPosition() != null;
    }

    /** A survival player standing in the air over ruined Earth at the given position. */
    public static ServerPlayer survivalOnRuinedEarth(GameTestHelper helper, double x, double y, double z) {
        ServerLevel earth = helper.getLevel().getServer().getLevel(com.voidreclaimer.earth.RuinedEarth.DIMENSION);
        if (earth == null) {
            throw new IllegalStateException("ruined_earth dimension is not loaded");
        }
        ServerPlayer player = join(helper);
        earth.getChunk((int) Math.floor(x) >> 4, (int) Math.floor(z) >> 4);
        player.teleportTo(earth, x, y, z, 0f, 0f);
        player.hasChangedDimension();
        player.gameMode.changeGameModeForPlayer(GameType.SURVIVAL);
        return player;
    }

    /**
     * Installs a module straight onto the body's {@code index}-th mount of {@code kind} (bypassing the inventory and
     * the rules), e.g. a Dust Sensor or a tool.
     */
    public static void installModule(ServerPlayer player, ModuleKind kind, int index, ItemStack module) {
        BodyView view = Bodies.view(player);
        BodyData.Mount mount = view.mounts().stream().filter(m -> m.kind() == kind).toList().get(index);
        Bodies.store(player, view.data().withModule(mount, module));
    }

    /** The first slot holding {@code item}, whatever its components (a starter body's parts are issued), or -1. */
    public static int slotOf(net.minecraft.world.entity.player.Inventory inventory, net.minecraft.world.item.Item item) {
        for (int i = 0; i < inventory.items.size(); i++) {
            if (inventory.items.get(i).is(item)) {
                return i;
            }
        }
        return -1;
    }

    /** The first slot holding {@code item} that {@code which} accepts, or -1. */
    public static int slotOf(net.minecraft.world.entity.player.Inventory inventory, net.minecraft.world.item.Item item,
                      java.util.function.Predicate<net.minecraft.world.item.ItemStack> which) {
        for (int i = 0; i < inventory.items.size(); i++) {
            if (inventory.items.get(i).is(item) && which.test(inventory.items.get(i))) {
                return i;
            }
        }
        return -1;
    }

    public static ServerLevel deepSpace(GameTestHelper helper) {
        ServerLevel level = helper.getLevel().getServer().getLevel(ModDimensions.DEEP_SPACE);
        if (level == null) {
            throw new IllegalStateException("deep_space dimension is not loaded");
        }
        return level;
    }

    public static void remove(ServerPlayer player) {
        stopRecording(player);
        MADE_BY.remove(player.getUUID());
        player.getServer().getPlayerList().remove(player);
    }
}
