package com.voidreclaimer.gametest.world;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.body.Bodies;
import com.voidreclaimer.body.BuiltinBodies;
import com.voidreclaimer.dyson.DerelictsWaiting;
import com.voidreclaimer.dyson.SwarmDerelicts;
import com.voidreclaimer.gametest.GameTestFilter;
import com.voidreclaimer.gametest.RestartTests;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestEventListeners;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.relic.BuiltinRelics;
import com.voidreclaimer.relic.RelicField;
import com.voidreclaimer.relic.RelicLockerBlockEntity;
import com.voidreclaimer.relic.Relics;
import com.voidreclaimer.relic.WreckDoorBlock;
import com.voidreclaimer.relic.WreckWake;
import com.voidreclaimer.relic.WrecksAwake;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.AfterBatch;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.StringTag;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.network.protocol.game.ClientboundSystemChatPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * A wreck's locked room (wreck-locked-room): it changes nothing else of its wreck, its door opens as the wreck is woken, now or when its
 * chunk next loads, and it can hold nobody in.
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class LockedRoomGameTests {
    private static final int WAKE_X = 1_724_000;
    private static final int OTHER_X = 1_725_000;
    private static final int UNMADE_X = 1_726_000;
    private static final int RELOAD_X = 1_727_000;
    private static final BlockPos HAND_SPOT = new BlockPos(1_728_000, 300, 8);
    /**
     * How far a test looks. The nearest wreck with a room can be thousands of blocks away, so each test has an area of its own: this is under
     * half the step between the z below. At one z, three of them found one wreck, and the last found its door open.
     */
    private static final int ROOM_RANGE = 14_000;
    private static final int OTHER_Z = 30_000;
    private static final int RESTART_Z = 60_000;
    private static final int UNMADE_Z = 90_000;
    private static final int RELOAD_Z = 120_000;
    private static final BlockPos DRAWN_SPOT = new BlockPos(1_795_000, 300, 8);
    private static final List<String> DRAWN = List.of("survey_ship", "ore_freighter", "lots_ship");
    private static final StringTag UNREADABLE = StringTag.valueOf("vr_test not a region");

    private LockedRoomGameTests() {}

    private static Relics.Entry design(MinecraftServer server, String name) {
        return Relics.designs(server.registryAccess()).stream().filter(entry -> entry.id().equals(VoidReclaimer.id(name))).findFirst().orElseThrow();
    }

    /** The lower block of a built wreck's door, or null for a wreck with no locked room. */
    private static BlockPos door(Relics.Entry entry, List<Relics.Placed> wreck) {
        return Relics.landmarks(entry, wreck).stream().filter(block -> block.state().is(ModBlocks.WRECK_DOOR.get())).map(Relics.Placed::at).findFirst().orElse(null);
    }

    /** How far apart two blocks are along whichever axis is furthest. */
    private static int apart(BlockPos a, BlockPos b) {
        return Math.max(Math.abs(a.getX() - b.getX()), Math.max(Math.abs(a.getY() - b.getY()), Math.abs(a.getZ() - b.getZ())));
    }

    private static ChunkPos chunkOf(BlockPos at) {
        return new ChunkPos(at);
    }

    /** What the world holds of a wreck: the later of two blocks in one place, as they are written in order. */
    private static Map<BlockPos, String> byPlace(List<Relics.Placed> wreck) {
        Map<BlockPos, String> blocks = new HashMap<>();
        wreck.forEach(block -> blocks.put(block.at(), block.state() + " " + block.loot()));
        return blocks;
    }

    /**
     * The room is all that differs: the same wreck without one has every other block, in the same place, lights, heavy parts, crawlspace and
     * all. What differs lies in the door's own chunk. A wreck with no place for a room is the very same list.
     */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aLockedRoomLeavesTheRestOfTheWreckAsItWas(GameTestHelper helper) {
        MinecraftServer server = helper.getLevel().getServer();
        for (String name : List.of("transport", "ark", "great_ark")) {
            Relics.Entry entry = design(server, name);
            Relics.Entry none = new Relics.Entry(entry.id(), entry.design().withLockedRoom(Optional.empty()));
            int rooms = 0;
            int without = 0;
            for (int seed = 1; seed <= 30; seed++) {
                RelicField.Spot spot = new RelicField.Spot(0, 0, new BlockPos(500 + seed, 200, 500), seed * 104_729L, seed);
                List<Relics.Placed> with = Relics.build(server, spot, entry);
                List<Relics.Placed> plain = Relics.build(server, spot, none);
                BlockPos door = door(entry, with);
                if (door == null) {
                    without++;
                    helper.assertTrue(with.equals(plain), "the " + name + " of seed " + seed + " has no room and still changed");
                    continue;
                }
                rooms++;
                Map<BlockPos, String> now = byPlace(with);
                Map<BlockPos, String> before = byPlace(plain);
                Set<BlockPos> changed = new HashSet<>();
                Set<BlockPos> all = new HashSet<>(now.keySet());
                all.addAll(before.keySet());
                for (BlockPos at : all) {
                    if (!java.util.Objects.equals(now.get(at), before.get(at))) {
                        helper.assertTrue(apart(at, door) <= 4 && chunkOf(at).equals(chunkOf(door)),
                                "the room of the " + name + " of seed " + seed + ", its door at " + door + ", changed " + at + " from " + before.get(at) + " to " + now.get(at));
                        changed.add(at);
                    }
                }
                List<BlockPos> written = with.stream().map(Relics.Placed::at).filter(changed::contains).toList();
                helper.assertTrue(written.size() == new HashSet<>(written).size(), "the room of the " + name + " of seed " + seed + " has two blocks in one place");
                long caches = with.stream().filter(block -> BuiltinRelics.LOCKED_ROOM_LOOT.equals(block.loot())).count();
                helper.assertTrue(caches == 1, "the room of the " + name + " of seed " + seed + " has " + caches + " caches");
            }
            helper.assertTrue(rooms > 0 && (without > 0 || name.equals("great_ark")), rooms + " " + name + "s with a room and " + without + " with none: this tests nothing");
        }
        helper.succeed();
    }

    /** Each chunk of a wreck builds it anew and writes its own share: in any order the shares make the one wreck. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void everyChunkAgreesOnTheLockedRoom(GameTestHelper helper) {
        MinecraftServer server = helper.getLevel().getServer();
        int several = 0;
        // Several wrecks of each: many have one place only for a room, and there every way of picking one agrees.
        for (String name : List.of("transport", "ark", "great_ark")) {
            Relics.Entry entry = design(server, name);
            int rooms = 0;
            for (int seed = 1; seed <= 200 && rooms < 5; seed++) {
                RelicField.Spot spot = new RelicField.Spot(0, 0, new BlockPos(500, 200, 500), seed * 104_729L, seed);
                List<Relics.Placed> whole = Relics.build(server, spot, entry);
                if (door(entry, whole) == null) {
                    continue;
                }
                rooms++;
                List<ChunkPos> chunks = new ArrayList<>(whole.stream().map(block -> chunkOf(block.at())).distinct().toList());
                several += chunks.size() > 3 ? 1 : 0;
                Collections.reverse(chunks);
                List<Relics.Placed> shares = new ArrayList<>();
                for (ChunkPos chunk : chunks) {
                    Relics.build(server, spot, entry).stream().filter(block -> chunkOf(block.at()).equals(chunk)).forEach(shares::add);
                }
                helper.assertTrue(byPlace(shares).equals(byPlace(whole)), "the chunks' shares of the " + name + " of seed " + seed + " are not the wreck");
            }
            helper.assertTrue(rooms > 0, "none of 200 " + name + "s has a locked room");
        }
        helper.assertTrue(several > 0, "no wreck lies in more than 3 chunks: this tests nothing");
        helper.succeed();
    }

    /** A built wreck of a level's own field that has a locked room, which is all in its door's chunk; a drawn one need not be. */
    private record Found(RelicField.Spot spot, Relics.Entry entry, List<Relics.Placed> blocks, BlockPos door) {
        ChunkPos chunk() {
            return chunkOf(door);
        }
    }

    private static Found wreckWithARoom(ServerLevel space, int x, int z) {
        RelicField field = Relics.fieldOf(space);
        List<Relics.Entry> designs = Relics.designs(space);
        for (RelicField.Spot spot : field.near(x, z, ROOM_RANGE)) {
            Relics.Entry entry = Relics.designOf(spot, field.distance(spot.at()), designs);
            if (entry != null && entry.design().lockedRoom().isPresent() && entry.design().shape().built().isPresent()) {
                List<Relics.Placed> blocks = Relics.build(space.getServer(), spot, entry);
                BlockPos door = door(entry, blocks);
                if (door != null) {
                    return new Found(spot, entry, blocks, door);
                }
            }
        }
        throw new GameTestAssertException("no wreck with a locked room near " + x + " " + z);
    }

    /** The test world is kept between runs, so a wreck may be awake from the last one. */
    private static void asleep(ServerLevel space, Found... wrecks) {
        WrecksAwake awake = space.getData(ModAttachments.WRECKS_AWAKE);
        List<Long> regions = new ArrayList<>(awake.regions());
        for (Found wreck : wrecks) {
            regions.removeAll(WrecksAwake.NONE.with(wreck.spot().regionX(), wreck.spot().regionZ()).regions());
        }
        space.setData(ModAttachments.WRECKS_AWAKE, new WrecksAwake(regions, awake.unread()));
    }

    private static void force(ServerLevel space, ChunkPos chunk, boolean on) {
        space.setChunkForced(chunk.x, chunk.z, on);
    }

    private static void assertDoor(GameTestHelper helper, ServerLevel space, BlockPos door, boolean open) {
        for (BlockPos at : List.of(door, door.above())) {
            BlockState state = space.getBlockState(at);
            helper.assertTrue(state.is(ModBlocks.WRECK_DOOR.get()) && state.getValue(WreckDoorBlock.OPEN) == open, "the door at " + at + " is " + state + ", and open should be " + open);
        }
    }

    /**
     * Two wrecks as the world makes them, only their rooms' chunks loaded: each has its room block for block, its door shut and a crawlspace's
     * worth in its cache. Waking one opens its door, once, tells listeners once, and leaves the other's shut.
     */
    @GameTest(template = "empty", timeoutTicks = 900, batch = "locked_room_wake")
    public static void wakingAWreckOpensItsDoorOnce(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        Found wreck = wreckWithARoom(space, WAKE_X, 0);
        Found other = wreckWithARoom(space, OTHER_X, OTHER_Z);
        helper.assertTrue(!wreck.spot().equals(other.spot()), "both are the same wreck");
        asleep(space, wreck, other);
        TestEventListeners.WOKEN.clear();
        force(space, wreck.chunk(), true);
        force(space, other.chunk(), true);
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(space.shouldTickBlocksAt(wreck.chunk().toLong()) && space.shouldTickBlocksAt(other.chunk().toLong()), "the chunks do not tick yet"))
                .thenIdle(20)
                .thenExecute(() -> {
                    for (Relics.Placed block : wreck.blocks()) {
                        if (chunkOf(block.at()).equals(wreck.chunk())) {
                            BlockState found = space.getBlockState(block.at());
                            helper.assertTrue(found.equals(block.state()), wreck.entry().id() + " has " + block.state() + " at " + block.at() + ", and found " + found);
                            if (BuiltinRelics.LOCKED_ROOM_LOOT.equals(block.loot())) {
                                helper.assertTrue(space.getBlockEntity(block.at()) instanceof RelicLockerBlockEntity locker
                                        && BuiltinRelics.LOCKED_ROOM_LOOT.equals(locker.getLootTable()), "the room's cache has another loot");
                            }
                        }
                    }
                    assertDoor(helper, space, wreck.door(), false);
                    assertDoor(helper, space, other.door(), false);
                    WreckWake.Wake first = WreckWake.wake(space, wreck.spot().at());
                    helper.assertTrue(first.wreck() != null && first.wreck().id().equals(wreck.entry().id()) && first.first() && first.doors() == 1, "waking it gave " + first);
                    assertDoor(helper, space, wreck.door(), true);
                    WreckWake.Wake again = WreckWake.wake(space, wreck.door());
                    helper.assertTrue(again.wreck() != null && !again.first() && again.doors() == 0, "waking it again gave " + again);
                    helper.assertTrue(TestEventListeners.WOKEN.equals(List.of(wreck.entry().id() + " " + wreck.spot().at())), "listeners were told " + TestEventListeners.WOKEN);
                    helper.assertTrue(WreckWake.awake(space, wreck.door()) && !WreckWake.awake(space, other.door()), "the wrong wreck is awake");
                    assertDoor(helper, space, other.door(), false);
                    // Between wrecks there is nothing to wake.
                    WrecksAwake before = space.getData(ModAttachments.WRECKS_AWAKE);
                    WreckWake.Wake none = WreckWake.wake(space, wreck.spot().at().offset(400, 0, 400));
                    helper.assertTrue(none.wreck() == null && !none.first() && space.getData(ModAttachments.WRECKS_AWAKE).equals(before), "waking nothing gave " + none);
                })
                .thenSucceed();
    }

    @AfterBatch(batch = "locked_room_wake")
    public static void afterWake(ServerLevel level) {
        letGo(level, WAKE_X, 0);
        letGo(level, OTHER_X, OTHER_Z);
    }

    private static void letGo(ServerLevel level, int x, int z) {
        ServerLevel space = level.getServer().getLevel(com.voidreclaimer.space.ModDimensions.DEEP_SPACE);
        if (space != null) {
            Found wreck = wreckWithARoom(space, x, z);
            force(space, wreck.chunk(), false);
            asleep(space, wreck);
        }
    }

    /** A wreck woken before its room's chunk was ever made: waking loads no chunk, and the door opens as the chunk comes. */
    @GameTest(template = "empty", timeoutTicks = 900, batch = "locked_room_unmade")
    public static void aDoorInAChunkNotMadeYetOpensAsItComes(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        Found wreck = wreckWithARoom(space, UNMADE_X, UNMADE_Z);
        asleep(space, wreck);
        helper.assertTrue(space.getChunkSource().getChunkNow(wreck.chunk().x, wreck.chunk().z) == null, "the room's chunk is loaded already");
        WreckWake.Wake wake = WreckWake.wake(space, wreck.spot().at());
        helper.assertTrue(wake.first() && wake.doors() == 0, "waking it gave " + wake);
        helper.assertTrue(space.getChunkSource().getChunkNow(wreck.chunk().x, wreck.chunk().z) == null, "waking it loaded the room's chunk");
        force(space, wreck.chunk(), true);
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(space.shouldTickBlocksAt(wreck.chunk().toLong()), "the chunk does not tick yet"))
                .thenWaitUntil(() -> assertDoor(helper, space, wreck.door(), true))
                .thenSucceed();
    }

    @AfterBatch(batch = "locked_room_unmade")
    public static void afterUnmade(ServerLevel level) {
        letGo(level, UNMADE_X, UNMADE_Z);
    }

    /** A door seen shut, its chunk then saved and unloaded, and the wreck woken while it is away: it is open when the chunk comes back. */
    @GameTest(template = "empty", timeoutTicks = 1800, batch = "locked_room_reload")
    public static void aDoorSavedShutOpensAsItsChunkLoadsAgain(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        Found wreck = wreckWithARoom(space, RELOAD_X, RELOAD_Z);
        asleep(space, wreck);
        ChunkPos chunk = wreck.chunk();
        List<ChunkPos> released = new ArrayList<>();
        force(space, chunk, true);
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(space.shouldTickBlocksAt(chunk.toLong()), "the chunk does not tick yet"))
                .thenIdle(20)
                .thenExecute(() -> {
                    // A run that was stopped may have left it open in the kept test world.
                    Relics.write(space, wreck.entry(), wreck.blocks(), at -> at.equals(wreck.door()) || at.equals(wreck.door().above()));
                    // Only a chunk that was saved comes back with this block.
                    space.setBlock(wreck.door().above(3), Blocks.DIAMOND_BLOCK.defaultBlockState(), 2);
                    assertDoor(helper, space, wreck.door(), false);
                    for (long forced : space.getForcedChunks().toLongArray()) {
                        ChunkPos one = new ChunkPos(forced);
                        if (one.getChessboardDistance(chunk) <= RestartTests.RELEASE_RADIUS) {
                            released.add(one);
                            GameTestFilter.keepSaving(forced);
                            force(space, one, false);
                        }
                    }
                })
                .thenWaitUntil(() -> helper.assertTrue(RestartTests.unloaded(space, chunk), "chunk " + chunk + " has not unloaded: " + RestartTests.heldBy(space, chunk)))
                .thenExecute(() -> {
                    WreckWake.Wake wake = WreckWake.wake(space, wreck.spot().at());
                    helper.assertTrue(wake.first() && wake.doors() == 0 && RestartTests.unloaded(space, chunk), "waking it gave " + wake);
                    released.forEach(one -> force(space, one, true));
                })
                .thenWaitUntil(() -> helper.assertTrue(space.shouldTickBlocksAt(chunk.toLong()), "the chunk does not tick again yet"))
                .thenWaitUntil(() -> {
                    helper.assertTrue(space.getBlockState(wreck.door().above(3)).is(Blocks.DIAMOND_BLOCK), "the chunk was made anew, not loaded");
                    assertDoor(helper, space, wreck.door(), true);
                })
                .thenSucceed();
    }

    @AfterBatch(batch = "locked_room_reload")
    public static void afterReload(ServerLevel level) {
        letGo(level, RELOAD_X, RELOAD_Z);
    }

    /**
     * An ark's locked room, written with only what is round it. A hand at the door from outside is told why it stays shut; from inside it
     * opens, and a Mech gets out through it. That wakes nothing.
     */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aHandOpensTheDoorFromInsideOnly(GameTestHelper helper) {
        MinecraftServer server = helper.getLevel().getServer();
        Relics.Entry ark = design(server, "ark");
        List<Relics.Placed> placed = List.of();
        BlockPos found = null;
        for (long seed = 1; found == null; seed++) {
            helper.assertTrue(seed <= 200, "none of 200 arks has a locked room");
            placed = Relics.build(server, new RelicField.Spot(0, 0, HAND_SPOT, seed * 104_729L, 0), ark);
            found = door(ark, placed);
        }
        List<Relics.Placed> wreck = placed;
        BlockPos door = found;
        BlockPos cache = wreck.stream().filter(block -> BuiltinRelics.LOCKED_ROOM_LOOT.equals(block.loot())).findFirst().orElseThrow().at();
        TestAreas.inLoadedArea(helper, door, 7, () -> {
            ServerLevel space = TestPlayers.deepSpace(helper);
            Relics.write(space, ark, wreck, at -> apart(at, door) <= 7);
            Direction out = space.getBlockState(door).getValue(WreckDoorBlock.FACING);
            BlockPos inside = door.relative(out.getOpposite());
            BlockPos outside = door.relative(out);
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, outside.getX() + 0.5, outside.getY(), outside.getZ() + 0.5);
            try {
                Bodies.store(player, Bodies.preset(BuiltinBodies.MECH, true));
                player.refreshDimensions();
                helper.assertTrue(space.noCollision(player, player.getBoundingBox()), "a Mech doesn't fit before the door");
                var said = TestPlayers.recordPackets(player, ClientboundSystemChatPacket.class);
                click(player, space, door, out);
                assertDoor(helper, space, door, false);
                helper.assertTrue(said.stream().map(ClientboundSystemChatPacket.class::cast).anyMatch(packet -> packet.overlay()
                        && packet.content().getContents() instanceof TranslatableContents text && text.getKey().equals(WreckDoorBlock.SEALED)), "a hand from outside was told " + said);
                TestPlayers.stopRecording(player);

                assertClosed(helper, space, inside);
                player.moveTo(inside.getX() + 0.5, inside.getY(), inside.getZ() + 0.5);
                helper.assertTrue(space.noCollision(player, player.getBoundingBox()), "a Mech doesn't fit the room");
                helper.assertTrue(space.getBlockEntity(cache) instanceof RelicLockerBlockEntity, "the cache is " + space.getBlockState(cache));
                WrecksAwake awake = space.getData(ModAttachments.WRECKS_AWAKE);
                click(player, space, door.above(), out.getOpposite());
                assertDoor(helper, space, door, true);
                Vec3 step = Vec3.atLowerCornerOf(out.getNormal()).scale(0.25);
                for (int steps = 0; steps <= 8; steps++) {
                    helper.assertTrue(space.noCollision(player, player.getBoundingBox()), "a Mech is stopped on its way out at " + player.position());
                    player.setPos(player.position().add(step));
                }
                helper.assertTrue(space.getData(ModAttachments.WRECKS_AWAKE).equals(awake), "a hand woke a wreck: " + space.getData(ModAttachments.WRECKS_AWAKE));
                helper.succeed();
            } finally {
                TestPlayers.stopRecording(player);
                TestPlayers.remove(player);
            }
        });
    }

    /**
     * The three story ships have a locked room in their drawing (template-locked-room), and every one of 60 wrecks of each has it whole: a
     * two-block Sealed Door, shut, with the one cache behind it and no other way in, whatever the damage took of the rest.
     */
    @GameTest(template = "empty")
    public static void aDrawnLockedRoomIsShutInEveryWreck(GameTestHelper helper) {
        MinecraftServer server = helper.getLevel().getServer();
        for (String name : DRAWN) {
            Relics.Entry entry = design(server, name);
            Set<Integer> sizes = new HashSet<>();
            for (int seed = 1; seed <= 60; seed++) {
                List<Relics.Placed> wreck = Relics.build(server, new RelicField.Spot(0, 0, DRAWN_SPOT, seed * 104_729L, seed), entry);
                String what = name + " " + seed;
                sizes.add(wreck.size());
                Map<BlockPos, BlockState> blocks = new HashMap<>();
                wreck.forEach(block -> blocks.put(block.at(), block.state()));
                BlockPos door = door(entry, wreck);
                helper.assertTrue(door != null && blocks.get(door.above()).equals(blocks.get(door)) && !blocks.get(door).getValue(WreckDoorBlock.OPEN), what + " has no shut door of two blocks");
                List<Relics.Placed> caches = wreck.stream().filter(block -> block.loot() != null).toList();
                helper.assertTrue(caches.size() == 1 && caches.getFirst().loot().equals(BuiltinRelics.LOCKED_ROOM_LOOT)
                        && caches.getFirst().state().is(ModBlocks.RELIC_LOCKER.get()), what + " has " + caches + " for its one cache");
                Set<BlockPos> room = new HashSet<>(Set.of(door.relative(blocks.get(door).getValue(WreckDoorBlock.FACING).getOpposite())));
                List<BlockPos> next = new ArrayList<>(room);
                while (!next.isEmpty()) {
                    BlockPos at = next.removeLast();
                    BlockState state = blocks.get(at);
                    helper.assertTrue(state != null, what + ": the room is open to the outside at " + at + ", its door is at " + door);
                    if (state.isAir() || state.is(ModBlocks.RELIC_LOCKER.get())) {
                        helper.assertTrue(apart(at, door) <= 5, what + ": the room is open at " + at + ", its door is at " + door);
                        for (Direction way : Direction.values()) {
                            if (room.add(at.relative(way))) {
                                next.add(at.relative(way));
                            }
                        }
                    }
                }
                helper.assertTrue(room.contains(caches.getFirst().at()), what + "'s cache is not in its room");
            }
            helper.assertTrue(sizes.size() > 10, name + ": the damage took nothing, or the same from each: " + sizes);
        }
        helper.succeed();
    }

    /** The drawn room in the world: its cache rolls its own loot and the other lockers the wreck's, and a hand opens the door from inside only. */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aDrawnLockedRoomHoldsItsOwnCache(GameTestHelper helper) {
        MinecraftServer server = helper.getLevel().getServer();
        Relics.Entry ship = design(server, "ore_freighter");
        List<Relics.Placed> wreck = Relics.build(server, new RelicField.Spot(0, 0, DRAWN_SPOT, 104_729L, 1), ship);
        BlockPos door = door(ship, wreck);
        TestAreas.inLoadedArea(helper, door, 9, () -> {
            ServerLevel space = TestPlayers.deepSpace(helper);
            Relics.write(space, ship, wreck, at -> apart(at, door) <= 9);
            List<String> tables = wreck.stream().filter(block -> block.state().is(ModBlocks.RELIC_LOCKER.get()) && apart(block.at(), door) <= 9)
                    .map(block -> ((RelicLockerBlockEntity) space.getBlockEntity(block.at())).getLootTable().location().getPath()).sorted().toList();
            helper.assertTrue(tables.equals(List.of("relic/locked_room", "relic/medium", "relic/prize/ship_medium")), "the lockers aft hold " + tables);
            Direction out = space.getBlockState(door).getValue(WreckDoorBlock.FACING);
            BlockPos inside = door.relative(out.getOpposite());
            assertClosed(helper, space, inside);
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, inside.getX() + 0.5, inside.getY(), inside.getZ() + 0.5);
            try {
                click(player, space, door, out);
                assertDoor(helper, space, door, false);
                click(player, space, door, out.getOpposite());
                assertDoor(helper, space, door, true);
                helper.succeed();
            } finally {
                TestPlayers.remove(player);
            }
        });
    }

    /** A pack's drawing: a locker saved with a loot table keeps it, and a door that shuts nothing in saves no wall from the damage. */
    @GameTest(template = "empty")
    public static void aDrawnDoorWithNoRoomKeepsNoWall(GameTestHelper helper) {
        MinecraftServer server = helper.getLevel().getServer();
        Relics.Entry freighter = design(server, "ore_freighter");
        Relics.Entry open = new Relics.Entry(VoidReclaimer.id("test_open_room"), new com.voidreclaimer.api.relic.RelicDesign(com.voidreclaimer.api.relic.RelicDesign.DEEP_SPACE,
                Relics.SHIP, 1, 0.0, com.voidreclaimer.api.relic.RelicDesign.ANY_DISTANCE, 1f, freighter.design().loot(), java.util.Optional.empty(), Map.of(),
                com.voidreclaimer.api.relic.RelicDesign.Shape.ofTemplate(ResourceLocation.fromNamespaceAndPath("void_reclaimer_test", "relic/open_room"), 5)));
        int least = Integer.MAX_VALUE;
        for (int seed = 1; seed <= 20; seed++) {
            List<Relics.Placed> wreck = Relics.build(server, new RelicField.Spot(0, 0, DRAWN_SPOT, seed * 104_729L, 0), open);
            least = Math.min(least, (int) wreck.stream().filter(block -> block.state().is(ModBlocks.RELIC_HULL.get())).count());
            List<String> own = wreck.stream().filter(block -> block.loot() != null).map(block -> block.loot().location().toString()).distinct().toList();
            helper.assertTrue(own.equals(List.of("void_reclaimer_test:relic/own")), "the drawn lockers' own loot is " + own);
        }
        helper.assertTrue(least < 20, "a door with no room kept its walls: " + least + " of 60 hull blocks are the fewest left");
        helper.succeed();
    }

    private static void click(ServerPlayer player, ServerLevel level, BlockPos at, Direction face) {
        player.gameMode.useItemOn(player, level, ItemStack.EMPTY, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(at), face, at, false));
    }

    /** Whether no open cell joined to {@code inside} is more than a room away: the walls, the floor and the ceiling have no hole. */
    private static void assertClosed(GameTestHelper helper, ServerLevel level, BlockPos inside) {
        Set<BlockPos> seen = new HashSet<>(Set.of(inside));
        List<BlockPos> next = new ArrayList<>(seen);
        while (!next.isEmpty()) {
            BlockPos at = next.remove(next.size() - 1);
            helper.assertTrue(apart(at, inside) <= 3, "the closed room is open at " + at);
            for (Direction way : Direction.values()) {
                BlockPos beside = at.relative(way);
                if (level.getBlockState(beside).isAir() && seen.add(beside)) {
                    next.add(beside);
                }
            }
        }
    }

    /** A locked room's cache rolls what a crawlspace's rolls: the same loot for the same seed. */
    @GameTest(template = "empty")
    public static void aLockedRoomsCacheIsWorthACrawlspaces(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        LootTable room = level.getServer().reloadableRegistries().getLootTable(BuiltinRelics.LOCKED_ROOM_LOOT);
        LootTable crawlspace = level.getServer().reloadableRegistries().getLootTable(BuiltinRelics.CACHE_LOOT);
        LootParams params = new LootParams.Builder(level).withParameter(LootContextParams.ORIGIN, Vec3.ZERO).create(LootContextParamSets.CHEST);
        for (long seed = 1; seed <= 50; seed++) {
            String rolled = room.getRandomItems(params, seed).toString();
            String expected = crawlspace.getRandomItems(params, seed).toString();
            helper.assertTrue(!rolled.equals("[]") && rolled.equals(expected), "seed " + seed + " rolled " + rolled + ", and a crawlspace's " + expected);
        }
        helper.succeed();
    }

    /** A design with a locked room that a pack also puts in the derelicts comes down without one: a derelict is no region's, so nothing wakes it. */
    @GameTest(template = "empty")
    public static void aDerelictHasNoLockedRoom(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        Relics.Entry ark = design(space.getServer(), "ark");
        int rooms = 0;
        for (int seed = 1; seed <= 20; seed++) {
            BlockPos at = new BlockPos(500, 200, 500);
            rooms += door(ark, Relics.build(space.getServer(), new RelicField.Spot(0, 0, at, seed, seed % 4), ark)) == null ? 0 : 1;
            SwarmDerelicts.Built built = SwarmDerelicts.build(space, new DerelictsWaiting.Waiting(at, seed), List.of(ark));
            helper.assertTrue(door(built.entry(), built.blocks()) == null, "the derelict of seed " + seed + " has a locked room");
        }
        helper.assertTrue(rooms > 0, "none of these arks has a room anyway: this tests nothing");
        helper.succeed();
    }

    /** A pack's design has a locked room by one field, with its own loot, in a wreck of its own blocks. */
    @GameTest(template = "empty")
    public static void aPacksDesignCanHaveALockedRoom(GameTestHelper helper) {
        MinecraftServer server = helper.getLevel().getServer();
        Relics.Entry entry = Relics.designs(server.registryAccess()).stream()
                .filter(known -> known.id().equals(ResourceLocation.fromNamespaceAndPath("void_reclaimer_test", "locked_wreck"))).findFirst().orElseThrow();
        List<Relics.Placed> wreck = List.of();
        for (int seed = 1; seed <= 20 && door(entry, wreck) == null; seed++) {
            wreck = Relics.build(server, new RelicField.Spot(0, 0, new BlockPos(500, 200, 500), seed, seed), entry);
        }
        helper.assertTrue(door(entry, wreck) != null, "20 of the pack's wrecks have no locked room");
        helper.assertTrue(wreck.stream().filter(block -> block.loot() != null).map(Relics.Placed::loot).toList().equals(List.of(entry.design().lockedRoom().orElseThrow())),
                "its cache has another loot");
        helper.succeed();
    }

    /** The first half ends normally, so the server saves the level as it stops: a woken wreck, and one entry this version can't read. */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void aWokenWreckOutlivesARestartBeforeRestart(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        Found wreck = wreckWithARoom(space, WAKE_X, RESTART_Z);
        asleep(space, wreck);
        // Another test's wreck may be awake in the same level, before or after this one.
        space.setData(ModAttachments.WRECKS_AWAKE, new WrecksAwake(space.getData(ModAttachments.WRECKS_AWAKE).regions(), List.of(UNREADABLE)));
        WreckWake.Wake wake = WreckWake.wake(space, wreck.spot().at());
        helper.assertTrue(wake.first() && wake.doors() == 0, "waking it gave " + wake);
        helper.succeed();
    }

    /** After the restart it is still awake, once woken for good, and its door opens as its chunk is first made. */
    @GameTest(template = "empty", timeoutTicks = 900)
    public static void aWokenWreckOutlivesARestartAfterRestart(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        Found wreck = wreckWithARoom(space, WAKE_X, RESTART_Z);
        WrecksAwake loaded = space.getData(ModAttachments.WRECKS_AWAKE);
        helper.assertTrue(loaded.has(wreck.spot().regionX(), wreck.spot().regionZ()) && loaded.unread().equals(List.of(UNREADABLE)),
                "the woken wrecks came back as " + loaded);
        helper.assertTrue(!WreckWake.wake(space, wreck.spot().at()).first(), "it could be woken again");
        force(space, wreck.chunk(), true);
        helper.startSequence()
                .thenWaitUntil(() -> assertDoor(helper, space, wreck.door(), true))
                .thenExecute(() -> {
                    force(space, wreck.chunk(), false);
                    asleep(space, wreck);
                    space.setData(ModAttachments.WRECKS_AWAKE, new WrecksAwake(space.getData(ModAttachments.WRECKS_AWAKE).regions(), List.of()));
                })
                .thenSucceed();
    }
}
