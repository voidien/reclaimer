package com.voidreclaimer.gametest.world;

import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.earth.RuinedEarth;
import com.voidreclaimer.gametest.TestEventListeners;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.gametest.earth.SpireGameTests;
import com.voidreclaimer.monolith.MonolithBlockEntity;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.registry.ModDataComponents;
import com.voidreclaimer.registry.ModItems;
import com.voidreclaimer.relic.Archive;
import com.voidreclaimer.relic.Archives;
import com.voidreclaimer.relic.Relics;
import com.voidreclaimer.replicator.Milestones;
import com.voidreclaimer.replicator.Replicator;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Decoding at a Monolith. The archive belongs to the whole world, so each test has its own batch: tests in one batch run side by side. */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class ArchiveGameTests {
    private static final int TICKS = 20;
    private static final long NOW = 10_000L;

    private ArchiveGameTests() {}

    private static int decodeTicks() {
        return Config.RELIC_DECODE_SECONDS.get() * TICKS;
    }

    private static ItemStack holding(Item item, int count, ResourceLocation kind) {
        ItemStack stack = new ItemStack(item, count);
        stack.set(ModDataComponents.RELIC_KIND.get(), kind);
        return stack;
    }

    /** A Monolith on Earth with an empty archive, which is emptied again afterwards. */
    private static void monolith(GameTestHelper helper, BlockPos pos, Consumer<MonolithBlockEntity> test) {
        ServerLevel earth = helper.getLevel().getServer().getLevel(RuinedEarth.DIMENSION);
        SpireGameTests.forceChunks(earth, pos, 1, true);
        helper.runAfterDelay(5, () -> {
            earth.setData(ModAttachments.ARCHIVE, Archive.EMPTY);
            earth.setBlock(pos, ModBlocks.DATA_MONOLITH.get().defaultBlockState(), 3);
            try {
                test.accept((MonolithBlockEntity) earth.getBlockEntity(pos));
                helper.succeed();
            } finally {
                earth.setData(ModAttachments.ARCHIVE, Archive.EMPTY);
                ((MonolithBlockEntity) earth.getBlockEntity(pos)).archive().setStackInSlot(0, ItemStack.EMPTY);
                earth.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
                SpireGameTests.forceChunks(earth, pos, 1, false);
            }
        });
    }

    /** A Data Core decodes in its own time, on the world's clock, and goes in the doing. A dark Monolith holds its place. */
    @GameTest(template = "empty", timeoutTicks = 100, batch = "archive_time")
    public static void aCoreDecodesInItsTime(GameTestHelper helper) {
        monolith(helper, new BlockPos(32, 90, 32), monolith -> {
            ServerLevel earth = (ServerLevel) monolith.getLevel();
            monolith.archive().setStackInSlot(0, holding(ModItems.DATA_CORE.get(), 2, Relics.SHIP));
            Archives.tick(earth, monolith, NOW, false);
            helper.assertTrue(monolith.decodedAt() == 0L, "it started in the dark");
            Archives.tick(earth, monolith, NOW, true);
            helper.assertTrue(monolith.decodedAt() == NOW + decodeTicks(), "it finishes at " + monolith.decodedAt());
            Archives.tick(earth, monolith, NOW + decodeTicks() - 1, true);
            helper.assertTrue(Archives.of(earth.getServer()).total() == 0, "it finished early");
            long before = monolith.decodedAt();
            Archives.tick(earth, monolith, NOW + decodeTicks(), false);
            helper.assertTrue(Archives.of(earth.getServer()).total() == 0, "it finished in the dark");
            helper.assertTrue(monolith.decodedAt() > before, "a dark second cost it nothing");
            Archives.tick(earth, monolith, NOW + 2L * decodeTicks(), true);
            helper.assertTrue(Archives.of(earth.getServer()).count(Relics.SHIP) == 1, "decoded " + Archives.of(earth.getServer()).decoded());
            helper.assertTrue(monolith.archive().getStackInSlot(0).getCount() == 1, "the core is not spent: " + monolith.archive().getStackInSlot(0));
            helper.assertTrue(monolith.decodedAt() == 0L, "it is still decoding");
        });
    }

    /** Shards wait until there are enough of a kind, then go all together. */
    @GameTest(template = "empty", timeoutTicks = 100, batch = "archive_shards")
    public static void shardsMakeOneLog(GameTestHelper helper) {
        monolith(helper, new BlockPos(64, 90, 32), monolith -> {
            ServerLevel earth = (ServerLevel) monolith.getLevel();
            int needed = Config.RELIC_SHARDS_A_LOG.get();
            monolith.archive().setStackInSlot(0, holding(ModItems.DATA_SHARD.get(), needed - 1, Relics.MIND));
            Archives.tick(earth, monolith, NOW, true);
            helper.assertTrue(monolith.decodedAt() == 0L, "it started with too few shards");
            helper.assertTrue(Archives.state(earth, monolith) == Archives.State.NEEDS_SHARDS, "state " + Archives.state(earth, monolith));
            monolith.archive().setStackInSlot(0, holding(ModItems.DATA_SHARD.get(), needed + 1, Relics.MIND));
            Archives.tick(earth, monolith, NOW, true);
            Archives.tick(earth, monolith, NOW + decodeTicks(), true);
            helper.assertTrue(Archives.of(earth.getServer()).count(Relics.MIND) == 1, "decoded " + Archives.of(earth.getServer()).decoded());
            helper.assertTrue(monolith.archive().getStackInSlot(0).getCount() == 1, "shards left: " + monolith.archive().getStackInSlot(0));
        });
    }

    /** Logs come in story order within a kind, and reach the player as milestones. Taking the core out stops the decode. */
    @GameTest(template = "empty", timeoutTicks = 200, batch = "archive_order")
    public static void logsComeInOrderAndReachThePlayer(GameTestHelper helper) {
        monolith(helper, new BlockPos(96, 90, 32), monolith -> {
            ServerLevel earth = (ServerLevel) monolith.getLevel();
            var access = earth.registryAccess();
            helper.assertTrue(Archives.next(access, Archive.EMPTY, Relics.SHIP).orElseThrow().key().location().getPath().equals("relic_log_the_count"), "the first log is wrong");
            helper.assertTrue(Archives.next(access, Archive.EMPTY.with(Relics.SHIP), Relics.SHIP).orElseThrow().key().location().getPath().equals("relic_log_the_furnaces"), "the second log is wrong");
            ServerPlayer player = TestPlayers.survivalOnRuinedEarth(helper, 96.5, 90, 40.5);
            try {
                ResourceKey<com.voidreclaimer.api.milestone.Milestone> first = Archives.next(access, Archive.EMPTY, Relics.MIND).orElseThrow().key();
                Replicator.checkMilestones(player);
                helper.assertFalse(player.getData(ModAttachments.REPLICATOR).isUnlocked(first), "the log came before it was decoded");
                monolith.archive().setStackInSlot(0, holding(ModItems.DATA_CORE.get(), 1, Relics.MIND));
                Archives.tick(earth, monolith, NOW, true);
                Archives.tick(earth, monolith, NOW + decodeTicks(), true);
                Replicator.checkMilestones(player);
                helper.assertTrue(player.getData(ModAttachments.REPLICATOR).isUnlocked(first), "the log did not reach the player");

                monolith.archive().setStackInSlot(0, holding(ModItems.DATA_CORE.get(), 1, Relics.MIND));
                Archives.tick(earth, monolith, NOW, true);
                helper.assertTrue(monolith.decodedAt() != 0L, "the second core did not start");
                monolith.archive().setStackInSlot(0, ItemStack.EMPTY);
                Archives.tick(earth, monolith, NOW + 1, true);
                helper.assertTrue(monolith.decodedAt() == 0L, "it went on decoding nothing");
            } finally {
                TestPlayers.remove(player);
            }
        });
    }

    /** With every log decoded a kind has nothing new, its core stays, and the last log comes. */
    @GameTest(template = "empty", timeoutTicks = 200, batch = "archive_last")
    public static void theLastLogComesWhenAllAreDecoded(GameTestHelper helper) {
        monolith(helper, new BlockPos(128, 90, 32), monolith -> {
            ServerLevel earth = (ServerLevel) monolith.getLevel();
            var logs = Archives.logs(earth.registryAccess());
            ResourceLocation kept = logs.get(0).kind();
            Archive almost = Archive.EMPTY;
            for (Archives.Log log : logs) {
                almost = log.equals(logs.get(0)) ? almost : almost.with(log.kind());
            }
            helper.assertFalse(Archives.complete(earth.registryAccess(), almost), "one short counted as complete");
            Archive all = almost.with(kept);
            helper.assertTrue(Archives.complete(earth.registryAccess(), all), "all of them did not count");
            earth.setData(ModAttachments.ARCHIVE, all);
            ServerPlayer player = TestPlayers.survivalOnRuinedEarth(helper, 128.5, 90, 40.5);
            try {
                Replicator.checkMilestones(player);
                helper.assertTrue(player.getData(ModAttachments.REPLICATOR).isUnlocked(Milestones.ARCHIVE_COMPLETE), "the last log did not come");
            } finally {
                TestPlayers.remove(player);
            }
            monolith.archive().setStackInSlot(0, holding(ModItems.DATA_CORE.get(), 1, Relics.SHIP));
            helper.assertTrue(Archives.state(earth, monolith) == Archives.State.NOTHING_NEW, "state " + Archives.state(earth, monolith));
            Archives.tick(earth, monolith, NOW, true);
            helper.assertTrue(monolith.decodedAt() == 0L && !monolith.archive().getStackInSlot(0).isEmpty(), "it took a core with nothing new in it");
        });
    }

    /**
     * Each of the five wreck stories (relic-story-logs) holds its own log: the story's design gives its core the story's kind, that kind has
     * one log, and a core of it decodes that log at once, with nothing of the ship's or the mind's decoded yet and those counts left as they
     * were. A second core of a story has nothing new.
     */
    @GameTest(template = "empty", timeoutTicks = 200, batch = "archive_stories")
    public static void eachStoryCoreDecodesItsOwnLog(GameTestHelper helper) {
        monolith(helper, new BlockPos(160, 90, 32), monolith -> {
            ServerLevel earth = (ServerLevel) monolith.getLevel();
            java.util.Map<String, String> stories = java.util.Map.of("survey_ship", "crossed_out", "ore_freighter", "half_a_hold",
                    "lots_ship", "forty_seats", "watch_post", "bearing_held", "unfinished_order", "standing_order");
            var designs = Relics.designs(earth.registryAccess());
            long now = NOW;
            for (var story : stories.entrySet()) {
                ResourceLocation design = VoidReclaimer.id(story.getKey());
                ResourceLocation kind = designs.stream().filter(entry -> entry.id().equals(design)).findFirst().orElseThrow().design().kind();
                var logs = Archives.logs(earth.registryAccess()).stream().filter(log -> log.kind().equals(kind)).toList();
                helper.assertTrue(logs.size() == 1 && logs.get(0).key().location().equals(VoidReclaimer.id("relic_log_" + story.getValue())),
                        story.getKey() + "'s core holds " + kind + ", whose logs are " + logs);
                monolith.archive().setStackInSlot(0, holding(ModItems.DATA_CORE.get(), 2, kind));
                Archives.tick(earth, monolith, now, true);
                Archives.tick(earth, monolith, now + decodeTicks(), true);
                Archive archive = Archives.of(earth.getServer());
                helper.assertTrue(archive.count(kind) == 1, story.getKey() + "'s core decoded " + archive.decoded());
                helper.assertTrue(archive.count(Relics.SHIP) == 0 && archive.count(Relics.MIND) == 0, "a story's core moved its kind's logs on: " + archive.decoded());
                helper.assertTrue(Archives.state(earth, monolith) == Archives.State.NOTHING_NEW, "a second " + story.getKey() + " core: " + Archives.state(earth, monolith));
                now += 2L * decodeTicks();
            }
        });
    }

    /** A log from a pack decodes like any other, and an addon can refuse one, which leaves the core where it was. */
    @GameTest(template = "empty", timeoutTicks = 100, batch = "archive_pack")
    public static void aPackAddsALogAndAnAddonCanRefuseOne(GameTestHelper helper) {
        monolith(helper, new BlockPos(160, 90, 32), monolith -> {
            ServerLevel earth = (ServerLevel) monolith.getLevel();
            ResourceLocation stone = ResourceLocation.fromNamespaceAndPath("void_reclaimer_test", "stone");
            monolith.archive().setStackInSlot(0, holding(ModItems.DATA_CORE.get(), 1, stone));
            Archives.tick(earth, monolith, NOW, true);
            Archives.tick(earth, monolith, NOW + decodeTicks(), true);
            helper.assertTrue(Archives.of(earth.getServer()).count(stone) == 1, "the pack's log did not decode");
            monolith.archive().setStackInSlot(0, holding(ModItems.DATA_CORE.get(), 1, TestEventListeners.REFUSED_LOG_KIND));
            Archives.tick(earth, monolith, NOW, true);
            Archives.tick(earth, monolith, NOW + decodeTicks(), true);
            helper.assertTrue(Archives.of(earth.getServer()).count(TestEventListeners.REFUSED_LOG_KIND) == 0, "a refused log went through");
            helper.assertTrue(!monolith.archive().getStackInSlot(0).isEmpty(), "a refused log spent its core");
        });
    }

    /** A shift-click on a dark Monolith marks it to save, both ways and on both kinds of slot, or a chunk unload would lose shards or give a stack twice. */
    @GameTest(template = "empty", timeoutTicks = 200, batch = "archive_marks")
    public static void aShiftClickOnADarkMonolithIsSaved(GameTestHelper helper) {
        monolith(helper, new BlockPos(224, 90, 32), monolith -> {
            ServerLevel earth = (ServerLevel) monolith.getLevel();
            ServerPlayer player = TestPlayers.survivalOnRuinedEarth(helper, 224.5, 90, 40.5);
            try {
                player.getInventory().clearContent();
                var menu = monolith.createMenu(1, player.getInventory(), player);
                var chunk = earth.getChunkAt(monolith.getBlockPos());
                monolith.archive().setStackInSlot(0, holding(ModItems.DATA_SHARD.get(), 1, Relics.MIND));
                player.getInventory().setItem(10, holding(ModItems.DATA_SHARD.get(), 3, Relics.MIND));

                chunk.setUnsaved(false);
                int fromPack = java.util.stream.IntStream.range(0, menu.slots.size()).filter(i -> menu.slots.get(i).container == player.getInventory() && menu.slots.get(i).getContainerSlot() == 10).findFirst().orElseThrow();
                menu.quickMoveStack(player, fromPack);
                helper.assertTrue(monolith.archive().getStackInSlot(0).getCount() == 4, "the slot holds " + monolith.archive().getStackInSlot(0));
                helper.assertTrue(chunk.isUnsaved(), "shards went in unsaved");

                chunk.setUnsaved(false);
                player.getInventory().setItem(10, ItemStack.EMPTY);
                player.getInventory().setItem(11, holding(ModItems.DATA_SHARD.get(), 62, Relics.MIND));
                for (int slot = 12; slot < 36; slot++) {
                    player.getInventory().setItem(slot, new ItemStack(Items.DIRT, 64));
                }
                for (int slot = 0; slot < 11; slot++) {
                    player.getInventory().setItem(slot, new ItemStack(Items.DIRT, 64));
                }
                menu.quickMoveStack(player, menu.slots.size() - 1);
                helper.assertTrue(monolith.archive().getStackInSlot(0).getCount() == 2, "partly out, the slot holds " + monolith.archive().getStackInSlot(0));
                helper.assertTrue(chunk.isUnsaved(), "a partial take-out went unsaved");

                chunk.setUnsaved(false);
                player.getInventory().clearContent();
                monolith.tributes().setStackInSlot(0, new ItemStack(Items.WHEAT, 5));
                chunk.setUnsaved(false);
                menu.quickMoveStack(player, 0);
                helper.assertTrue(monolith.tributes().getStackInSlot(0).isEmpty(), "the tribute stayed");
                helper.assertTrue(chunk.isUnsaved(), "a tribute came out unsaved");
                player.getInventory().setItem(10, ItemStack.EMPTY);
                for (int slot = 0; slot < 36; slot++) {
                    player.getInventory().setItem(slot, new ItemStack(Items.DIRT, 64));
                }
                player.getInventory().setItem(11, new ItemStack(Items.WHEAT, 60));
                monolith.tributes().setStackInSlot(0, new ItemStack(Items.WHEAT, 10));
                chunk.setUnsaved(false);
                menu.quickMoveStack(player, 0);
                helper.assertTrue(monolith.tributes().getStackInSlot(0).getCount() == 6, "partly out, the tribute slot holds " + monolith.tributes().getStackInSlot(0));
                helper.assertTrue(chunk.isUnsaved(), "a partial tribute went unsaved");
            } finally {
                monolith.tributes().setStackInSlot(0, ItemStack.EMPTY);
                player.getInventory().clearContent();
                TestPlayers.remove(player);
            }
        });
    }

    /** Only what holds a memory goes in the slot, and the slot and the decode survive a save. */
    @GameTest(template = "empty", timeoutTicks = 100, batch = "archive_save")
    public static void theArchiveSlotKeepsItsPlaceThroughASave(GameTestHelper helper) {
        monolith(helper, new BlockPos(192, 90, 32), monolith -> {
            ServerLevel earth = (ServerLevel) monolith.getLevel();
            helper.assertFalse(monolith.archive().isItemValid(0, new ItemStack(Items.DIRT)), "it took dirt");
            helper.assertTrue(monolith.archive().isItemValid(0, new ItemStack(ModItems.DATA_SHARD.get())), "it would not take a shard");
            monolith.archive().setStackInSlot(0, holding(ModItems.DATA_CORE.get(), 3, Relics.SHIP));
            monolith.setDecodedAt(NOW);
            CompoundTag saved = monolith.saveWithoutMetadata(earth.registryAccess());
            monolith.archive().setStackInSlot(0, ItemStack.EMPTY);
            monolith.setDecodedAt(0L);
            monolith.loadWithComponents(saved, earth.registryAccess());
            helper.assertTrue(monolith.decodedAt() == NOW, "the decode came back at " + monolith.decodedAt());
            helper.assertTrue(monolith.archive().getStackInSlot(0).getCount() == 3
                    && Relics.SHIP.equals(monolith.archive().getStackInSlot(0).get(ModDataComponents.RELIC_KIND.get())), "the slot came back as " + monolith.archive().getStackInSlot(0));
        });
    }
}
