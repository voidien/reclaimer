package com.voidreclaimer.gametest.replicator;

import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.debug.ItemCensus;
import com.voidreclaimer.energy.EnergyData;
import com.voidreclaimer.fabricator.DustOwed;
import com.voidreclaimer.fabricator.Fabricator;
import com.voidreclaimer.fabricator.FabricatorBlockEntity;
import com.voidreclaimer.fabricator.FabricatorJob;
import com.voidreclaimer.fabricator.FabricatorRules.Result;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestEventListeners;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.gametest.ships.AeronauticsGameTests;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.registry.ModBlocks;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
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
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.stats.Stats;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.GameRules;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandler;

/** The Fabricator: crafting recipes paid from the body and its energy, timed, into an output that pipes empty. */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public class FabricatorGameTests {
    private static ResourceLocation vanilla(String path) {
        return ResourceLocation.withDefaultNamespace(path);
    }

    /** A Fabricator at {@code pos} and a survival player beside it with {@code items}, in a held chunk. */
    private static void withFabricator(GameTestHelper helper, BlockPos pos, List<ItemStack> items, Setup body) {
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            level.getEntitiesOfClass(ItemEntity.class, new AABB(pos).inflate(4)).forEach(Entity::discard);
            level.setBlock(pos, ModBlocks.FABRICATOR.get().defaultBlockState(), 3);
            FabricatorBlockEntity fabricator = (FabricatorBlockEntity) level.getBlockEntity(pos);
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 0.5, pos.getY() + 2, pos.getZ() + 0.5);
            items.forEach(stack -> player.getInventory().add(stack.copy()));
            body.run(level, fabricator, player);
        });
    }

    private interface Setup {
        void run(ServerLevel level, FabricatorBlockEntity fabricator, ServerPlayer player);
    }

    /**
     * {@link Fabricator#queue}, first checking that {@link Fabricator#predict}, which JEI's "+" asks on the client, foresees the same answer.
     * Only an addon's refusal can't be foreseen. Every queue in these tests goes through here, so the two can't drift apart.
     */
    private static Result queue(GameTestHelper helper, ServerPlayer player, FabricatorBlockEntity fabricator, ResourceLocation id) {
        Result foreseen = Fabricator.predict(player, holder -> !player.level().getGameRules().getBoolean(GameRules.RULE_LIMITED_CRAFTING)
                || player.getRecipeBook().contains(holder), fabricator.jobs().size(), id,
                com.voidreclaimer.fabricator.StorageLinks.stacks(player.level(), fabricator.getBlockPos()));
        Result result = Fabricator.queue(player, fabricator, id);
        helper.assertTrue(foreseen == result || result == Result.REFUSED && foreseen == Result.QUEUED,
                "queuing " + id + " foresaw " + foreseen + " but the queue said " + result);
        return result;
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

    private static void done(GameTestHelper helper, ServerLevel level, BlockPos pos, ServerPlayer player) {
        TestPlayers.remove(player);
        level.removeBlock(pos, false);
        level.getEntitiesOfClass(ItemEntity.class, new AABB(pos).inflate(4)).forEach(Entity::discard);
        helper.succeed();
    }

    /**
     * Two planks make four sticks: the planks leave the body when the job is queued, one energy goes, and the sticks come out only once
     * the job's time has run. A bucket's shaped recipe, with gaps in its grid, takes its three ingots the same way.
     */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aFabricatorMakesSticksFromPlanks(GameTestHelper helper) {
        BlockPos pos = new BlockPos(270_200, 80, 0);
        withFabricator(helper, pos, List.of(new ItemStack(Items.OAK_PLANKS, 3), new ItemStack(Items.IRON_INGOT, 3)), (level, fabricator, player) -> {
            float before = player.getData(ModAttachments.ENERGY).energy();
            Result result = queue(helper, player, fabricator, vanilla("stick"));
            helper.assertTrue(result == Result.QUEUED, "the sticks were not queued: " + result);
            helper.assertTrue(carried(player, Items.OAK_PLANKS) == 1, "planks left in the body: " + carried(player, Items.OAK_PLANKS) + ", want 1");
            float spent = before - player.getData(ModAttachments.ENERGY).energy();
            helper.assertTrue(Math.abs(spent - Config.FABRICATOR_ENERGY.get().floatValue()) < 1e-4f, "energy spent: " + spent + ", want " + Config.FABRICATOR_ENERGY.get());
            helper.assertTrue(crafted(player, Items.STICK) == 0, "the crafting stat counted sticks not yet made: " + crafted(player, Items.STICK));
            Result bucket = queue(helper, player, fabricator, vanilla("bucket"));
            helper.assertTrue(bucket == Result.QUEUED && carried(player, Items.IRON_INGOT) == 0, "the bucket: " + bucket + ", ingots left " + carried(player, Items.IRON_INGOT));
            helper.assertTrue(fabricator.jobs().size() == 2, "jobs queued: " + fabricator.jobs().size());
            // Timed from the first tick of work, not from the queueing: a chunk can take a while to start ticking its blocks.
            int ticks = Config.FABRICATOR_CRAFT_TICKS.get();
            long[] at = new long[3];
            int[] workedAtStart = new int[1];
            helper.startSequence()
                    .thenWaitUntil(() -> helper.assertTrue(inOutput(fabricator, Items.STICK) > 0 || fabricator.jobs().get(0).progress() > 0, "the Fabricator never ticked"))
                    .thenExecute(() -> {
                        at[0] = level.getGameTime();
                        workedAtStart[0] = fabricator.jobs().isEmpty() ? -1 : fabricator.jobs().get(0).progress();
                        helper.assertTrue(inOutput(fabricator, Items.STICK) == 0 && fabricator.jobs().size() == 2,
                                "sticks out after " + workedAtStart[0] + " of " + ticks + " ticks of work: " + inOutput(fabricator, Items.STICK));
                    })
                    .thenWaitUntil(() -> helper.assertTrue(inOutput(fabricator, Items.STICK) == 4, "sticks out: " + inOutput(fabricator, Items.STICK) + ", want 4"))
                    .thenExecute(() -> at[1] = level.getGameTime())
                    .thenWaitUntil(() -> helper.assertTrue(inOutput(fabricator, Items.BUCKET) == 1, "buckets out: " + inOutput(fabricator, Items.BUCKET) + ", want 1"))
                    .thenExecute(() -> {
                        at[2] = level.getGameTime();
                        // One tick of slack either way: the test looks once a tick, before or after the block works.
                        long stickWork = at[1] - at[0] + workedAtStart[0];
                        long bucketWork = at[2] - at[1];
                        helper.assertTrue(stickWork >= ticks - 1 && bucketWork >= ticks - 1,
                                "the sticks took " + stickWork + " ticks of work and the bucket " + bucketWork + ", want " + ticks + " each");
                        helper.assertTrue(fabricator.jobs().isEmpty(), "jobs left: " + fabricator.jobs());
                        helper.assertTrue(crafted(player, Items.STICK) == 4 && crafted(player, Items.BUCKET) == 1,
                                "the crafting stat reads " + crafted(player, Items.STICK) + " sticks and " + crafted(player, Items.BUCKET) + " buckets, want 4 and 1");
                        done(helper, level, pos, player);
                    });
        });
    }

    private static int crafted(ServerPlayer player, Item item) {
        return player.getStats().getValue(Stats.ITEM_CRAFTED.get(item));
    }

    /**
     * What a recipe leaves comes out with what it makes: a cake gives back its three milk buckets, empty. Nothing goes in before the job is
     * done, and the queue is paid in full or not at all.
     */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aCakeGivesBackItsBuckets(GameTestHelper helper) {
        BlockPos pos = new BlockPos(270_400, 80, 0);
        List<ItemStack> items = List.of(new ItemStack(Items.MILK_BUCKET), new ItemStack(Items.MILK_BUCKET), new ItemStack(Items.MILK_BUCKET),
                new ItemStack(Items.SUGAR, 2), new ItemStack(Items.EGG), new ItemStack(Items.WHEAT, 3));
        withFabricator(helper, pos, items, (level, fabricator, player) -> {
            Result result = queue(helper, player, fabricator, vanilla("cake"));
            helper.assertTrue(result == Result.QUEUED, "the cake was not queued: " + result);
            helper.assertTrue(carried(player, Items.MILK_BUCKET) == 0 && carried(player, Items.WHEAT) == 0 && carried(player, Items.BUCKET) == 0,
                    "left in the body: milk " + carried(player, Items.MILK_BUCKET) + ", wheat " + carried(player, Items.WHEAT) + ", buckets " + carried(player, Items.BUCKET));
            FabricatorJob job = fabricator.jobs().get(0);
            helper.assertTrue(job.paid().size() == 9, "the job took " + job.paid().size() + " items, want 9: " + job.paid());
            helper.startSequence()
                    .thenWaitUntil(() -> helper.assertTrue(inOutput(fabricator, Items.CAKE) == 1, "cakes out: " + inOutput(fabricator, Items.CAKE)))
                    .thenExecute(() -> {
                        helper.assertTrue(inOutput(fabricator, Items.BUCKET) == 3, "empty buckets out: " + inOutput(fabricator, Items.BUCKET) + ", want 3");
                        done(helper, level, pos, player);
                    });
        });
    }

    /**
     * What stops a job is said and costs nothing: a missing item, a special recipe, a recipe that isn't there, a full queue, an empty
     * body and a recipe not learned in a world that limits crafting. Armour worn, and a named, enchanted, damaged or artifact item, is
     * never spent: one plain plank and one of each of those make no sticks.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aFabricatorRefusesAndTakesNothing(GameTestHelper helper) {
        BlockPos pos = new BlockPos(270_600, 80, 0);
        ItemStack named = new ItemStack(Items.OAK_PLANKS);
        named.set(DataComponents.CUSTOM_NAME, net.minecraft.network.chat.Component.literal("Keepsake"));
        ItemStack damaged = new ItemStack(Items.OAK_PLANKS);
        damaged.set(DataComponents.MAX_STACK_SIZE, 1);
        damaged.set(DataComponents.MAX_DAMAGE, 10);
        damaged.set(DataComponents.DAMAGE, 3);
        ItemStack artifact = new ItemStack(Items.OAK_PLANKS);
        artifact.set(com.voidreclaimer.registry.ModDataComponents.ARTIFACT.get(),
                new com.voidreclaimer.relic.Artifact(1, List.of(), List.of(), java.util.Map.of(), false));
        withFabricator(helper, pos, List.of(new ItemStack(Items.OAK_PLANKS), named, damaged, artifact), (level, fabricator, player) -> {
            ItemStack enchanted = new ItemStack(Items.OAK_PLANKS);
            // Planks carry no enchantment component of their own, so enchant() would leave them as they are.
            var sharpness = new net.minecraft.world.item.enchantment.ItemEnchantments.Mutable(net.minecraft.world.item.enchantment.ItemEnchantments.EMPTY);
            sharpness.set(level.registryAccess().registryOrThrow(Registries.ENCHANTMENT).getHolderOrThrow(Enchantments.SHARPNESS), 1);
            enchanted.set(DataComponents.ENCHANTMENTS, sharpness.toImmutable());
            player.getInventory().add(enchanted.copy());
            player.getInventory().armor.set(0, new ItemStack(Items.OAK_PLANKS, 2));
            helper.assertTrue(damaged.isDamaged() && enchanted.isEnchanted(), "the test's own stacks are wrong: damaged " + damaged.isDamaged() + " ("
                    + damaged.getDamageValue() + " of " + damaged.getMaxDamage() + ", damageable " + damaged.isDamageableItem() + "), enchanted " + enchanted.isEnchanted()
                    + " " + enchanted.get(DataComponents.ENCHANTMENTS));
            float before = player.getData(ModAttachments.ENERGY).energy();
            Result missing = queue(helper, player, fabricator, vanilla("stick"));
            helper.assertTrue(missing == Result.MISSING_ITEMS, "one plain plank with kept ones: " + missing + ", want MISSING_ITEMS");
            helper.assertTrue(carried(player, Items.OAK_PLANKS) == 7 && fabricator.jobs().isEmpty(), "the refusal took planks: " + carried(player, Items.OAK_PLANKS) + " left of 7");
            Result special = queue(helper, player, fabricator, vanilla("armor_dye"));
            helper.assertTrue(special == Result.NOT_A_RECIPE, "a special recipe: " + special);
            Result unknown = queue(helper, player, fabricator, VoidReclaimer.id("no_such_recipe"));
            helper.assertTrue(unknown == Result.NOT_A_RECIPE, "a recipe that isn't there: " + unknown);
            Result smelting = queue(helper, player, fabricator, vanilla("iron_ingot_from_smelting_raw_iron"));
            helper.assertTrue(smelting == Result.NOT_A_RECIPE, "a smelting recipe: " + smelting);
            float spent = before - player.getData(ModAttachments.ENERGY).energy();
            helper.assertTrue(spent == 0f, "refusals spent energy: " + spent);
            player.getInventory().add(new ItemStack(Items.OAK_PLANKS, 64));
            for (int i = 0; i < Config.FABRICATOR_QUEUE.get(); i++) {
                Result filling = queue(helper, player, fabricator, vanilla("stick"));
                helper.assertTrue(filling == Result.QUEUED, "job " + i + " of a full queue: " + filling);
            }
            Result full = queue(helper, player, fabricator, vanilla("stick"));
            helper.assertTrue(full == Result.QUEUE_FULL, "one past the queue: " + full);
            while (!fabricator.jobs().isEmpty()) {
                Fabricator.cancel(player, fabricator, 0);
            }
            EnergyData energy = player.getData(ModAttachments.ENERGY);
            player.setData(ModAttachments.ENERGY, new EnergyData(0f, energy.capacity(), true));
            Result flat = queue(helper, player, fabricator, vanilla("stick"));
            helper.assertTrue(flat == Result.LOW_POWER, "an empty body: " + flat);
            player.setData(ModAttachments.ENERGY, energy);
            // The rule is set and put back within this tick, so no other test sees it.
            var stick = Fabricator.recipe(level, vanilla("stick"));
            GameRules.BooleanValue limited = level.getGameRules().getRule(GameRules.RULE_LIMITED_CRAFTING);
            boolean was = limited.get();
            Result locked;
            Result learned;
            try {
                limited.set(true, level.getServer());
                player.resetRecipes(List.<net.minecraft.world.item.crafting.RecipeHolder<?>>of(stick));
                locked = queue(helper, player, fabricator, vanilla("stick"));
                player.awardRecipes(List.<net.minecraft.world.item.crafting.RecipeHolder<?>>of(stick));
                learned = queue(helper, player, fabricator, vanilla("stick"));
            } finally {
                limited.set(was, level.getServer());
            }
            helper.assertTrue(locked == Result.LOCKED && learned == Result.QUEUED, "limited crafting: unlearned " + locked + ", learned " + learned);
            Fabricator.cancel(player, fabricator, 0);
            List<ItemStack> swords = new ArrayList<>();
            for (int i = 0; i < FabricatorBlockEntity.OUTPUT_SLOTS; i++) {
                swords.add(new ItemStack(Items.IRON_SWORD));
            }
            helper.assertTrue(FabricatorBlockEntity.fitsEmpty(swords), "nine swords don't fit nine slots");
            swords.add(new ItemStack(Items.IRON_SWORD));
            helper.assertTrue(!FabricatorBlockEntity.fitsEmpty(swords), "ten swords fit nine slots");
            done(helper, level, pos, player);
        });
    }

    /**
     * A job that is done waits while the output is full and nothing is lost; it comes out once there is room. Pipes take what it made
     * and can't put anything in. A cancel gives the items back.
     */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aFullOutputHoldsTheJob(GameTestHelper helper) {
        BlockPos pos = new BlockPos(270_800, 80, 0);
        withFabricator(helper, pos, List.of(new ItemStack(Items.OAK_PLANKS, 4)), (level, fabricator, player) -> {
            IItemHandler pipe = level.getCapability(Capabilities.ItemHandler.BLOCK, pos, null);
            helper.assertTrue(pipe != null, "the Fabricator offers pipes nothing");
            ItemStack pushed = pipe.insertItem(0, new ItemStack(Items.DIRT), false);
            helper.assertTrue(pushed.getCount() == 1 && fabricator.output().getStackInSlot(0).isEmpty(),
                    "a pipe put an item into an empty output: " + fabricator.output().getStackInSlot(0));
            for (int slot = 0; slot < FabricatorBlockEntity.OUTPUT_SLOTS; slot++) {
                fabricator.output().setStackInSlot(slot, new ItemStack(Items.COBBLESTONE, 64));
            }
            helper.assertTrue(queue(helper, player, fabricator, vanilla("stick")) == Result.QUEUED, "the first job");
            helper.assertTrue(queue(helper, player, fabricator, vanilla("stick")) == Result.QUEUED, "the second job");
            helper.assertTrue(Fabricator.cancel(player, fabricator, 1) && carried(player, Items.OAK_PLANKS) == 2,
                    "a cancel gave back " + carried(player, Items.OAK_PLANKS) + " planks, want 2");
            helper.assertTrue(crafted(player, Items.STICK) == 0, "a cancelled job counted as crafted: " + crafted(player, Items.STICK));
            helper.startSequence()
                    .thenWaitUntil(() -> helper.assertTrue(fabricator.waitingForRoom(), "the job never waited for room"))
                    .thenExecuteAfter(20, () -> {
                        helper.assertTrue(fabricator.jobs().size() == 1 && inOutput(fabricator, Items.STICK) == 0, "the job left a full output: " + fabricator.jobs());
                        ItemStack taken = pipe.extractItem(4, 64, false);
                        helper.assertTrue(taken.is(Items.COBBLESTONE) && taken.getCount() == 64, "a pipe took " + taken);
                    })
                    .thenWaitUntil(() -> helper.assertTrue(inOutput(fabricator, Items.STICK) == 4, "sticks out after room was made: " + inOutput(fabricator, Items.STICK)))
                    .thenExecute(() -> {
                        helper.assertTrue(!fabricator.waitingForRoom() && fabricator.jobs().isEmpty(), "the job stayed: " + fabricator.jobs());
                        done(helper, level, pos, player);
                    });
        });
    }

    /** Broken, a Fabricator drops what it made and what its jobs took. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aBrokenFabricatorDropsItsItems(GameTestHelper helper) {
        BlockPos pos = new BlockPos(271_000, 80, 0);
        withFabricator(helper, pos, List.of(new ItemStack(Items.OAK_PLANKS, 4)), (level, fabricator, player) -> {
            helper.assertTrue(queue(helper, player, fabricator, vanilla("stick")) == Result.QUEUED, "the first job");
            helper.assertTrue(queue(helper, player, fabricator, vanilla("stick")) == Result.QUEUED, "the second job");
            fabricator.output().setStackInSlot(0, new ItemStack(Items.STICK, 7));
            level.removeBlock(pos, false);
            List<ItemEntity> drops = level.getEntitiesOfClass(ItemEntity.class, new AABB(pos).inflate(2));
            int planks = drops.stream().filter(e -> e.getItem().is(Items.OAK_PLANKS)).mapToInt(e -> e.getItem().getCount()).sum();
            int sticks = drops.stream().filter(e -> e.getItem().is(Items.STICK)).mapToInt(e -> e.getItem().getCount()).sum();
            helper.assertTrue(planks == 4 && sticks == 7, "dropped " + planks + " planks and " + sticks + " sticks, want 4 and 7");
            done(helper, level, pos, player);
        });
    }

    /** The queue and the output are saved: a job reads back as it was, its progress, what it makes and what it took. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aFabricatorKeepsItsQueue(GameTestHelper helper) {
        BlockPos pos = new BlockPos(271_200, 80, 0);
        withFabricator(helper, pos, List.of(new ItemStack(Items.OAK_PLANKS, 2), new ItemStack(Items.MILK_BUCKET, 3), new ItemStack(Items.SUGAR, 2),
                new ItemStack(Items.EGG), new ItemStack(Items.WHEAT, 3)), (level, fabricator, player) -> {
            helper.assertTrue(queue(helper, player, fabricator, vanilla("stick")) == Result.QUEUED, "the stick job");
            helper.assertTrue(queue(helper, player, fabricator, vanilla("cake")) == Result.QUEUED, "the cake job");
            fabricator.output().setStackInSlot(5, new ItemStack(Items.STICK, 3));
            helper.startSequence()
                    .thenWaitUntil(() -> helper.assertTrue(fabricator.jobs().get(0).progress() > 0, "the Fabricator never ticked"))
                    .thenExecute(() -> {
                        var saved = fabricator.saveWithFullMetadata(level.registryAccess());
                        BlockEntity loaded = BlockEntity.loadStatic(pos, fabricator.getBlockState(), saved, level.registryAccess());
                        helper.assertTrue(loaded instanceof FabricatorBlockEntity, "the saved Fabricator loads as " + loaded);
                        FabricatorBlockEntity copy = (FabricatorBlockEntity) loaded;
                        List<String> before = describe(fabricator.jobs());
                        List<String> after = describe(copy.jobs());
                        helper.assertTrue(before.equals(after) && same(fabricator.jobs(), copy.jobs()), "the queue saved as " + before + " and loaded as " + after);
                        helper.assertTrue(copy.jobs().get(0).progress() > 0, "the progress was lost: " + after);
                        helper.assertTrue(copy.jobs().get(0).owner().equals(java.util.Optional.of(player.getUUID())), "the owner loaded as " + copy.jobs().get(0).owner());
                        helper.assertTrue(ItemStack.matches(copy.output().getStackInSlot(5), new ItemStack(Items.STICK, 3)), "the output loaded as " + copy.output().getStackInSlot(5));
                        done(helper, level, pos, player);
                    });
        });
    }

    /** Whether two queues hold the same stacks, data and all. */
    private static boolean same(List<FabricatorJob> a, List<FabricatorJob> b) {
        if (a.size() != b.size()) {
            return false;
        }
        for (int i = 0; i < a.size(); i++) {
            if (!sameStacks(a.get(i).results(), b.get(i).results()) || !sameStacks(a.get(i).paid(), b.get(i).paid())) {
                return false;
            }
        }
        return true;
    }

    private static boolean sameStacks(List<ItemStack> a, List<ItemStack> b) {
        if (a.size() != b.size()) {
            return false;
        }
        for (int i = 0; i < a.size(); i++) {
            if (!ItemStack.matches(a.get(i), b.get(i))) {
                return false;
            }
        }
        return true;
    }

    /**
     * Vanilla's recipe book picks which item fills which ingredient: with an oak plank first and a birch one second, a recipe of any plank
     * and an oak plank takes the birch for the first, where taking items in order would spend the oak and find no second one.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aTagNeverTakesWhatAnotherIngredientNeeds(GameTestHelper helper) {
        BlockPos pos = new BlockPos(271_400, 80, 0);
        withFabricator(helper, pos, List.of(new ItemStack(Items.OAK_PLANKS), new ItemStack(Items.BIRCH_PLANKS)), (level, fabricator, player) -> {
            helper.assertTrue(player.getInventory().items.get(0).is(Items.OAK_PLANKS), "the oak plank isn't first: " + player.getInventory().items.get(0));
            Result result = queue(helper, player, fabricator, ResourceLocation.fromNamespaceAndPath("void_reclaimer_test", "fabricator/picker"));
            helper.assertTrue(result == Result.QUEUED, "the picker recipe: " + result);
            helper.assertTrue(carried(player, Items.OAK_PLANKS) == 0 && carried(player, Items.BIRCH_PLANKS) == 0,
                    "left: " + carried(player, Items.OAK_PLANKS) + " oak, " + carried(player, Items.BIRCH_PLANKS) + " birch");
            done(helper, level, pos, player);
        });
    }

    /**
     * A crafting job spends what a tag takes in the tag's own order, as our own recipes do (pay-order, 2026-11-23; fab-craft-tag-order,
     * 2026-11-28): with two oak and two birch planks carried, a recipe whose tag lists birch first takes a birch plank, and one whose tag
     * lists oak first an oak plank. Vanilla's recipe book alone picks by item number, the same plank for both.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aCraftingJobSpendsATagInItsOwnOrder(GameTestHelper helper) {
        BlockPos pos = new BlockPos(277_700, 80, 0);
        withFabricator(helper, pos, List.of(new ItemStack(Items.OAK_PLANKS, 2), new ItemStack(Items.BIRCH_PLANKS, 2)), (level, fabricator, player) -> {
            Result birchFirst = queue(helper, player, fabricator, testRecipe("birch_then_oak"));
            helper.assertTrue(birchFirst == Result.QUEUED && carried(player, Items.OAK_PLANKS) == 2 && carried(player, Items.BIRCH_PLANKS) == 1,
                    "a tag of birch, then oak: " + birchFirst + ", left " + carried(player, Items.OAK_PLANKS) + " oak, "
                            + carried(player, Items.BIRCH_PLANKS) + " birch (want 2 and 1)");
            Result oakFirst = queue(helper, player, fabricator, testRecipe("oak_then_birch"));
            helper.assertTrue(oakFirst == Result.QUEUED && carried(player, Items.OAK_PLANKS) == 1 && carried(player, Items.BIRCH_PLANKS) == 1,
                    "a tag of oak, then birch: " + oakFirst + ", left " + carried(player, Items.OAK_PLANKS) + " oak, "
                            + carried(player, Items.BIRCH_PLANKS) + " birch (want 1 and 1)");
            done(helper, level, pos, player);
        });
    }

    /** A job whose item can't be read back (from a mod that has gone) gives back what it took, into the output, when it's done. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void anUnreadableJobGivesBackWhatItTook(GameTestHelper helper) {
        BlockPos pos = new BlockPos(271_600, 80, 0);
        withFabricator(helper, pos, List.of(), (level, fabricator, player) -> {
            CompoundTag job = new CompoundTag();
            job.putString("recipe", "gone_mod:gear");
            ListTag results = new ListTag();
            CompoundTag gone = new CompoundTag();
            gone.putString("id", "gone_mod:gear");
            gone.putInt("count", 1);
            results.add(gone);
            job.put("results", results);
            ListTag paid = new ListTag();
            paid.add(new ItemStack(Items.IRON_INGOT, 3).save(level.registryAccess()));
            job.put("paid", paid);
            job.putInt("total", 5);
            ListTag jobs = new ListTag();
            jobs.add(job);
            CompoundTag tag = new CompoundTag();
            tag.put("jobs", jobs);
            fabricator.loadCustomOnly(tag, level.registryAccess());
            helper.assertTrue(fabricator.jobs().size() == 1 && fabricator.jobs().get(0).results().isEmpty() && fabricator.jobs().get(0).paid().size() == 1,
                    "the job loaded as " + describe(fabricator.jobs()));
            helper.startSequence()
                    .thenWaitUntil(() -> helper.assertTrue(inOutput(fabricator, Items.IRON_INGOT) == 3, "iron back in the output: " + inOutput(fabricator, Items.IRON_INGOT)))
                    .thenExecute(() -> {
                        helper.assertTrue(fabricator.jobs().isEmpty(), "the job stayed: " + describe(fabricator.jobs()));
                        done(helper, level, pos, player);
                    });
        });
    }

    /**
     * The screen's payload acts only for a player with that Fabricator's screen open and in reach: without it, for another block, or from
     * too far, nothing happens. A shift-click fills the queue, and a cancel through it gives the items back.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void theScreenActsOnlyForItsOwnOpenMenu(GameTestHelper helper) {
        BlockPos pos = new BlockPos(271_800, 80, 0);
        withFabricator(helper, pos, List.of(new ItemStack(Items.OAK_PLANKS, 20)), (level, fabricator, player) -> {
            var stick = com.voidreclaimer.network.FabricatorActionPayload.queue(pos, vanilla("stick"), 1);
            helper.assertTrue(!stick.apply(player) && fabricator.jobs().isEmpty(), "it queued with no screen open");
            player.openMenu(fabricator);
            helper.assertTrue(player.containerMenu instanceof com.voidreclaimer.fabricator.FabricatorMenu, "the screen did not open: " + player.containerMenu);
            // A second Fabricator beside it: the open screen is for the first, so the second takes nothing.
            level.setBlock(pos.east(), ModBlocks.FABRICATOR.get().defaultBlockState(), 3);
            var other = (FabricatorBlockEntity) level.getBlockEntity(pos.east());
            var elsewhere = com.voidreclaimer.network.FabricatorActionPayload.queue(pos.east(), vanilla("stick"), 1);
            helper.assertTrue(!elsewhere.apply(player) && other.jobs().isEmpty() && fabricator.jobs().isEmpty(), "it queued at a Fabricator whose screen isn't open: " + other.jobs().size());
            level.removeBlock(pos.east(), false);
            helper.assertTrue(stick.apply(player) && fabricator.jobs().size() == 1, "one job: " + fabricator.jobs().size());
            var fill = com.voidreclaimer.network.FabricatorActionPayload.queue(pos, vanilla("stick"), Config.FABRICATOR_QUEUE.get());
            helper.assertTrue(fill.apply(player) && fabricator.jobs().size() == Config.FABRICATOR_QUEUE.get(),
                    "a shift-click left " + fabricator.jobs().size() + " jobs, want " + Config.FABRICATOR_QUEUE.get());
            int before = carried(player, Items.OAK_PLANKS);
            helper.assertTrue(!com.voidreclaimer.network.FabricatorActionPayload.cancel(pos, 1, vanilla("bowl")).apply(player)
                    && fabricator.jobs().size() == Config.FABRICATOR_QUEUE.get(), "a cancel naming the wrong recipe went through");
            helper.assertTrue(com.voidreclaimer.network.FabricatorActionPayload.cancel(pos, 1, vanilla("stick")).apply(player) && carried(player, Items.OAK_PLANKS) == before + 2,
                    "a cancel gave back " + (carried(player, Items.OAK_PLANKS) - before) + " planks, want 2");
            int jobs = fabricator.jobs().size();
            player.teleportTo(pos.getX() + 40.5, pos.getY(), pos.getZ() + 0.5);
            helper.assertTrue(!stick.apply(player) && fabricator.jobs().size() == jobs, "it queued from 40 blocks away");
            player.closeContainer();
            done(helper, level, pos, player);
        });
    }

    /**
     * A spectator neither opens a Fabricator (no menu, so no client left without its place) nor queues at one whose screen it had open
     * before turning spectator: creative and spectator bodies pay no energy.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aSpectatorNeitherOpensNorQueues(GameTestHelper helper) {
        BlockPos pos = new BlockPos(273_400, 80, 0);
        withFabricator(helper, pos, List.of(new ItemStack(Items.OAK_PLANKS, 4)), (level, fabricator, player) -> {
            player.setGameMode(net.minecraft.world.level.GameType.SPECTATOR);
            helper.assertTrue(player.openMenu(fabricator).isEmpty() && player.containerMenu == player.inventoryMenu, "a spectator opened it: " + player.containerMenu);
            player.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
            player.openMenu(fabricator);
            player.setGameMode(net.minecraft.world.level.GameType.SPECTATOR);
            boolean queued = com.voidreclaimer.network.FabricatorActionPayload.queue(pos, vanilla("stick"), 1).apply(player);
            player.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
            helper.assertTrue(!queued && fabricator.jobs().isEmpty(), "a spectator queued " + fabricator.jobs().size() + " jobs");
            player.closeContainer();
            done(helper, level, pos, player);
        });
    }

    /** A new Fabricator put in the same place is not the one a screen was opened on: the screen closes rather than show the old slots. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aNewFabricatorIsNotTheOneOnScreen(GameTestHelper helper) {
        BlockPos pos = new BlockPos(273_600, 80, 0);
        withFabricator(helper, pos, List.of(), (level, fabricator, player) -> {
            player.openMenu(fabricator);
            var menu = player.containerMenu;
            helper.assertTrue(menu.stillValid(player), "the screen is not valid at its block");
            level.removeBlock(pos, false);
            level.setBlock(pos, ModBlocks.FABRICATOR.get().defaultBlockState(), 3);
            helper.assertTrue(!menu.stillValid(player), "the screen stayed valid on a new Fabricator in the same place");
            player.closeContainer();
            done(helper, level, pos, player);
        });
    }

    /**
     * The screen's output slots only give: nothing goes in, and a shift-click sends what was made to the inventory and out of the block.
     * Its numbers carry the job in front's progress.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void theScreensOutputOnlyGives(GameTestHelper helper) {
        BlockPos pos = new BlockPos(273_000, 80, 0);
        withFabricator(helper, pos, List.of(new ItemStack(Items.OAK_PLANKS, 2)), (level, fabricator, player) -> {
            player.openMenu(fabricator);
            var menu = (com.voidreclaimer.fabricator.FabricatorMenu) player.containerMenu;
            fabricator.output().setStackInSlot(0, new ItemStack(Items.STICK, 5));
            helper.assertTrue(!menu.getSlot(0).mayPlace(new ItemStack(Items.DIRT)), "an output slot takes items");
            menu.quickMoveStack(player, 0);
            helper.assertTrue(carried(player, Items.STICK) == 5 && fabricator.output().getStackInSlot(0).isEmpty(),
                    "a shift-click moved " + carried(player, Items.STICK) + " sticks and left " + fabricator.output().getStackInSlot(0));
            helper.assertTrue(queue(helper, player, fabricator, vanilla("stick")) == Result.QUEUED, "the job");
            helper.startSequence()
                    .thenWaitUntil(() -> helper.assertTrue(menu.value(com.voidreclaimer.fabricator.FabricatorMenu.PROGRESS) > 0
                            && menu.value(com.voidreclaimer.fabricator.FabricatorMenu.TOTAL) == Config.FABRICATOR_CRAFT_TICKS.get(),
                            "the screen's numbers: " + menu.value(com.voidreclaimer.fabricator.FabricatorMenu.PROGRESS) + "/" + menu.value(com.voidreclaimer.fabricator.FabricatorMenu.TOTAL)))
                    .thenExecute(() -> {
                        player.closeContainer();
                        done(helper, level, pos, player);
                    });
        });
    }

    /**
     * A shift-click that takes part of an output stack (the inventory has room for only some) makes room for a job waiting on a full
     * output: the slot writes its change back, so the block sees it.
     */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aShiftClickMakesRoomForAWaitingJob(GameTestHelper helper) {
        BlockPos pos = new BlockPos(273_200, 80, 0);
        withFabricator(helper, pos, List.of(new ItemStack(Items.OAK_PLANKS, 2)), (level, fabricator, player) -> {
            helper.assertTrue(queue(helper, player, fabricator, vanilla("stick")) == Result.QUEUED, "the job");
            for (int slot = 0; slot < FabricatorBlockEntity.OUTPUT_SLOTS; slot++) {
                fabricator.output().setStackInSlot(slot, new ItemStack(Items.STICK, 64));
            }
            var inventory = player.getInventory();
            for (int slot = 0; slot < inventory.items.size(); slot++) {
                inventory.items.set(slot, slot == 0 ? new ItemStack(Items.STICK, 60) : new ItemStack(Items.DIRT, 64));
            }
            player.openMenu(fabricator);
            var menu = (com.voidreclaimer.fabricator.FabricatorMenu) player.containerMenu;
            helper.startSequence()
                    .thenWaitUntil(() -> helper.assertTrue(fabricator.waitingForRoom(), "the job never waited for room"))
                    .thenExecuteAfter(5, () -> {
                        menu.quickMoveStack(player, 0);
                        helper.assertTrue(fabricator.output().getStackInSlot(0).getCount() == 60, "the shift-click left " + fabricator.output().getStackInSlot(0));
                    })
                    .thenWaitUntil(() -> helper.assertTrue(fabricator.jobs().isEmpty(), "the job still waits: the block never saw the room"))
                    .thenExecute(() -> {
                        player.closeContainer();
                        done(helper, level, pos, player);
                    });
        });
    }

    /** The screen's list: every recipe the Fabricator runs, what the body can afford, and what it's short of. */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void theScreensListKnowsWhatTheBodyCanMake(GameTestHelper helper) {
        ServerLevel level = TestPlayers.deepSpace(helper);
        var recipes = Fabricator.recipes(level);
        var ids = recipes.stream().map(holder -> holder.id()).collect(java.util.stream.Collectors.toSet());
        helper.assertTrue(ids.contains(vanilla("stick")) && ids.contains(vanilla("bucket")) && !ids.contains(vanilla("armor_dye")),
                "the list holds " + recipes.size() + " recipes; stick " + ids.contains(vanilla("stick")) + ", armor_dye " + ids.contains(vanilla("armor_dye")));
        var stick = Fabricator.recipe(level, vanilla("stick")).value();
        List<ItemStack> one = List.of(new ItemStack(Items.OAK_PLANKS));
        List<ItemStack> two = List.of(new ItemStack(Items.OAK_PLANKS, 2));
        helper.assertTrue(!Fabricator.affordable(Fabricator.contents(one), stick) && Fabricator.affordable(Fabricator.contents(two), stick),
                "one plank affords sticks, or two don't");
        var needs = Fabricator.needs(one, stick);
        helper.assertTrue(needs.size() == 1 && needs.get(0).needed() == 2 && needs.get(0).held() == 1 && needs.get(0).missing() == 1, "the stick needs: " + needs);
        helper.succeed();
    }

    /**
     * An item in {@code #void_reclaimer:not_fabricated} (the test pack puts the flower pot there) is neither listed nor made: its recipe is
     * not one the Fabricator runs, and the bricks for it stay with the body.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aTaggedItemIsNotFabricated(GameTestHelper helper) {
        BlockPos pos = new BlockPos(274_000, 80, 0);
        withFabricator(helper, pos, List.of(new ItemStack(Items.BRICK, 3)), (level, fabricator, player) -> {
            helper.assertTrue(new ItemStack(Items.FLOWER_POT).is(com.voidreclaimer.registry.ModTags.NOT_FABRICATED), "the test pack's tag is missing");
            helper.assertTrue(Fabricator.recipe(level, vanilla("flower_pot")) == null, "the Fabricator still runs the flower pot");
            helper.assertTrue(Fabricator.recipes(level).stream().noneMatch(holder -> holder.id().equals(vanilla("flower_pot"))), "the list still holds the flower pot");
            Result result = queue(helper, player, fabricator, vanilla("flower_pot"));
            helper.assertTrue(result == Result.NOT_A_RECIPE && carried(player, Items.BRICK) == 3, "the flower pot: " + result + ", bricks left " + carried(player, Items.BRICK));
            helper.assertTrue(Fabricator.recipe(level, vanilla("stick")) != null, "the tag kept out a stick too");
            done(helper, level, pos, player);
        });
    }

    /**
     * There's no crafting table in space: its recipe is gone (the craftingTableRecipe toggle is off), so the Fabricator doesn't list it,
     * and the Replicator makes oak logs and planks from carbon dust at First Dust, which space has no trees for.
     */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void noCraftingTableButWoodFromTheReplicator(GameTestHelper helper) {
        ServerLevel level = TestPlayers.deepSpace(helper);
        helper.assertTrue(level.getRecipeManager().byKey(vanilla("crafting_table")).isEmpty(), "the crafting table still has its recipe");
        helper.assertTrue(Fabricator.recipe(level, vanilla("crafting_table")) == null, "the Fabricator still makes crafting tables");
        for (String name : List.of("oak_log", "oak_planks")) {
            var holder = level.getRecipeManager().byKey(VoidReclaimer.id("replicator/" + name)).orElse(null);
            helper.assertTrue(holder != null && holder.value() instanceof com.voidreclaimer.replicator.ReplicatorRecipe, "no Replicator recipe for " + name);
            var recipe = (com.voidreclaimer.replicator.ReplicatorRecipe) holder.value();
            helper.assertTrue(recipe.milestone().equals(com.voidreclaimer.replicator.Milestones.FIRST_DUST), name + " opens at " + recipe.milestone().location());
        }
        helper.succeed();
    }

    /**
     * On Forge Energy a Fabricator works {@code feSpeed} times as fast, and pays {@code fePerTick} for each tick it works: a stick job of
     * 40 ticks takes 10 powered ticks and 500 FE. Idle, it spends nothing.
     */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void forgeEnergyMakesItFaster(GameTestHelper helper) {
        BlockPos pos = new BlockPos(274_200, 80, 0);
        withFabricator(helper, pos, List.of(new ItemStack(Items.OAK_PLANKS, 2)), (level, fabricator, player) -> {
            int perTick = Config.FABRICATOR_FE_PER_TICK.get();
            int speed = Config.FABRICATOR_FE_SPEED.get();
            int total = Config.FABRICATOR_CRAFT_TICKS.get();
            var cable = level.getCapability(net.neoforged.neoforge.capabilities.Capabilities.EnergyStorage.BLOCK, pos, null);
            helper.assertTrue(cable != null && cable.receiveEnergy(100_000, false) == Config.FABRICATOR_FE_BUFFER.get(), "a cable could not fill the Fabricator");
            helper.assertTrue(cable.extractEnergy(10, false) == 0, "a cable took energy out");
            int full = fabricator.storedEnergy();
            helper.startSequence()
                    .thenExecuteAfter(5, () -> helper.assertTrue(fabricator.storedEnergy() == full, "it spent energy idle: " + fabricator.storedEnergy() + " of " + full))
                    .thenExecute(() -> helper.assertTrue(queue(helper, player, fabricator, vanilla("stick")) == Result.QUEUED, "the job"))
                    .thenWaitUntil(() -> helper.assertTrue(inOutput(fabricator, Items.STICK) == 4, "sticks out: " + inOutput(fabricator, Items.STICK)))
                    .thenExecute(() -> {
                        int powered = (total + speed - 1) / speed;
                        int spent = full - fabricator.storedEnergy();
                        helper.assertTrue(spent == powered * perTick, "the job spent " + spent + " FE, want " + powered + " powered ticks of " + perTick);
                        done(helper, level, pos, player);
                    });
        });
    }

    private static ResourceLocation testRecipe(String name) {
        return ResourceLocation.fromNamespaceAndPath("void_reclaimer_test", "fabricator/" + name);
    }

    private static float metallic(ServerPlayer player) {
        var dust = player.getData(ModAttachments.DUST);
        return dust.amounts().getOrDefault(com.voidreclaimer.dust.DustData.of(1, 0, 0, 0).amounts().keySet().iterator().next(), 0f);
    }

    /**
     * One of the Fabricator's own recipes ({@code void_reclaimer:fabricating}, from the test pack: 2 iron and 5 Metallic for 2 chains, 3
     * energy, 20 ticks) takes its items, dust and energy when queued, takes its own time, and a cancel gives the items and the dust back.
     * Short of dust, or of its milestone, nothing is taken; a computer can't cancel a job that took dust, as only a body holds dust.
     */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void ourOwnRecipeTakesItemsDustAndEnergy(GameTestHelper helper) {
        BlockPos pos = new BlockPos(274_400, 80, 0);
        withFabricator(helper, pos, List.of(new ItemStack(Items.IRON_INGOT, 5)), (level, fabricator, player) -> {
            player.setData(ModAttachments.DUST, com.voidreclaimer.dust.DustData.of(12, 0, 0, 0));
            float before = player.getData(ModAttachments.ENERGY).energy();
            Result result = queue(helper, player, fabricator, testRecipe("dusty"));
            helper.assertTrue(result == Result.QUEUED, "the dusty recipe: " + result);
            helper.assertTrue(carried(player, Items.IRON_INGOT) == 3 && Math.abs(metallic(player) - 7f) < 1e-4f,
                    "after queuing: iron " + carried(player, Items.IRON_INGOT) + " (want 3), Metallic " + metallic(player) + " (want 7)");
            float spent = before - player.getData(ModAttachments.ENERGY).energy();
            helper.assertTrue(Math.abs(spent - 3f) < 1e-4f, "energy spent: " + spent + ", want 3");
            FabricatorJob job = fabricator.jobs().get(0);
            helper.assertTrue(job.total() == 20 && !job.dust().isFree(), "the job: " + job.total() + " ticks, dust " + job.dust());
            var saved = FabricatorJob.CODEC.encodeStart(level.registryAccess().createSerializationContext(net.minecraft.nbt.NbtOps.INSTANCE), job).getOrThrow();
            var loaded = FabricatorJob.CODEC.parse(level.registryAccess().createSerializationContext(net.minecraft.nbt.NbtOps.INSTANCE), saved).getOrThrow();
            helper.assertTrue(loaded.dust().equals(job.dust()), "the job's dust saved as " + loaded.dust());
            helper.assertTrue(!fabricator.cancelIntoOutput(0), "a computer cancelled a job that took dust");
            // A second job, cancelled: its iron and dust come back.
            helper.assertTrue(queue(helper, player, fabricator, testRecipe("dusty")) == Result.QUEUED, "the second job");
            helper.assertTrue(Fabricator.cancel(player, fabricator, 1) && carried(player, Items.IRON_INGOT) == 3 && Math.abs(metallic(player) - 7f) < 1e-4f,
                    "after a cancel: iron " + carried(player, Items.IRON_INGOT) + ", Metallic " + metallic(player));
            player.setData(ModAttachments.DUST, com.voidreclaimer.dust.DustData.of(4, 0, 0, 0));
            Result poor = queue(helper, player, fabricator, testRecipe("dusty"));
            helper.assertTrue(poor == Result.MISSING_DUST && carried(player, Items.IRON_INGOT) == 3, "short of dust: " + poor + ", iron " + carried(player, Items.IRON_INGOT));
            Result locked = queue(helper, player, fabricator, testRecipe("locked"));
            helper.assertTrue(locked == Result.LOCKED && carried(player, Items.IRON_INGOT) == 3, "before its milestone: " + locked);
            helper.startSequence()
                    .thenWaitUntil(() -> helper.assertTrue(inOutput(fabricator, Items.CHAIN) == 2, "chains out: " + inOutput(fabricator, Items.CHAIN)))
                    .thenExecute(() -> {
                        helper.assertTrue(crafted(player, Items.CHAIN) == 2, "the crafting stat reads " + crafted(player, Items.CHAIN) + " chains, want 2");
                        done(helper, level, pos, player);
                    });
        });
    }

    /**
     * Our recipes keep the Fabricator's rules: a worn, named, enchanted or damaged item is never spent; the narrowest input goes first,
     * so a tag of planks doesn't take the one oak plank another input needs; a cancel gives the dust back in full though the reserve
     * filled meanwhile, and only to who queued the job; a job saved before jobs kept dust reads as having none; and a recipe file that
     * gives both "result" and "results", or results too big for the output, is refused.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void ourOwnRecipesFollowTheFabricatorsRules(GameTestHelper helper) {
        BlockPos pos = new BlockPos(274_600, 80, 0);
        ItemStack named = new ItemStack(Items.IRON_INGOT);
        named.set(DataComponents.CUSTOM_NAME, net.minecraft.network.chat.Component.literal("Keepsake"));
        withFabricator(helper, pos, List.of(new ItemStack(Items.IRON_INGOT), named), (level, fabricator, player) -> {
            float capacity = com.voidreclaimer.dust.DustData.capacity(player);
            player.setData(ModAttachments.DUST, com.voidreclaimer.dust.DustData.of(capacity, 0, 0, 0));
            Result kept = queue(helper, player, fabricator, testRecipe("dusty"));
            helper.assertTrue(kept == Result.MISSING_ITEMS && carried(player, Items.IRON_INGOT) == 2, "a plain ingot and a named one: " + kept);
            player.getInventory().add(new ItemStack(Items.IRON_INGOT));
            helper.assertTrue(queue(helper, player, fabricator, testRecipe("dusty")) == Result.QUEUED && carried(player, Items.IRON_INGOT) == 1,
                    "two plain ingots: iron left " + carried(player, Items.IRON_INGOT) + ", want the named one");
            // The reserve fills again while the job waits; the cancel still gives back all 5.
            player.setData(ModAttachments.DUST, com.voidreclaimer.dust.DustData.of(capacity, 0, 0, 0));
            var other = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 1.5, pos.getY() + 2, pos.getZ() + 0.5);
            helper.assertTrue(!Fabricator.cancel(other, fabricator, 0) && fabricator.jobs().size() == 1, "another player cancelled a dust job");
            TestPlayers.remove(other);
            helper.assertTrue(Fabricator.cancel(player, fabricator, 0) && Math.abs(metallic(player) - (capacity + 5f)) < 1e-3f,
                    "a cancel at a full reserve left " + metallic(player) + " Metallic, want " + (capacity + 5f));
            // Planks: four oak first, then four birch. The single oak plank goes first, so it isn't spent by the tag.
            player.getInventory().clearContent();
            player.getInventory().add(new ItemStack(Items.OAK_PLANKS, 4));
            player.getInventory().add(new ItemStack(Items.BIRCH_PLANKS, 4));
            Result barrel = queue(helper, player, fabricator, testRecipe("planks_first"));
            helper.assertTrue(barrel == Result.QUEUED && carried(player, Items.OAK_PLANKS) == 0 && carried(player, Items.BIRCH_PLANKS) == 3,
                    "planks first: " + barrel + ", oak " + carried(player, Items.OAK_PLANKS) + ", birch " + carried(player, Items.BIRCH_PLANKS));
            var ops = level.registryAccess().createSerializationContext(net.minecraft.nbt.NbtOps.INSTANCE);
            CompoundTag old = new CompoundTag();
            old.putString("recipe", "minecraft:stick");
            old.putInt("total", 40);
            var oldJob = FabricatorJob.CODEC.parse(ops, old).result().orElse(null);
            helper.assertTrue(oldJob != null && oldJob.dust().isFree(), "a job saved before jobs kept dust reads as " + oldJob);
            var json = level.registryAccess().createSerializationContext(com.mojang.serialization.JsonOps.INSTANCE);
            for (String bad : List.of(
                    "{\"result\":{\"id\":\"minecraft:chain\"},\"results\":[{\"id\":\"minecraft:chain\"}],\"cost\":{\"void_reclaimer:metallic\":1}}",
                    "{\"results\":[" + String.join(",", java.util.Collections.nCopies(10, "{\"id\":\"minecraft:iron_sword\"}")) + "],\"cost\":{\"void_reclaimer:metallic\":1}}",
                    "{\"cost\":{\"void_reclaimer:metallic\":1}}")) {
                var parsed = com.voidreclaimer.fabricator.FabricatingRecipe.CODEC.codec().parse(json, com.google.gson.JsonParser.parseString(bad));
                helper.assertTrue(parsed.error().isPresent(), "a bad recipe file loaded: " + bad);
            }
            done(helper, level, pos, player);
        });
    }

    /**
     * The screen's list holds our own recipes too: what the body can afford of them counts the dust and the items, what it's short of
     * names each input, and a recipe viewer sees their ingredients.
     */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void theListKnowsOurOwnRecipes(GameTestHelper helper) {
        ServerLevel level = TestPlayers.deepSpace(helper);
        var own = Fabricator.ownRecipes(level);
        var dusty = own.stream().filter(holder -> holder.id().equals(testRecipe("dusty"))).findFirst().orElse(null);
        helper.assertTrue(dusty != null, "our own recipes hold no test recipe: " + own.stream().map(holder -> holder.id().toString()).toList());
        var recipe = dusty.value();
        List<ItemStack> two = List.of(new ItemStack(Items.IRON_INGOT, 2));
        List<ItemStack> one = List.of(new ItemStack(Items.IRON_INGOT, 1));
        var rich = com.voidreclaimer.dust.DustData.of(10, 0, 0, 0);
        var poor = com.voidreclaimer.dust.DustData.of(4, 0, 0, 0);
        helper.assertTrue(Fabricator.ownAffordable(two, rich, recipe) && !Fabricator.ownAffordable(two, poor, recipe) && !Fabricator.ownAffordable(one, rich, recipe),
                "affordable: with all " + Fabricator.ownAffordable(two, rich, recipe) + ", short of dust " + Fabricator.ownAffordable(two, poor, recipe)
                        + ", short of iron " + Fabricator.ownAffordable(one, rich, recipe));
        var needs = Fabricator.ownNeeds(one, recipe);
        helper.assertTrue(needs.size() == 1 && needs.get(0).needed() == 2 && needs.get(0).held() == 1, "the needs: " + needs);
        helper.assertTrue(recipe.getIngredients().size() == 1 && recipe.getIngredients().get(0).test(new ItemStack(Items.IRON_INGOT)),
                "a recipe viewer sees " + recipe.getIngredients().size() + " ingredients");
        helper.succeed();
    }

    /**
     * The first of the Fabricator's own recipes break Create's loop (Electron Tubes need crushing; Crushing Wheels need Tubes): both are
     * there, open from the start, and a pair of Tubes comes out of iron, redstone, quartz and dust.
     */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void theFabricatorMakesTubesAndWheels(GameTestHelper helper) {
        BlockPos pos = new BlockPos(274_800, 80, 0);
        withFabricator(helper, pos, List.of(new ItemStack(Items.IRON_INGOT), new ItemStack(Items.REDSTONE, 2), new ItemStack(Items.QUARTZ)), (level, fabricator, player) -> {
            for (String name : List.of("electron_tube", "crushing_wheel", "dried_kelp")) {
                var holder = Fabricator.fabricating(level, VoidReclaimer.id("fabricator/" + name));
                helper.assertTrue(holder != null && holder.value().milestone().isEmpty(), "no open Fabricator recipe for " + name);
            }
            player.setData(ModAttachments.DUST, com.voidreclaimer.dust.DustData.of(10, 10, 10, 10));
            // Dried Kelp, for belts and the Spout, from dust alone: space has no kelp.
            Result kelp = queue(helper, player, fabricator, VoidReclaimer.id("fabricator/dried_kelp"));
            helper.assertTrue(kelp == Result.QUEUED, "the dried kelp: " + kelp);
            Result result = queue(helper, player, fabricator, VoidReclaimer.id("fabricator/electron_tube"));
            helper.assertTrue(result == Result.QUEUED && carried(player, Items.REDSTONE) == 0, "the tubes: " + result + ", redstone left " + carried(player, Items.REDSTONE));
            var tube = com.simibubi.create.AllItems.ELECTRON_TUBE.get();
            helper.startSequence()
                    .thenWaitUntil(() -> helper.assertTrue(inOutput(fabricator, tube) == 2, "tubes out: " + inOutput(fabricator, tube)))
                    .thenExecute(() -> {
                        helper.assertTrue(inOutput(fabricator, Items.DRIED_KELP) == 4, "dried kelp out: " + inOutput(fabricator, Items.DRIED_KELP));
                        done(helper, level, pos, player);
                    });
        });
    }

    /** Super Glue at the owner's price of 2026-12-22: an iron sheet, an iron nugget, 8 Carbon and 4 Ice for one, open from the start; a unit of Ice short, none. */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void theFabricatorMakesSuperGlue(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_662_400, 80, 0);
        var sheet = com.simibubi.create.AllItems.IRON_SHEET.get();
        var glue = com.simibubi.create.AllItems.SUPER_GLUE.get();
        withFabricator(helper, pos, List.of(new ItemStack(sheet), new ItemStack(Items.IRON_NUGGET)), (level, fabricator, player) -> {
            ResourceLocation id = VoidReclaimer.id("fabricator/super_glue");
            var holder = Fabricator.fabricating(level, id);
            helper.assertTrue(holder != null && holder.value().milestone().isEmpty(), "no open Fabricator recipe for super glue");
            player.setData(ModAttachments.DUST, com.voidreclaimer.dust.DustData.of(0, 0, 3, 8));
            Result poor = queue(helper, player, fabricator, id);
            helper.assertTrue(poor != Result.QUEUED && carried(player, sheet) == 1, "super glue with 3 Ice: " + poor + ", sheets left " + carried(player, sheet));
            player.setData(ModAttachments.DUST, com.voidreclaimer.dust.DustData.of(0, 0, 4, 8));
            Result result = queue(helper, player, fabricator, id);
            helper.assertTrue(result == Result.QUEUED && carried(player, sheet) == 0 && carried(player, Items.IRON_NUGGET) == 0,
                    "super glue: " + result + ", sheets left " + carried(player, sheet) + ", nuggets left " + carried(player, Items.IRON_NUGGET));
            var left = player.getData(ModAttachments.DUST);
            helper.assertTrue(left.total() < 0.01f, "dust left of 4 Ice and 8 Carbon: " + left);
            helper.startSequence()
                    .thenWaitUntil(() -> helper.assertTrue(inOutput(fabricator, glue) == 1, "glue out: " + inOutput(fabricator, glue)))
                    .thenExecute(() -> done(helper, level, pos, player));
        });
    }

    /** Create's Wand of Symmetry without its ender pearl and obsidian (n1226z-i-unmakeable-create): the rest of its own recipe, and dust. */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void theFabricatorMakesTheWandOfSymmetry(GameTestHelper helper) {
        makesFromItsPartsAndDust(helper, new BlockPos(2_011_000, 80, 0), "wand_of_symmetry", com.simibubi.create.AllItems.WAND_OF_SYMMETRY.get(),
                List.of(new ItemStack(com.simibubi.create.AllItems.PRECISION_MECHANISM.get()), new ItemStack(com.simibubi.create.AllItems.BRASS_INGOT.get()),
                        new ItemStack(Items.GLASS, 3)), 0, 8, 4, 4);
    }

    /** Simulated's Plunger Launcher without its two slimeballs (n1226z-i-unmakeable-create): the rest of its own recipe, and Super Glue's dust for two. */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void theFabricatorMakesThePlungerLauncher(GameTestHelper helper) {
        makesFromItsPartsAndDust(helper, new BlockPos(2_012_000, 80, 0), "plunger_launcher", simulated("plunger_launcher"),
                List.of(new ItemStack(com.simibubi.create.AllItems.PRECISION_MECHANISM.get()), new ItemStack(com.simibubi.create.AllItems.ANDESITE_ALLOY.get()),
                        new ItemStack(com.simibubi.create.AllBlocks.FLUID_PIPE.get()), new ItemStack(simulated("rope_coupling")),
                        new ItemStack(Items.COPPER_INGOT, 2)), 0, 0, 4, 8);
    }

    private static net.minecraft.world.item.Item simulated(String path) {
        return net.minecraft.core.registries.BuiltInRegistries.ITEM.getOptional(ResourceLocation.fromNamespaceAndPath("simulated", path)).orElseThrow();
    }

    /** {@code fabricator/name} is open from the start, wants every one of {@code parts} and the whole of the dust, takes them all and gives one {@code made}. */
    private static void makesFromItsPartsAndDust(GameTestHelper helper, BlockPos pos, String name, net.minecraft.world.item.Item made, List<ItemStack> parts,
            float metallic, float silicate, float ice, float carbon) {
        withFabricator(helper, pos, parts, (level, fabricator, player) -> {
            ResourceLocation id = VoidReclaimer.id("fabricator/" + name);
            var holder = Fabricator.fabricating(level, id);
            helper.assertTrue(holder != null && holder.value().milestone().isEmpty(), "no open Fabricator recipe " + id);
            player.setData(ModAttachments.DUST, com.voidreclaimer.dust.DustData.of(metallic, silicate, ice, carbon - 1));
            Result poor = queue(helper, player, fabricator, id);
            helper.assertTrue(poor != Result.QUEUED && parts.stream().allMatch(part -> carried(player, part.getItem()) == part.getCount()),
                    name + " with a unit of Carbon short: " + poor);
            player.setData(ModAttachments.DUST, com.voidreclaimer.dust.DustData.of(metallic, silicate, ice, carbon));
            Result result = queue(helper, player, fabricator, id);
            helper.assertTrue(result == Result.QUEUED && parts.stream().allMatch(part -> carried(player, part.getItem()) == 0),
                    name + ": " + result + ", parts left " + parts.stream().map(part -> carried(player, part.getItem()) + " " + part.getItem()).toList());
            helper.assertTrue(player.getData(ModAttachments.DUST).total() < 0.01f, name + ", dust left: " + player.getData(ModAttachments.DUST));
            helper.startSequence()
                    .thenWaitUntil(() -> helper.assertTrue(inOutput(fabricator, made) == 1, name + " out: " + inOutput(fabricator, made)))
                    .thenExecute(() -> done(helper, level, pos, player));
        });
    }

    /**
     * The three parts of Advanced Electricity's computers that space can't give (the owner's answer of 2026-12-26, n1226s-computers-parts),
     * open from the start: three blank boards, two capacitors and four LEDs from a little metal and exactly 10 Silicate and 5 Carbon.
     */
    @GameTest(template = "empty", timeoutTicks = 600)
    public static void theFabricatorMakesTheComputerPartsSpaceLacks(GameTestHelper helper) {
        BlockPos pos = new BlockPos(2_005_000, 80, 0);
        var sheet = com.simibubi.create.AllItems.COPPER_SHEET.get();
        var wire = net.minecraft.core.registries.BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("createaddition", "copper_wire"));
        withFabricator(helper, pos, List.of(new ItemStack(sheet, 3), new ItemStack(Items.IRON_NUGGET), new ItemStack(Items.REDSTONE), new ItemStack(wire, 2)), (level, fabricator, player) -> {
            player.setData(ModAttachments.DUST, com.voidreclaimer.dust.DustData.of(0, 10, 0, 5));
            var made = java.util.Map.of("circuit_board_blank", 3, "capacitor", 2, "led", 4);
            made.keySet().forEach(name -> {
                var holder = Fabricator.fabricating(level, VoidReclaimer.id("fabricator/" + name));
                helper.assertTrue(holder != null && holder.value().milestone().isEmpty(), "no open Fabricator recipe for " + name);
                Result result = queue(helper, player, fabricator, VoidReclaimer.id("fabricator/" + name));
                helper.assertTrue(result == Result.QUEUED, name + ": " + result);
            });
            helper.assertTrue(carried(player, sheet) + carried(player, wire) + carried(player, Items.IRON_NUGGET) + carried(player, Items.REDSTONE) == 0, "metal left over");
            helper.assertTrue(player.getData(ModAttachments.DUST).total() < 0.01f, "dust left: " + player.getData(ModAttachments.DUST));
            helper.startSequence()
                    .thenWaitUntil(() -> made.forEach((name, count) -> {
                        var item = net.minecraft.core.registries.BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("light_bulb_addon_create_crafts_and__addions", name));
                        helper.assertTrue(inOutput(fabricator, item) == count, name + " out: " + inOutput(fabricator, item));
                    }))
                    .thenExecute(() -> done(helper, level, pos, player));
        });
    }

    /**
     * Create's filters can be made in deep space (the owner's answers of 2026-12-21): two White Wool from 8 Silicate dust and nothing
     * else, open from the start, and then, with that wool and the nuggets in a chest touching the Fabricator, Create's own recipes for
     * the Filter, the Attribute Filter and the Package Filter run on it unchanged.
     */
    @GameTest(template = "empty", timeoutTicks = 600)
    public static void aFabricatorMakesWoolAndThenAFilter(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_601_000, 80, 0);
        withFabricator(helper, pos, List.of(), (level, fabricator, player) -> {
            ResourceLocation wool = VoidReclaimer.id("fabricator/white_wool");
            var holder = Fabricator.fabricating(level, wool);
            helper.assertTrue(holder != null && holder.value().milestone().isEmpty(), "no open Fabricator recipe for white wool");
            player.setData(ModAttachments.DUST, com.voidreclaimer.dust.DustData.of(0, 16, 0, 0));
            for (int job = 0; job < 2; job++) {
                Result result = queue(helper, player, fabricator, wool);
                helper.assertTrue(result == Result.QUEUED, "white wool from Silicate alone, job " + job + ": " + result);
            }
            Result third = queue(helper, player, fabricator, wool);
            helper.assertTrue(third == Result.MISSING_DUST, "16 Silicate should pay for two jobs of 8 and no third: " + third);
            var filters = List.of(com.simibubi.create.AllItems.FILTER.get(), com.simibubi.create.AllItems.ATTRIBUTE_FILTER.get(), com.simibubi.create.AllItems.PACKAGE_FILTER.get());
            var chest = chestWith(level, pos.east());
            helper.startSequence()
                    .thenWaitUntil(() -> helper.assertTrue(fabricator.jobs().isEmpty() && inOutput(fabricator, Items.WHITE_WOOL) == 4, "white wool out: " + inOutput(fabricator, Items.WHITE_WOOL)))
                    .thenExecute(() -> {
                        emptyQueueAndOutput(fabricator);
                        chest.setItem(0, new ItemStack(Items.WHITE_WOOL, 4));
                        chest.setItem(1, new ItemStack(Items.IRON_NUGGET, 2));
                        chest.setItem(2, new ItemStack(com.simibubi.create.AllItems.BRASS_NUGGET.get(), 2));
                        chest.setItem(3, new ItemStack(com.simibubi.create.AllItems.ZINC_NUGGET.get(), 2));
                        for (String name : List.of("filter", "attribute_filter", "package_filter")) {
                            Result result = queue(helper, player, fabricator, ResourceLocation.fromNamespaceAndPath("create", "crafting/kinetics/" + name));
                            helper.assertTrue(result == Result.QUEUED, "Create's " + name + " from wool and nuggets in the chest: " + result);
                        }
                        helper.assertTrue(held(chest, Items.WHITE_WOOL) == 1, "three filters take three wool from the chest, which has left: " + held(chest, Items.WHITE_WOOL));
                    })
                    .thenWaitUntil(() -> filters.forEach(filter -> helper.assertTrue(inOutput(fabricator, filter) == 1, filter + " out: " + inOutput(fabricator, filter))))
                    .thenExecute(() -> {
                        chest.clearContent();
                        level.setBlock(pos.east(), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
                        done(helper, level, pos, player);
                    });
        });
    }

    /**
     * The three tier-1 components (the owner's answers of 2026-11-05) are Fabricator recipes open from the start. A plate comes from
     * Metallic dust alone; a motor takes two plates of any sort the plate tag holds, spent in the tag's order whatever slots they lie
     * in (our own Plate and an iron sheet here, so the brass and copper sheets in the first slots are left; the playtest of 2026-11-23
     * lost three brass sheets to slot order); a circuit takes the next in that order, the copper sheet, so a stand-in serves alone too,
     * and the brass sheet is still there at the end. A Sturdy Sheet is no plate: nothing is taken and no job is queued.
     */
    @GameTest(template = "empty", timeoutTicks = 600)
    public static void theFabricatorMakesPlatesMotorsAndCircuits(GameTestHelper helper) {
        BlockPos pos = new BlockPos(280_000, 80, 0);
        var plate =com.voidreclaimer.registry.ModMaterials.PLATE.get();
        var motor = com.voidreclaimer.registry.ModMaterials.MOTOR.get();
        var circuit = com.voidreclaimer.registry.ModMaterials.CIRCUIT.get();
        var ironSheet = com.simibubi.create.AllItems.IRON_SHEET.get();
        var copperSheet = com.simibubi.create.AllItems.COPPER_SHEET.get();
        var brassSheet = com.simibubi.create.AllItems.BRASS_SHEET.get();
        var sturdySheet = com.simibubi.create.AllItems.STURDY_SHEET.get();
        var alloy = com.simibubi.create.AllItems.ANDESITE_ALLOY.get();
        withFabricator(helper, pos, List.of(new ItemStack(brassSheet), new ItemStack(copperSheet), new ItemStack(ironSheet), new ItemStack(Items.COPPER_INGOT, 4),
                new ItemStack(Items.REDSTONE, 4), new ItemStack(Items.QUARTZ), new ItemStack(plate), new ItemStack(alloy)), (level, fabricator, player) -> {
            for (String name : List.of("plate", "motor", "circuit")) {
                var holder = Fabricator.fabricating(level, VoidReclaimer.id("fabricator/" + name));
                helper.assertTrue(holder != null && holder.value().milestone().isEmpty(), "no open Fabricator recipe for " + name);
            }
            player.setData(ModAttachments.DUST, com.voidreclaimer.dust.DustData.of(40, 40, 0, 0));
            Result plates = queue(helper, player, fabricator, VoidReclaimer.id("fabricator/plate"));
            helper.assertTrue(plates == Result.QUEUED, "the plates, from dust alone: " + plates);
            Result motors = queue(helper, player, fabricator, VoidReclaimer.id("fabricator/motor"));
            helper.assertTrue(motors == Result.QUEUED && carried(player, plate) == 0 && carried(player, ironSheet) == 0 && carried(player, copperSheet) == 1
                            && carried(player, brassSheet) == 1 && carried(player, Items.COPPER_INGOT) == 2 && carried(player, alloy) == 0,
                    "the motor, from our plate, an iron sheet and an andesite alloy: " + motors + ", plates left " + carried(player, plate) + ", iron sheets "
                            + carried(player, ironSheet) + ", copper sheets " + carried(player, copperSheet) + ", brass sheets " + carried(player, brassSheet)
                            + ", copper ingots " + carried(player, Items.COPPER_INGOT) + ", alloy " + carried(player, alloy));
            Result circuits = queue(helper, player, fabricator, VoidReclaimer.id("fabricator/circuit"));
            helper.assertTrue(circuits == Result.QUEUED && carried(player, copperSheet) == 0 && carried(player, brassSheet) == 1,
                    "the circuit, from the copper sheet: " + circuits + ", copper sheets left " + carried(player, copperSheet) + ", brass sheets " + carried(player, brassSheet));
            player.getInventory().add(new ItemStack(sturdySheet, 2));
            player.getInventory().add(new ItemStack(alloy));
            Result sturdy = queue(helper, player, fabricator, VoidReclaimer.id("fabricator/motor"));
            helper.assertTrue(sturdy != Result.QUEUED && carried(player, sturdySheet) == 2 && carried(player, Items.COPPER_INGOT) == 2,
                    "a motor from Sturdy Sheets: " + sturdy + ", sheets left " + carried(player, sturdySheet) + ", copper ingots " + carried(player, Items.COPPER_INGOT));
            helper.startSequence()
                    .thenWaitUntil(() -> helper.assertTrue(inOutput(fabricator, plate) == 2 && inOutput(fabricator, motor) == 1 && inOutput(fabricator, circuit) == 1,
                            "out: " + inOutput(fabricator, plate) + " plates, " + inOutput(fabricator, motor) + " motors, " + inOutput(fabricator, circuit) + " circuits"))
                    .thenExecute(() -> done(helper, level, pos, player));
        });
    }

    /** A motor takes a Create part, a Shaft or an Andesite Alloy (the owner's answer of 2026-11-14): with none it is refused and takes nothing, and a Shaft serves. */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aShaftServesAsTheMotorsCreatePart(GameTestHelper helper) {
        BlockPos pos = new BlockPos(280_300, 80, 0);
        var ironSheet = com.simibubi.create.AllItems.IRON_SHEET.get();
        var shaft = com.simibubi.create.AllBlocks.SHAFT.get().asItem();
        withFabricator(helper, pos, List.of(new ItemStack(ironSheet, 2), new ItemStack(Items.COPPER_INGOT, 2), new ItemStack(Items.REDSTONE, 1)), (level, fabricator, player) -> {
            player.setData(ModAttachments.DUST, com.voidreclaimer.dust.DustData.of(40, 40, 0, 0));
            Result none = queue(helper, player, fabricator, VoidReclaimer.id("fabricator/motor"));
            helper.assertTrue(none == Result.MISSING_ITEMS && carried(player, ironSheet) == 2 && carried(player, Items.COPPER_INGOT) == 2,
                    "a motor with no Create part: " + none + ", iron sheets left " + carried(player, ironSheet));
            player.getInventory().add(new ItemStack(shaft));
            Result shafted = queue(helper, player, fabricator, VoidReclaimer.id("fabricator/motor"));
            helper.assertTrue(shafted == Result.QUEUED && carried(player, shaft) == 0 && carried(player, ironSheet) == 0,
                    "a motor from a shaft: " + shafted + ", shafts left " + carried(player, shaft) + ", iron sheets left " + carried(player, ironSheet));
            done(helper, level, pos, player);
        });
    }

    /**
     * The later components open by tier (the owner's answers of 2026-11-05): a power cell at Expansion, from plates, a circuit and redstone;
     * a superconductor at Starship, from a power cell, two circuits and gold, where a Crafts & Additions capacitor serves as the power cell.
     * Before its milestone a recipe is locked and takes nothing.
     */
    @GameTest(template = "empty", timeoutTicks = 1000)
    public static void thePowerCellAndTheSuperconductorOpenWithTheirMilestones(GameTestHelper helper) {
        BlockPos pos = new BlockPos(280_100, 80, 0);
        var plate = com.voidreclaimer.registry.ModMaterials.PLATE.get();
        var circuit = com.voidreclaimer.registry.ModMaterials.CIRCUIT.get();
        var cell = com.voidreclaimer.registry.ModMaterials.POWER_CELL.get();
        var superconductor = com.voidreclaimer.registry.ModMaterials.SUPERCONDUCTOR.get();
        var capacitor = net.minecraft.core.registries.BuiltInRegistries.ITEM.get(ResourceLocation.parse("createaddition:capacitor"));
        withFabricator(helper, pos, List.of(new ItemStack(plate, 2), new ItemStack(circuit, 3), new ItemStack(Items.REDSTONE, 4), new ItemStack(capacitor),
                new ItemStack(Items.GOLD_INGOT, 2)), (level, fabricator, player) -> {
            var cellRecipe = Fabricator.fabricating(level, VoidReclaimer.id("fabricator/power_cell"));
            var superRecipe = Fabricator.fabricating(level, VoidReclaimer.id("fabricator/superconductor"));
            helper.assertTrue(cellRecipe != null && cellRecipe.value().milestone().equals(java.util.Optional.of(com.voidreclaimer.replicator.Milestones.EXPANSION)),
                    "the power cell opens at " + (cellRecipe == null ? "nothing" : cellRecipe.value().milestone()));
            helper.assertTrue(superRecipe != null && superRecipe.value().milestone().equals(java.util.Optional.of(com.voidreclaimer.replicator.Milestones.STARSHIP)),
                    "the superconductor opens at " + (superRecipe == null ? "nothing" : superRecipe.value().milestone()));
            player.setData(ModAttachments.DUST, com.voidreclaimer.dust.DustData.of(40, 40, 40, 40));
            EnergyData energy = player.getData(ModAttachments.ENERGY);
            player.setData(ModAttachments.ENERGY, new EnergyData(energy.capacity(), energy.capacity(), false));
            Result early = queue(helper, player, fabricator, VoidReclaimer.id("fabricator/power_cell"));
            helper.assertTrue(early == Result.LOCKED && carried(player, plate) == 2 && carried(player, Items.REDSTONE) == 4,
                    "a power cell before Expansion: " + early + ", plates " + carried(player, plate) + ", redstone " + carried(player, Items.REDSTONE));
            com.voidreclaimer.replicator.Replicator.store(player, com.voidreclaimer.replicator.Replicator.data(player).withUnlocked(com.voidreclaimer.replicator.Milestones.EXPANSION));
            Result made = queue(helper, player, fabricator, VoidReclaimer.id("fabricator/power_cell"));
            helper.assertTrue(made == Result.QUEUED && carried(player, plate) == 0 && carried(player, circuit) == 2 && carried(player, Items.REDSTONE) == 0,
                    "a power cell at Expansion: " + made + ", plates " + carried(player, plate) + ", circuits " + carried(player, circuit) + ", redstone " + carried(player, Items.REDSTONE));
            Result late = queue(helper, player, fabricator, VoidReclaimer.id("fabricator/superconductor"));
            helper.assertTrue(late == Result.LOCKED && carried(player, capacitor) == 1 && carried(player, Items.GOLD_INGOT) == 2,
                    "a superconductor before Starship: " + late + ", capacitors " + carried(player, capacitor) + ", gold " + carried(player, Items.GOLD_INGOT));
            com.voidreclaimer.replicator.Replicator.store(player, com.voidreclaimer.replicator.Replicator.data(player).withUnlocked(com.voidreclaimer.replicator.Milestones.STARSHIP));
            player.setData(ModAttachments.ENERGY, new EnergyData(energy.capacity(), energy.capacity(), false));
            Result forged = queue(helper, player, fabricator, VoidReclaimer.id("fabricator/superconductor"));
            helper.assertTrue(forged == Result.QUEUED && carried(player, capacitor) == 0 && carried(player, circuit) == 0 && carried(player, Items.GOLD_INGOT) == 0,
                    "a superconductor at Starship, a capacitor for its power cell: " + forged + ", capacitors " + carried(player, capacitor) + ", circuits "
                            + carried(player, circuit) + ", gold " + carried(player, Items.GOLD_INGOT));
            helper.startSequence()
                    .thenWaitUntil(() -> helper.assertTrue(inOutput(fabricator, cell) == 1 && inOutput(fabricator, superconductor) == 1,
                            "out: " + inOutput(fabricator, cell) + " power cells, " + inOutput(fabricator, superconductor) + " superconductors"))
                    .thenExecute(() -> done(helper, level, pos, player));
        });
    }

    /**
     * Shield Cells come from a Fabricator at the Replicator's price and milestone (the owner, 2026-12-22): locked and taking nothing before
     * Restoration, then two cells for its dust, a Void Alloy and energy. The Shield Pylon has no recipe there.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aFabricatorMakesShieldCellsAtTheReplicatorsPrice(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_665_000, 80, 0);
        var alloy = com.voidreclaimer.registry.ModMaterials.VOID_ALLOY.get();
        var cell = com.voidreclaimer.registry.ModItems.SHIELD_CELL.get();
        withFabricator(helper, pos, List.of(new ItemStack(alloy, 2)), (level, fabricator, player) -> {
            ResourceLocation id = VoidReclaimer.id("fabricator/shield_cell");
            var holder = Fabricator.fabricating(level, id);
            helper.assertTrue(holder != null, "no Fabricator recipe for Shield Cells");
            var here = holder.value();
            var there = (com.voidreclaimer.replicator.ReplicatorRecipe) level.getRecipeManager().byKey(VoidReclaimer.id("replicator/shield_cell")).orElseThrow().value();
            helper.assertTrue(here.cost().equals(there.cost()) && here.inputs().equals(there.inputs()) && here.milestone().equals(java.util.Optional.of(there.milestone()))
                            && here.ticks() == there.ticks() && ItemStack.listMatches(here.results(), there.results()),
                    "the Fabricator's recipe is not the Replicator's: " + here + ", " + there);
            helper.assertTrue(level.getRecipeManager().getAllRecipesFor(com.voidreclaimer.registry.ModRecipeTypes.FABRICATING.get()).stream()
                    .noneMatch(each -> each.value().results().stream().anyMatch(stack -> stack.is(com.voidreclaimer.registry.ModItems.SHIELD_PYLON.get()))),
                    "a Fabricator makes Shield Pylons");
            player.setData(ModAttachments.DUST, com.voidreclaimer.dust.DustData.of(200, 200, 200, 200));
            player.setData(ModAttachments.ENERGY, new EnergyData(500f, 500f, false));
            Result early = queue(helper, player, fabricator, id);
            helper.assertTrue(early == Result.LOCKED && carried(player, alloy) == 2, "before Restoration: " + early + ", alloy " + carried(player, alloy));
            com.voidreclaimer.replicator.Replicator.store(player, com.voidreclaimer.replicator.Replicator.data(player).withUnlocked(com.voidreclaimer.replicator.Milestones.RESTORATION));
            Result made = queue(helper, player, fabricator, id);
            var dust = player.getData(ModAttachments.DUST);
            helper.assertTrue(made == Result.QUEUED && carried(player, alloy) == 1, "at Restoration: " + made + ", alloy " + carried(player, alloy));
            helper.assertTrue(dust.get(com.voidreclaimer.dust.DustKinds.METALLIC) == 80f, "the dust left is " + dust);
            // Its own ticker, called as often as the job is long: a minute of waiting tells no more.
            var state = level.getBlockState(pos);
            var ticker = state.getTicker(level, com.voidreclaimer.registry.ModBlockEntities.FABRICATOR.get());
            for (int tick = 0; tick < here.ticks() + 5; tick++) {
                ticker.tick(level, pos, state, fabricator);
            }
            helper.assertTrue(inOutput(fabricator, cell) == 2, "out: " + inOutput(fabricator, cell) + " Shield Cells");
            done(helper, level, pos, player);
        });
    }

    /**
     * The Grid's pattern (the owner's answers of 2026-11-04): three ghost ingots laid in a V pick the bucket recipe; making it is
     * paid from the body, and the ghosts stay. The pattern is saved, is no item (a broken Fabricator drops only what jobs took), takes a
     * ghost of one whatever the cursor holds, and is set only from that Fabricator's open screen. Lua reads it and its recipe.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aPatternPicksARecipeAndIsKept(GameTestHelper helper) {
        BlockPos pos = new BlockPos(275_000, 80, 0);
        withFabricator(helper, pos, List.of(new ItemStack(Items.IRON_INGOT, 3)), (level, fabricator, player) -> {
            var lay = new com.voidreclaimer.network.FabricatorPatternPayload(pos, 0, new ItemStack(Items.IRON_INGOT, 64));
            helper.assertTrue(!lay.apply(player) && fabricator.pattern().get(0).isEmpty(), "a ghost was laid with no screen open");
            player.openMenu(fabricator);
            helper.assertTrue(lay.apply(player) && new com.voidreclaimer.network.FabricatorPatternPayload(pos, 2, new ItemStack(Items.IRON_INGOT)).apply(player)
                    && new com.voidreclaimer.network.FabricatorPatternPayload(pos, 4, new ItemStack(Items.IRON_INGOT)).apply(player), "the screen could not lay ghosts");
            helper.assertTrue(fabricator.pattern().get(0).getCount() == 1, "a ghost holds " + fabricator.pattern().get(0).getCount() + ", want 1");
            var recipe = fabricator.patternRecipe();
            helper.assertTrue(recipe != null && recipe.id().equals(vanilla("bucket")), "the pattern lays out " + (recipe == null ? "nothing" : recipe.id()));
            var lua = new com.voidreclaimer.compat.cc.FabricatorPeripheral();
            helper.assertTrue("minecraft:bucket".equals(lua.getPatternRecipe(fabricator)) && lua.getPattern(fabricator).keySet().equals(java.util.Set.of(1, 3, 5)),
                    "Lua reads the pattern as " + lua.getPattern(fabricator) + " making " + lua.getPatternRecipe(fabricator));
            helper.assertTrue(com.voidreclaimer.network.FabricatorActionPayload.queue(pos, recipe.id(), 1).apply(player) && carried(player, Items.IRON_INGOT) == 0,
                    "making the pattern: ingots left " + carried(player, Items.IRON_INGOT));
            helper.assertTrue(fabricator.pattern().get(0).is(Items.IRON_INGOT) && fabricator.pattern().get(4).is(Items.IRON_INGOT), "making it spent the ghosts");
            var saved = fabricator.saveWithFullMetadata(level.registryAccess());
            var copy = (FabricatorBlockEntity) BlockEntity.loadStatic(pos, fabricator.getBlockState(), saved, level.registryAccess());
            helper.assertTrue(copy != null && copy.pattern().get(2).is(Items.IRON_INGOT) && copy.pattern().get(4).is(Items.IRON_INGOT), "the pattern was not saved");
            player.closeContainer();
            level.removeBlock(pos, false);
            int ingots = level.getEntitiesOfClass(ItemEntity.class, new AABB(pos).inflate(2)).stream()
                    .filter(e -> e.getItem().is(Items.IRON_INGOT)).mapToInt(e -> e.getItem().getCount()).sum();
            helper.assertTrue(ingots == 3, "a broken Fabricator dropped " + ingots + " ingots, want the job's 3 and no ghosts");
            level.setBlock(pos, ModBlocks.FABRICATOR.get().defaultBlockState(), 3);
            var fresh = (FabricatorBlockEntity) level.getBlockEntity(pos);
            fresh.setPattern(0, new ItemStack(Items.STONE));
            player.openMenu(fresh);
            helper.assertTrue(com.voidreclaimer.network.FabricatorPatternPayload.clearAll(pos).apply(player) && fresh.pattern().stream().allMatch(ItemStack::isEmpty),
                    "Clear left " + fresh.pattern());
            player.closeContainer();
            done(helper, level, pos, player);
        });
    }

    /**
     * A broken Fabricator gives a job's dust back to whoever paid it, as dust never drops: to an online owner at once, and to one who's
     * away through the overworld's ledger, paid at their next login.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aBrokenFabricatorGivesItsDustBack(GameTestHelper helper) {
        BlockPos pos = new BlockPos(275_200, 80, 0);
        withFabricator(helper, pos, List.of(new ItemStack(Items.IRON_INGOT, 2)), (level, fabricator, player) -> {
            var server = level.getServer();
            player.setData(ModAttachments.DUST, com.voidreclaimer.dust.DustData.of(20, 0, 0, 0));
            helper.assertTrue(queue(helper, player, fabricator, testRecipe("dusty")) == Result.QUEUED, "the dusty job");
            // A second job, its owner away: what a save holds for someone who has logged out.
            UUID away = UUID.randomUUID();
            var job = new FabricatorJob(vanilla("stick"), List.of(new ItemStack(Items.STICK, 4)), List.of(), java.util.Optional.of(away),
                    com.voidreclaimer.replicator.DustCost.of(3, 0, 0, 0), 0, 40);
            var ops = level.registryAccess().createSerializationContext(net.minecraft.nbt.NbtOps.INSTANCE);
            CompoundTag tag = fabricator.saveCustomOnly(level.registryAccess());
            ListTag jobs = tag.getList("jobs", net.minecraft.nbt.Tag.TAG_COMPOUND);
            jobs.add(FabricatorJob.CODEC.encodeStart(ops, job).getOrThrow());
            tag.put("jobs", jobs);
            fabricator.loadCustomOnly(tag, level.registryAccess());
            helper.assertTrue(fabricator.jobs().size() == 2, "the jobs: " + describe(fabricator.jobs()));
            level.removeBlock(pos, false);
            helper.assertTrue(Math.abs(metallic(player) - 20f) < 1e-3f, "the owner's Metallic after the break: " + metallic(player) + ", want 20");
            var owed = DustOwed.of(server, away);
            helper.assertTrue(!owed.isFree(), "nothing was owed to the absent owner");
            ServerPlayer back = TestPlayers.joinAs(helper, away);
            float got = metallic(back);
            boolean cleared = DustOwed.of(server, away).isFree();
            TestPlayers.remove(back);
            helper.assertTrue(cleared && got >= 3f - 1e-3f, "at login: Metallic " + got + " (want at least 3), ledger cleared " + cleared);
            done(helper, level, pos, player);
        });
    }

    /**
     * Addons hear a Fabricator job twice (extension rule 4): when it is queued, before it is paid, where a cancel takes nothing and a
     * change to what it makes is kept; and when it puts what it made out, with its owner. Test listeners act on tagged players only.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void addonsHearAndShapeFabricatorJobs(GameTestHelper helper) {
        BlockPos pos = new BlockPos(275_400, 80, 0);
        withFabricator(helper, pos, List.of(new ItemStack(Items.OAK_PLANKS, 4)), (level, fabricator, player) -> {
            player.addTag(TestEventListeners.NO_FABRICATING);
            Result refused = queue(helper, player, fabricator, vanilla("stick"));
            player.removeTag(TestEventListeners.NO_FABRICATING);
            helper.assertTrue(refused == Result.REFUSED && carried(player, Items.OAK_PLANKS) == 4 && fabricator.jobs().isEmpty(),
                    "a cancelled job: " + refused + ", planks " + carried(player, Items.OAK_PLANKS));
            player.addTag(TestEventListeners.FABRICATOR_BONUS);
            Result bonus = queue(helper, player, fabricator, vanilla("stick"));
            player.removeTag(TestEventListeners.FABRICATOR_BONUS);
            helper.assertTrue(bonus == Result.QUEUED && fabricator.jobs().get(0).results().stream().anyMatch(stack -> stack.is(Items.DIAMOND)),
                    "the bonus job makes " + fabricator.jobs().get(0).results());
            helper.startSequence()
                    .thenWaitUntil(() -> helper.assertTrue(inOutput(fabricator, Items.DIAMOND) == 1 && inOutput(fabricator, Items.STICK) == 4,
                            "out: " + inOutput(fabricator, Items.STICK) + " sticks, " + inOutput(fabricator, Items.DIAMOND) + " diamonds"))
                    .thenExecute(() -> {
                        var heard = TestEventListeners.FABRICATED.getOrDefault(player.getUUID(), List.of());
                        helper.assertTrue(heard.equals(List.of(vanilla("stick"))), "the finished event heard " + heard);
                        TestEventListeners.FABRICATED.remove(player.getUUID());
                        done(helper, level, pos, player);
                    });
        });
    }

    /**
     * Extensibility rule 9: a job's items that can't be read (their mod gone), a whole job that can't be, and the output's, are kept as
     * saved and written back. A cancel (by a body or a computer) and a finish hand a job's unreadable items to the Fabricator's unread
     * list, never nowhere; one that can be read again goes back into the output.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aGoneModsItemsWaitInTheFabricator(GameTestHelper helper) {
        BlockPos pos = new BlockPos(275_600, 80, 0);
        withFabricator(helper, pos, List.of(), (level, fabricator, player) -> {
            var registries = level.registryAccess();
            ListTag jobs = new ListTag();
            jobs.add(goneJob(registries, "a", 0));
            jobs.add(goneJob(registries, "b", 0));
            CompoundTag broken = goneJob(registries, "c", 0);
            broken.putString("recipe", "Not An Id!");
            jobs.add(broken);
            CompoundTag out = new CompoundTag();
            ListTag items = new ListTag();
            CompoundTag stick = (CompoundTag) new ItemStack(Items.STICK).save(registries);
            stick.putByte("Slot", (byte) 0);
            items.add(stick);
            CompoundTag goneOut = goneItem("gone_mod:output");
            goneOut.putByte("Slot", (byte) 1);
            items.add(goneOut);
            // A vanilla item with a component whose mod has gone: read leniently, it would come back stripped of it, for good.
            CompoundTag pickaxe = goneComponent("minecraft:iron_pickaxe");
            pickaxe.putByte("Slot", (byte) 2);
            items.add(pickaxe);
            out.put("Items", items);
            out.putInt("Size", FabricatorBlockEntity.OUTPUT_SLOTS);
            ListTag kept = new ListTag();
            kept.add(new ItemStack(Items.APPLE).save(registries));
            kept.add(goneItem("gone_mod:kept"));
            kept.add(goneComponent("minecraft:diamond"));
            CompoundTag tag = new CompoundTag();
            tag.put("jobs", jobs);
            tag.put("output", out);
            tag.put("unread_output", kept);
            fabricator.loadCustomOnly(tag, registries);

            FabricatorJob read = fabricator.jobs().isEmpty() ? null : fabricator.jobs().get(0);
            helper.assertTrue(fabricator.jobs().size() == 2 && read.unreadResults().size() == 1 && read.unreadPaid().size() == 1,
                    "the jobs read as " + describe(fabricator.jobs()));
            // The load itself, which the client runs too, puts nothing into the output: the server's next tick does.
            helper.assertTrue(inOutput(fabricator, Items.STICK) == 1 && inOutput(fabricator, Items.APPLE) == 0 && inOutput(fabricator, Items.IRON_PICKAXE) == 0,
                    "the output didn't keep its stick, put the kept apple in at the load, or kept the pickaxe stripped of its gone component");
            CompoundTag shown = fabricator.getUpdateTag(registries);
            ListTag shownJobs = shown.getList("jobs", net.minecraft.nbt.Tag.TAG_COMPOUND);
            helper.assertTrue(!shown.contains("unread_output") && shownJobs.size() == 2
                    && shownJobs.getCompound(0).getList("paid", net.minecraft.nbt.Tag.TAG_COMPOUND).size() == 1,
                    "the client is sent what can't be read: " + shown);
            helper.startSequence()
                    .thenWaitUntil(() -> helper.assertTrue(inOutput(fabricator, Items.APPLE) == 1, "a kept apple that can be read again didn't come back"))
                    .thenExecute(() -> {
                        helper.assertTrue(fabricator.unreadHeld() == 7 && kept(fabricator, registries).equals(
                                List.of("gone_mod:output", "minecraft:iron_pickaxe", "gone_mod:kept", "minecraft:diamond")),
                                "it holds " + fabricator.unreadHeld() + " unread, the output keeps " + kept(fabricator, registries));
                        CompoundTag keptPickaxe = fabricator.saveCustomOnly(registries).getList("unread_output", net.minecraft.nbt.Tag.TAG_COMPOUND).getCompound(1);
                        helper.assertTrue(keptPickaxe.getCompound("components").contains("gone_mod:affix") && !keptPickaxe.contains("Slot"),
                                "the pickaxe wasn't kept whole, as saved: " + keptPickaxe);
                        ListTag saved = fabricator.saveCustomOnly(registries).getList("jobs", net.minecraft.nbt.Tag.TAG_COMPOUND);
                        helper.assertTrue(saved.size() == 3 && saved.getCompound(0).getList("paid", net.minecraft.nbt.Tag.TAG_COMPOUND).size() == 2
                                && saved.getCompound(2).getString("recipe").equals("Not An Id!"), "the jobs weren't written back as saved: " + saved);

                        helper.assertTrue(Fabricator.cancel(player, fabricator, 0) && carried(player, Items.OAK_PLANKS) == 2
                                && kept(fabricator, registries).contains("gone_mod:paid_a"), "a body's cancel left the unreadable item nowhere: " + kept(fabricator, registries));
                        helper.assertTrue(fabricator.cancelIntoOutput(0) && kept(fabricator, registries).contains("gone_mod:paid_b"),
                                "a computer's cancel left the unreadable item nowhere: " + kept(fabricator, registries));
                        helper.assertTrue(fabricator.unreadHeld() == 7, "a cancel lost or doubled what was kept: " + fabricator.unreadHeld());

                        CompoundTag finishing = new CompoundTag();
                        ListTag one = new ListTag();
                        // Three ticks along, so it works two more (each a new job) before it finishes.
                        one.add(goneJob(registries, "d", 3));
                        finishing.put("jobs", one);
                        fabricator.loadCustomOnly(finishing, registries);
                    })
                    .thenWaitUntil(() -> helper.assertTrue(fabricator.jobs().isEmpty(), "the job didn't finish: " + describe(fabricator.jobs())))
                    .thenExecute(() -> {
                        helper.assertTrue(inOutput(fabricator, Items.STICK) == 4 && kept(fabricator, registries).equals(List.of("gone_mod:made_d")),
                                "a finish didn't hand on the unreadable result alone: " + kept(fabricator, registries));
                        done(helper, level, pos, player);
                    });
        });
    }

    /** A job for four sticks that also makes and took something from a mod that has gone, {@code done} ticks of 5 along. */
    private static CompoundTag goneJob(net.minecraft.core.HolderLookup.Provider registries, String name, int done) {
        CompoundTag job = new CompoundTag();
        job.putString("recipe", "minecraft:stick");
        ListTag results = new ListTag();
        results.add(new ItemStack(Items.STICK, 4).save(registries));
        results.add(goneItem("gone_mod:made_" + name));
        job.put("results", results);
        ListTag paid = new ListTag();
        paid.add(new ItemStack(Items.OAK_PLANKS, 2).save(registries));
        paid.add(goneItem("gone_mod:paid_" + name));
        job.put("paid", paid);
        job.putInt("progress", done);
        job.putInt("total", 5);
        return job;
    }

    /** One of {@code id}, a vanilla item, with a component from a mod that has gone. */
    /**
     * {@code fabricator unreadable} plants an item the game really can't read, of either kind, in the Fabricator's unread
     * list: it is counted, stays out of the output when the Fabricator reads its list again, and is saved as planted. Where no
     * Fabricator stands the command does nothing.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void theDebugCommandPlantsUnreadableItems(GameTestHelper helper) {
        BlockPos pos = new BlockPos(275_700, 80, 0);
        withFabricator(helper, pos, List.of(), (level, fabricator, player) -> {
            var server = level.getServer();
            var source = server.createCommandSourceStack().withLevel(level).withPermission(4).withSuppressedOutput();
            String at = pos.getX() + " " + pos.getY() + " " + pos.getZ();
            server.getCommands().performPrefixedCommand(source, "void_reclaimer fabricator unreadable " + at);
            server.getCommands().performPrefixedCommand(source, "void_reclaimer fabricator unreadable " + at + " component");
            server.getCommands().performPrefixedCommand(source, "void_reclaimer fabricator unreadable "
                    + at.replace(" 80 ", " 82 ") + " id");
            // A saved apple beside them, and a change to the output: the Fabricator looks at its unread list again and takes the
            // apple back, so what it leaves there it really could not read.
            fabricator.keepUnread(List.of(new ItemStack(Items.APPLE).save(level.registryAccess())));
            fabricator.output().insertItem(0, new ItemStack(Items.STICK), false);
            helper.runAfterDelay(5, () -> {
                try {
                    helper.assertTrue(fabricator.unreadHeld() == 2, "the Fabricator holds " + fabricator.unreadHeld() + " unread, not 2");
                    List<String> out = new ArrayList<>();
                    for (int slot = 0; slot < FabricatorBlockEntity.OUTPUT_SLOTS; slot++) {
                        ItemStack stack = fabricator.output().getStackInSlot(slot);
                        if (!stack.isEmpty()) {
                            out.add(stack.getCount() + " " + net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(stack.getItem()));
                        }
                    }
                    helper.assertTrue(out.equals(List.of("1 minecraft:stick", "1 minecraft:apple")), "the output holds " + out);
                    helper.assertTrue(kept(fabricator, level.registryAccess()).equals(List.of("gone_mod:item", "minecraft:stick")),
                            "kept: " + kept(fabricator, level.registryAccess()));
                } finally {
                    TestPlayers.remove(player);
                    level.setBlock(pos, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
                }
                helper.succeed();
            });
        });
    }

    /**
     * The goggles and Jade say how many saved things a Fabricator keeps for a missing mod (i141), on the server and on a client,
     * which is sent the count alone and none of the things. A Fabricator that keeps none says nothing of it.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void theGogglesSayWhatIsKeptForAMissingMod(GameTestHelper helper) {
        BlockPos pos = new BlockPos(275_740, 80, 0);
        withFabricator(helper, pos, List.of(), (level, fabricator, player) -> {
            try {
                var registries = level.registryAccess();
                helper.assertTrue(unreadLine(fabricator) == -1, "a Fabricator that keeps nothing unread says " + unreadLine(fabricator));
                helper.assertTrue(!fabricator.getUpdateTag(registries).contains("unread_held"), "the client is sent a count of nothing");
                fabricator.keepUnread(List.of(goneItem("gone_mod:item"), goneComponent("minecraft:stick")));
                helper.assertTrue(unreadLine(fabricator) == 2, "the server's line counts " + unreadLine(fabricator) + ", not 2");
                CompoundTag sent = fabricator.getUpdateTag(registries);
                helper.assertTrue(!sent.contains("unread_output"), "the client is sent the unread things themselves");
                FabricatorBlockEntity client = new FabricatorBlockEntity(pos, fabricator.getBlockState());
                client.loadCustomOnly(sent, registries);
                helper.assertTrue(client.unreadHeld() == 0, "the client holds " + client.unreadHeld() + " unread things");
                helper.assertTrue(unreadLine(client) == 2, "the client's line counts " + unreadLine(client) + ", not 2");
                // The count is never saved: a save read back counts what it really holds.
                CompoundTag saved = fabricator.saveCustomOnly(registries);
                helper.assertTrue(!saved.contains("unread_held"), "the count is saved");
            } finally {
                TestPlayers.remove(player);
                level.setBlock(pos, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
            }
            helper.succeed();
        });
    }

    /**
     * The item census counts what a Fabricator nearby holds (i192): queuing moves planks from the body into a job, and the two counted
     * together stay the same; read back as a job that can't be read (its recipe id broken), the job still counts its planks, by their
     * id; and what the output holds counts, with an item it keeps for a missing mod.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void theItemCensusCountsWhatAFabricatorHolds(GameTestHelper helper) {
        BlockPos pos = new BlockPos(275_770, 80, 0);
        withFabricator(helper, pos, List.of(new ItemStack(Items.OAK_PLANKS, 3)), (level, fabricator, player) -> {
            try {
                var registries = level.registryAccess();
                ItemCensus before = ItemCensus.of(player).plus(ItemCensus.nearby(player, 4));
                helper.assertTrue(queue(helper, player, fabricator, vanilla("stick")) == Result.QUEUED, "the sticks were not queued");
                var queued = ItemCensus.of(player).plus(ItemCensus.nearby(player, 4)).since(before);
                helper.assertTrue(queued.isEmpty(), "queuing the sticks changed the count by " + queued);
                CompoundTag saved = fabricator.saveCustomOnly(registries);
                saved.getList("jobs", net.minecraft.nbt.Tag.TAG_COMPOUND).getCompound(0).putString("recipe", "Not An Id!");
                fabricator.loadCustomOnly(saved, registries);
                helper.assertTrue(fabricator.jobs().isEmpty() && fabricator.unreadJobs().size() == 1,
                        "the job read back as " + fabricator.jobs() + ", unread " + fabricator.unreadJobs());
                var unreadJob = ItemCensus.of(player).plus(ItemCensus.nearby(player, 4)).since(before);
                helper.assertTrue(unreadJob.equals(java.util.Map.of("minecraft:oak_planks", -2, ItemCensus.UNREAD + "minecraft:oak_planks", 2)),
                        "a job that can't be read changed the count by " + unreadJob);
                ItemCensus around = ItemCensus.nearby(player, 4);
                fabricator.output().insertItem(0, new ItemStack(Items.STICK, 2), false);
                fabricator.keepUnread(List.of(com.voidreclaimer.debug.UnreadReadout.unreadableItem(false)));
                var output = ItemCensus.nearby(player, 4).since(around);
                helper.assertTrue(output.equals(java.util.Map.of("minecraft:stick", 2, ItemCensus.UNREAD + "gone_mod:item", 1)),
                        "the output changed the count by " + output);
                // A census as wide as a far chunk that is not loaded looks for Fabricators there without loading it.
                BlockPos far = pos.offset(0, 0, -616);
                helper.assertTrue(level.getChunkSource().getChunkNow(far.getX() >> 4, far.getZ() >> 4) == null, "the far chunk is loaded, so this proves nothing");
                ItemCensus.nearby(player, 640);
                helper.assertTrue(level.getChunkSource().getChunkNow(far.getX() >> 4, far.getZ() >> 4) == null, "a census loaded a far chunk");
            } finally {
                TestPlayers.remove(player);
                fabricator.clearContent();
                level.setBlock(pos, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
            }
            helper.succeed();
        });
    }

    /**
     * A Fabricator aboard a ship counts where the ship carries it, not where its plot is (i192, the T14's review): a census beside the
     * ship counts the sticks in its output. In a batch of its own, as ship tests are: Sable hands a removed ship's plot to the next ship.
     */
    @GameTest(template = "empty", timeoutTicks = 300, batch = "census_aboard")
    public static void theItemCensusCountsAFabricatorAboardAShip(GameTestHelper helper) {
        net.minecraft.server.MinecraftServer server = helper.getLevel().getServer();
        ServerLevel space = server.getLevel(com.voidreclaimer.space.ModDimensions.DEEP_SPACE);
        BlockPos pos = new BlockPos(276_600, 230, -3_000);
        space.setChunkForced(pos.getX() >> 4, pos.getZ() >> 4, true);
        helper.runAfterDelay(5, () -> {
            AeronauticsGameTests.clearArea(server, space, pos);
            AeronauticsGameTests.command(server, space, pos, "fill " + (pos.getX() - 1) + " " + (pos.getY() - 1) + " " + (pos.getZ() - 1) + " "
                    + (pos.getX() + 1) + " " + (pos.getY() - 1) + " " + (pos.getZ() + 1) + " minecraft:iron_block");
            space.setBlock(pos, ModBlocks.FABRICATOR.get().defaultBlockState(), 3);
            ((FabricatorBlockEntity) space.getBlockEntity(pos)).output().insertItem(0, new ItemStack(Items.STICK, 2), false);
            helper.startSequence()
                    .thenExecute(() -> AeronauticsGameTests.command(server, space, pos,
                            "sable assemble connected " + pos.getX() + " " + (pos.getY() - 1) + " " + pos.getZ()))
                    .thenWaitUntil(() -> helper.assertTrue(aboard(space, pos) != null, "the Fabricator did not go aboard"))
                    .thenExecute(() -> {
                        FabricatorBlockEntity fabricator = aboard(space, pos);
                        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 0.5, pos.getY() + 2, pos.getZ() + 0.5);
                        try {
                            helper.assertTrue(com.voidreclaimer.ship.Ships.inPlots(space, fabricator.getBlockPos()),
                                    "the Fabricator aboard stands at " + fabricator.getBlockPos() + ", not in a plot");
                            var counted = ItemCensus.nearby(player, 8).counts();
                            helper.assertTrue(counted.getOrDefault("minecraft:stick", 0) == 2, "a census beside the ship counted " + counted);
                        } finally {
                            TestPlayers.remove(player);
                            fabricator.clearContent();
                            AeronauticsGameTests.nameShip(server, space, pos);
                            AeronauticsGameTests.removeShip(server, space, pos);
                            space.setChunkForced(pos.getX() >> 4, pos.getZ() >> 4, false);
                        }
                    })
                    .thenSucceed();
        });
    }

    /** The Fabricator aboard a ship that carries it within three blocks of {@code pos}, or null. */
    private static FabricatorBlockEntity aboard(ServerLevel space, BlockPos pos) {
        for (var any : dev.ryanhcode.sable.api.sublevel.SubLevelContainer.getContainer(space).getAllSubLevels()) {
            if (!(any instanceof dev.ryanhcode.sable.sublevel.ServerSubLevel ship) || ship.isRemoved()) {
                continue;
            }
            for (BlockPos p : com.voidreclaimer.ship.Ships.blocksOf(space, ship)) {
                if (space.getBlockEntity(p) instanceof FabricatorBlockEntity fabricator
                        && ship.logicalPose().transformPosition(net.minecraft.world.phys.Vec3.atCenterOf(p)).distanceTo(net.minecraft.world.phys.Vec3.atCenterOf(pos)) < 3) {
                    return fabricator;
                }
            }
        }
        return null;
    }

    /** The count in the "kept for a missing mod" line of what the goggles and Jade show, or -1 without the line. */
    private static int unreadLine(FabricatorBlockEntity fabricator) {
        List<net.minecraft.network.chat.Component> lines = new ArrayList<>();
        fabricator.addMachineLines(lines);
        for (var line : lines) {
            if (line.getContents() instanceof net.minecraft.network.chat.contents.TranslatableContents said
                    && said.getKey().equals("goggles.void_reclaimer.fabricator.unread")) {
                return (Integer) said.getArgs()[0];
            }
        }
        return -1;
    }

    private static CompoundTag goneComponent(String id) {
        CompoundTag item = goneItem(id);
        CompoundTag components = new CompoundTag();
        components.putInt("gone_mod:affix", 1);
        item.put("components", components);
        return item;
    }

    private static CompoundTag goneItem(String id) {
        CompoundTag item = new CompoundTag();
        item.putString("id", id);
        item.putInt("count", 1);
        return item;
    }

    /** The ids of what the Fabricator keeps unread for its output, as it saves them. */
    private static List<String> kept(FabricatorBlockEntity fabricator, net.minecraft.core.HolderLookup.Provider registries) {
        ListTag kept = fabricator.saveCustomOnly(registries).getList("unread_output", net.minecraft.nbt.Tag.TAG_COMPOUND);
        List<String> ids = new ArrayList<>();
        for (int i = 0; i < kept.size(); i++) {
            ids.add(kept.getCompound(i).getString("id"));
        }
        return ids;
    }

    private static List<String> describe(List<FabricatorJob> jobs) {
        List<String> out = new ArrayList<>();
        for (FabricatorJob job : jobs) {
            out.add(job.recipe() + " " + job.progress() + "/" + job.total() + " makes " + job.results().stream().map(ItemStack::toString).toList()
                    + " took " + job.paid().stream().map(ItemStack::toString).toList());
        }
        return out;
    }

    /** A fresh chest at {@code at} holding {@code items} in its first slots (a chest set over an old one keeps its contents, so air first). */
    private static net.minecraft.world.level.block.entity.ChestBlockEntity chestWith(ServerLevel level, BlockPos at, ItemStack... items) {
        level.setBlock(at, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
        level.setBlock(at, net.minecraft.world.level.block.Blocks.CHEST.defaultBlockState(), 3);
        var chest = (net.minecraft.world.level.block.entity.ChestBlockEntity) level.getBlockEntity(at);
        chest.clearContent();
        for (int slot = 0; slot < items.length; slot++) {
            chest.setItem(slot, items[slot]);
        }
        return chest;
    }

    /** Cancels every job (what it paid goes to the output) and then empties the output, so a test starts a step from nothing. */
    private static void emptyQueueAndOutput(FabricatorBlockEntity fabricator) {
        for (int guard = 0; guard < 20 && !fabricator.jobs().isEmpty(); guard++) {
            fabricator.cancelIntoOutput(0);
        }
        for (int slot = 0; slot < FabricatorBlockEntity.OUTPUT_SLOTS; slot++) {
            fabricator.output().setStackInSlot(slot, ItemStack.EMPTY);
        }
    }

    private static int held(net.minecraft.world.Container container, Item item) {
        int count = 0;
        for (int slot = 0; slot < container.getContainerSize(); slot++) {
            count += container.getItem(slot).is(item) ? container.getItem(slot).getCount() : 0;
        }
        return count;
    }

    /**
     * Step 3, storage links: a job is paid from a chest touching the Fabricator before what the body carries. A cancel gives each item back
     * to where it came from: the storage's planks into the chest, the body's own to the body. A chest two blocks away is not reached, and a named item in a
     * touching chest is never spent (as in a body). {@code queue} checks that JEI's prediction, given the storage, says the same.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aFabricatorPaysFromAChestTouchingIt(GameTestHelper helper) {
        BlockPos pos = new BlockPos(272_200, 80, 0);
        withFabricator(helper, pos, List.of(new ItemStack(Items.OAK_PLANKS, 1)), (level, fabricator, player) -> {
            var chest = chestWith(level, pos.east(), new ItemStack(Items.OAK_PLANKS, 3));
            Result result = queue(helper, player, fabricator, vanilla("stick"));
            helper.assertTrue(result == Result.QUEUED, "the sticks were not queued with a chest of planks beside the Fabricator: " + result);
            helper.assertTrue(carried(player, Items.OAK_PLANKS) == 1 && held(chest, Items.OAK_PLANKS) == 1,
                    "the chest's planks should go first, the body keeping its own: the body holds " + carried(player, Items.OAK_PLANKS) + ", the chest " + held(chest, Items.OAK_PLANKS));
            helper.assertTrue(fabricator.jobs().get(0).paid().stream().mapToInt(ItemStack::getCount).sum() == 2, "the job holds " + fabricator.jobs().get(0).paid());
            helper.assertTrue(Fabricator.cancel(player, fabricator, 0) && carried(player, Items.OAK_PLANKS) == 1 && held(chest, Items.OAK_PLANKS) == 3,
                    "a cancel should give both planks back to the chest that paid them: the body holds " + carried(player, Items.OAK_PLANKS) + " (want 1), the chest " + held(chest, Items.OAK_PLANKS) + " (want 3)");
            player.getInventory().clearContent();
            level.setBlock(pos.east(), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
            var far = chestWith(level, pos.east(2), new ItemStack(Items.OAK_PLANKS, 4));
            Result away = queue(helper, player, fabricator, vanilla("stick"));
            helper.assertTrue(away == Result.MISSING_ITEMS && held(far, Items.OAK_PLANKS) == 4, "a chest two blocks away: " + away + ", planks left " + held(far, Items.OAK_PLANKS));
            ItemStack named = new ItemStack(Items.OAK_PLANKS, 4);
            named.set(DataComponents.CUSTOM_NAME, net.minecraft.network.chat.Component.literal("Keepsake"));
            level.setBlock(pos.east(2), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
            var keep = chestWith(level, pos.north(), named);
            Result kept = queue(helper, player, fabricator, vanilla("stick"));
            helper.assertTrue(kept == Result.MISSING_ITEMS && held(keep, Items.OAK_PLANKS) == 4, "named planks in a touching chest: " + kept);
            level.setBlock(pos.north(), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
            done(helper, level, pos, player);
        });
    }

    /** One of our own recipes is paid from a touching chest as well, with its dust and energy still from the body. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void ourOwnRecipePaysItsItemsFromAChestTouchingIt(GameTestHelper helper) {
        BlockPos pos = new BlockPos(272_400, 80, 0);
        withFabricator(helper, pos, List.of(new ItemStack(Items.IRON_INGOT, 1)), (level, fabricator, player) -> {
            player.setData(ModAttachments.DUST, com.voidreclaimer.dust.DustData.of(12, 0, 0, 0));
            var chest = chestWith(level, pos.west(), new ItemStack(Items.IRON_INGOT, 4));
            Result result = queue(helper, player, fabricator, testRecipe("dusty"));
            helper.assertTrue(result == Result.QUEUED, "the dusty recipe with iron in a chest beside it: " + result);
            helper.assertTrue(carried(player, Items.IRON_INGOT) == 1 && held(chest, Items.IRON_INGOT) == 2 && Math.abs(metallic(player) - 7f) < 1e-4f,
                    "after queuing: body iron " + carried(player, Items.IRON_INGOT) + ", chest iron " + held(chest, Items.IRON_INGOT) + ", Metallic " + metallic(player));
            level.setBlock(pos.west(), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
            done(helper, level, pos, player);
        });
    }

    /**
     * Storage first holds for an input a tag can pay too (the owner's answer of 2026-11-14, kept by {@code pay-order-storage}): a brass
     * sheet in a touching chest pays a Circuit's plate before our own Plate in the pockets, though the plate tag lists the Plate first.
     * Inside the chest the tag's order decides: with a brass sheet and a Plate both there, the Plate goes and the brass stays.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aSheetInAChestPaysBeforeAPlateInThePockets(GameTestHelper helper) {
        BlockPos pos = new BlockPos(280_600, 80, 0);
        var plate = com.voidreclaimer.registry.ModMaterials.PLATE.get();
        var brassSheet = com.simibubi.create.AllItems.BRASS_SHEET.get();
        withFabricator(helper, pos, List.of(new ItemStack(plate), new ItemStack(Items.REDSTONE, 4), new ItemStack(Items.QUARTZ, 2)), (level, fabricator, player) -> {
            player.setData(ModAttachments.DUST, com.voidreclaimer.dust.DustData.of(40, 40, 0, 0));
            var chest = chestWith(level, pos.east(), new ItemStack(brassSheet));
            Result stored = queue(helper, player, fabricator, VoidReclaimer.id("fabricator/circuit"));
            helper.assertTrue(stored == Result.QUEUED && held(chest, brassSheet) == 0 && carried(player, plate) == 1,
                    "a circuit with a brass sheet in the chest and a Plate in the pockets: " + stored + ", brass sheets left in the chest "
                            + held(chest, brassSheet) + " (want 0), Plates left in the pockets " + carried(player, plate) + " (want 1)");
            chest.setItem(0, new ItemStack(brassSheet));
            chest.setItem(1, new ItemStack(plate));
            Result both = queue(helper, player, fabricator, VoidReclaimer.id("fabricator/circuit"));
            helper.assertTrue(both == Result.QUEUED && held(chest, plate) == 0 && held(chest, brassSheet) == 1 && carried(player, plate) == 1,
                    "a circuit with a brass sheet and a Plate in the chest: " + both + ", Plates left in the chest " + held(chest, plate)
                            + " (want 0), brass sheets " + held(chest, brassSheet) + " (want 1), Plates left in the pockets " + carried(player, plate) + " (want 1)");
            level.setBlock(pos.east(), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
            done(helper, level, pos, player);
        });
    }

    /**
     * What the screen names is what is spent (n1123d-pay-says-which): for a Circuit with a brass sheet in the chest and a Plate in the
     * pockets, the plate input's share is the brass sheet, a stand-in the line names, and the job then takes that sheet; with the Plate
     * alone left, the share is the Plate and there is no stand-in to name. An input one item pays never names one.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aTaggedInputNamesTheStandInItWillTake(GameTestHelper helper) {
        BlockPos pos = new BlockPos(283_600, 80, 0);
        var plate = com.voidreclaimer.registry.ModMaterials.PLATE.get();
        var brassSheet = com.simibubi.create.AllItems.BRASS_SHEET.get();
        withFabricator(helper, pos, List.of(new ItemStack(plate), new ItemStack(Items.REDSTONE, 8), new ItemStack(Items.QUARTZ, 4)), (level, fabricator, player) -> {
            player.setData(ModAttachments.DUST, com.voidreclaimer.dust.DustData.of(40, 40, 0, 0));
            var chest = chestWith(level, pos.east(), new ItemStack(brassSheet));
            var recipe = Fabricator.fabricating(level, VoidReclaimer.id("fabricator/circuit")).value();
            int plateInput = -1;
            for (int i = 0; i < recipe.inputs().size(); i++) {
                if (recipe.inputs().get(i).ingredient().test(new ItemStack(plate))) {
                    plateInput = i;
                }
            }
            helper.assertTrue(plateInput >= 0, "the circuit takes no plate any more: " + recipe.inputs());
            var plateIngredient = recipe.inputs().get(plateInput).ingredient();
            var pool = Fabricator.pool(player, fabricator);
            var takes = Fabricator.ownTakes(pool.stacks(), pool.storageSlots(), recipe);
            var named = Fabricator.standIns(plateIngredient, takes.get(plateInput));
            helper.assertTrue(takes.size() == recipe.inputs().size() && named.size() == 1 && named.get(0).is(brassSheet) && named.get(0).getCount() == 1,
                    "with a brass sheet in the chest and a Plate in the pockets the plate input names " + named + " (want 1 brass sheet), of " + takes);
            for (int i = 0; i < recipe.inputs().size(); i++) {
                if (recipe.inputs().get(i).ingredient().getItems().length == 1) {
                    helper.assertTrue(Fabricator.standIns(recipe.inputs().get(i).ingredient(), takes.get(i)).isEmpty() && !takes.get(i).isEmpty(),
                            "an input one item pays names a stand-in, or takes nothing: " + takes.get(i));
                }
            }
            Result queued = queue(helper, player, fabricator, VoidReclaimer.id("fabricator/circuit"));
            helper.assertTrue(queued == Result.QUEUED && held(chest, brassSheet) == 0 && carried(player, plate) == 1,
                    "the job took what was named: " + queued + ", brass sheets left " + held(chest, brassSheet) + " (want 0), Plates " + carried(player, plate) + " (want 1)");
            pool = Fabricator.pool(player, fabricator);
            takes = Fabricator.ownTakes(pool.stacks(), pool.storageSlots(), recipe);
            helper.assertTrue(takes.get(plateInput).size() == 1 && takes.get(plateInput).get(0).is(plate)
                            && Fabricator.standIns(plateIngredient, takes.get(plateInput)).isEmpty(),
                    "with the Plate alone the plate input takes " + takes.get(plateInput) + " and names "
                            + Fabricator.standIns(plateIngredient, takes.get(plateInput)) + " (want the Plate, and nothing named)");
            level.setBlock(pos.east(), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
            done(helper, level, pos, player);
        });
    }

    /** With {@code fabricator.storageLinks} off, a touching chest is ignored. */
    @GameTest(template = "empty", timeoutTicks = 200, batch = "fabricator_no_storage")
    public static void aFabricatorIgnoresStorageWhenLinksAreOff(GameTestHelper helper) {
        BlockPos pos = new BlockPos(272_600, 80, 0);
        withFabricator(helper, pos, List.of(), (level, fabricator, player) -> {
            Config.FABRICATOR_STORAGE.set(false);
            try {
                var chest = chestWith(level, pos.east(), new ItemStack(Items.OAK_PLANKS, 4));
                Result result = queue(helper, player, fabricator, vanilla("stick"));
                helper.assertTrue(result == Result.MISSING_ITEMS && held(chest, Items.OAK_PLANKS) == 4, "with storage links off: " + result + ", planks " + held(chest, Items.OAK_PLANKS));
            } finally {
                Config.FABRICATOR_STORAGE.set(true);
            }
            level.setBlock(pos.east(), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
            done(helper, level, pos, player);
        });
    }

    /**
     * What the screen is told of the storage ({@code StorageLinks.compact}): stacks of one item and its data merge and split at the item's
     * stack size, a slot over that size counts as one stack (as a job's plan counts it), data keeps stacks apart, and what a job would never
     * take (named, damaged) is left out.
     */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void theStorageTheScreenIsToldOfIsCompacted(GameTestHelper helper) {
        ItemStack model = new ItemStack(Items.OAK_PLANKS, 5);
        model.set(DataComponents.CUSTOM_MODEL_DATA, new net.minecraft.world.item.component.CustomModelData(7));
        ItemStack named = new ItemStack(Items.OAK_PLANKS, 9);
        named.set(DataComponents.CUSTOM_NAME, net.minecraft.network.chat.Component.literal("Keepsake"));
        ItemStack worn = new ItemStack(Items.IRON_PICKAXE);
        worn.setDamageValue(5);
        List<ItemStack> slots = List.of(new ItemStack(Items.OAK_PLANKS, 40), new ItemStack(Items.IRON_PICKAXE), named, model, ItemStack.EMPTY, worn,
                new ItemStack(Items.OAK_PLANKS, 1000), new ItemStack(Items.IRON_PICKAXE));
        List<ItemStack> told = com.voidreclaimer.fabricator.StorageLinks.compact(slots);
        List<String> seen = told.stream().map(stack -> stack.getItem() + " x" + stack.getCount() + (stack.has(DataComponents.CUSTOM_MODEL_DATA) ? " model" : "")).toList();
        helper.assertTrue(seen.equals(List.of("minecraft:oak_planks x64", "minecraft:oak_planks x40", "minecraft:iron_pickaxe x1", "minecraft:iron_pickaxe x1",
                "minecraft:oak_planks x5 model")), "the compacted storage: " + seen);
        helper.assertTrue(com.voidreclaimer.fabricator.StorageLinks.compact(List.of()).isEmpty(), "an empty storage is not empty");
        helper.succeed();
    }

    /**
     * The screen counts the storage as the server does: a player with a Fabricator's screen open is told what the touching chest holds
     * at once, again only when it changes and no oftener than once a second, and the stacks it is told of, laid after the body's slots,
     * afford what {@code queue} then makes. A payload acts only on the open menu of that block, and survives the wire.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void theScreenIsToldWhatTheStorageHolds(GameTestHelper helper) {
        BlockPos pos = new BlockPos(272_900, 80, 0);
        withFabricator(helper, pos, List.of(), (level, fabricator, player) -> {
            var chest = chestWith(level, pos.east(), new ItemStack(Items.OAK_PLANKS, 3));
            var stick = Fabricator.recipe(level, vanilla("stick")).value();
            var menu = new com.voidreclaimer.fabricator.FabricatorMenu(99, player.getInventory(), fabricator);
            List<ItemStack> first = menu.storageUpdate();
            helper.assertTrue(first != null && first.size() == 1 && first.get(0).is(Items.OAK_PLANKS) && first.get(0).getCount() == 3, "the first look: " + first);
            helper.assertTrue(Fabricator.affordable(Fabricator.contents(Fabricator.slots(player.getInventory(), first)), stick)
                            && !Fabricator.affordable(Fabricator.contents(Fabricator.slots(player.getInventory())), stick),
                    "the stacks told of should afford the sticks the empty body can't");
            helper.assertTrue(menu.storageUpdate() == null, "told again at once, with nothing changed");
            chest.setItem(1, new ItemStack(Items.OAK_PLANKS, 2));
            for (int tick = 2; tick < com.voidreclaimer.fabricator.FabricatorMenu.STORAGE_TICKS; tick++) {
                helper.assertTrue(menu.storageUpdate() == null, "told of a change " + tick + " ticks after, before a second had passed");
            }
            List<ItemStack> second = menu.storageUpdate();
            helper.assertTrue(second != null && second.size() == 1 && second.get(0).getCount() == 5, "the change, after a second: " + second);
            for (int tick = 0; tick < com.voidreclaimer.fabricator.FabricatorMenu.STORAGE_TICKS; tick++) {
                helper.assertTrue(menu.storageUpdate() == null, "told again with nothing changed, at tick " + tick);
            }
            helper.assertTrue(queue(helper, player, fabricator, vanilla("stick")) == Result.QUEUED, "the queue disagrees with the screen's count");
            player.openMenu(fabricator);
            var open = (com.voidreclaimer.fabricator.FabricatorMenu) player.containerMenu;
            open.broadcastChanges();
            helper.assertTrue(!new com.voidreclaimer.network.FabricatorStoragePayload(pos.east(), second).apply(player) && open.storage().isEmpty(),
                    "a payload for another block reached the open menu");
            var payload = new com.voidreclaimer.network.FabricatorStoragePayload(pos, second);
            var wire = new net.minecraft.network.RegistryFriendlyByteBuf(io.netty.buffer.Unpooled.buffer(), level.registryAccess());
            com.voidreclaimer.network.FabricatorStoragePayload.STREAM_CODEC.encode(wire, payload);
            var read = com.voidreclaimer.network.FabricatorStoragePayload.STREAM_CODEC.decode(wire);
            helper.assertTrue(read.pos().equals(pos) && ItemStack.listMatches(read.stacks(), second), "the payload changed on the wire: " + read);
            helper.assertTrue(read.apply(player) && ItemStack.listMatches(open.storage(), second), "the open menu was not given the storage: " + open.storage());
            player.closeContainer();
            helper.assertTrue(!payload.apply(player), "a payload reached a player with no Fabricator screen open");
            level.setBlock(pos.east(), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
            done(helper, level, pos, player);
        });
    }

    /**
     * Step 3, auto-crafting: a standing order queues one bodyless job per check while the storage, the output and the queue together hold
     * fewer than it keeps, and never more than two of its jobs wait in the queue at once. What is on its way counts (a job is never
     * ordered twice), so does what the chest and the output hold, an order short of items waits without stopping the next, a recipe that
     * is gone does nothing, and orders may fill the whole queue (the owner's answer of 2026-11-14), so a computer's job finds it full.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aStandingOrderQueuesJobsUntilTheStorageHoldsEnough(GameTestHelper helper) {
        BlockPos pos = new BlockPos(275_100, 80, 0);
        withFabricator(helper, pos, List.of(), (level, fabricator, player) -> {
            var chest = chestWith(level, pos.east(), new ItemStack(Items.OAK_PLANKS, 8));
            ResourceLocation stick = vanilla("stick");
            helper.assertTrue(fabricator.setOrder(new com.voidreclaimer.fabricator.StockOrder(stick, 4), 16), "the order was refused");
            com.voidreclaimer.fabricator.StockOrders.run(level, fabricator, 0);
            helper.assertTrue(fabricator.jobs().size() == 1 && fabricator.jobs().get(0).owner().isEmpty() && held(chest, Items.OAK_PLANKS) == 6,
                    "a short order should queue an ownerless job paid from the chest: jobs " + fabricator.jobs().size() + ", planks " + held(chest, Items.OAK_PLANKS));
            // Four sticks are on their way: exactly enough is enough.
            com.voidreclaimer.fabricator.StockOrders.run(level, fabricator, 1);
            helper.assertTrue(fabricator.jobs().size() == 1, "four sticks were on their way, and the order queued again: " + fabricator.jobs().size() + " jobs");
            fabricator.setOrder(new com.voidreclaimer.fabricator.StockOrder(stick, 100), 16);
            helper.assertTrue(fabricator.orders().size() == 1 && fabricator.orders().get(0).keep() == 100, "an order for the same recipe should replace it: " + fabricator.orders());
            com.voidreclaimer.fabricator.StockOrders.run(level, fabricator, 2);
            helper.assertTrue(fabricator.jobs().size() == 2, "far short, a check still queues one job and not more: " + fabricator.jobs().size());
            // Two of its jobs are all an order may have waiting, however short it is.
            fabricator.setOrder(new com.voidreclaimer.fabricator.StockOrder(stick, 1000), 16);
            for (int round = 3; round < 8; round++) {
                com.voidreclaimer.fabricator.StockOrders.run(level, fabricator, round);
            }
            helper.assertTrue(fabricator.jobs().size() == com.voidreclaimer.fabricator.StockOrders.MOST_QUEUED_PER_ORDER && held(chest, Items.OAK_PLANKS) == 4,
                    "an order should keep two jobs in the queue and no more: jobs " + fabricator.jobs().size() + ", planks " + held(chest, Items.OAK_PLANKS));
            var standing = com.voidreclaimer.fabricator.StockOrders.standings(level, fabricator).get(0);
            helper.assertTrue(standing.state() == com.voidreclaimer.fabricator.StockOrders.State.MAKING && standing.held() == 8, "an order at its two jobs is making: " + standing);
            // What the chest and the output hold counts as well. The queue is emptied first: its jobs give the planks back.
            emptyQueueAndOutput(fabricator);
            chest.setItem(0, new ItemStack(Items.OAK_PLANKS, 64));
            chest.setItem(1, new ItemStack(Items.STICK, 20));
            fabricator.output().setStackInSlot(0, new ItemStack(Items.STICK, 50));
            var item = new ItemStack(Items.STICK);
            helper.assertTrue(fabricator.jobs().isEmpty() && com.voidreclaimer.fabricator.StockOrders.held(level, fabricator, item) == 20 + 50,
                    "held should be 20 in the chest and 50 in the output, with nothing on its way: jobs " + fabricator.jobs().size() + ", held "
                            + com.voidreclaimer.fabricator.StockOrders.held(level, fabricator, item));
            fabricator.setOrder(new com.voidreclaimer.fabricator.StockOrder(stick, 70), 16);
            com.voidreclaimer.fabricator.StockOrders.run(level, fabricator, 8);
            helper.assertTrue(fabricator.jobs().isEmpty(), "70 held and 70 kept, and it queued: " + fabricator.jobs().size());
            fabricator.setOrder(new com.voidreclaimer.fabricator.StockOrder(stick, 71), 16);
            com.voidreclaimer.fabricator.StockOrders.run(level, fabricator, 9);
            helper.assertTrue(fabricator.jobs().size() == 1, "71 kept, 70 held: jobs " + fabricator.jobs().size());
            fabricator.setOrder(new com.voidreclaimer.fabricator.StockOrder(stick, 74), 16);
            com.voidreclaimer.fabricator.StockOrders.run(level, fabricator, 10);
            helper.assertTrue(fabricator.jobs().size() == 1, "74 kept, 74 held counting the four on their way: " + fabricator.jobs().size());
            // Out of planks: it waits, and an order behind it still runs.
            emptyQueueAndOutput(fabricator);
            chest.clearContent();
            chest.setItem(2, new ItemStack(Items.IRON_INGOT, 3));
            fabricator.setOrder(new com.voidreclaimer.fabricator.StockOrder(vanilla("no_such_recipe"), 5), 16);
            fabricator.setOrder(new com.voidreclaimer.fabricator.StockOrder(stick, 1000), 16);
            fabricator.setOrder(new com.voidreclaimer.fabricator.StockOrder(vanilla("bucket"), 1), 16);
            com.voidreclaimer.fabricator.StockOrders.run(level, fabricator, 0);
            helper.assertTrue(fabricator.jobs().size() == 1 && fabricator.jobs().get(0).recipe().equals(vanilla("bucket")) && held(chest, Items.IRON_INGOT) == 0,
                    "the sticks lack planks and the order for a recipe that is gone does nothing, but the bucket behind them still queues: " + describe(fabricator.jobs()));
            // Later orders see what the earlier ones took: the bucket takes three of the four ingots, and the order for ingots that follows it
            // must be told one is left, not four, and so make one from the nuggets.
            emptyQueueAndOutput(fabricator);
            chest.clearContent();
            chest.setItem(0, new ItemStack(Items.IRON_INGOT, 4));
            chest.setItem(1, new ItemStack(Items.IRON_NUGGET, 9));
            for (var order : List.copyOf(fabricator.orders())) {
                fabricator.clearOrder(order.recipe());
            }
            fabricator.setOrder(new com.voidreclaimer.fabricator.StockOrder(vanilla("bucket"), 1), 16);
            fabricator.setOrder(new com.voidreclaimer.fabricator.StockOrder(vanilla("iron_ingot_from_nuggets"), 2), 16);
            com.voidreclaimer.fabricator.StockOrders.run(level, fabricator, 0);
            helper.assertTrue(fabricator.jobs().size() == 2 && fabricator.jobs().get(1).recipe().equals(vanilla("iron_ingot_from_nuggets")) && held(chest, Items.IRON_NUGGET) == 0,
                    "after the bucket took three ingots, one ingot is held and two are kept: " + describe(fabricator.jobs()));
            // However many orders there are, they fill the whole queue: none of its places is kept for a player.
            for (var order : List.copyOf(fabricator.orders())) {
                fabricator.clearOrder(order.recipe());
            }
            emptyQueueAndOutput(fabricator);
            chest.clearContent();
            chest.setItem(0, new ItemStack(Items.OAK_PLANKS, 64));
            for (String name : List.of("stick", "chest", "crafting_table", "oak_slab", "oak_stairs", "oak_button")) {
                fabricator.setOrder(new com.voidreclaimer.fabricator.StockOrder(vanilla(name), 1000), 16);
            }
            for (int round = 0; round < 30; round++) {
                com.voidreclaimer.fabricator.StockOrders.run(level, fabricator, round);
            }
            int most = Config.FABRICATOR_QUEUE.get();
            helper.assertTrue(fabricator.jobs().size() == most, "orders should fill the queue: " + fabricator.jobs().size() + " of " + most);
            helper.assertTrue(com.voidreclaimer.fabricator.StorageCrafting.craft(level, fabricator, stick, true) == Result.QUEUE_FULL && fabricator.jobs().size() == most,
                    "no place should be left for a computer's job once orders fill the queue: " + fabricator.jobs().size() + " of " + most);
            level.setBlock(pos.east(), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
            done(helper, level, pos, player);
        });
    }

    /**
     * Orders share a short queue fairly: with room for one job, each check starts from a different order, so the first in the list is not
     * always the one that gets it; and with room for both they fill it, no place being kept free for a computer (the owner's answer of
     * 2026-11-14, "Let orders fill the queue").
     */
    @GameTest(template = "empty", timeoutTicks = 200, batch = "fabricator_stock_queue")
    public static void standingOrdersTakeTurnsForAShortQueue(GameTestHelper helper) {
        BlockPos pos = new BlockPos(275_150, 80, 0);
        withFabricator(helper, pos, List.of(), (level, fabricator, player) -> {
            var chest = chestWith(level, pos.east(), new ItemStack(Items.OAK_PLANKS, 64));
            int was = Config.FABRICATOR_QUEUE.get();
            try {
                Config.FABRICATOR_QUEUE.set(1);
                fabricator.setOrder(new com.voidreclaimer.fabricator.StockOrder(vanilla("stick"), 1000), 16);
                fabricator.setOrder(new com.voidreclaimer.fabricator.StockOrder(vanilla("chest"), 1000), 16);
                List<ResourceLocation> made = new ArrayList<>();
                for (int round = 0; round < 4; round++) {
                    com.voidreclaimer.fabricator.StockOrders.run(level, fabricator, round);
                    helper.assertTrue(fabricator.jobs().size() == 1, "with a queue of one, orders may fill its one place: " + fabricator.jobs().size() + " in round " + round);
                    made.add(fabricator.jobs().get(0).recipe());
                    emptyQueueAndOutput(fabricator);
                }
                helper.assertTrue(made.equals(List.of(vanilla("stick"), vanilla("chest"), vanilla("stick"), vanilla("chest"))), "each check should start from the next order: " + made);
                Config.FABRICATOR_QUEUE.set(2);
                com.voidreclaimer.fabricator.StockOrders.run(level, fabricator, 0);
                helper.assertTrue(fabricator.jobs().size() == 2, "with a queue of two, both orders get a place in one check: " + fabricator.jobs().size());
                helper.assertTrue(com.voidreclaimer.fabricator.StorageCrafting.craft(level, fabricator, vanilla("stick"), true) == Result.QUEUE_FULL,
                        "no place is left free for a computer's job once orders fill the queue: " + fabricator.jobs().size());
            } finally {
                Config.FABRICATOR_QUEUE.set(was);
            }
            chest.clearContent();
            level.setBlock(pos.east(), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
            done(helper, level, pos, player);
        });
    }

    /**
     * What a storage holds is counted in every slot of it, not only the ones a job can pay from ({@code fabricator.storageSlots}): sticks
     * past that limit still count as held, so an order is not made twice over for want of seeing them.
     */
    @GameTest(template = "empty", timeoutTicks = 200, batch = "fabricator_stock_slots")
    public static void standingOrdersCountTheWholeStorage(GameTestHelper helper) {
        BlockPos pos = new BlockPos(275_350, 80, 0);
        withFabricator(helper, pos, List.of(), (level, fabricator, player) -> {
            var chest = chestWith(level, pos.east(), new ItemStack(Items.OAK_PLANKS, 8));
            chest.setItem(20, new ItemStack(Items.STICK, 40));
            int was = Config.FABRICATOR_STORAGE_SLOTS.get();
            try {
                Config.FABRICATOR_STORAGE_SLOTS.set(3);
                helper.assertTrue(com.voidreclaimer.fabricator.StorageLinks.stacks(level, pos).size() == 3, "a job should see only the first three slots");
                helper.assertTrue(com.voidreclaimer.fabricator.StockOrders.held(level, fabricator, new ItemStack(Items.STICK)) == 40,
                        "the sticks in slot 20 should count: " + com.voidreclaimer.fabricator.StockOrders.held(level, fabricator, new ItemStack(Items.STICK)));
                fabricator.setOrder(new com.voidreclaimer.fabricator.StockOrder(vanilla("stick"), 40), 16);
                com.voidreclaimer.fabricator.StockOrders.run(level, fabricator, 0);
                helper.assertTrue(fabricator.jobs().isEmpty(), "40 held past the slots a job reads and 40 kept, and it queued: " + fabricator.jobs().size());
                fabricator.setOrder(new com.voidreclaimer.fabricator.StockOrder(vanilla("stick"), 41), 16);
                com.voidreclaimer.fabricator.StockOrders.run(level, fabricator, 0);
                helper.assertTrue(fabricator.jobs().size() == 1, "41 kept, 40 held: " + fabricator.jobs().size());
            } finally {
                Config.FABRICATOR_STORAGE_SLOTS.set(was);
            }
            level.setBlock(pos.east(), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
            done(helper, level, pos, player);
        });
    }

    /**
     * An order for a recipe whose result carries data (a named item) counts only items with that same data; an order for one that
     * carries none counts the item whatever its data.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aStandingOrderForANamedResultCountsOnlyTheSameName(GameTestHelper helper) {
        BlockPos pos = new BlockPos(275_550, 80, 0);
        withFabricator(helper, pos, List.of(), (level, fabricator, player) -> {
            var chest = chestWith(level, pos.east(), new ItemStack(Items.IRON_INGOT, 4), new ItemStack(Items.IRON_NUGGET, 30));
            ResourceLocation stamped = testRecipe("stamped");
            helper.assertTrue(com.voidreclaimer.fabricator.StockOrders.made(level, stamped).has(net.minecraft.core.component.DataComponents.CUSTOM_NAME),
                    "the test recipe's result should be named: " + com.voidreclaimer.fabricator.StockOrders.made(level, stamped));
            fabricator.setOrder(new com.voidreclaimer.fabricator.StockOrder(stamped, 3), 16);
            com.voidreclaimer.fabricator.StockOrders.run(level, fabricator, 0);
            helper.assertTrue(fabricator.jobs().size() == 1 && held(chest, Items.IRON_NUGGET) == 30,
                    "30 plain nuggets are not three stamped ones, so a job should be queued: " + fabricator.jobs().size());
            com.voidreclaimer.fabricator.StockOrders.run(level, fabricator, 1);
            helper.assertTrue(fabricator.jobs().size() == 1, "the three stamped nuggets on their way count: " + fabricator.jobs().size());
            fabricator.setOrder(new com.voidreclaimer.fabricator.StockOrder(testRecipe("free"), 33), 16);
            fabricator.clearOrder(stamped);
            com.voidreclaimer.fabricator.StockOrders.run(level, fabricator, 2);
            helper.assertTrue(fabricator.jobs().size() == 1, "an order for plain nuggets counts the 30 and the 3 stamped, whatever their name: " + describe(fabricator.jobs()));
            level.setBlock(pos.east(), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
            done(helper, level, pos, player);
        });
    }

    /**
     * On its own, with nobody calling it: the block's tick checks its orders, the jobs run, and when the storage holds what it keeps it
     * queues no more. The orders are saved with the block, an order that can't be read is kept as saved, and the client is sent none.
     */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aStandingOrderRunsOnItsOwnAndIsSaved(GameTestHelper helper) {
        BlockPos pos = new BlockPos(275_300, 80, 0);
        withFabricator(helper, pos, List.of(), (level, fabricator, player) -> {
            var chest = chestWith(level, pos.east(), new ItemStack(Items.OAK_PLANKS, 6));
            ResourceLocation stick = vanilla("stick");
            fabricator.setOrder(new com.voidreclaimer.fabricator.StockOrder(stick, 8), 16);
            fabricator.setOrder(new com.voidreclaimer.fabricator.StockOrder(vanilla("bucket"), 2), 16);
            helper.startSequence()
                    .thenWaitUntil(() -> helper.assertTrue(inOutput(fabricator, Items.STICK) == 8, "sticks made: " + inOutput(fabricator, Items.STICK) + ", want 8"))
                    .thenExecute(() -> helper.assertTrue(fabricator.jobs().isEmpty() && held(chest, Items.OAK_PLANKS) == 2, "two jobs of two planks: jobs " + fabricator.jobs().size()
                            + ", planks left " + held(chest, Items.OAK_PLANKS)))
                    .thenIdle(Config.FABRICATOR_STOCK_TICKS.get() * 2 + 2)
                    .thenExecute(() -> {
                        helper.assertTrue(fabricator.jobs().isEmpty() && inOutput(fabricator, Items.STICK) == 8 && held(chest, Items.OAK_PLANKS) == 2,
                                "stocked, it should queue no more: jobs " + fabricator.jobs().size() + ", sticks " + inOutput(fabricator, Items.STICK));
                        var saved = fabricator.saveWithFullMetadata(level.registryAccess());
                        ListTag stock = saved.getList("stock", 10);
                        helper.assertTrue(stock.size() == 2 && stock.getCompound(0).getString("recipe").equals("minecraft:stick") && stock.getCompound(0).getInt("keep") == 8,
                                "the orders saved as " + stock);
                        CompoundTag odd = new CompoundTag();
                        odd.putString("recipe", "Not An Id!");
                        odd.putInt("keep", 5);
                        stock.add(odd);
                        BlockEntity loaded = BlockEntity.loadStatic(pos, fabricator.getBlockState(), saved, level.registryAccess());
                        helper.assertTrue(loaded instanceof FabricatorBlockEntity copy && copy.orders().equals(fabricator.orders()), "the orders loaded as " + loaded);
                        ListTag again = ((FabricatorBlockEntity) loaded).saveWithFullMetadata(level.registryAccess()).getList("stock", 10);
                        helper.assertTrue(again.size() == 3 && again.getCompound(2).equals(odd), "an order that can't be read should be written back as it was: " + again);
                        helper.assertTrue(!fabricator.getUpdateTag(level.registryAccess()).contains("stock"), "the client was sent the standing orders");
                        helper.assertTrue(!((FabricatorBlockEntity) loaded).setOrder(new com.voidreclaimer.fabricator.StockOrder(vanilla("chest"), 1), 3),
                                "an order that can't be read should count against the most there may be");
                        level.setBlock(pos.east(), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
                        done(helper, level, pos, player);
                    });
        });
    }

    /** {@code fabricator.stockOrders}: no more orders than it says, an order for a recipe already there replaces it, and 0 turns auto-crafting off. */
    @GameTest(template = "empty", timeoutTicks = 200, batch = "fabricator_stock_orders")
    public static void theConfigLimitsAndSwitchesOffStandingOrders(GameTestHelper helper) {
        BlockPos pos = new BlockPos(275_500, 80, 0);
        withFabricator(helper, pos, List.of(), (level, fabricator, player) -> {
            var chest = chestWith(level, pos.east(), new ItemStack(Items.OAK_PLANKS, 8));
            int was = Config.FABRICATOR_STOCK_ORDERS.get();
            try {
                Config.FABRICATOR_STOCK_ORDERS.set(1);
                helper.assertTrue(fabricator.setOrder(new com.voidreclaimer.fabricator.StockOrder(vanilla("stick"), 4), Config.FABRICATOR_STOCK_ORDERS.get()), "the first of one");
                helper.assertTrue(!fabricator.setOrder(new com.voidreclaimer.fabricator.StockOrder(vanilla("chest"), 1), Config.FABRICATOR_STOCK_ORDERS.get()) && fabricator.orders().size() == 1,
                        "a second order with room for one");
                helper.assertTrue(fabricator.setOrder(new com.voidreclaimer.fabricator.StockOrder(vanilla("stick"), 6), Config.FABRICATOR_STOCK_ORDERS.get()) && fabricator.orders().get(0).keep() == 6,
                        "the order for the same recipe should replace it even when it is full");
                Config.FABRICATOR_STOCK_ORDERS.set(0);
                com.voidreclaimer.fabricator.StockOrders.run(level, fabricator, 0);
                helper.assertTrue(fabricator.jobs().isEmpty() && held(chest, Items.OAK_PLANKS) == 8, "with 0 orders allowed, auto-crafting should be off: jobs " + fabricator.jobs().size());
            } finally {
                Config.FABRICATOR_STOCK_ORDERS.set(was);
            }
            com.voidreclaimer.fabricator.StockOrders.run(level, fabricator, 0);
            helper.assertTrue(fabricator.jobs().size() == 1, "back on, it should queue: " + fabricator.jobs().size());
            level.setBlock(pos.east(), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
            done(helper, level, pos, player);
        });
    }

    /**
     * What can't be read is kept as saved and written back after the rest, and it can be of any kind: a string where an order, a job or an
     * item was (a hand edit, {@code /data merge}, a later format). A plain list holds one kind and its {@code add} threw at another, so a
     * block that held one of these beside an entry it could read could not be saved: its chunk stopped saving. Written through
     * {@code ModCodecs.listOf} and read through {@code entriesOf} it saves, and every entry, the string too, comes back as it was, again
     * and again.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aKeptEntryOfAnotherKindDoesNotStopTheBlockSaving(GameTestHelper helper) {
        BlockPos pos = new BlockPos(601_400, 80, 0);
        withFabricator(helper, pos, List.of(new ItemStack(Items.OAK_PLANKS, 3)), (level, fabricator, player) -> {
            var registries = level.registryAccess();
            CompoundTag edited = new CompoundTag();
            ListTag stringInStock = new ListTag();
            stringInStock.add(StringTag.valueOf("minecraft:stick"));
            edited.put("stock", stringInStock);
            ListTag stringInJobs = new ListTag();
            stringInJobs.add(StringTag.valueOf("minecraft:stick"));
            edited.put("jobs", stringInJobs);
            fabricator.loadCustomOnly(edited, registries);
            helper.assertTrue(fabricator.orders().isEmpty() && fabricator.unreadOrderCount() == 1 && fabricator.jobs().isEmpty() && fabricator.unreadJobs().size() == 1,
                    "the strings should be kept unread: orders " + fabricator.orders() + ", unread orders " + fabricator.unreadOrderCount()
                            + ", jobs " + describe(fabricator.jobs()) + ", unread jobs " + fabricator.unreadJobs());
            // A readable order and a readable job beside them: each list then holds a compound and a string.
            helper.assertTrue(fabricator.setOrder(new com.voidreclaimer.fabricator.StockOrder(vanilla("stick"), 8), 16), "the order beside the kept one was refused");
            Result queued = queue(helper, player, fabricator, vanilla("stick"));
            helper.assertTrue(queued == Result.QUEUED, "the job beside the kept one was not queued: " + queued);
            // The items a job took that can't be read are kept with the output: one of a gone mod, and a string where an item was.
            List<net.minecraft.nbt.Tag> keptItems = List.of(goneItem("gone_mod:took"), StringTag.valueOf("minecraft:stick"));
            fabricator.keepUnread(keptItems);
            CompoundTag saved = null;
            try {
                saved = fabricator.saveWithFullMetadata(registries);
                CompoundTag sent = fabricator.getUpdateTag(registries);
                helper.assertTrue(!sent.contains("stock") && !sent.contains("unread_output"), "the client was sent what is kept unread: " + sent);
            } catch (RuntimeException e) {
                helper.assertTrue(false, "saving the block threw " + e);
            }
            helper.assertTrue(saved.getList("stock", net.minecraft.nbt.Tag.TAG_COMPOUND).size() == 2 && saved.getList("jobs", net.minecraft.nbt.Tag.TAG_COMPOUND).size() == 2
                            && saved.getList("unread_output", net.minecraft.nbt.Tag.TAG_COMPOUND).size() == 2,
                    "each list should hold the entry it could read and the one it could not: " + saved.get("stock") + ", " + saved.get("jobs") + " and " + saved.get("unread_output"));
            // Back from what was saved, twice over: the string is still there, in all three lists, and nothing else has changed.
            for (int round = 0; round < 2; round++) {
                fabricator.loadCustomOnly(saved, registries);
                helper.assertTrue(fabricator.orders().size() == 1 && fabricator.unreadOrderCount() == 1 && fabricator.jobs().size() == 1 && fabricator.unreadJobs().size() == 1,
                        "round " + round + ": orders " + fabricator.orders() + ", unread orders " + fabricator.unreadOrderCount()
                                + ", jobs " + describe(fabricator.jobs()) + ", unread jobs " + fabricator.unreadJobs());
                helper.assertTrue(fabricator.unreadJobs().get(0).equals(StringTag.valueOf("minecraft:stick")),
                        "round " + round + ": the job that can't be read came back as " + fabricator.unreadJobs().get(0));
                helper.assertTrue(fabricator.unreadOutput().equals(keptItems),
                        "round " + round + ": the items kept with the output came back as " + fabricator.unreadOutput() + ", not " + keptItems);
                CompoundTag again = fabricator.saveWithFullMetadata(registries);
                helper.assertTrue(again.get("stock").equals(saved.get("stock")) && again.get("jobs").equals(saved.get("jobs")) && again.get("unread_output").equals(saved.get("unread_output")),
                        "round " + round + ": saved again it wrote " + again.get("stock") + ", " + again.get("jobs") + " and " + again.get("unread_output")
                                + ", not " + saved.get("stock") + ", " + saved.get("jobs") + " and " + saved.get("unread_output"));
                saved = again;
            }
            done(helper, level, pos, player);
        });
    }
}
