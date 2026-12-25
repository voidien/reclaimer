package com.voidreclaimer.gametest.body;

import com.simibubi.create.AllBlocks;
import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.body.WakerStats;
import com.voidreclaimer.body.Bodies;
import com.voidreclaimer.body.BuiltinBodies;
import com.voidreclaimer.body.Modules;
import com.voidreclaimer.body.ToolModules;
import com.voidreclaimer.body.waker.WakerRules;
import com.voidreclaimer.body.waker.Wakers;
import com.voidreclaimer.earth.RuinedEarth;
import com.voidreclaimer.energy.EnergyData;
import com.voidreclaimer.gametest.GameTestFilter;
import com.voidreclaimer.gametest.RestartTests;
import com.voidreclaimer.gametest.TestEventListeners;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.nanite.GhostPrint;
import com.voidreclaimer.network.WreckWordsPayload;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.registry.ModDataComponents;
import com.voidreclaimer.registry.ModItems;
import com.voidreclaimer.relic.Archive;
import com.voidreclaimer.relic.Archives;
import com.voidreclaimer.relic.RelicField;
import com.voidreclaimer.relic.Relics;
import com.voidreclaimer.relic.WokenLights;
import com.voidreclaimer.relic.WreckDoorBlock;
import com.voidreclaimer.relic.WreckLights;
import com.voidreclaimer.relic.WreckWake;
import com.voidreclaimer.relic.WreckWords;
import com.voidreclaimer.relic.WrecksAwake;
import com.voidreclaimer.replicator.Milestones;
import com.voidreclaimer.space.ModDimensions;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.RegistryAccess;
import net.minecraft.gametest.framework.AfterBatch;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientboundSystemChatPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The Waker, the Diver's second pack (waker-pack): five seconds and 40 energy at a wreck wake it, once; anything that stops it costs only what
 * it drew; and what wakes with the wreck, its lights in every chunk, its door and a line of its story, from words that are there already.
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class WakerGameTests {
    private static final int X = 1_738_000;
    private static final int WAKE_Z = 100_000;
    private static final int STOP_Z = 200_000;
    private static final int ADDON_Z = 300_000;
    private static final int UNMADE_Z = 400_000;
    private static final int RELOAD_Z = 500_000;
    private static final int RESTART_Z = 600_000;
    private static final String SAYS = "message.void_reclaimer.waker.";
    private static final int CHARGE = 100;
    /** Half a tick's price: a cost is told apart from one a tick longer. */
    private static final float NEAR = 0.2f;

    private WakerGameTests() {}

    /** A wreck of a level's own field, and the lights waking it hangs. */
    private record Wreck(RelicField.Spot spot, Relics.Entry entry, List<Relics.Placed> blocks, List<WreckLights.Light> lights) {
        List<WreckLights.Light> lightsIn(ChunkPos chunk) {
            return lights.stream().filter(light -> new ChunkPos(light.at()).equals(chunk)).toList();
        }

        /** One of those lights that has no other near it and is not by the door, or null: what holds it can be taken away and nothing else changes. */
        WreckLights.Light lonely(ChunkPos chunk) {
            return lightsIn(chunk).stream().filter(light -> light.at().distManhattan(door()) > 4
                    && lights.stream().allMatch(other -> other == light || other.at().distManhattan(light.at()) > 2)).findFirst().orElse(null);
        }

        /** The lower block of its locked room's door, or null. */
        BlockPos door() {
            return blocks.stream().filter(block -> block.state().is(ModBlocks.WRECK_DOOR.get())).map(Relics.Placed::at)
                    .min(Comparator.comparingInt(BlockPos::getY)).orElse(null);
        }

        /** How far the middle of {@code player}'s body is from its nearest block. */
        double distance(ServerPlayer player) {
            var middle = player.getBoundingBox().getCenter();
            return Math.sqrt(blocks.stream().filter(block -> !block.state().isAir()).mapToDouble(block -> WakerRules.distanceSqr(middle, block.at())).min().orElseThrow());
        }

        String told(String what, ServerPlayer player) {
            return what + " " + player.getUUID() + " " + entry.id() + " " + spot.at();
        }
    }

    private static Wreck find(ServerLevel level, int x, int z, int range, Predicate<Wreck> wanted) {
        RelicField field = Relics.fieldOf(level);
        for (RelicField.Spot spot : field.near(x, z, range)) {
            Relics.Entry entry = Relics.designOf(spot, field.distance(spot.at()), Relics.designs(level));
            if (entry != null) {
                Wreck wreck = new Wreck(spot, entry, Relics.blocks(level.getServer(), spot, entry), WokenLights.of(level, spot, entry));
                if (wanted.test(wreck)) {
                    return wreck;
                }
            }
        }
        throw new GameTestAssertException("no such wreck near " + x + " " + z);
    }

    /** What each test found by its z, for its batch's end: looked for again there, a wreck not found would take the server down. */
    private static final Map<Integer, Wreck> FOUND = new HashMap<>();

    /** A dark wreck with a locked room, and lights to come in the chunk of its door. */
    private static Wreck withARoom(ServerLevel space, int z) {
        Wreck found = find(space, X, z, 45_000, wreck -> wreck.door() != null && wreck.lightsIn(new ChunkPos(wreck.door())).size() >= 2
                && wreck.lonely(new ChunkPos(wreck.door())) != null);
        FOUND.put(z, found);
        return found;
    }

    private static void asleep(ServerLevel level, Wreck wreck) {
        WrecksAwake awake = level.getData(ModAttachments.WRECKS_AWAKE);
        List<Long> regions = new ArrayList<>(awake.regions());
        regions.removeAll(WrecksAwake.NONE.with(wreck.spot().regionX(), wreck.spot().regionZ()).regions());
        level.setData(ModAttachments.WRECKS_AWAKE, new WrecksAwake(regions, awake.unread()));
    }

    private static void letGo(ServerLevel any, int z) {
        ServerLevel space = any.getServer().getLevel(ModDimensions.DEEP_SPACE);
        Wreck wreck = FOUND.remove(z);
        if (wreck == null) {
            return;
        }
        ChunkPos chunk = new ChunkPos(wreck.door());
        space.setChunkForced(chunk.x, chunk.z, false);
        asleep(space, wreck);
    }

    private static boolean isLight(ServerLevel level, WreckLights.Light light) {
        return level.getBlockState(light.at()).is(Relics.lightBlock(light.kind()));
    }

    /** Every one of {@code lights} hangs; one whose cell something else is in counts, but not all of them. */
    private static void assertLit(GameTestHelper helper, ServerLevel level, List<WreckLights.Light> lights) {
        int hung = 0;
        for (WreckLights.Light light : lights) {
            BlockState state = level.getBlockState(light.at());
            helper.assertTrue(!state.isAir(), "no light at " + light.at());
            hung += isLight(level, light) ? 1 : 0;
        }
        helper.assertTrue(hung > 0, "none of " + lights + " hangs");
    }

    private static void assertDark(GameTestHelper helper, ServerLevel level, List<WreckLights.Light> lights) {
        lights.forEach(light -> helper.assertTrue(!isLight(level, light), "a light at " + light.at() + " of a wreck that sleeps"));
    }

    /** A Diver with a Waker before a wreck, whose ticks the test gives it. */
    private static final class Rig {
        final GameTestHelper helper;
        final ServerPlayer player;
        final ServerLevel level;
        final List<Packet<?>> said;

        Rig(GameTestHelper helper, ServerPlayer player) {
            this.helper = helper;
            this.player = player;
            this.level = player.serverLevel();
            player.getInventory().clearContent();
            pack(new ItemStack(ModItems.WAKER_PACK.get()));
            said = TestPlayers.recordPackets(player, ClientboundSystemChatPacket.class);
        }

        void pack(ItemStack pack) {
            Bodies.store(player, Bodies.preset(BuiltinBodies.DIVER).withSection("pack", pack));
        }

        void charge(float energy) {
            float capacity = player.getData(ModAttachments.ENERGY).capacity();
            helper.assertTrue(energy < capacity, "a Diver holds " + capacity);
            player.setData(ModAttachments.ENERGY, new EnergyData(energy, capacity, energy <= 0f));
        }

        void ticks(int ticks) {
            for (int tick = 0; tick < ticks; tick++) {
                player.doTick();
            }
        }

        /** What {@code ticks} ticks cost, its body's own running aside. */
        float cost(int ticks) {
            float from = energy();
            ticks(ticks);
            return from - energy() - idle * ticks;
        }

        float energy() {
            return player.getData(ModAttachments.ENERGY).energy();
        }

        private float idle;

        /** Finds what its body takes or gains in a tick where it is. */
        void settle() {
            charge(60f);
            ticks(20);
            float from = energy();
            ticks(20);
            idle = (from - energy()) / 20f;
        }

        boolean charging() {
            return player.getData(ModAttachments.WAKER_CHARGE).charging();
        }

        /** The Waker's lines said since the last call, by the last word of their keys. */
        List<String> heard() {
            List<String> keys = saying();
            said.clear();
            return keys;
        }

        /** The same, forgetting none: a message of an assertion is made up whether it fails or not. */
        List<String> saying() {
            return said.stream().map(ClientboundSystemChatPacket.class::cast).filter(ClientboundSystemChatPacket::overlay)
                    .map(packet -> packet.content().getContents() instanceof TranslatableContents text ? text.getKey() : "")
                    .filter(key -> key.startsWith(SAYS)).map(key -> key.substring(SAYS.length())).toList();
        }

        void end() {
            TestPlayers.stopRecording(player);
            if (!player.isRemoved()) {
                TestPlayers.remove(player);
            }
        }
    }

    private static Rig before(GameTestHelper helper, Wreck wreck) {
        BlockPos door = wreck.door();
        BlockPos at = door.relative(wreck.blocks().stream().filter(block -> block.at().equals(door)).findFirst().orElseThrow().state().getValue(WreckDoorBlock.FACING));
        return new Rig(helper, TestPlayers.survivalInDeepSpace(helper, at.getX() + 0.5, at.getY(), at.getZ() + 0.5));
    }

    /**
     * Held for a hundred ticks, not for ninety-nine: 40 energy, and the wreck is awake, its door open, its lights on, but for one whose wall was
     * salvaged, and one text of its story sent. Held again it says so and costs nothing.
     */
    @GameTest(template = "empty", timeoutTicks = 900, batch = "waker_wake")
    public static void aFullChargeWakesTheWreckOnce(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        Wreck wreck = withARoom(space, WAKE_Z);
        asleep(space, wreck);
        ChunkPos chunk = new ChunkPos(wreck.door());
        space.setChunkForced(chunk.x, chunk.z, true);
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(space.shouldTickBlocksAt(chunk.toLong()), "the chunk does not tick yet"))
                .thenIdle(20)
                .thenExecute(() -> {
                    Rig rig = before(helper, wreck);
                    var words = TestPlayers.record(rig.player, WreckWordsPayload.TYPE);
                    try {
                        rig.settle();
                        rig.charge(60f);
                        assertDark(helper, space, wreck.lightsIn(chunk));
                        WreckLights.Light loose = wreck.lonely(chunk);
                        for (Direction side : Direction.values()) {
                            space.setBlock(loose.at().relative(side), Blocks.AIR.defaultBlockState(), 2);
                        }
                        Wakers.hold(rig.player, true);
                        float cost = rig.cost(CHARGE - 1);
                        helper.assertTrue(rig.charging() && !WreckWake.awake(space, wreck.spot().at()), "after 99 ticks it charges: " + rig.charging());
                        cost += rig.cost(1);
                        helper.assertTrue(WreckWake.awake(space, wreck.spot().at()) && !rig.charging(), "a full charge woke nothing, and it said " + rig.saying());
                        helper.assertTrue(Math.abs(cost - 40f) < NEAR, "it cost " + cost);
                        helper.assertTrue(space.getBlockState(wreck.door()).getValue(WreckDoorBlock.OPEN), "its door is shut");
                        assertLit(helper, space, wreck.lightsIn(chunk).stream().filter(light -> light != loose).toList());
                        helper.assertTrue(space.getBlockState(loose.at()).isAir(), "a light hangs on nothing at " + loose.at());
                        List<String> said = rig.heard();
                        helper.assertTrue(said.equals(List.of("woken")), "it said " + said);
                        helper.assertTrue(words.count(WreckWordsPayload.class) == 1
                                && words.lastSent(WreckWordsPayload.class).words().equals(WreckWords.of(space, wreck.spot(), wreck.entry())), "it was sent " + words);

                        helper.assertTrue(Math.abs(rig.cost(50)) < NEAR, "the key still held goes on costing");
                        Wakers.hold(rig.player, false);
                        Wakers.hold(rig.player, true);
                        helper.assertTrue(Math.abs(rig.cost(CHARGE)) < NEAR, "a wreck that is awake costs energy");
                        helper.assertTrue(rig.heard().equals(List.of("awake")), "it is not told that the wreck is awake");
                        helper.assertTrue(words.count(WreckWordsPayload.class) == 1, "the line came twice");
                        List<String> told = TestEventListeners.WAKER_CHARGES.stream().filter(line -> line.contains(rig.player.getUUID().toString())).toList();
                        helper.assertTrue(told.equals(List.of(wreck.told("start", rig.player), wreck.told("end", rig.player) + " true")), "listeners were told " + told);
                    } finally {
                        rig.end();
                    }
                })
                .thenSucceed();
    }

    @AfterBatch(batch = "waker_wake")
    public static void afterWake(ServerLevel level) {
        letGo(level, WAKE_Z);
    }

    /** What stops a charge, what it says, and whether the energy is left as it was to be counted. */
    private record Stop(String what, List<String> says, Runnable cause, Runnable undo) {}

    /**
     * Thirty ticks in, each thing that stops a charge: 12 energy are gone and no more, the line for it comes once, and the key held on does
     * nothing until it is pressed again. No charge goes on from where another stopped. With the same thing wrong from the start nothing is drawn.
     */
    @GameTest(template = "empty", timeoutTicks = 900, batch = "waker_stops")
    public static void whateverStopsItCostsOnlyWhatWasDrawn(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        Wreck wreck = withARoom(space, STOP_Z);
        asleep(space, wreck);
        ChunkPos chunk = new ChunkPos(wreck.door());
        space.setChunkForced(chunk.x, chunk.z, true);
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(space.shouldTickBlocksAt(chunk.toLong()), "the chunk does not tick yet"))
                .thenIdle(20)
                .thenExecute(() -> {
                    Rig rig = before(helper, wreck);
                    ServerPlayer player = rig.player;
                    try {
                        rig.settle();
                        var at = player.position();
                        List<Stop> stops = List.of(
                                new Stop("the hand full", List.of("hand_full"), () -> player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.STONE)),
                                        () -> player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY)),
                                new Stop("the other hand full", List.of("hand_full"), () -> player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.STONE)),
                                        () -> player.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY)),
                                new Stop("moved off", List.of("too_far"), () -> player.setPos(at.x, at.y + 120, at.z), () -> player.setPos(at)),
                                new Stop("the pack off", List.of(), () -> rig.pack(ItemStack.EMPTY), () -> rig.pack(new ItemStack(ModItems.WAKER_PACK.get()))),
                                new Stop("a spectator", List.of(), () -> player.setGameMode(GameType.SPECTATOR), () -> player.setGameMode(GameType.SURVIVAL)),
                                new Stop("dead", List.of(), () -> player.setHealth(0f), () -> {
                                    player.setHealth(player.getMaxHealth());
                                    player.deathTime = 0;
                                }),
                                new Stop("let go", List.of(), () -> Wakers.hold(player, false), () -> {}));
                        for (Stop stop : stops) {
                            rig.charge(60f);
                            Wakers.hold(player, true);
                            float cost = rig.cost(30);
                            helper.assertTrue(rig.charging() && Math.abs(cost - 12f) < NEAR, stop.what() + ": before it, it charges: " + rig.charging() + ", at " + cost + ", and said " + rig.saying());
                            stop.cause().run();
                            rig.ticks(1);
                            helper.assertTrue(!rig.charging(), stop.what() + " did not stop it");
                            helper.assertTrue(rig.heard().equals(stop.says()), stop.what() + " has another line");
                            stop.undo().run();
                            rig.ticks(20);
                            helper.assertTrue(!rig.charging() && Math.abs(rig.cost(80)) < NEAR && rig.heard().isEmpty(), stop.what() + ": it went on by itself");
                            Wakers.hold(player, false);

                            if (!stop.what().equals("let go")) {
                                stop.cause().run();
                                Wakers.hold(player, true);
                                rig.ticks(1);
                                helper.assertTrue(rig.heard().equals(stop.says().equals(List.of("too_far")) ? List.of("no_wreck") : stop.says()) && !rig.charging(), stop.what() + " from the start has another line");
                                stop.undo().run();
                                Wakers.hold(player, false);
                            }
                        }
                        // Dry in the middle: 4 energy are ten ticks of it.
                        rig.charge(4.1f + 11 * Math.max(0f, rig.idle));
                        Wakers.hold(player, true);
                        rig.ticks(5);
                        helper.assertTrue(rig.charging(), "it does not charge on its last energy: " + rig.saying());
                        rig.ticks(CHARGE);
                        helper.assertTrue(!rig.charging() && rig.heard().equals(List.of("no_power")), "running dry has another line");
                        Wakers.hold(player, false);
                        helper.assertTrue(!WreckWake.awake(space, wreck.spot().at()), "charges cut short woke it");

                        // Woken by something else while it charges: the pack has nothing left to do and no words of its own.
                        rig.charge(60f);
                        Wakers.hold(player, true);
                        rig.ticks(30);
                        WreckWake.wake(space, wreck.spot().at());
                        helper.assertTrue(Math.abs(rig.cost(CHARGE)) < NEAR && rig.heard().equals(List.of("awake")), "it charges a wreck something else woke");
                        List<String> told = TestEventListeners.WAKER_CHARGES.stream().filter(line -> line.contains(player.getUUID().toString())).toList();
                        helper.assertTrue(told.size() == 2 * (stops.size() + 2) && told.stream().noneMatch(line -> line.endsWith("true")), "listeners were told " + told);
                        helper.assertTrue(told.stream().filter(line -> line.startsWith("start")).count() == stops.size() + 2, "a charge has no end");
                    } finally {
                        rig.end();
                    }
                })
                .thenSucceed();
    }

    @AfterBatch(batch = "waker_stops")
    public static void afterStops(ServerLevel level) {
        letGo(level, STOP_Z);
    }

    /** A listener that says no keeps the wreck asleep for nothing; any section with the component is a Waker, by its own numbers. */
    @GameTest(template = "empty", timeoutTicks = 900, batch = "waker_addon")
    public static void anAddonRefusesAChargeOrMakesItsOwnWaker(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        Wreck wreck = withARoom(space, ADDON_Z);
        asleep(space, wreck);
        ChunkPos chunk = new ChunkPos(wreck.door());
        space.setChunkForced(chunk.x, chunk.z, true);
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(space.shouldTickBlocksAt(chunk.toLong()), "the chunk does not tick yet"))
                .thenIdle(20)
                .thenExecute(() -> {
                    Rig rig = before(helper, wreck);
                    try {
                        rig.settle();
                        rig.charge(60f);
                        rig.player.addTag(TestEventListeners.NO_WAKER);
                        Wakers.hold(rig.player, true);
                        helper.assertTrue(Math.abs(rig.cost(CHARGE)) < NEAR && !WreckWake.awake(space, wreck.spot().at()) && rig.heard().isEmpty(), "a refused charge went on");
                        Wakers.hold(rig.player, false);
                        rig.player.removeTag(TestEventListeners.NO_WAKER);

                        // Another section made a Waker, twice as dear and five times as fast, that must all but touch the wreck.
                        ItemStack own = new ItemStack(ModItems.RUNNER_PACK.get());
                        own.set(ModDataComponents.WAKER.get(), new WakerStats(16f, 1f, 3f));
                        rig.pack(own);
                        var at = rig.player.position();
                        BlockPos top = wreck.blocks().stream().filter(block -> !block.state().isAir() && new ChunkPos(block.at()).equals(chunk)).map(Relics.Placed::at)
                                .max(Comparator.comparingInt(BlockPos::getY)).orElseThrow();
                        double up = 1.0;
                        do {
                            rig.player.setPos(top.getX() + 0.5, top.getY() + up, top.getZ() + 0.5);
                            up += 0.5;
                        } while (wreck.distance(rig.player) < 4.0);
                        helper.assertTrue(wreck.distance(rig.player) < 5.0, "it stands " + wreck.distance(rig.player) + " blocks off");
                        Wakers.hold(rig.player, true);
                        rig.ticks(1);
                        helper.assertTrue(rig.heard().equals(List.of("no_wreck")), "it reaches further than its own 3 blocks");
                        Wakers.hold(rig.player, false);
                        rig.player.setPos(at);
                        Wakers.hold(rig.player, true);
                        float cost = rig.cost(20);
                        helper.assertTrue(WreckWake.awake(space, wreck.spot().at()) && Math.abs(cost - 16f) < 2 * NEAR, "its own numbers gave " + cost + ", and " + rig.saying());

                        // Who leaves in the middle of a charge ends it.
                        asleep(space, wreck);
                        rig.charge(60f);
                        Wakers.hold(rig.player, false);
                        Wakers.hold(rig.player, true);
                        rig.ticks(5);
                        helper.assertTrue(rig.charging(), "it does not charge again: " + rig.saying());
                        TestEventListeners.WAKER_CHARGES.clear();
                        TestPlayers.remove(rig.player);
                        helper.assertTrue(TestEventListeners.WAKER_CHARGES.equals(List.of(wreck.told("end", rig.player) + " false")), "leaving told " + TestEventListeners.WAKER_CHARGES);
                    } finally {
                        rig.end();
                    }
                })
                .thenSucceed();
    }

    @AfterBatch(batch = "waker_addon")
    public static void afterAddon(ServerLevel level) {
        letGo(level, ADDON_Z);
    }

    /** A wreck woken before anyone made its chunks: waking loads none, and each has its lights as it comes. */
    @GameTest(template = "empty", timeoutTicks = 900, batch = "waker_unmade")
    public static void lightsComeOnInAChunkNotMadeYet(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        Wreck wreck = withARoom(space, UNMADE_Z);
        asleep(space, wreck);
        ChunkPos chunk = new ChunkPos(wreck.door());
        helper.assertTrue(space.getChunkSource().getChunkNow(chunk.x, chunk.z) == null, "its chunk is loaded already");
        helper.assertTrue(WreckWake.wake(space, wreck.spot().at()).first(), "it was awake");
        helper.assertTrue(space.getChunkSource().getChunkNow(chunk.x, chunk.z) == null, "waking it loaded its chunk");
        ChunkPos plain = ChunkPos.rangeClosed(new ChunkPos(wreck.spot().at()), 5).filter(one -> wreck.lightsIn(one).isEmpty()).findFirst().orElseThrow();
        space.setChunkForced(chunk.x, chunk.z, true);
        space.setChunkForced(plain.x, plain.z, true);
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(space.shouldTickBlocksAt(chunk.toLong()) && space.shouldTickBlocksAt(plain.toLong()), "the chunks do not tick yet"))
                .thenWaitUntil(() -> assertLit(helper, space, wreck.lightsIn(chunk)))
                .thenIdle(5)
                .thenExecute(() -> {
                    space.setChunkForced(plain.x, plain.z, false);
                    helper.assertTrue(space.getChunk(chunk.x, chunk.z).hasData(ModAttachments.WOKEN_LIGHTS_HUNG), "a chunk with its lights hung has no mark");
                    helper.assertTrue(!space.getChunk(plain.x, plain.z).hasData(ModAttachments.WOKEN_LIGHTS_HUNG), "a chunk with none of its lights has the mark, to be saved");
                })
                .thenSucceed();
    }

    @AfterBatch(batch = "waker_unmade")
    public static void afterUnmade(ServerLevel level) {
        letGo(level, UNMADE_Z);
    }

    /** A chunk saved dark has its lights when it loads after the waking, and one taken down then stays down through the next load. */
    @GameTest(template = "empty", timeoutTicks = 1800, batch = "waker_reload")
    public static void lightsComeOnceInAChunkThatLoadsAgain(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        Wreck wreck = withARoom(space, RELOAD_Z);
        asleep(space, wreck);
        ChunkPos chunk = new ChunkPos(wreck.door());
        List<WreckLights.Light> lights = wreck.lightsIn(chunk);
        List<ChunkPos> released = new ArrayList<>();
        List<BlockPos> down = new ArrayList<>();
        Runnable unload = () -> {
            released.clear();
            for (long forced : space.getForcedChunks().toLongArray()) {
                ChunkPos one = new ChunkPos(forced);
                if (one.getChessboardDistance(chunk) <= RestartTests.RELEASE_RADIUS) {
                    released.add(one);
                    GameTestFilter.keepSaving(forced);
                    space.setChunkForced(one.x, one.z, false);
                }
            }
        };
        Runnable load = () -> released.forEach(one -> space.setChunkForced(one.x, one.z, true));
        Runnable ticks = () -> helper.assertTrue(space.shouldTickBlocksAt(chunk.toLong()), "the chunk does not tick yet");
        Runnable gone = () -> helper.assertTrue(RestartTests.unloaded(space, chunk), "chunk " + chunk + " has not unloaded: " + RestartTests.heldBy(space, chunk));
        space.setChunkForced(chunk.x, chunk.z, true);
        helper.startSequence()
                .thenWaitUntil(ticks)
                .thenIdle(20)
                .thenExecute(() -> {
                    // The test world is kept between runs: the last one saved this chunk with its lights.
                    space.getChunk(chunk.x, chunk.z).removeData(ModAttachments.WOKEN_LIGHTS_HUNG);
                    lights.stream().filter(light -> isLight(space, light)).forEach(light -> space.setBlock(light.at(), Blocks.AIR.defaultBlockState(), 2));
                    space.getChunk(chunk.x, chunk.z).setUnsaved(true);
                    unload.run();
                })
                .thenWaitUntil(gone)
                .thenExecute(() -> {
                    WreckWake.wake(space, wreck.spot().at());
                    helper.assertTrue(RestartTests.unloaded(space, chunk), "waking it loaded its chunk");
                    load.run();
                })
                .thenWaitUntil(ticks)
                .thenWaitUntil(() -> assertLit(helper, space, lights))
                .thenExecute(() -> {
                    BlockPos first = lights.stream().filter(light -> isLight(space, light)).findFirst().orElseThrow().at();
                    down.add(first);
                    space.setBlock(first, Blocks.AIR.defaultBlockState(), 2);
                    WreckWake.wake(space, wreck.spot().at());
                    helper.assertTrue(space.getBlockState(first).isAir(), "waking it again hung the light again");
                    unload.run();
                })
                .thenWaitUntil(gone)
                .thenExecute(load)
                .thenWaitUntil(ticks)
                .thenIdle(40)
                .thenExecute(() -> {
                    helper.assertTrue(space.getBlockState(down.getFirst()).isAir(), "a light taken down is back");
                    assertLit(helper, space, lights.stream().filter(light -> !light.at().equals(down.getFirst())).toList());
                })
                .thenSucceed();
    }

    @AfterBatch(batch = "waker_reload")
    public static void afterReload(ServerLevel level) {
        letGo(level, RELOAD_Z);
    }

    /**
     * Where the lights go, over many wrecks: in an empty cell beside a block, never in the locked room and never in the way of its door; and a
     * wreck that kept its own lights gets no more.
     */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void lightsKeepOutOfTheRoomAndItsDoorway(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        MinecraftServer server = space.getServer();
        Relics.Entry ark = Relics.designs(space).stream().filter(entry -> entry.id().equals(VoidReclaimer.id("ark"))).findFirst().orElseThrow();
        int rooms = 0;
        for (int seed = 1; seed <= 30; seed++) {
            RelicField.Spot spot = new RelicField.Spot(0, 0, new BlockPos(500 + seed, 200, 500), seed * 104_729L, seed);
            List<Relics.Placed> blocks = Relics.build(server, spot, ark);
            Set<BlockPos> solid = new HashSet<>();
            Set<BlockPos> taken = new HashSet<>();
            Set<BlockPos> doorway = new HashSet<>();
            for (Relics.Placed block : blocks) {
                taken.add(block.at());
                if (!block.state().isAir()) {
                    solid.add(block.at());
                }
                if (block.state().is(ModBlocks.WRECK_DOOR.get())) {
                    doorway.add(block.at().relative(block.state().getValue(WreckDoorBlock.FACING)));
                }
            }
            if (!doorway.isEmpty() && rooms++ == 0) {
                // One wreck, many seeds: a doorway is two cells of hundreds, and few seeds would ever pick them.
                for (long other = 1; other <= 1_000; other++) {
                    for (WreckLights.Light light : WokenLights.place(other, blocks)) {
                        helper.assertTrue(!doorway.contains(light.at()), "a light before the door at " + light.at() + " with seed " + other);
                    }
                }
            }
            List<WreckLights.Light> lights = WokenLights.place(spot.seed(), blocks);
            helper.assertTrue(!lights.isEmpty(), "the ark of seed " + seed + " has no place for a light");
            for (WreckLights.Light light : lights) {
                helper.assertTrue(!taken.contains(light.at()), "a light in the wreck's own block or room at " + light.at());
                helper.assertTrue(java.util.Arrays.stream(Direction.values()).anyMatch(side -> solid.contains(light.at().relative(side))), "a light on nothing at " + light.at());
            }
            boolean kept = WreckLights.lit(spot.seed(), Config.RELIC_LIT_SHARE.get());
            helper.assertTrue(WokenLights.of(space, spot, ark).equals(kept ? List.of() : lights), "seed " + seed + ", which kept its lights: " + kept + ", gets others");
        }
        helper.assertTrue(rooms > 0, "no ark has a room: this tests nothing");
        helper.succeed();
    }

    /** A wreck on Ruined Earth wakes as one in space does. */
    @GameTest(template = "empty", timeoutTicks = 900, batch = "waker_earth")
    public static void aWreckOnRuinedEarthWakesToo(GameTestHelper helper) {
        ServerLevel earth = helper.getLevel().getServer().getLevel(RuinedEarth.DIMENSION);
        Wreck wreck = onEarth(earth);
        FOUND.put(0, wreck);
        asleep(earth, wreck);
        BlockPos top = top(wreck);
        ChunkPos chunk = new ChunkPos(top);
        earth.setChunkForced(chunk.x, chunk.z, true);
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(earth.shouldTickBlocksAt(chunk.toLong()), "the chunk does not tick yet"))
                .thenIdle(20)
                .thenExecute(() -> {
                    Rig rig = new Rig(helper, TestPlayers.survivalOnRuinedEarth(helper, top.getX() + 0.5, top.getY() + 1.0, top.getZ() + 0.5));
                    try {
                        rig.charge(60f);
                        Wakers.hold(rig.player, true);
                        rig.ticks(CHARGE);
                        helper.assertTrue(WreckWake.awake(earth, wreck.spot().at()), "a full charge woke nothing, and it said " + rig.saying());
                        List<String> said = rig.heard();
                        helper.assertTrue(said.equals(List.of("woken")), "it said " + said);
                    } finally {
                        rig.end();
                    }
                })
                .thenSucceed();
    }

    private static Wreck onEarth(ServerLevel earth) {
        return find(earth, 0, 0, 4_000, wreck -> true);
    }

    private static BlockPos top(Wreck wreck) {
        return wreck.blocks().stream().filter(block -> !block.state().isAir()).map(Relics.Placed::at).max(Comparator.comparingInt(BlockPos::getY)).orElseThrow();
    }

    @AfterBatch(batch = "waker_earth")
    public static void afterEarth(ServerLevel level) {
        ServerLevel earth = level.getServer().getLevel(RuinedEarth.DIMENSION);
        Wreck wreck = FOUND.remove(0);
        if (wreck == null) {
            return;
        }
        ChunkPos chunk = new ChunkPos(top(wreck));
        earth.setChunkForced(chunk.x, chunk.z, false);
        asleep(earth, wreck);
    }

    /** With a Data Core: the next log of the wreck's kind, the last once all are decoded. Without: its signal, whole. Every one is a line that exists. */
    @GameTest(template = "empty")
    public static void aWreckSpeaksInWordsThatAreThere(GameTestHelper helper) {
        RegistryAccess access = helper.getLevel().registryAccess();
        List<Relics.Entry> designs = Relics.designs(TestPlayers.deepSpace(helper));
        int logs = 0;
        for (Relics.Entry entry : designs) {
            List<Archives.Log> kind = Archives.logs(access).stream().filter(log -> log.kind().equals(entry.design().kind())).toList();
            if (!kind.isEmpty()) {
                logs++;
                Archive archive = Archive.EMPTY;
                for (int read = 0; read <= kind.size(); read++) {
                    Archives.Log next = kind.get(Math.min(read, kind.size() - 1));
                    WreckWords words = WreckWords.of(access, archive, entry.design(), true);
                    helper.assertTrue(!words.signal() && words.title().equals(Milestones.logTitle(access, next.key())) && words.text().equals(Milestones.logText(access, next.key())),
                            entry.id() + " with " + read + " read says " + words);
                    String line = WreckWords.shown(words.text().getString(), false);
                    helper.assertTrue(!line.isBlank() && words.text().getString().startsWith(line), entry.id() + " says " + line);
                    archive = archive.with(entry.design().kind());
                }
            }
            WreckWords signal = WreckWords.of(access, Archive.EMPTY, entry.design(), false);
            String line = WreckWords.shown(signal.text().getString(), true);
            if (entry.id().getNamespace().equals(VoidReclaimer.MOD_ID)) {
                helper.assertTrue(signal.signal() && !line.isBlank() && line.equals(signal.text().getString().replace("*", "")), entry.id() + " with no core says " + line);
            }
        }
        helper.assertTrue(logs > 0, "no design has a log");
        helper.succeed();
    }

    /**
     * What the use key does already goes first: a block with a use of its own and a tool with one are never the Waker's, and a Data Core, a
     * wreck's hull and a drill, which have none, are.
     */
    @GameTest(template = "empty")
    public static void whatTheUseKeyDoesAlreadyComesFirst(GameTestHelper helper) {
        BlockPos at = helper.absolutePos(new BlockPos(1, 2, 1));
        ServerLevel level = helper.getLevel();
        Map<Block, Boolean> blocks = new java.util.LinkedHashMap<>();
        for (Block used : List.of(ModBlocks.WRECK_DOOR.get(), ModBlocks.RELIC_LOCKER.get(), ModBlocks.FABRICATOR.get(), Blocks.OAK_DOOR, Blocks.CHEST, Blocks.CRAFTING_TABLE)) {
            blocks.put(used, true);
        }
        // Create hears of a click on a filter or a value box itself: these blocks have no use of their own.
        for (Block box : List.of(AllBlocks.BRASS_BELT_FUNNEL.get(), AllBlocks.SMART_FLUID_PIPE.get(), AllBlocks.CREATIVE_MOTOR.get())) {
            blocks.put(box, true);
        }
        // A lamp says how it is to an empty hand; our glass, frames and painted plates take a dye or a cover, and an empty hand does nothing to them.
        blocks.put(ModBlocks.LIGHT_STRIP.get(), true);
        for (Block plain : List.of(ModBlocks.RELIC_CORE.get(), ModBlocks.RELIC_ARRAY.get(), Blocks.STONE, ModBlocks.VIEWPORT.get(), ModBlocks.VIEWPORT_SHAPED.get(),
                ModBlocks.VIEWPORT_PANE.get(), ModBlocks.DOME_GLASS.get(), ModBlocks.MARKING.get(), ModBlocks.HULL.values().iterator().next().stenciled().get(),
                ModBlocks.COVER_FRAMES.values().iterator().next().block().get(), ModBlocks.COVER_FRAMES.values().iterator().next().shaped().get())) {
            blocks.put(plain, false);
        }
        blocks.forEach((block, used) -> {
            level.setBlock(at, block.defaultBlockState(), 2);
            helper.assertTrue(GhostPrint.blockTakesUse(level, at, level.getBlockState(at)) == used, block + " takes the use key: " + !used);
        });
        level.setBlock(at, Blocks.AIR.defaultBlockState(), 2);
        helper.assertTrue(Modules.hasUse(ToolModules.NANITE_SWARM.get()), "the Nanite Swarm has no use");
        helper.assertTrue(!Modules.hasUse(ToolModules.DRILL.get()), "a drill has a use");
        helper.succeed();
    }

    /** The first half ends normally, so the server saves as it stops: a woken wreck with its lights on, but for one taken down. */
    @GameTest(template = "empty", timeoutTicks = 900)
    public static void aWokenWrecksLightsOutliveARestartBeforeRestart(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        Wreck wreck = withARoom(space, RESTART_Z);
        ChunkPos chunk = new ChunkPos(wreck.door());
        space.setChunkForced(chunk.x, chunk.z, true);
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(space.shouldTickBlocksAt(chunk.toLong()), "the chunk does not tick yet"))
                .thenIdle(20)
                .thenExecute(() -> {
                    WreckWake.wake(space, wreck.spot().at());
                    assertLit(helper, space, wreck.lightsIn(chunk));
                    // Its place left empty, as a player leaves it: where a block stands no light would be hung again anyway.
                    space.setBlock(hanging(space, wreck.lightsIn(chunk)), Blocks.AIR.defaultBlockState(), 2);
                })
                .thenSucceed();
    }

    /** The first of {@code lights} that hangs. */
    private static BlockPos hanging(ServerLevel level, List<WreckLights.Light> lights) {
        return lights.stream().filter(light -> isLight(level, light)).findFirst().orElseThrow().at();
    }

    /** After it the lights hang, the one taken down does not, though its chunk has loaded again. */
    @GameTest(template = "empty", timeoutTicks = 900)
    public static void aWokenWrecksLightsOutliveARestartAfterRestart(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        Wreck wreck = withARoom(space, RESTART_Z);
        ChunkPos chunk = new ChunkPos(wreck.door());
        space.setChunkForced(chunk.x, chunk.z, true);
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(space.shouldTickBlocksAt(chunk.toLong()), "the chunk does not tick yet"))
                .thenIdle(40)
                .thenExecute(() -> {
                    List<WreckLights.Light> lights = wreck.lightsIn(chunk);
                    helper.assertTrue(space.getChunk(chunk.x, chunk.z).getData(ModAttachments.WOKEN_LIGHTS_HUNG), "the chunk forgot that its lights were hung");
                    List<WreckLights.Light> gone = lights.stream().filter(light -> space.getBlockState(light.at()).isAir()).toList();
                    helper.assertTrue(gone.size() == 1, "of " + lights.size() + " lights one was taken down, and now " + gone + " are gone: it is back, or nothing was saved");
                    assertLit(helper, space, lights.stream().filter(light -> !gone.contains(light)).toList());
                    space.setChunkForced(chunk.x, chunk.z, false);
                    asleep(space, wreck);
                })
                .thenSucceed();
    }
}
