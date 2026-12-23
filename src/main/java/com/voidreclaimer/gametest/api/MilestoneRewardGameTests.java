package com.voidreclaimer.gametest.api;

import com.simibubi.create.AllDataComponents;
import com.simibubi.create.AllItems;
import com.simibubi.create.content.schematics.SchematicInstances;
import com.simibubi.create.content.schematics.requirement.ItemRequirement;
import com.voidreclaimer.dust.DustData;
import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.VoidReclaimerRegistries;
import com.voidreclaimer.api.milestone.Milestone;
import com.voidreclaimer.blueprint.BlueprintFiles;
import com.voidreclaimer.blueprint.PackSchematics;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestCommands;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.link.LinkState;
import com.voidreclaimer.nanite.GhostPrint;
import com.voidreclaimer.nanite.SchematicPrint;
import com.voidreclaimer.network.BlueprintFilePayload;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.replicator.Milestones;
import com.voidreclaimer.replicator.Replicator;
import com.voidreclaimer.replicator.ReplicatorData;
import com.voidreclaimer.replicator.ReplicatorLogic;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Vec3i;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * What a milestone gives ({@code replicator/MilestoneRewards}), by the test pack's {@code void_reclaimer_test:rewarded}, whose loot table gives
 * three echo shards and a Create schematic of the pack's own structure; and what Starship gives.
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class MilestoneRewardGameTests {
    private static final ResourceKey<Milestone> REWARDED = ResourceKey.create(VoidReclaimerRegistries.MILESTONE,
            ResourceLocation.fromNamespaceAndPath("void_reclaimer_test", "rewarded"));
    private static final ResourceLocation BOX = ResourceLocation.fromNamespaceAndPath("void_reclaimer_test", "relic/test_box");

    private MilestoneRewardGameTests() {}

    /** Takes the milestone away, as {@code /void_reclaimer milestone revoke} does. */
    private static void revoke(ServerPlayer player, ResourceKey<Milestone> milestone) {
        ReplicatorData data = Replicator.data(player);
        List<ResourceKey<Milestone>> left = new ArrayList<>(data.unlocked());
        left.remove(milestone);
        Replicator.store(player, new ReplicatorData(data.jobs(), data.buffer(), left, data.blocksPlaced(), data.itemsMade(), data.dimensionsVisited()));
    }

    /** How many shards and schematics of {@code structure} are among {@code stacks}: "3 shards, 1 schematics". */
    private static String count(Iterable<ItemStack> stacks, ResourceLocation structure) {
        int shards = 0;
        int schematics = 0;
        for (ItemStack stack : stacks) {
            shards += stack.is(Items.ECHO_SHARD) ? stack.getCount() : 0;
            schematics += stack.is(AllItems.SCHEMATIC.get()) && structure.equals(PackSchematics.structure(stack)) ? stack.getCount() : 0;
        }
        return shards + " shards, " + schematics + " schematics";
    }

    /** Reached twice, with the milestone taken away between, and after a log-out and back in, it has given once. */
    @GameTest(template = "empty")
    public static void aMilestoneGivesItsRewardOnce(GameTestHelper helper) {
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, 1_689_500.5, 80, 0.5);
        try {
            player.getInventory().clearContent();
            Replicator.grant(player, REWARDED);
            String first = count(player.getInventory().items, BOX);
            revoke(player, REWARDED);
            helper.assertTrue(!Replicator.data(player).isUnlocked(REWARDED), "the milestone was not taken away");
            Replicator.grant(player, REWARDED);
            String again = count(player.getInventory().items, BOX);
            player = TestPlayers.rejoin(helper, player);
            String back = count(player.getInventory().items, BOX);
            helper.assertTrue(first.equals("3 shards, 1 schematics"), "the milestone gave " + first);
            helper.assertTrue(again.equals(first), "reached again it left " + again);
            helper.assertTrue(back.equals(first), "after a log-in the player has " + back);
            helper.succeed();
        } finally {
            TestPlayers.remove(player);
        }
    }

    /** A save whose milestone was reached before it gave anything gets nothing at a log-in, and the reward when it is reached again. */
    @GameTest(template = "empty")
    public static void aMilestoneReachedBeforeItsRewardGivesNone(GameTestHelper helper) {
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, 1_689_500.5, 80, 100.5);
        try {
            player.getInventory().clearContent();
            Replicator.store(player, Replicator.data(player).withUnlocked(REWARDED)); // as a save from before the reward holds it: no event
            String before = count(player.getInventory().items, BOX);
            player = TestPlayers.rejoin(helper, player);
            String after = count(player.getInventory().items, BOX);
            List<String> why = whyReward(player, REWARDED);
            revoke(player, REWARDED);
            Replicator.grant(player, REWARDED);
            String again = count(player.getInventory().items, BOX);
            helper.assertTrue(before.equals("0 shards, 0 schematics") && after.equals(before), "with an old save's milestone the player had " + before + ", after a log-in " + after);
            helper.assertTrue(why.size() == 1 && why.get(0).contains(": not given, "), "the readout says " + why);
            helper.assertTrue(again.equals("3 shards, 1 schematics"), "reached from now on it gave " + again);
            helper.succeed();
        } finally {
            TestPlayers.remove(player);
        }
    }

    /** What the packs could not give as a milestone was reached is saved as owed: a log-in gives it once they can, only while the milestone is held, and once. */
    @GameTest(template = "empty")
    public static void aLogInGivesWhatWasOwed(GameTestHelper helper) {
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, 1_689_500.5, 80, 1000.5);
        try {
            player.getInventory().clearContent();
            // As it is saved once the reward's loot table was missing: the table is there now.
            var owes = new com.voidreclaimer.replicator.MilestoneRewards(List.of(), List.of(REWARDED.location()));
            player.setData(ModAttachments.MILESTONE_REWARDS, owes);
            player = TestPlayers.rejoin(helper, player);
            String taken = count(player.getInventory().items, BOX);
            Replicator.store(player, Replicator.data(player).withUnlocked(REWARDED));
            List<String> why = whyReward(player, REWARDED);
            player = TestPlayers.rejoin(helper, player);
            String after = count(player.getInventory().items, BOX);
            var had = player.getData(ModAttachments.MILESTONE_REWARDS);
            player = TestPlayers.rejoin(helper, player);
            String later = count(player.getInventory().items, BOX);
            helper.assertTrue(taken.equals("0 shards, 0 schematics"), "a milestone taken away gave " + taken);
            helper.assertTrue(why.size() == 1 && why.get(0).contains(": owed, "), "the readout says " + why);
            helper.assertTrue(after.equals("3 shards, 1 schematics"), "the log-in gave " + after);
            helper.assertTrue(had.owed().isEmpty() && had.given().equals(List.of(REWARDED.location())), "saved after it: " + had);
            helper.assertTrue(later.equals(after), "the next log-in left " + later);
            var list = new net.minecraft.nbt.ListTag();
            list.add(net.minecraft.nbt.StringTag.valueOf(REWARDED.location().toString()));
            var old = com.voidreclaimer.replicator.MilestoneRewards.CODEC.parse(net.minecraft.nbt.NbtOps.INSTANCE, list).getOrThrow();
            helper.assertTrue(old.given().equals(List.of(REWARDED.location())) && old.owed().isEmpty(), "a bare list is read as " + old);
            helper.succeed();
        } finally {
            TestPlayers.remove(player);
        }
    }

    /** A command that grants the milestone gives its reward there and then, and a second time nothing more. */
    @GameTest(template = "empty")
    public static void theGrantCommandGivesTheReward(GameTestHelper helper) {
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, 1_689_500.5, 80, 500.5);
        try {
            player.getInventory().clearContent();
            var source = player.createCommandSourceStack().withPermission(4);
            player.server.getCommands().performPrefixedCommand(source, "void_reclaimer milestone grant @s " + REWARDED.location());
            String first = count(player.getInventory().items, BOX);
            player.server.getCommands().performPrefixedCommand(source, "void_reclaimer milestone revoke @s " + REWARDED.location());
            player.server.getCommands().performPrefixedCommand(source, "void_reclaimer milestone grant @s " + REWARDED.location());
            String again = count(player.getInventory().items, BOX);
            helper.assertTrue(first.equals("3 shards, 1 schematics"), "the command gave " + first);
            helper.assertTrue(again.equals(first), "granted again it left " + again);
            helper.succeed();
        } finally {
            TestPlayers.remove(player);
        }
    }

    /** {@code milestone why} says what became of each milestone's reward, and asking gives nothing. */
    @GameTest(template = "empty")
    public static void theReadoutSaysWhatBecameOfAReward(GameTestHelper helper) {
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, 1_689_500.5, 80, 900.5);
        try {
            player.getInventory().clearContent();
            ResourceKey<Milestone> noTable = ResourceKey.create(VoidReclaimerRegistries.MILESTONE, ResourceLocation.fromNamespaceAndPath("void_reclaimer_test", "owed_table"));
            ResourceKey<Milestone> noPlan = ResourceKey.create(VoidReclaimerRegistries.MILESTONE, ResourceLocation.fromNamespaceAndPath("void_reclaimer_test", "owed_plan"));
            List<String> before = whyReward(player, REWARDED);
            boolean gaveNothing = player.getInventory().isEmpty() && player.getData(ModAttachments.MILESTONE_REWARDS).given().isEmpty();
            for (ResourceKey<Milestone> key : List.of(REWARDED, noTable, noPlan)) {
                Replicator.grant(player, key);
            }
            List<String> after = whyReward(player, REWARDED);
            List<String> table = whyReward(player, noTable);
            List<String> plan = whyReward(player, noPlan);
            List<String> none = whyReward(player, Milestones.FIRST_DUST);
            helper.assertTrue(before.size() == 1 && before.get(0).endsWith("given when the milestone is reached"), "before it is reached: " + before);
            helper.assertTrue(gaveNothing, "asking gave the reward");
            helper.assertTrue(after.size() == 1 && after.get(0).contains(": given; "), "once given: " + after);
            helper.assertTrue(table.size() == 1 && table.get(0).contains("no datapack has this loot table"), "with no loot table: " + table);
            helper.assertTrue(plan.size() == 1 && plan.get(0).contains(": owed, "), "with no structure: " + plan);
            helper.assertTrue(none.isEmpty(), "a milestone with no reward: " + none);
            helper.succeed();
        } finally {
            TestPlayers.remove(player);
        }
    }

    /** The lines of {@code milestone why} about the reward. */
    private static List<String> whyReward(ServerPlayer player, ResourceKey<Milestone> milestone) {
        return TestCommands.run(player.createCommandSourceStack().withPermission(4), "void_reclaimer milestone why @s " + milestone.location())
                .stream().filter(line -> line.startsWith("reward ")).toList();
    }

    /** Dead, or with the mind in another body, the player's reward waits in the Replicator, which death leaves alone, and is there afterwards. */
    @GameTest(template = "empty")
    public static void aRewardWaitsForThePlayersOwnBody(GameTestHelper helper) {
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, 1_689_500.5, 80, 600.5);
        ServerPlayer linked = TestPlayers.survivalInDeepSpace(helper, 1_689_500.5, 80, 700.5);
        try {
            player.getInventory().clearContent();
            player.setHealth(0);
            Replicator.grant(player, REWARDED);
            String dead = count(player.getInventory().items, BOX);
            player = player.server.getPlayerList().respawn(player, false, Entity.RemovalReason.KILLED);
            Replicator.collect(player);
            String back = count(player.getInventory().items, BOX);

            linked.getInventory().clearContent();
            var seat = new LinkState.Place(linked.level().dimension(), linked.position(), 0f, 0f);
            linked.setData(ModAttachments.LINK, new LinkState(Optional.of(new LinkState.Link(new UUID(1_689_500L, 1L), 0L, new CompoundTag(), seat,
                    Optional.of(new UUID(1_689_500L, 2L)), 0L, false, 0L)), List.of(), List.of(), List.of()));
            Replicator.grant(linked, REWARDED);
            String away = count(linked.getInventory().items, BOX);
            String waits = count(Replicator.data(linked).buffer(), BOX);
            linked.setData(ModAttachments.LINK, LinkState.NONE);

            helper.assertTrue(dead.equals("0 shards, 0 schematics"), "a dead player's inventory was given " + dead);
            helper.assertTrue(back.equals("3 shards, 1 schematics"), "after the respawn Collect brought " + back);
            helper.assertTrue(away.equals("0 shards, 0 schematics") && waits.equals("3 shards, 1 schematics"),
                    "linked, the body the mind is in was given " + away + " and the Replicator's output " + waits);
            helper.succeed();
        } finally {
            TestPlayers.remove(player);
            TestPlayers.remove(linked);
        }
    }

    /** A reward whose loot table no pack has, or that asks for a schematic of a structure no pack has, gives nothing and is still owed: a mended pack gives it. */
    @GameTest(template = "empty")
    public static void aRewardNoPackCanGiveIsStillOwed(GameTestHelper helper) {
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, 1_689_500.5, 80, 800.5);
        try {
            player.getInventory().clearContent();
            for (String owed : List.of("owed_table", "owed_plan")) {
                ResourceLocation id = ResourceLocation.fromNamespaceAndPath("void_reclaimer_test", owed);
                Replicator.grant(player, ResourceKey.create(VoidReclaimerRegistries.MILESTONE, id));
                List<ResourceLocation> given = player.getData(ModAttachments.MILESTONE_REWARDS).given();
                helper.assertTrue(player.getInventory().isEmpty() && Replicator.data(player).buffer().isEmpty(), owed + " gave " + player.getInventory().items);
                helper.assertTrue(!given.contains(id), owed + " counts as given: " + given);
                List<ResourceLocation> owes = player.getData(ModAttachments.MILESTONE_REWARDS).owed();
                helper.assertTrue(owes.contains(id), owed + " is not owed: " + owes);
            }
            Replicator.grant(player, REWARDED);
            helper.assertTrue(player.getData(ModAttachments.MILESTONE_REWARDS).given().equals(List.of(REWARDED.location())), "given is "
                    + player.getData(ModAttachments.MILESTONE_REWARDS).given());
            helper.succeed();
        } finally {
            TestPlayers.remove(player);
        }
    }

    /**
     * With no room for all of it, in survival and in creative, the rest of the reward waits in the Replicator's output, nothing is dropped or
     * lost, and Collect brings as much as fits each time.
     */
    @GameTest(template = "empty")
    public static void aRewardWithNoRoomWaitsInTheReplicator(GameTestHelper helper) {
        for (GameType mode : List.of(GameType.SURVIVAL, GameType.CREATIVE)) {
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, 1_689_500.5, 80, 200.5);
            try {
                player.setGameMode(mode);
                for (int slot = 0; slot < player.getInventory().items.size(); slot++) {
                    player.getInventory().items.set(slot, new ItemStack(Items.COBBLESTONE, 64));
                }
                // One more shard fits here.
                player.getInventory().items.set(5, new ItemStack(Items.ECHO_SHARD, 63));
                Replicator.grant(player, REWARDED);
                String waits = count(Replicator.data(player).buffer(), BOX);
                int dropped = player.serverLevel().getEntitiesOfClass(ItemEntity.class, player.getBoundingBox().inflate(8)).size();
                player.getInventory().items.set(3, ItemStack.EMPTY);
                Replicator.collect(player);
                String one = count(player.getInventory().items, BOX);
                String left = count(Replicator.data(player).buffer(), BOX);
                player.getInventory().items.set(4, ItemStack.EMPTY);
                Replicator.collect(player);
                String got = count(player.getInventory().items, BOX);
                helper.assertTrue(waits.equals("2 shards, 1 schematics"), mode + ": with room for one shard the Replicator's output holds " + waits);
                helper.assertTrue(dropped == 0, mode + ": " + dropped + " items were dropped");
                helper.assertTrue(one.equals("66 shards, 0 schematics") && left.equals("0 shards, 1 schematics"),
                        mode + ": with one slot free Collect left the inventory " + one + " and the output " + left);
                helper.assertTrue(got.equals("66 shards, 1 schematics"), mode + ": Collect brought " + got);
            } finally {
                TestPlayers.remove(player);
            }
        }
        helper.succeed();
    }

    /** Starship gives one Create schematic of the first ship, named, not placed yet, knowing the ship's size. */
    @GameTest(template = "empty")
    public static void starshipGivesTheFirstShipsSchematic(GameTestHelper helper) {
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, 1_689_500.5, 80, 300.5);
        try {
            player.getInventory().clearContent();
            Replicator.grant(player, Milestones.STARSHIP);
            List<ItemStack> got = player.getInventory().items.stream().filter(stack -> stack.is(AllItems.SCHEMATIC.get())).toList();
            helper.assertTrue(got.size() == 1 && got.getFirst().getCount() == 1, "Starship gave " + got);
            ItemStack ship = got.getFirst();
            helper.assertTrue(VoidReclaimer.id("first_ship").equals(PackSchematics.structure(ship)), "it is of " + PackSchematics.structure(ship));
            helper.assertTrue(Boolean.FALSE.equals(ship.get(AllDataComponents.SCHEMATIC_DEPLOYED)), "it is placed already");
            helper.assertTrue(new Vec3i(11, 4, 10).equals(ship.get(AllDataComponents.SCHEMATIC_BOUNDS)), "its size is " + ship.get(AllDataComponents.SCHEMATIC_BOUNDS));
            helper.assertTrue(ship.getHoverName().getString().equals("First Ship"), "it is named " + ship.getHoverName().getString());
            helper.succeed();
        } finally {
            TestPlayers.remove(player);
        }
    }

    /** The Replicator's recipe for a lost one makes the very schematic Starship gives, its size as the structure is in the packs loaded now. */
    @GameTest(template = "empty")
    public static void theReplicatorMakesAnotherFirstShipSchematic(GameTestHelper helper) {
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, 1_689_500.5, 80, 1100.5);
        try {
            player.getInventory().clearContent();
            Replicator.grant(player, Milestones.STARSHIP);
            ItemStack gift = player.getInventory().items.stream().filter(stack -> stack.is(AllItems.SCHEMATIC.get())).findFirst().orElseThrow().copy();
            player.getInventory().clearContent();
            player.setData(ModAttachments.DUST, DustData.of(0, 2, 0, 4));
            var queued = Replicator.queue(player, VoidReclaimer.id("replicator/first_ship_schematic"));
            helper.assertTrue(queued == ReplicatorLogic.QueueResult.QUEUED, "the recipe was not queued: " + queued);
            ReplicatorData data = Replicator.data(player);
            Replicator.store(player, data.withJobs(List.of(data.jobs().get(0).withProgress(data.jobs().get(0).total() - 1))));
            player.doTick();
            player.doTick();
            ItemStack made = player.getInventory().items.stream().filter(stack -> stack.is(AllItems.SCHEMATIC.get())).findFirst().orElse(ItemStack.EMPTY);
            helper.assertTrue(ItemStack.matches(gift, made), "Starship gave " + gift.getComponentsPatch() + " and the Replicator made " + made.getComponentsPatch());
            helper.succeed();
        } finally {
            TestPlayers.remove(player);
        }
    }

    /** The outline a client shows comes from the server: a player who carries the schematic is sent the whole structure, one who doesn't is not. */
    @GameTest(template = "empty")
    public static void theFirstShipsPlanIsSentToWhoCarriesIt(GameTestHelper helper) throws java.io.IOException {
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, 1_689_500.5, 80, 400.5);
        try {
            player.getInventory().clearContent();
            ResourceLocation ship = VoidReclaimer.id("first_ship");
            TestPlayers.Recorder sent = TestPlayers.record(player, BlueprintFilePayload.Data.TYPE);
            BlueprintFiles.answer(player, PackSchematics.owner(ship), PackSchematics.file(ship));
            int without = sent.lastSent(BlueprintFilePayload.Data.class).bytes().length;
            Replicator.grant(player, Milestones.STARSHIP);
            BlueprintFiles.answer(player, PackSchematics.owner(ship), PackSchematics.file(ship));
            byte[] bytes = sent.lastSent(BlueprintFilePayload.Data.class).bytes();
            helper.assertTrue(without == 0, "a player without the schematic was sent " + without + " bytes");
            helper.assertTrue(bytes.length > 0, "the plan was refused to a player who carries it");
            var plan = new net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate();
            plan.load(helper.getLevel().holderLookup(net.minecraft.core.registries.Registries.BLOCK),
                    net.minecraft.nbt.NbtIo.readCompressed(new java.io.ByteArrayInputStream(bytes), net.minecraft.nbt.NbtAccounter.unlimitedHeap()));
            helper.assertTrue(new Vec3i(11, 4, 10).equals(plan.getSize()), "the plan sent is " + plan.getSize());
            helper.succeed();
        } finally {
            TestPlayers.remove(player);
        }
    }

    /** The Codex says the Nanite Swarm prints the plan: set down in space, a use beside it places the first of its blocks from the pack, where the plan has them. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void theSwarmPrintsFromStarshipsSchematic(GameTestHelper helper) {
        BlockPos corner = new BlockPos(1_689_400, 200, 900);
        ServerLevel space = TestPlayers.deepSpace(helper);
        TestAreas.inEntityTickingArea(helper, space, corner, 12, () -> {
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, corner.getX() - 2.5, corner.getY(), corner.getZ() + 4.5);
            var box = BlockPos.betweenClosedStream(corner, corner.offset(10, 3, 9)).map(BlockPos::immutable).toList();
            try {
                player.getInventory().clearContent();
                Replicator.grant(player, Milestones.STARSHIP);
                ItemStack schematic = player.getInventory().items.stream().filter(stack -> stack.is(AllItems.SCHEMATIC.get())).findFirst().orElse(ItemStack.EMPTY).copy();
                // As Create's client places it.
                schematic.set(AllDataComponents.SCHEMATIC_DEPLOYED, true);
                schematic.set(AllDataComponents.SCHEMATIC_ANCHOR, corner);
                SchematicInstances.clearHash(schematic);
                player.getInventory().clearContent();
                player.getInventory().setItem(9, schematic);
                var plan = SchematicPrint.plan(space, schematic);
                helper.assertTrue(plan != null, "the Swarm can't read it");
                var needs = new LinkedHashMap<Item, Integer>();
                box.forEach(at -> ItemRequirement.of(plan.getBlockState(at), plan.getBlockEntity(at)).getRequiredItems()
                        .forEach(one -> needs.merge(one.stack.getItem(), one.stack.getCount(), Integer::sum)));
                int slot = 10;
                for (var need : needs.entrySet()) {
                    player.getInventory().setItem(slot++, new ItemStack(need.getKey(), need.getValue()));
                }
                GhostPrint.Result said = GhostPrint.use(player);
                List<BlockPos> placed = box.stream().filter(at -> !space.getBlockState(at).isAir()).toList();
                helper.assertTrue(said == GhostPrint.Result.PRINTED && placed.size() == Config.PRINT_CELLS.get(), "a use beside it said " + said + " and placed " + placed);
                for (BlockPos at : placed) {
                    helper.assertTrue(space.getBlockState(at).is(plan.getBlockState(at).getBlock()), "at " + at + " it placed " + space.getBlockState(at)
                            + ", the plan has " + plan.getBlockState(at));
                }
                helper.succeed();
            } finally {
                box.forEach(at -> space.setBlock(at, Blocks.AIR.defaultBlockState(), 3));
                TestPlayers.remove(player);
            }
        });
    }
}
