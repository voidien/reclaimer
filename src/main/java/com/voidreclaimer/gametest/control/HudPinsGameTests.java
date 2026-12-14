package com.voidreclaimer.gametest.control;

import com.voidreclaimer.control.BlockIdentity;
import com.voidreclaimer.gametest.HeldDecks;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.gametest.ships.AeronauticsGameTests;
import com.voidreclaimer.gametest.ships.StationGameTests;
import com.voidreclaimer.link.FarScreenPlaces;
import com.voidreclaimer.link.FarScreens;
import com.voidreclaimer.link.RelayList;
import com.voidreclaimer.link.Relays;
import com.voidreclaimer.marks.HudMarks;
import com.voidreclaimer.marks.HudPins;
import com.voidreclaimer.network.PinBlockPayload;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.ship.Ships;
import com.voidreclaimer.space.ModDimensions;
import com.voidreclaimer.station.StationAssembly;
import com.voidreclaimer.station.StationCoreBlockEntity;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.AfterBatch;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.joml.Quaterniond;

/**
 * Pinning a block to the HUD from a Control tab row ({@link PinBlockPayload}, {@link HudPins}, the Control Panel plan's PR 48): the gates,
 * the cap of 16, an unpin, and a pin kept on its block as it moves or dropped once its block is shown gone. Part of the Aeronautics suite,
 * as the reach and ship tests are; the store's own tests are {@code HudMarksGameTests}.
 */
@GameTestHolder(AeronauticsGameTests.NAMESPACE)
@PrefixGameTestTemplate(false)
public final class HudPinsGameTests {
    private HudPinsGameTests() {}

    private static final String BATCH = "hud_pins";
    private static final UUID RELAY = new UUID(880_000L, 1L);

    @AfterBatch(batch = BATCH)
    public static void afterHudPins(ServerLevel level) {
        ServerLevel space = level.getServer().getLevel(ModDimensions.DEEP_SPACE);
        if (space != null) {
            space.setData(ModAttachments.RELAYS, Relays.of(space).without(RELAY));
        }
    }

    /** Waypoints a pinning player has, which no pin, unpin or resolve may touch. */
    private static final com.voidreclaimer.marks.Waypoints WAYPOINTS = new com.voidreclaimer.marks.Waypoints(List.of(
            com.voidreclaimer.marks.Waypoint.mark("Home", ModDimensions.DEEP_SPACE, new Vec3(1, 2, 3)),
            new com.voidreclaimer.marks.Waypoint("Rock", ModDimensions.DEEP_SPACE, new Vec3(-4, 5, 6), 0x123456, true, com.voidreclaimer.marks.Waypoint.PLAYER)),
            List.of());

    private static String key(Component refusal) {
        return refusal == null ? "nothing (done)"
                : refusal.getContents() instanceof TranslatableContents translatable ? translatable.getKey() : refusal.getString();
    }

    private static HudMarks marks(ServerPlayer player) {
        return player.getData(ModAttachments.HUD_MARKS);
    }

    /** A pin of the block at {@code place} as a reference that kept its id and world point would hold it. */
    private static HudMarks.Pin pinOf(ServerLevel level, BlockPos pos, UUID id) {
        return new HudMarks.Pin(GlobalPos.of(level.dimension(), pos), Optional.of(id), Optional.of(Vec3.atCenterOf(pos)),
                Optional.of(BuiltInRegistries.BLOCK.getKey(level.getBlockState(pos).getBlock())));
    }

    /**
     * A Probe Launcher on no list is refused and not pinned; listed but in a chunk no one loaded, it is refused as not loaded and the chunk
     * stays unloaded; listed in reach (over a relay) it is pinned, with an id given to the block. With 16 other pins a 17th is refused,
     * saying the cap; a block already pinned is pinned again at the cap; an unpin takes it off, and passes no gate.
     */
    @GameTest(template = "empty", timeoutTicks = 200, batch = BATCH)
    public static void aPinPassesTheGatesAndASeventeenthIsRefused(GameTestHelper helper) {
        BlockPos pos = new BlockPos(880_000, 80, 3_000);
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
            level.setBlock(pos, ModBlocks.PROBE_LAUNCHER.get().defaultBlockState(), 3);
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 0.5, pos.getY() + 2, pos.getZ() + 20.5);
            GlobalPos place = GlobalPos.of(level.dimension(), pos);
            ResourceLocation launcher = BuiltInRegistries.BLOCK.getKey(ModBlocks.PROBE_LAUNCHER.get());
            try {
                player.setData(ModAttachments.FAR_SCREENS, FarScreens.NONE);
                player.setData(ModAttachments.HUD_MARKS, HudMarks.NONE.withWaypoints(WAYPOINTS));
                level.setData(ModAttachments.RELAYS, Relays.of(level).without(RELAY));
                Component unlisted = HudPins.toggle(player, place, launcher, true);
                helper.assertTrue("message.void_reclaimer.control.not_listed".equals(key(unlisted)), "a launcher on no list said " + key(unlisted));
                helper.assertTrue(marks(player).pins().isEmpty(), "a refused pin was kept: " + marks(player));

                BlockPos far = new BlockPos(880_000, 80, 913_000);
                ChunkPos farChunk = new ChunkPos(far);
                GlobalPos farPlace = GlobalPos.of(level.dimension(), far);
                FarScreenPlaces.note(player, farPlace);
                helper.assertFalse(level.getChunkSource().hasChunk(farChunk.x, farChunk.z), "the far chunk was loaded before the pin");
                Component unloaded = HudPins.toggle(player, farPlace, launcher, true);
                helper.assertTrue("message.void_reclaimer.control.not_loaded".equals(key(unloaded)), "a launcher in a chunk not loaded said " + key(unloaded));
                helper.assertFalse(level.getChunkSource().hasChunk(farChunk.x, farChunk.z), "the refused pin loaded the far chunk");
                helper.assertTrue(marks(player).pins().isEmpty(), "a pin in a chunk not loaded was kept: " + marks(player));

                FarScreenPlaces.note(player, place);
                Relays.note(level, new RelayList.Entry(RELAY, new BlockPos(pos.getX(), 80, 900_000), player.position(), true, Optional.empty()));
                Component pinned = HudPins.toggle(player, place, launcher, true);
                helper.assertTrue(pinned == null, "a listed launcher in reach was refused: " + key(pinned));
                Optional<UUID> id = BlockIdentity.existing(level.getBlockEntity(pos));
                helper.assertTrue(id.isPresent(), "pinning gave the launcher no id");
                HudMarks.Pin pin = new HudMarks.Pin(place, id, Optional.of(Vec3.atCenterOf(pos)), Optional.of(launcher));
                helper.assertTrue(marks(player).pins().equals(List.of(pin)), "the pin reads " + marks(player) + ", not " + pin);

                List<HudMarks.Pin> others = new ArrayList<>();
                for (int i = 0; i < HudMarks.MOST_PINS; i++) {
                    others.add(HudMarks.Pin.at(GlobalPos.of(level.dimension(), pos.offset(0, 0, -1000 - i))));
                }
                player.setData(ModAttachments.HUD_MARKS, marks(player).withPins(others));
                Component full = HudPins.toggle(player, place, launcher, true);
                helper.assertTrue(HudPins.FULL.equals(key(full)), "a 17th pin said " + key(full));
                helper.assertTrue(full.getContents() instanceof TranslatableContents words && words.getArgs().length == 1
                        && Integer.valueOf(HudMarks.MOST_PINS).equals(words.getArgs()[0]), "the cap's refusal does not name the cap: " + full);
                helper.assertFalse(marks(player).has(pin), "a 17th pin was kept");

                List<HudMarks.Pin> fifteenAndIt = new ArrayList<>(others.subList(0, HudMarks.MOST_PINS - 1));
                fifteenAndIt.add(new HudMarks.Pin(place, id, Optional.empty(), Optional.empty()));
                player.setData(ModAttachments.HUD_MARKS, marks(player).withPins(fifteenAndIt));
                Component again = HudPins.toggle(player, place, launcher, true);
                helper.assertTrue(again == null, "a pinned block pinned again at the cap was refused: " + key(again));
                helper.assertTrue(marks(player).pins().get(HudMarks.MOST_PINS - 1).equals(pin), "pinned again, it reads " + marks(player));

                level.setData(ModAttachments.RELAYS, Relays.of(level).without(RELAY));
                Component unpinned = HudPins.toggle(player, place, launcher, false);
                helper.assertTrue(unpinned == null, "an unpin out of reach was refused: " + key(unpinned));
                helper.assertFalse(marks(player).has(pin), "the unpin left " + marks(player));
                helper.assertTrue(marks(player).pins().size() == HudMarks.MOST_PINS - 1, "the unpin took others: " + marks(player));
                helper.assertTrue(marks(player).waypoints().equals(WAYPOINTS), "a pin, an unpin or a refusal changed the waypoints: " + marks(player).waypoints());
                helper.succeed();
            } finally {
                level.setData(ModAttachments.RELAYS, Relays.of(level).without(RELAY));
                player.setData(ModAttachments.FAR_SCREENS, FarScreens.NONE);
                level.removeBlock(pos, false);
                TestPlayers.remove(player);
            }
        });
    }

    /**
     * A pinned chest that stays put keeps its pin, its block id learnt; a pin with an id in a chunk no one loaded is kept as it was; a
     * chest broken in a loaded chunk drops its pin, and so does a pin with no id whose place now holds another block.
     */
    @GameTest(template = "empty", timeoutTicks = 200, batch = BATCH)
    public static void aGoneBlockDropsItsPinAndAChunkNotLoadedKeepsIt(GameTestHelper helper) {
        BlockPos pos = new BlockPos(881_000, 80, 3_000);
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            BlockPos chest = pos;
            BlockPos barrel = pos.east(2);
            level.setBlock(chest, Blocks.AIR.defaultBlockState(), 3);
            level.setBlock(chest, Blocks.CHEST.defaultBlockState(), 3);
            level.setBlock(barrel, Blocks.AIR.defaultBlockState(), 3);
            level.setBlock(barrel, Blocks.BARREL.defaultBlockState(), 3);
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 0.5, pos.getY() + 2, pos.getZ() + 20.5);
            try {
                UUID id = BlockIdentity.idOf(level.getBlockEntity(chest)).orElseThrow();
                HudMarks.Pin chestPin = new HudMarks.Pin(GlobalPos.of(level.dimension(), chest), Optional.of(id), Optional.empty(), Optional.empty());
                BlockPos far = new BlockPos(881_000, 80, 913_000);
                ChunkPos farChunk = new ChunkPos(far);
                HudMarks.Pin farPin = pinOf(level, chest, new UUID(881L, 2L));
                farPin = new HudMarks.Pin(GlobalPos.of(level.dimension(), far), farPin.id(), Optional.of(Vec3.atCenterOf(far)), farPin.kind());
                HudMarks.Pin barrelPin = new HudMarks.Pin(GlobalPos.of(level.dimension(), barrel), Optional.empty(), Optional.empty(),
                        Optional.of(BuiltInRegistries.BLOCK.getKey(Blocks.BARREL)));
                player.setData(ModAttachments.HUD_MARKS, HudMarks.NONE.withWaypoints(WAYPOINTS).withPins(List.of(chestPin, farPin, barrelPin)));

                HudPins.resolve(player);
                HudMarks.Pin kept = pinOf(level, chest, id);
                helper.assertTrue(marks(player).pins().size() == 3 && marks(player).pins().get(0).equals(kept),
                        "the chest that stayed put reads " + marks(player).pins() + ", not " + kept);
                helper.assertTrue(marks(player).pins().get(1).equals(farPin), "the pin in a chunk not loaded changed: " + marks(player).pins());
                helper.assertFalse(level.getChunkSource().hasChunk(farChunk.x, farChunk.z), "resolving loaded the far chunk");
                helper.assertTrue(marks(player).pins().get(2).id().isPresent(), "the barrel pinned by place took no id: " + marks(player).pins());

                level.setBlock(chest, Blocks.AIR.defaultBlockState(), 3);
                player.setData(ModAttachments.HUD_MARKS, marks(player).withPins(List.of(kept, farPin, barrelPin)));
                level.setBlock(barrel, Blocks.AIR.defaultBlockState(), 3);
                level.setBlock(barrel, Blocks.FURNACE.defaultBlockState(), 3);
                HudPins.resolve(player);
                helper.assertTrue(marks(player).pins().equals(List.of(farPin)),
                        "with the chest broken and the barrel a furnace, the pins read " + marks(player).pins());
                helper.assertTrue(marks(player).waypoints().equals(WAYPOINTS), "a resolve that changed the pins changed the waypoints: " + marks(player).waypoints());
                helper.succeed();
            } finally {
                level.removeBlock(chest, false);
                level.removeBlock(barrel, false);
                TestPlayers.remove(player);
            }
        });
    }

    /**
     * A pinned chest on a station's deck keeps its pin through the assembly, which now names its place in the ship's plot, and again once the
     * station is set down, its place back in the world.
     */
    @GameTest(template = "empty", timeoutTicks = 500, batch = BATCH)
    public static void aPinnedChestFollowsItsShipAndBack(GameTestHelper helper) {
        BlockPos pos = new BlockPos(882_000, 200, 3_000);
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel space = TestPlayers.deepSpace(helper);
        space.setChunkForced(pos.getX() >> 4, pos.getZ() >> 4, true);
        helper.runAfterDelay(5, () -> {
            AeronauticsGameTests.clearArea(server, space, pos);
            int x = pos.getX(), y = pos.getY(), z = pos.getZ();
            AeronauticsGameTests.command(server, space, pos, "setblock " + x + " " + y + " " + z + " void_reclaimer:station_core[facing=north]");
            AeronauticsGameTests.command(server, space, pos, "fill " + x + " " + y + " " + (z + 1) + " " + x + " " + y + " " + (z + 3) + " minecraft:stone");
            BlockPos chest = pos.offset(0, 1, 2);
            space.setBlock(chest, Blocks.CHEST.defaultBlockState(), 3);
            UUID id = BlockIdentity.idOf(space.getBlockEntity(chest)).orElseThrow();
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, x + 0.5, y + 2, z + 20.5);
            player.setData(ModAttachments.HUD_MARKS, new HudMarks(List.of(pinOf(space, chest, id)), List.of(), com.voidreclaimer.marks.Waypoints.NONE));
            StationCoreBlockEntity core = (StationCoreBlockEntity) space.getBlockEntity(pos);
            core.setStationName("Pin Hull");
            helper.assertTrue(StationAssembly.assemble(core) == StationAssembly.Result.ASSEMBLED, "assembly failed");
            helper.runAfterDelay(10, () -> {
                List<String> problems = new ArrayList<>();
                StationCoreBlockEntity moved = StationGameTests.coreOf(space, "Pin Hull");
                if (moved == null || moved.ship() == null) {
                    TestPlayers.remove(player);
                    AeronauticsGameTests.clearArea(server, space, pos);
                    helper.fail("no assembled core named Pin Hull");
                    return;
                }
                HudPins.resolve(player);
                List<HudMarks.Pin> aboard = marks(player).pins();
                if (aboard.size() != 1 || Ships.shipAt(space, aboard.get(0).place().pos()) == null
                        || !aboard.get(0).id().equals(Optional.of(id)) || aboard.get(0).lastWorld().get().distanceTo(Vec3.atCenterOf(chest)) > 1.0) {
                    problems.add("assembled, the pin reads " + aboard);
                }
                StationAssembly.Result result = StationAssembly.disassemble(moved);
                helper.runAfterDelay(10, () -> {
                    if (result != StationAssembly.Result.DISASSEMBLED) {
                        StationGameTests.remove(server, space, pos, "\"Pin Hull\"");
                        problems.add("setting down: " + result);
                    } else {
                        HudPins.resolve(player);
                        List<HudMarks.Pin> down = marks(player).pins();
                        if (down.size() != 1 || Ships.inPlots(space, down.get(0).place().pos())
                                || !(space.getBlockEntity(down.get(0).place().pos()) instanceof ChestBlockEntity)) {
                            problems.add("set down, the pin reads " + down);
                        }
                    }
                    TestPlayers.remove(player);
                    AeronauticsGameTests.clearArea(server, space, pos);
                    helper.assertTrue(problems.isEmpty(), String.join("; ", problems));
                    helper.succeed();
                });
            });
        });
    }

    /** A pinned chest aboard a deck keeps its pin; the moment the deck is removed its plot lingers, and the pin is dropped. */
    @GameTest(template = "empty", timeoutTicks = 300, batch = BATCH)
    public static void aLingeringPlotDropsItsPin(GameTestHelper helper) {
        BlockPos pos = new BlockPos(883_000, 80, 23_000);
        ServerLevel space = TestPlayers.deepSpace(helper);
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, pos, 1, new Quaterniond(), (level, top) -> level.setBlock(top, Blocks.CHEST.defaultBlockState(), 3));
            boolean removed = false;
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 0.5, pos.getY() + 3, pos.getZ() + 20.5);
            try {
                BlockEntity chest = null;
                for (BlockEntity entity : Ships.entitiesOf(space, deck.ship())) {
                    if (entity instanceof ChestBlockEntity) {
                        chest = entity;
                    }
                }
                helper.assertTrue(chest != null, "no chest aboard the deck");
                BlockPos plot = chest.getBlockPos();
                UUID id = BlockIdentity.idOf(chest).orElseThrow();
                HudMarks.Pin pin = new HudMarks.Pin(GlobalPos.of(space.dimension(), plot), Optional.of(id),
                        Optional.of(Ships.worldCentre(space, plot)), Optional.of(BuiltInRegistries.BLOCK.getKey(Blocks.CHEST)));
                HudMarks.Pin byPlace = HudMarks.Pin.at(GlobalPos.of(space.dimension(), plot));
                player.setData(ModAttachments.HUD_MARKS, new HudMarks(List.of(pin), List.of(), com.voidreclaimer.marks.Waypoints.NONE));
                HudPins.resolve(player);
                helper.assertTrue(marks(player).pins().size() == 1 && marks(player).pins().get(0).place().pos().equals(plot),
                        "the chest aboard lost its pin: " + marks(player).pins());
                deck.remove(space);
                removed = true;
                // In the same tick: another test's new ship could take the freed plot a few ticks later.
                helper.assertTrue(Ships.lingering(space, plot) && Ships.removedPlot(space, plot), "the removed deck's plot is not removed at " + plot);
                player.setData(ModAttachments.HUD_MARKS, new HudMarks(List.of(pin, byPlace), List.of(), com.voidreclaimer.marks.Waypoints.NONE));
                HudPins.resolve(player);
                helper.assertTrue(marks(player).pins().isEmpty(), "pins in a removed ship's lingering plot were kept: " + marks(player).pins());
                helper.succeed();
            } finally {
                if (!removed) {
                    deck.remove(space);
                }
                TestPlayers.remove(player);
            }
        });
    }

    /**
     * A pinned chest aboard a deck whose ship only unloads (its holding chunk let go, as Sable does) keeps its pin as it was, the one by id
     * and the one by place: Sable empties an unloaded ship's plot slot as it does a removed one's, so it reads as lingering, but its
     * blocks are only out of reach for now.
     */
    @GameTest(template = "empty", timeoutTicks = 300, batch = BATCH)
    public static void anUnloadedShipKeepsItsPins(GameTestHelper helper) {
        BlockPos pos = new BlockPos(884_000, 80, 23_000);
        ServerLevel space = TestPlayers.deepSpace(helper);
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, pos, 1, new Quaterniond(), (level, top) -> level.setBlock(top, Blocks.CHEST.defaultBlockState(), 3));
            boolean unloaded = false;
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 0.5, pos.getY() + 3, pos.getZ() + 20.5);
            try {
                BlockEntity chest = null;
                for (BlockEntity entity : Ships.entitiesOf(space, deck.ship())) {
                    if (entity instanceof ChestBlockEntity) {
                        chest = entity;
                    }
                }
                helper.assertTrue(chest != null, "no chest aboard the deck");
                BlockPos plot = chest.getBlockPos();
                UUID id = BlockIdentity.idOf(chest).orElseThrow();
                HudMarks.Pin pin = new HudMarks.Pin(GlobalPos.of(space.dimension(), plot), Optional.of(id),
                        Optional.of(Ships.worldCentre(space, plot)), Optional.of(BuiltInRegistries.BLOCK.getKey(Blocks.CHEST)));
                HudMarks.Pin byPlace = new HudMarks.Pin(GlobalPos.of(space.dimension(), plot.above()), Optional.empty(), Optional.empty(),
                        Optional.of(BuiltInRegistries.BLOCK.getKey(Blocks.CHEST)));
                dev.ryanhcode.sable.api.sublevel.SubLevelContainer.getContainer(space).removeSubLevel(deck.ship(),
                        dev.ryanhcode.sable.sublevel.storage.SubLevelRemovalReason.UNLOADED);
                unloaded = true;
                helper.assertTrue(Ships.lingering(space, plot) && !Ships.removedPlot(space, plot),
                        "the unloaded deck's plot reads lingering " + Ships.lingering(space, plot) + ", removed " + Ships.removedPlot(space, plot));
                List<HudMarks.Pin> both = List.of(pin, byPlace);
                player.setData(ModAttachments.HUD_MARKS, new HudMarks(both, List.of(), com.voidreclaimer.marks.Waypoints.NONE));
                HudPins.resolve(player);
                helper.assertTrue(marks(player).pins().equals(both), "pins aboard an unloaded ship changed: " + marks(player).pins());
                helper.succeed();
            } finally {
                if (!unloaded) {
                    deck.remove(space);
                }
                TestPlayers.remove(player);
            }
        });
    }
}
