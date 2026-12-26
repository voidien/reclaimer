package com.voidreclaimer.gametest;

import com.mojang.authlib.GameProfile;
import com.voidreclaimer.body.Bodies;
import com.voidreclaimer.api.body.ModuleKind;
import com.voidreclaimer.body.BodyData;
import com.voidreclaimer.body.BodyView;
import com.voidreclaimer.space.ModDimensions;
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
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.network.protocol.game.ClientboundBundlePacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameType;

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
        UUID id = profile.getId();
        ServerPlayer player = com.voidreclaimer.debug.FakeConnections.join(helper.getLevel().getServer(), helper.getLevel(), profile,
                message -> noteSent(id, message));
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
     * From now on, keeps every payload of {@code types} the server sends {@code player}, oldest first, in the {@link Recorder} returned,
     * until {@link #stopRecording}. Everything else a test player is sent is still dropped.
     */
    public static Recorder record(ServerPlayer player, CustomPacketPayload.Type<?>... types) {
        return record(player.getUUID(), types);
    }

    /** The same for an account that has not joined yet: what it is sent as it logs in ({@link #joinAs}) is kept too. */
    public static Recorder record(UUID account, CustomPacketPayload.Type<?>... types) {
        Recording recording = new Recording(Set.of(types), new CopyOnWriteArrayList<>());
        RECORDINGS.put(account, recording);
        return new Recorder(recording.got());
    }

    /**
     * The payloads a test player was sent, from {@link #record} (test-recorder). Read what the client holds now with {@link #lastSent}
     * and wait for it with {@link #untilLastSent}, never with "some payload sent matches": a payload goes out at the end of the tick its
     * state changed in, so an early, partial one can match before the whole one is sent, or be followed by one that undoes it
     * (realhud-wait). {@link #all} and {@link #count} read every one of a kind, for a test about the sends themselves; {@link #everySent}
     * is the raw list, every recorded kind in the order sent, for a test about that order.
     */
    public static final class Recorder {
        private final List<CustomPacketPayload> got;

        private Recorder(List<CustomPacketPayload> got) {
            this.got = got;
        }

        /** The last payload of {@code kind} sent, or null before any. */
        @org.jetbrains.annotations.Nullable
        public <T extends CustomPacketPayload> T lastSent(Class<T> kind) {
            for (int i = got.size() - 1; i >= 0; i--) {
                CustomPacketPayload payload = got.get(i);
                if (kind.isInstance(payload)) {
                    return kind.cast(payload);
                }
            }
            return null;
        }

        /**
         * A wait for {@code helper.startSequence().thenWaitUntil(...)} (ci-wait-helper): it holds until the LAST payload of {@code kind}
         * sent passes {@code test}, and fails the test outright, naming {@code what} and the last one sent, once {@code timeoutTicks} have
         * passed since its first try. One wait each: it counts its ticks from its own first try.
         */
        public <T extends CustomPacketPayload> LastSentWait<T> untilLastSent(GameTestHelper helper, Class<T> kind, int timeoutTicks,
                String what, java.util.function.Predicate<? super T> test) {
            return new LastSentWait<>(helper, this, kind, timeoutTicks, what, test);
        }

        /** Every payload of {@code kind} sent so far, oldest first: a copy, which later sends do not change. */
        public <T extends CustomPacketPayload> List<T> all(Class<T> kind) {
            return got.stream().filter(kind::isInstance).map(kind::cast).toList();
        }

        /** How many payloads of {@code kind} were sent so far. */
        public int count(Class<?> kind) {
            return (int) got.stream().filter(kind::isInstance).count();
        }

        /**
         * Every payload recorded so far, of every kind asked for, in the order sent: the live list, which grows as more are sent. For a test
         * about the order of sends or the sends themselves; what the client holds is {@link #lastSent}.
         */
        public List<CustomPacketPayload> everySent() {
            return got;
        }

        /** Forgets what was sent so far; what is sent from now on is still kept. */
        public void clear() {
            got.clear();
        }

        @Override
        public String toString() {
            return got.toString();
        }
    }

    /** See {@link Recorder#untilLastSent}. */
    public static final class LastSentWait<T extends CustomPacketPayload> implements Runnable {
        private final GameTestHelper helper;
        private final Recorder got;
        private final Class<T> kind;
        private final int timeoutTicks;
        private final String what;
        private final java.util.function.Predicate<? super T> test;
        private long firstTry = -1;
        private boolean gaveUp;

        private LastSentWait(GameTestHelper helper, Recorder got, Class<T> kind, int timeoutTicks, String what,
                java.util.function.Predicate<? super T> test) {
            this.helper = helper;
            this.got = got;
            this.kind = kind;
            this.timeoutTicks = timeoutTicks;
            this.what = what;
            this.test = test;
        }

        /**
         * One try at game tick {@code tick}: null once the last payload passes, else why not; from {@code timeoutTicks} after the first
         * try on, {@link #gaveUp()} is true. {@link #run} calls it with the test's tick; a test of the wait itself calls it with its own.
         */
        @org.jetbrains.annotations.Nullable
        public String check(long tick) {
            if (firstTry < 0) {
                firstTry = tick;
            }
            T last = got.lastSent(kind);
            if (last != null && test.test(last)) {
                return null;
            }
            long waited = tick - firstTry;
            gaveUp = waited >= timeoutTicks;
            int sent = got.count(kind);
            return what + ": the last of " + sent + " " + kind.getSimpleName() + " sent is " + (last == null ? "none" : last)
                    + (gaveUp ? ", still after " + waited + " ticks (the wait gives up at " + timeoutTicks + ")" : "");
        }

        /** Whether the last try came {@code timeoutTicks} or more after the first with no match. */
        public boolean gaveUp() {
            return gaveUp;
        }

        @Override
        public void run() {
            String why = check(helper.getTick());
            if (why == null) {
                return;
            }
            net.minecraft.gametest.framework.GameTestAssertException failure = new net.minecraft.gametest.framework.GameTestAssertException(why);
            if (gaveUp) {
                // A sequence's wait only retries on a thrown assert, until the test's own timeout: fail the test itself, now, with this.
                helper.testInfo.fail(failure);
            }
            throw failure;
        }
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

    private static final Map<UUID, java.util.function.Consumer<CustomPacketPayload>> PAYLOAD_LISTENERS = new ConcurrentHashMap<>();

    /** Hands {@code listener} every payload {@code player} is sent, beside any {@link #record}ing, until it leaves: for {@link HeldKeys}, one a player. */
    static void onPayload(ServerPlayer player, java.util.function.Consumer<CustomPacketPayload> listener) {
        PAYLOAD_LISTENERS.put(player.getUUID(), listener);
    }

    private static void noteSent(UUID player, Object message) {
        var listener = PAYLOAD_LISTENERS.get(player);
        Recording recording = RECORDINGS.get(player);
        PacketRecording packets = PACKET_RECORDINGS.get(player);
        UpdateRecording updates = UPDATE_RECORDINGS.get(player);
        if (listener == null && recording == null && packets == null && updates == null) {
            return;
        }
        if (message instanceof ClientboundBundlePacket bundle) {
            bundle.subPackets().forEach(packet -> noteSent(player, packet));
            return;
        }
        if (listener != null && message instanceof ClientboundCustomPayloadPacket packet) {
            listener.accept(packet.payload());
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

    /**
     * One tick of the player's client as a real one sends it: it accepts the teleport the server waits for (a real client does once the packet
     * has reached it, a second or so after a login), as the server's own handler takes it, then a riding one sends its look, which also moves
     * its chunks to where the server has it. A test player has no client, so the server never hears a late accept without this.
     */
    public static void clientTick(ServerPlayer player) {
        var listener = (com.voidreclaimer.mixin.ServerGamePacketListenerImplAccessor) player.connection;
        if (listener.void_reclaimer$awaitingPosition() != null) {
            player.connection.handleAcceptTeleportPacket(
                    new net.minecraft.network.protocol.game.ServerboundAcceptTeleportationPacket(listener.void_reclaimer$awaitingTeleport()));
        }
        if (player.isPassenger()) {
            player.connection.handleMovePlayer(new net.minecraft.network.protocol.game.ServerboundMovePlayerPacket.Rot(player.getYRot(), player.getXRot(), false));
        }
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
        PAYLOAD_LISTENERS.remove(player.getUUID());
        player.getServer().getPlayerList().remove(player);
    }

    /**
     * Takes a test player off the server as a real disconnect does, through its connection's {@code onDisconnect} with {@code reason} (a
     * kick's, a time out's): what reads the reason there sees it, then the player leaves the list as {@link #remove} leaves it.
     */
    public static void disconnect(ServerPlayer player, net.minecraft.network.chat.Component reason) {
        stopRecording(player);
        MADE_BY.remove(player.getUUID());
        PAYLOAD_LISTENERS.remove(player.getUUID());
        player.connection.onDisconnect(new net.minecraft.network.DisconnectionDetails(reason));
    }

    /**
     * Breaks the main body waiting in {@code player}'s link as {@code link break-home} does ({@link com.voidreclaimer.debug.HomeBreak}):
     * it can't be read until {@link #mendHome}. Fails the test if the command refuses (no link, already broken). Gives back the broken
     * tag, for a test that checks it is kept as it was (n1121b-homebreak-helper: the hop tests broke it by hand, each its own way).
     */
    public static CompoundTag breakHome(GameTestHelper helper, ServerPlayer player) {
        helper.assertTrue(com.voidreclaimer.debug.HomeBreak.breakHome(homeSource(player), player) == 1, "break-home refused");
        return player.getData(com.voidreclaimer.registry.ModAttachments.LINK).link().orElseThrow().home().copy();
    }

    /** Mends what {@link #breakHome} broke, as {@code link mend-home} does; fails the test unless the main body can be read again. */
    public static void mendHome(GameTestHelper helper, ServerPlayer player) {
        helper.assertTrue(com.voidreclaimer.debug.HomeBreak.mendHome(homeSource(player), player) == 1, "mend-home refused");
    }

    private static net.minecraft.commands.CommandSourceStack homeSource(ServerPlayer player) {
        return player.createCommandSourceStack().withPermission(4).withSuppressedOutput();
    }
}
