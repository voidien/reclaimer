package com.voidreclaimer.gametest.replicator;

import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.dust.DustData;
import com.voidreclaimer.energy.EnergyData;
import com.voidreclaimer.fabricator.Fabricator;
import com.voidreclaimer.fabricator.Fabricator.TreeOutcome;
import com.voidreclaimer.fabricator.FabricatorBlockEntity;
import com.voidreclaimer.fabricator.FabricatorJob;
import com.voidreclaimer.fabricator.FabricatorRules;
import com.voidreclaimer.fabricator.TreePlanner;
import com.voidreclaimer.fabricator.TreeRecipes;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestEventListeners;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.network.FabricatorActionPayload;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.registry.ModBlocks;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * A whole tree of crafts queued as one job (Fabricator step 3, the owner's answers of 2026-11-14: "ask for an item and a count, and the
 * whole tree is shown first and queued all or nothing", "a tree is one entry in the queue"): paid at once, made as one job, given back
 * whole on a cancel, and refused with nothing taken for what a job is refused for and for what can't be planned.
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public class FabricatorTreeGameTests {
    private static ResourceLocation vanilla(String path) {
        return ResourceLocation.withDefaultNamespace(path);
    }

    private static ResourceLocation id(Item item) {
        return ResourceLocation.parse(TreeRecipes.idOf(item));
    }

    private interface Setup {
        void run(ServerLevel level, FabricatorBlockEntity fabricator, ServerPlayer player);
    }

    /** A Fabricator at {@code pos} with a pattern for each of {@code patterns}, and a survival player beside it with {@code items} and full energy. */
    private static void with(GameTestHelper helper, BlockPos pos, List<ItemStack> items, List<ResourceLocation> patterns, Setup body) {
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            level.getEntitiesOfClass(ItemEntity.class, new AABB(pos).inflate(4)).forEach(Entity::discard);
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
            level.setBlock(pos, ModBlocks.FABRICATOR.get().defaultBlockState(), 3);
            FabricatorBlockEntity fabricator = (FabricatorBlockEntity) level.getBlockEntity(pos);
            for (ResourceLocation pattern : patterns) {
                helper.assertTrue(fabricator.savePattern(pattern, 64), "the pattern for " + pattern + " was refused");
            }
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 0.5, pos.getY() + 2, pos.getZ() + 0.5);
            EnergyData energy = player.getData(ModAttachments.ENERGY);
            player.setData(ModAttachments.ENERGY, new EnergyData(energy.capacity(), energy.capacity(), false));
            items.forEach(stack -> player.getInventory().add(stack.copy()));
            body.run(level, fabricator, player);
        });
    }

    private static void done(GameTestHelper helper, ServerLevel level, BlockPos pos, ServerPlayer player) {
        TestPlayers.remove(player);
        level.removeBlock(pos, false);
        level.getEntitiesOfClass(ItemEntity.class, new AABB(pos).inflate(4)).forEach(Entity::discard);
        helper.succeed();
    }

    private static int carried(ServerPlayer player, Item item) {
        return player.getInventory().countItem(item);
    }

    private static int inOutput(FabricatorBlockEntity fabricator, Item item) {
        int count = 0;
        for (int slot = 0; slot < FabricatorBlockEntity.OUTPUT_SLOTS; slot++) {
            ItemStack stack = fabricator.output().getStackInSlot(slot);
            count += stack.is(item) ? stack.getCount() : 0;
        }
        return count;
    }

    private static int paid(FabricatorJob job, Item item) {
        return job.paid().stream().mapToInt(stack -> stack.is(item) ? stack.getCount() : 0).sum();
    }

    /**
     * A chest takes eight planks and a log makes four: with patterns for both and two logs carried, one request for a chest takes the two
     * logs now, queues ONE job named for the chest's recipe that takes the time of all three runs, spends the body's energy for each, and
     * puts the chest into the output when the time has run.
     */
    @GameTest(template = "empty", timeoutTicks = 600)
    public static void aTreeIsPaidAtOnceAndMadeAsOneJob(GameTestHelper helper) {
        BlockPos pos = new BlockPos(602_200, 80, 0);
        with(helper, pos, List.of(new ItemStack(Items.OAK_LOG, 2)), List.of(vanilla("oak_planks"), vanilla("chest")), (level, fabricator, player) -> {
            float before = player.getData(ModAttachments.ENERGY).energy();
            var chestRecipe = Fabricator.recipe(level, vanilla("chest"));
            var planksRecipe = Fabricator.recipe(level, vanilla("oak_planks"));
            player.resetRecipes(List.<net.minecraft.world.item.crafting.RecipeHolder<?>>of(chestRecipe, planksRecipe));
            helper.assertTrue(!player.getRecipeBook().contains(chestRecipe) && !player.getRecipeBook().contains(planksRecipe), "the recipes were learned already");
            TreeOutcome outcome = Fabricator.queueTree(player, fabricator, id(Items.CHEST), 1, false);
            helper.assertTrue(outcome instanceof TreeOutcome.Queued queued && queued.plan().runs() == 3, "the chest was not queued as three runs: " + outcome);
            // Every crafting recipe the tree runs is learned, as a job of each would have taught it.
            helper.assertTrue(player.getRecipeBook().contains(chestRecipe) && player.getRecipeBook().contains(planksRecipe), "the recipes of the tree were not learned");
            helper.assertTrue(carried(player, Items.OAK_LOG) == 0, "the logs were not taken at once: " + carried(player, Items.OAK_LOG) + " left");
            helper.assertTrue(fabricator.jobs().size() == 1, "a tree should be one job in the queue: " + fabricator.jobs().size());
            FabricatorJob job = fabricator.jobs().get(0);
            helper.assertTrue(job.recipe().equals(vanilla("chest")), "the job should be named for the chest's recipe: " + job.recipe());
            helper.assertTrue(job.total() == 3 * Config.FABRICATOR_CRAFT_TICKS.get(), "the job should take the time of three runs: " + job.total());
            helper.assertTrue(paid(job, Items.OAK_LOG) == 2 && job.results().size() == 1 && job.results().get(0).is(Items.CHEST) && job.results().get(0).getCount() == 1,
                    "the job should hold the two logs it took and make one chest: paid " + job.paid() + ", makes " + job.results());
            float spent = before - player.getData(ModAttachments.ENERGY).energy();
            helper.assertTrue(Math.abs(spent - 3 * Config.FABRICATOR_ENERGY.get().floatValue()) < 1e-3f, "the energy for three runs should be spent: " + spent);
            helper.startSequence()
                    .thenWaitUntil(() -> helper.assertTrue(inOutput(fabricator, Items.CHEST) == 1, "chests out: " + inOutput(fabricator, Items.CHEST)))
                    .thenExecute(() -> {
                        helper.assertTrue(inOutput(fabricator, Items.OAK_PLANKS) == 0 && fabricator.jobs().isEmpty(), "nothing but the chest should be left: " + inOutput(fabricator, Items.OAK_PLANKS) + " planks");
                        done(helper, level, pos, player);
                    });
        });
    }

    /**
     * A tree is asked for through the screen's action, for the player with that Fabricator's screen open only; and a cancelled tree gives
     * back everything it took, as any job does: the logs, and the job leaves the queue.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aCancelledTreeGivesBackWhatItTook(GameTestHelper helper) {
        BlockPos pos = new BlockPos(602_400, 80, 0);
        with(helper, pos, List.of(new ItemStack(Items.OAK_LOG, 2)), List.of(vanilla("oak_planks"), vanilla("chest")), (level, fabricator, player) -> {
            helper.assertTrue(!FabricatorActionPayload.queueTree(pos, id(Items.CHEST), 1).apply(player) && fabricator.jobs().isEmpty() && carried(player, Items.OAK_LOG) == 2,
                    "a tree was queued with no screen open");
            player.openMenu(fabricator);
            helper.assertTrue(FabricatorActionPayload.queueTree(pos, id(Items.CHEST), 1).apply(player), "the screen's action did not queue the chest");
            helper.assertTrue(carried(player, Items.OAK_LOG) == 0, "the logs were not taken");
            helper.assertTrue(Fabricator.cancel(player, fabricator, 0), "the tree was not cancelled");
            helper.assertTrue(fabricator.jobs().isEmpty() && carried(player, Items.OAK_LOG) == 2, "the logs should be back: " + carried(player, Items.OAK_LOG) + ", jobs " + fabricator.jobs().size());
            player.closeContainer();
            done(helper, level, pos, player);
        });
    }

    /**
     * What can't be planned or paid is refused with nothing taken and nothing queued: no pattern for what is short (naming it and how many),
     * no pattern for the item itself, patterns that loop, and a body with no energy.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aTreeThatCannotBeMadeSaysWhyAndTakesNothing(GameTestHelper helper) {
        BlockPos pos = new BlockPos(602_600, 80, 0);
        with(helper, pos, List.of(new ItemStack(Items.OAK_PLANKS, 3), new ItemStack(Items.OAK_LOG, 2)),
                List.of(vanilla("chest"), vanilla("oak_planks"), vanilla("iron_block"), vanilla("iron_ingot_from_iron_block")), (level, fabricator, player) -> {
            // An item no saved pattern makes, however much is carried.
            TreeOutcome shortOf = Fabricator.queueTree(player, fabricator, id(Items.DIAMOND), 1, false);
            helper.assertTrue(shortOf instanceof TreeOutcome.Cannot cannot && cannot.why() instanceof TreePlanner.Result.NoPattern none
                    && none.item().equals("minecraft:diamond") && none.missing() == 1, "an item with no pattern: " + shortOf);
            TreeOutcome loop = Fabricator.queueTree(player, fabricator, id(Items.IRON_BLOCK), 1, false);
            helper.assertTrue(loop instanceof TreeOutcome.Cannot cannot && cannot.why() instanceof TreePlanner.Result.Cycle, "patterns that loop: " + loop);
            // No energy: the chest (three planks held, five made from the logs) plans, and is refused before anything is taken.
            EnergyData energy = player.getData(ModAttachments.ENERGY);
            player.setData(ModAttachments.ENERGY, new EnergyData(0f, energy.capacity(), true));
            TreeOutcome flat = Fabricator.queueTree(player, fabricator, id(Items.CHEST), 1, false);
            helper.assertTrue(flat instanceof TreeOutcome.Refused refused && refused.reason() == FabricatorRules.Result.LOW_POWER, "no energy: " + flat);
            helper.assertTrue(fabricator.jobs().isEmpty() && carried(player, Items.OAK_PLANKS) == 3 && carried(player, Items.OAK_LOG) == 2,
                    "nothing should be taken or queued: planks " + carried(player, Items.OAK_PLANKS) + ", logs " + carried(player, Items.OAK_LOG) + ", jobs " + fabricator.jobs().size());
            // With patterns removed there is nothing to plan from, and what is short is named.
            for (ResourceLocation pattern : List.of(vanilla("oak_planks"))) {
                fabricator.forgetPattern(pattern);
            }
            player.setData(ModAttachments.ENERGY, new EnergyData(energy.capacity(), energy.capacity(), false));
            TreeOutcome noPlanks = Fabricator.queueTree(player, fabricator, id(Items.CHEST), 1, false);
            helper.assertTrue(noPlanks instanceof TreeOutcome.Cannot cannot && cannot.why() instanceof TreePlanner.Result.NoPattern none
                    && none.item().equals("minecraft:oak_planks") && none.missing() == 5, "five planks short, with no pattern for planks: " + noPlanks);
            helper.assertTrue(fabricator.jobs().isEmpty() && carried(player, Items.OAK_PLANKS) == 3, "a refused tree took something");
            done(helper, level, pos, player);
        });
    }

    /** More than the nine output slots can hold is refused before anything is paid, however many logs there are. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aTreeBiggerThanTheOutputIsRefusedBeforeAnythingIsPaid(GameTestHelper helper) {
        BlockPos pos = new BlockPos(602_800, 80, 0);
        with(helper, pos, List.of(new ItemStack(Items.OAK_LOG, 64), new ItemStack(Items.OAK_LOG, 64)), List.of(vanilla("oak_planks"), vanilla("stick")), (level, fabricator, player) -> {
            // A thousand sticks are sixteen stacks, and the output has nine places.
            TreeOutcome big = Fabricator.queueTree(player, fabricator, id(Items.STICK), 1_000, false);
            helper.assertTrue(big instanceof TreeOutcome.NoRoom, "a thousand sticks: " + big);
            helper.assertTrue(fabricator.jobs().isEmpty() && carried(player, Items.OAK_LOG) == 128, "a refused tree took something: logs " + carried(player, Items.OAK_LOG));
            // As many as the output holds is made.
            TreeOutcome fits = Fabricator.queueTree(player, fabricator, id(Items.STICK), 64, false);
            helper.assertTrue(fits instanceof TreeOutcome.Queued, "sixty-four sticks: " + fits);
            done(helper, level, pos, player);
        });
    }

    /**
     * One of the Fabricator's own recipes in a tree: three Electron Tubes take two runs of the recipe (two a run), so the iron, redstone and
     * quartz, the dust and the energy of two runs are paid now, the job makes the four that two runs make, and a cancel gives the dust
     * back with the items.
     */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aTreeOfTheFabricatorsOwnRecipePaysForEveryRun(GameTestHelper helper) {
        BlockPos pos = new BlockPos(603_000, 80, 0);
        ResourceLocation tubeRecipe = VoidReclaimer.id("fabricator/electron_tube");
        Item tube = com.simibubi.create.AllItems.ELECTRON_TUBE.get();
        with(helper, pos, List.of(new ItemStack(Items.IRON_INGOT, 2), new ItemStack(Items.REDSTONE, 4), new ItemStack(Items.QUARTZ, 2)), List.of(tubeRecipe), (level, fabricator, player) -> {
            // Short of dust for two runs (16): refused, with nothing taken.
            player.setData(ModAttachments.DUST, DustData.of(3, 3, 3, 3));
            TreeOutcome poor = Fabricator.queueTree(player, fabricator, id(tube), 3, false);
            helper.assertTrue(poor instanceof TreeOutcome.Refused refused && refused.reason() == FabricatorRules.Result.MISSING_DUST, "short of dust: " + poor);
            helper.assertTrue(fabricator.jobs().isEmpty() && carried(player, Items.REDSTONE) == 4, "a tree short of dust took something");
            player.setData(ModAttachments.DUST, DustData.of(10, 10, 10, 10));
            float dustBefore = player.getData(ModAttachments.DUST).total();
            float energyBefore = player.getData(ModAttachments.ENERGY).energy();
            TreeOutcome outcome = Fabricator.queueTree(player, fabricator, id(tube), 3, false);
            helper.assertTrue(outcome instanceof TreeOutcome.Queued queued && queued.plan().runs() == 2, "three tubes should take two runs: " + outcome);
            helper.assertTrue(carried(player, Items.IRON_INGOT) == 0 && carried(player, Items.REDSTONE) == 0 && carried(player, Items.QUARTZ) == 0, "the items of two runs were not all taken");
            helper.assertTrue(Math.abs((dustBefore - player.getData(ModAttachments.DUST).total()) - 16f) < 1e-3f, "the dust of two runs (16) should be paid: "
                    + (dustBefore - player.getData(ModAttachments.DUST).total()));
            helper.assertTrue(Math.abs((energyBefore - player.getData(ModAttachments.ENERGY).energy()) - 16f) < 1e-3f, "the energy of two runs (16) should be paid");
            FabricatorJob job = fabricator.jobs().get(0);
            helper.assertTrue(job.recipe().equals(tubeRecipe) && job.results().size() == 1 && job.results().get(0).is(tube) && job.results().get(0).getCount() == 4
                    && Math.abs(job.dust().total() - 16f) < 1e-3f && job.total() == 200, "one job for the four tubes two runs make, holding their dust: " + job.results() + ", dust "
                    + job.dust().total() + ", total " + job.total());
            helper.assertTrue(Fabricator.cancel(player, fabricator, 0), "the tree was not cancelled");
            helper.assertTrue(Math.abs(player.getData(ModAttachments.DUST).total() - dustBefore) < 1e-3f && carried(player, Items.REDSTONE) == 4 && carried(player, Items.IRON_INGOT) == 2,
                    "the dust and the items should be back: dust " + player.getData(ModAttachments.DUST).total() + ", redstone " + carried(player, Items.REDSTONE));
            done(helper, level, pos, player);
        });
    }

    /** What a recipe gives back is part of what the job makes: a cake takes three milk buckets and returns three empty ones. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aTreeKeepsWhatItsRecipesGiveBack(GameTestHelper helper) {
        BlockPos pos = new BlockPos(603_200, 80, 0);
        with(helper, pos, List.of(new ItemStack(Items.MILK_BUCKET, 3), new ItemStack(Items.SUGAR, 2), new ItemStack(Items.EGG), new ItemStack(Items.WHEAT, 3)),
                List.of(vanilla("cake")), (level, fabricator, player) -> {
            helper.assertTrue(Fabricator.queueTree(player, fabricator, id(Items.CAKE), 1, false) instanceof TreeOutcome.Queued, "the cake was not queued");
            FabricatorJob job = fabricator.jobs().get(0);
            int cakes = job.results().stream().mapToInt(stack -> stack.is(Items.CAKE) ? stack.getCount() : 0).sum();
            int buckets = job.results().stream().mapToInt(stack -> stack.is(Items.BUCKET) ? stack.getCount() : 0).sum();
            helper.assertTrue(cakes == 1 && buckets == 3, "the job should make a cake and give back three buckets: " + job.results());
            helper.assertTrue(carried(player, Items.MILK_BUCKET) == 0 && carried(player, Items.WHEAT) == 0, "the cake's items were not all taken");
            done(helper, level, pos, player);
        });
    }

    /** Two saved patterns for one item: the first saved is the one used, whatever the later one could make it from. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void theFirstSavedPatternForAnItemIsTheOneUsed(GameTestHelper helper) {
        BlockPos pos = new BlockPos(603_400, 80, 0);
        with(helper, pos, List.of(new ItemStack(Items.BAMBOO, 2), new ItemStack(Items.OAK_PLANKS, 2)),
                List.of(vanilla("stick_from_bamboo_item"), vanilla("stick")), (level, fabricator, player) -> {
            helper.assertTrue(Fabricator.queueTree(player, fabricator, id(Items.STICK), 1, false) instanceof TreeOutcome.Queued, "the stick was not queued");
            FabricatorJob job = fabricator.jobs().get(0);
            helper.assertTrue(job.recipe().equals(vanilla("stick_from_bamboo_item")) && paid(job, Items.BAMBOO) == 2 && carried(player, Items.OAK_PLANKS) == 2,
                    "the first saved pattern should make it, from the bamboo: " + job.recipe() + ", paid " + job.paid());
            done(helper, level, pos, player);
        });
    }

    /**
     * What is named, enchanted or worn is never spent as a part, as for any job: eight named planks lie before three plain ones, and the
     * chest is made of the three and the planks two logs make, with the named ones untouched.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aTreeNeverSpendsWhatIsNamed(GameTestHelper helper) {
        BlockPos pos = new BlockPos(603_600, 80, 0);
        ItemStack keepsake = new ItemStack(Items.OAK_PLANKS, 8);
        keepsake.set(net.minecraft.core.component.DataComponents.CUSTOM_NAME, net.minecraft.network.chat.Component.literal("Keepsake"));
        with(helper, pos, List.of(keepsake, new ItemStack(Items.OAK_PLANKS, 3), new ItemStack(Items.OAK_LOG, 2)), List.of(vanilla("oak_planks"), vanilla("chest")), (level, fabricator, player) -> {
            helper.assertTrue(Fabricator.queueTree(player, fabricator, id(Items.CHEST), 1, false) instanceof TreeOutcome.Queued, "the chest was not queued");
            int named = 0;
            for (ItemStack stack : player.getInventory().items) {
                named += stack.is(Items.OAK_PLANKS) && stack.has(net.minecraft.core.component.DataComponents.CUSTOM_NAME) ? stack.getCount() : 0;
            }
            helper.assertTrue(named == 8 && carried(player, Items.OAK_PLANKS) == 8 && carried(player, Items.OAK_LOG) == 0,
                    "the named planks should stay and the plain planks and the logs be spent: named " + named + ", planks " + carried(player, Items.OAK_PLANKS)
                            + ", logs " + carried(player, Items.OAK_LOG));
            done(helper, level, pos, player);
        });
    }

    /**
     * A tree is paid from the storage touching the Fabricator first, as any job is, and a cancel gives that part back to the storage, not
     * the body: the logs leave the chest, and come back into it.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aTreeIsPaidFromTheStorageAndGivenBackToIt(GameTestHelper helper) {
        BlockPos pos = new BlockPos(603_800, 80, 0);
        with(helper, pos, List.of(), List.of(vanilla("oak_planks"), vanilla("chest")), (level, fabricator, player) -> {
            level.setBlock(pos.east(), Blocks.CHEST.defaultBlockState(), 3);
            net.minecraft.world.Container chest = (net.minecraft.world.Container) level.getBlockEntity(pos.east());
            chest.clearContent();
            chest.setItem(0, new ItemStack(Items.OAK_LOG, 2));
            helper.assertTrue(Fabricator.queueTree(player, fabricator, id(Items.CHEST), 1, false) instanceof TreeOutcome.Queued, "the chest was not queued from the storage");
            helper.assertTrue(chest.countItem(Items.OAK_LOG) == 0, "the logs were not taken from the chest: " + chest.countItem(Items.OAK_LOG));
            helper.assertTrue(Fabricator.cancel(player, fabricator, 0), "the tree was not cancelled");
            helper.assertTrue(chest.countItem(Items.OAK_LOG) == 2 && carried(player, Items.OAK_LOG) == 0,
                    "the logs should be back in the chest, not the body: chest " + chest.countItem(Items.OAK_LOG) + ", body " + carried(player, Items.OAK_LOG));
            level.setBlock(pos.east(), Blocks.AIR.defaultBlockState(), 3);
            done(helper, level, pos, player);
        });
    }

    /** Addons are asked about a tree as about any job: one can stop it before anything is paid, and one can add to what it makes. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void anAddonIsAskedAboutATree(GameTestHelper helper) {
        BlockPos pos = new BlockPos(604_000, 80, 0);
        with(helper, pos, List.of(new ItemStack(Items.OAK_LOG, 4)), List.of(vanilla("oak_planks"), vanilla("chest")), (level, fabricator, player) -> {
            player.addTag(TestEventListeners.NO_FABRICATING);
            TreeOutcome stopped = Fabricator.queueTree(player, fabricator, id(Items.CHEST), 1, false);
            player.removeTag(TestEventListeners.NO_FABRICATING);
            helper.assertTrue(stopped instanceof TreeOutcome.Refused refused && refused.reason() == FabricatorRules.Result.REFUSED, "an addon should be able to stop it: " + stopped);
            helper.assertTrue(fabricator.jobs().isEmpty() && carried(player, Items.OAK_LOG) == 4, "a tree an addon stopped took something");
            player.addTag(TestEventListeners.FABRICATOR_BONUS);
            TreeOutcome bonus = Fabricator.queueTree(player, fabricator, id(Items.CHEST), 1, false);
            player.removeTag(TestEventListeners.FABRICATOR_BONUS);
            helper.assertTrue(bonus instanceof TreeOutcome.Queued && fabricator.jobs().get(0).results().stream().anyMatch(stack -> stack.is(Items.DIAMOND)),
                    "an addon should be able to add to what it makes: " + fabricator.jobs());
            done(helper, level, pos, player);
        });
    }
}
