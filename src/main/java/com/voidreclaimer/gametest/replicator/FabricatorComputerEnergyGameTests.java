package com.voidreclaimer.gametest.replicator;

import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.dust.DustKinds;
import com.voidreclaimer.fabricator.FabricatorBlockEntity;
import com.voidreclaimer.fabricator.FabricatorRules;
import com.voidreclaimer.fabricator.FabricatorRules.Result;
import com.voidreclaimer.fabricator.Fabricator;
import com.voidreclaimer.fabricator.StockOrder;
import com.voidreclaimer.fabricator.StockOrders;
import com.voidreclaimer.fabricator.StorageCrafting;
import com.voidreclaimer.gametest.GameTestPack;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestEventListeners;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import dan200.computercraft.api.lua.LuaException;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * A job queued with no body (a computer's, or a standing order's) costs Forge Energy (the owner's answers of 2026-11-14: "Charge the
 * Fabricator's FE buffer per job", and an order's job "pulls energy from batteries"): {@code fabricator.fePerEnergy} for each unit of
 * energy its recipe would cost a body, from the buffer first and then from the batteries touching the Fabricator. The suite runs with the
 * rate at 0 ({@link TestEventListeners}), so each test here sets it and has a batch of its own: tests of a batch run together, and each puts the
 * rate back.
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public class FabricatorComputerEnergyGameTests {
    private static final int RATE = 100;
    private static final ResourceLocation STICK = ResourceLocation.withDefaultNamespace("stick");
    /** One iron ingot makes three nuggets, with no milestone and no dust, and costs the default 5 units of energy ({@code gametest_pack}). */
    private static final ResourceLocation FREE = ResourceLocation.fromNamespaceAndPath(GameTestPack.NAMESPACE, "fabricator/free");
    /** Two iron ingots make two chains for 3 units of energy and 5 Metallic dust ({@code gametest_pack}). */
    private static final ResourceLocation DUSTY = ResourceLocation.fromNamespaceAndPath(GameTestPack.NAMESPACE, "fabricator/dusty");
    private static final ResourceLocation CHAIN = ResourceLocation.withDefaultNamespace("chain");

    /** What a plain crafting job costs a computer at {@link #RATE}. */
    private static int craftCost() {
        return FabricatorRules.feCost(Config.FABRICATOR_ENERGY.get().floatValue(), RATE);
    }

    private static FabricatorBlockEntity fabricatorAt(ServerLevel level, BlockPos pos) {
        level.setBlock(pos, Blocks.AIR.defaultBlockState(), 2);
        level.setBlock(pos, ModBlocks.FABRICATOR.get().defaultBlockState(), 2);
        return (FabricatorBlockEntity) level.getBlockEntity(pos);
    }

    private static ChestBlockEntity chestWith(ServerLevel level, BlockPos at, ItemStack stack) {
        level.setBlock(at, Blocks.AIR.defaultBlockState(), 2);
        level.setBlock(at, Blocks.CHEST.defaultBlockState(), 2);
        ChestBlockEntity chest = (ChestBlockEntity) level.getBlockEntity(at);
        chest.clearContent();
        chest.setItem(0, stack);
        return chest;
    }

    private static void tidy(ServerLevel level, BlockPos pos, BlockPos... others) {
        for (BlockPos at : others) {
            level.setBlock(at, Blocks.AIR.defaultBlockState(), 2);
        }
        level.setBlock(pos, Blocks.AIR.defaultBlockState(), 2);
        level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, new net.minecraft.world.phys.AABB(pos).inflate(5)).forEach(net.minecraft.world.entity.Entity::discard);
    }

    /**
     * Forge Energy is taken from the buffer when the job is queued: a job with too little is refused (and so is the question) with nothing
     * paid; one of the Fabricator's own recipes costs what its recipe says; and at a rate of 0 a job is free.
     */
    @GameTest(template = "empty", timeoutTicks = 200, batch = "fabricator_fe_buffer")
    public static void aComputersJobCostsForgeEnergyFromTheBuffer(GameTestHelper helper) {
        BlockPos pos = new BlockPos(604_800, 80, 0);
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            FabricatorBlockEntity fabricator = fabricatorAt(level, pos);
            ChestBlockEntity chest = chestWith(level, pos.east(), new ItemStack(Items.OAK_PLANKS, 16));
            int was = Config.FABRICATOR_FE_PER_ENERGY.get();
            try {
                Config.FABRICATOR_FE_PER_ENERGY.set(RATE);
                int cost = craftCost();
                helper.assertTrue(cost == 100, "a plain crafting job should cost 100 at a rate of 100, not " + cost);
                Result none = StorageCrafting.craft(level, fabricator, STICK, true);
                helper.assertTrue(none == Result.LOW_POWER && fabricator.jobs().isEmpty() && chest.getItem(0).getCount() == 16,
                        "with no Forge Energy: " + none + ", jobs " + fabricator.jobs().size() + ", planks " + chest.getItem(0).getCount());
                helper.assertTrue(StorageCrafting.craft(level, fabricator, STICK, false) == Result.LOW_POWER, "the question should say low power too");
                fabricator.energy().receiveEnergy(cost + 50, false);
                Result asked = StorageCrafting.craft(level, fabricator, STICK, false);
                helper.assertTrue(asked == Result.QUEUED && fabricator.storedEnergy() == cost + 50, "a question should take nothing: " + asked + ", stored " + fabricator.storedEnergy());
                Result paid = StorageCrafting.craft(level, fabricator, STICK, true);
                helper.assertTrue(paid == Result.QUEUED && fabricator.storedEnergy() == 50 && fabricator.jobs().size() == 1 && chest.getItem(0).getCount() == 14,
                        "a job: " + paid + ", stored " + fabricator.storedEnergy() + " (want 50), jobs " + fabricator.jobs().size() + ", planks " + chest.getItem(0).getCount());
                Result poor = StorageCrafting.craft(level, fabricator, STICK, true);
                helper.assertTrue(poor == Result.LOW_POWER && fabricator.storedEnergy() == 50 && fabricator.jobs().size() == 1 && chest.getItem(0).getCount() == 14,
                        "with 50 left: " + poor + ", stored " + fabricator.storedEnergy() + ", jobs " + fabricator.jobs().size());
                // One of the Fabricator's own recipes costs what its recipe says: 5 units, so 500.
                chest.setItem(1, new ItemStack(Items.IRON_INGOT, 2));
                helper.assertTrue(StorageCrafting.craft(level, fabricator, FREE, true) == Result.LOW_POWER && chest.getItem(1).getCount() == 2,
                        "an own recipe of 5 units paid with 50");
                helper.assertTrue(StorageCrafting.craft(level, fabricator, FREE, false) == Result.LOW_POWER, "the question about an own recipe should say low power too");
                fabricator.energy().receiveEnergy(500, false);
                helper.assertTrue(StorageCrafting.craft(level, fabricator, FREE, true) == Result.QUEUED && fabricator.storedEnergy() == 50 && chest.getItem(1).getCount() == 1,
                        "an own recipe of 5 units: stored " + fabricator.storedEnergy() + " (want 50), iron " + chest.getItem(1).getCount());
                // At a rate of nought a job is free again.
                Config.FABRICATOR_FE_PER_ENERGY.set(0);
                helper.assertTrue(StorageCrafting.craft(level, fabricator, STICK, true) == Result.QUEUED && fabricator.storedEnergy() == 50 && fabricator.jobs().size() == 3,
                        "a free job: stored " + fabricator.storedEnergy() + ", jobs " + fabricator.jobs().size());
            } finally {
                Config.FABRICATOR_FE_PER_ENERGY.set(was);
            }
            tidy(level, pos, pos.east());
            helper.succeed();
        });
    }

    /**
     * What the buffer lacks is drawn from the batteries touching the Fabricator, all or nothing: one that does not touch it is left alone,
     * and a job that the buffer and the batteries together can't pay is refused with nothing taken from any of them.
     */
    @GameTest(template = "empty", timeoutTicks = 200, batch = "fabricator_fe_battery")
    public static void aBatteryTouchingTheFabricatorPaysWhatTheBufferLacks(GameTestHelper helper) {
        BlockPos pos = new BlockPos(605_000, 80, 0);
        TestAreas.inLoadedArea(helper, pos, 3, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            FabricatorBlockEntity fabricator = fabricatorAt(level, pos);
            ChestBlockEntity chest = chestWith(level, pos.east(), new ItemStack(Items.OAK_PLANKS, 16));
            BlockPos near = pos.north();
            BlockPos far = pos.north(2);
            level.setBlock(near, Blocks.LODESTONE.defaultBlockState(), 2);
            level.setBlock(far, Blocks.LODESTONE.defaultBlockState(), 2);
            int was = Config.FABRICATOR_FE_PER_ENERGY.get();
            try {
                Config.FABRICATOR_FE_PER_ENERGY.set(RATE);
                int cost = craftCost();
                // A battery that does not touch it gives nothing.
                GameTestPack.HELD_ENERGY.put(far, 1000);
                helper.assertTrue(StorageCrafting.craft(level, fabricator, STICK, true) == Result.LOW_POWER && GameTestPack.HELD_ENERGY.get(far) == 1000,
                        "a battery two blocks off paid, or was asked");
                // One that touches it gives what the buffer lacks: a job of 100 with 30 stored takes 70 from it.
                GameTestPack.HELD_ENERGY.put(near, 1000);
                fabricator.energy().receiveEnergy(30, false);
                helper.assertTrue(fabricator.availableEnergy() == 1030, "the Fabricator should count what it holds and what the battery would give: " + fabricator.availableEnergy());
                Result paid = StorageCrafting.craft(level, fabricator, STICK, true);
                helper.assertTrue(paid == Result.QUEUED && fabricator.storedEnergy() == 0 && GameTestPack.HELD_ENERGY.get(near) == 1000 - (cost - 30) && GameTestPack.HELD_ENERGY.get(far) == 1000,
                        "a job: " + paid + ", stored " + fabricator.storedEnergy() + " (want 0), battery " + GameTestPack.HELD_ENERGY.get(near) + " (want " + (1000 - (cost - 30)) + ")");
                // The buffer and the battery together can't pay: nothing is taken from either.
                GameTestPack.HELD_ENERGY.put(near, 60);
                fabricator.energy().receiveEnergy(20, false);
                Result short_ = StorageCrafting.craft(level, fabricator, STICK, true);
                helper.assertTrue(short_ == Result.LOW_POWER && fabricator.storedEnergy() == 20 && GameTestPack.HELD_ENERGY.get(near) == 60 && fabricator.jobs().size() == 1,
                        "80 for a job of 100: " + short_ + ", stored " + fabricator.storedEnergy() + ", battery " + GameTestPack.HELD_ENERGY.get(near));
            } finally {
                Config.FABRICATOR_FE_PER_ENERGY.set(was);
                GameTestPack.HELD_ENERGY.remove(near);
                GameTestPack.HELD_ENERGY.remove(far);
            }
            tidy(level, pos, pos.east(), near, far);
            helper.succeed();
        });
    }

    /** A standing order's job draws its energy from a battery touching the Fabricator, and an order that the battery can't pay waits and says so. */
    @GameTest(template = "empty", timeoutTicks = 200, batch = "fabricator_fe_order")
    public static void aStandingOrdersJobDrawsItsEnergyFromABattery(GameTestHelper helper) {
        BlockPos pos = new BlockPos(605_200, 80, 0);
        TestAreas.inLoadedArea(helper, pos, 3, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            FabricatorBlockEntity fabricator = fabricatorAt(level, pos);
            chestWith(level, pos.east(), new ItemStack(Items.OAK_PLANKS, 16));
            BlockPos battery = pos.north();
            level.setBlock(battery, Blocks.LODESTONE.defaultBlockState(), 2);
            int was = Config.FABRICATOR_FE_PER_ENERGY.get();
            try {
                Config.FABRICATOR_FE_PER_ENERGY.set(RATE);
                int cost = craftCost();
                fabricator.setOrder(new StockOrder(STICK, 100), 16);
                GameTestPack.HELD_ENERGY.put(battery, cost + 40);
                StockOrders.run(level, fabricator, 0);
                helper.assertTrue(fabricator.jobs().size() == 1 && GameTestPack.HELD_ENERGY.get(battery) == 40,
                        "the order's first job: jobs " + fabricator.jobs().size() + ", battery " + GameTestPack.HELD_ENERGY.get(battery) + " (want 40)");
                var standing = StockOrders.standings(level, fabricator).get(0);
                helper.assertTrue(standing.result() == Result.LOW_POWER && standing.state() == StockOrders.State.SHORT, "an order the battery can't pay: " + standing);
                StockOrders.run(level, fabricator, 1);
                helper.assertTrue(fabricator.jobs().size() == 1 && GameTestPack.HELD_ENERGY.get(battery) == 40, "the second job should wait: jobs " + fabricator.jobs().size());
            } finally {
                Config.FABRICATOR_FE_PER_ENERGY.set(was);
                GameTestPack.HELD_ENERGY.remove(battery);
            }
            tidy(level, pos, pos.east(), battery);
            helper.succeed();
        });
    }

    /** A whole tree costs the Forge Energy of every run it makes: a chest from logs is three runs, and too little refuses it with nothing taken. */
    @GameTest(template = "empty", timeoutTicks = 200, batch = "fabricator_fe_tree")
    public static void aComputersTreeCostsTheForgeEnergyOfEveryRun(GameTestHelper helper) {
        BlockPos pos = new BlockPos(605_400, 80, 0);
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            FabricatorBlockEntity fabricator = fabricatorAt(level, pos);
            ChestBlockEntity chest = chestWith(level, pos.east(), new ItemStack(Items.OAK_LOG, 2));
            fabricator.savePattern(ResourceLocation.withDefaultNamespace("oak_planks"), 16);
            fabricator.savePattern(ResourceLocation.withDefaultNamespace("chest"), 16);
            int was = Config.FABRICATOR_FE_PER_ENERGY.get();
            try {
                Config.FABRICATOR_FE_PER_ENERGY.set(RATE);
                int cost = 3 * craftCost();
                fabricator.energy().receiveEnergy(cost - 1, false);
                // What planTree tells a computer: the Forge Energy the tree would cost, what the Fabricator has to pay with, and the most its buffer holds.
                try {
                    Object[] plan = new com.voidreclaimer.compat.cc.FabricatorPeripheral().planTree(fabricator, "minecraft:chest", java.util.Optional.empty()).getResult();
                    helper.assertTrue(plan.length == 2 && Boolean.TRUE.equals(plan[0]) && plan[1] instanceof Map<?, ?> table && ((Number) table.get("fe")).intValue() == cost
                                    && ((Number) table.get("feAvailable")).longValue() == cost - 1 && ((Number) table.get("feBuffer")).intValue() == fabricator.energyCapacity(),
                            "planTree: " + java.util.Arrays.toString(plan));
                } catch (LuaException e) {
                    helper.fail("a Lua error: " + e.getMessage());
                }
                var poor = StorageCrafting.queueTree(level, fabricator, ResourceLocation.withDefaultNamespace("chest"), 1);
                helper.assertTrue(poor instanceof Fabricator.TreeOutcome.Refused refused && refused.reason() == Result.LOW_POWER && fabricator.jobs().isEmpty()
                                && chest.getItem(0).getCount() == 2 && fabricator.storedEnergy() == cost - 1,
                        "a tree one point short: " + poor + ", stored " + fabricator.storedEnergy() + ", logs " + chest.getItem(0).getCount());
                // An addon that would refuse the tree is not asked while there is too little energy: the energy is checked first, as a player's is.
                var fake = net.neoforged.neoforge.common.util.FakePlayerFactory.getMinecraft(level);
                fake.addTag(TestEventListeners.NO_FABRICATING);
                Fabricator.TreeOutcome vetoed;
                try {
                    vetoed = StorageCrafting.queueTree(level, fabricator, ResourceLocation.withDefaultNamespace("chest"), 1);
                } finally {
                    fake.removeTag(TestEventListeners.NO_FABRICATING);
                }
                helper.assertTrue(vetoed instanceof Fabricator.TreeOutcome.Refused tooPoor && tooPoor.reason() == Result.LOW_POWER, "low power should come before the addons: " + vetoed);
                fabricator.energy().receiveEnergy(51, false);
                var paid = StorageCrafting.queueTree(level, fabricator, ResourceLocation.withDefaultNamespace("chest"), 1);
                helper.assertTrue(paid instanceof Fabricator.TreeOutcome.Queued && fabricator.jobs().size() == 1 && fabricator.storedEnergy() == 50 && chest.getItem(0).isEmpty(),
                        "a tree of three runs: " + paid + ", stored " + fabricator.storedEnergy() + " (want 50)");
            } finally {
                Config.FABRICATOR_FE_PER_ENERGY.set(was);
            }
            tidy(level, pos, pos.east());
            helper.succeed();
        });
    }

    /**
     * A job refused after its Forge Energy was taken (the dust source that said it held the dust takes none out) gives all of it back, a
     * computer's single craft and its tree alike: the buffer is filled first and what it can't hold goes back into the battery that gave
     * it, so a job dearer than the buffer never destroys a battery's energy. With the source keeping its word, the same job is paid.
     */
    @GameTest(template = "empty", timeoutTicks = 200, batch = "fabricator_fe_refund")
    public static void aJobRefusedAfterItsEnergyWasTakenGivesTheEnergyBack(GameTestHelper helper) {
        BlockPos pos = new BlockPos(606_000, 80, 0);
        TestAreas.inLoadedArea(helper, pos, 3, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            FabricatorBlockEntity fabricator = fabricatorAt(level, pos);
            ChestBlockEntity chest = chestWith(level, pos.east(), new ItemStack(Items.IRON_INGOT, 4));
            BlockPos battery = pos.north();
            BlockPos source = pos.south();
            level.setBlock(battery, Blocks.LODESTONE.defaultBlockState(), 2);
            level.setBlock(source, Blocks.ENCHANTING_TABLE.defaultBlockState(), 2);
            int was = Config.FABRICATOR_FE_PER_ENERGY.get();
            try {
                // The recipe costs 3 units of energy: at 3,000 for each a job costs 9,000, more than the buffer holds (8,000 by default).
                Config.FABRICATOR_FE_PER_ENERGY.set(3000);
                int buffer = fabricator.energyCapacity();
                int cost = FabricatorRules.feCost(3f, 3000);
                helper.assertTrue(cost > buffer, "the job should cost more than the buffer holds: " + cost + " against " + buffer);
                fabricator.energy().receiveEnergy(buffer, false);
                GameTestPack.HELD_ENERGY.put(battery, 50_000);
                GameTestPack.HELD_DUST.put(source, new ConcurrentHashMap<>(Map.of(DustKinds.METALLIC, 50f)));
                GameTestPack.DUST_REFUSES.add(source);
                fabricator.savePattern(DUSTY, 16);
                Result refused = StorageCrafting.craft(level, fabricator, DUSTY, true);
                helper.assertTrue(refused == Result.MISSING_DUST && fabricator.storedEnergy() == buffer && GameTestPack.HELD_ENERGY.get(battery) == 50_000
                                && fabricator.jobs().isEmpty() && chest.getItem(0).getCount() == 4 && GameTestPack.HELD_DUST.get(source).get(DustKinds.METALLIC) == 50f,
                        "a craft the dust refused: " + refused + ", buffer " + fabricator.storedEnergy() + " (want " + buffer + "), battery " + GameTestPack.HELD_ENERGY.get(battery) + " (want 50000), jobs "
                                + fabricator.jobs().size());
                var tree = StorageCrafting.queueTree(level, fabricator, CHAIN, 1);
                helper.assertTrue(tree instanceof Fabricator.TreeOutcome.Refused refusedTree && refusedTree.reason() == Result.MISSING_DUST && fabricator.storedEnergy() == buffer
                                && GameTestPack.HELD_ENERGY.get(battery) == 50_000 && fabricator.jobs().isEmpty() && chest.getItem(0).getCount() == 4,
                        "a tree the dust refused: " + tree + ", buffer " + fabricator.storedEnergy() + " (want " + buffer + "), battery " + GameTestPack.HELD_ENERGY.get(battery) + " (want 50000)");
                // The source keeps its word: the same job is paid with the whole buffer and what the battery gives on top of it.
                GameTestPack.DUST_REFUSES.remove(source);
                Result paid = StorageCrafting.craft(level, fabricator, DUSTY, true);
                helper.assertTrue(paid == Result.QUEUED && fabricator.storedEnergy() == 0 && GameTestPack.HELD_ENERGY.get(battery) == 50_000 - (cost - buffer)
                                && GameTestPack.HELD_DUST.get(source).get(DustKinds.METALLIC) == 45f,
                        "the same craft with the dust given: " + paid + ", buffer " + fabricator.storedEnergy() + " (want 0), battery " + GameTestPack.HELD_ENERGY.get(battery) + " (want "
                                + (50_000 - (cost - buffer)) + ")");
            } finally {
                Config.FABRICATOR_FE_PER_ENERGY.set(was);
                GameTestPack.DUST_REFUSES.remove(source);
                GameTestPack.HELD_DUST.remove(source);
                GameTestPack.HELD_ENERGY.remove(battery);
            }
            tidy(level, pos, pos.east(), battery, source);
            helper.succeed();
        });
    }

    /**
     * A job whose items can't be taken after its Forge Energy and its dust were paid (the stand-in dust source empties the chest as it pays
     * out, as another mod might between the question and the taking) gives both back, a computer's single craft and its tree alike: the
     * buffer holds what it held, the source what it held, and no job is queued. With nothing meddling the same craft is paid, so the
     * refusals were the items' and not the setup's.
     */
    @GameTest(template = "empty", timeoutTicks = 200, batch = "fabricator_take_refund")
    public static void aJobRefusedAtItsItemsGivesTheEnergyAndTheDustBack(GameTestHelper helper) {
        BlockPos pos = new BlockPos(608_000, 80, 0);
        TestAreas.inLoadedArea(helper, pos, 3, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            FabricatorBlockEntity fabricator = fabricatorAt(level, pos);
            ChestBlockEntity chest = chestWith(level, pos.east(), new ItemStack(Items.IRON_INGOT, 4));
            BlockPos source = pos.south();
            level.setBlock(source, Blocks.ENCHANTING_TABLE.defaultBlockState(), 2);
            int was = Config.FABRICATOR_FE_PER_ENERGY.get();
            try {
                Config.FABRICATOR_FE_PER_ENERGY.set(RATE);
                fabricator.energy().receiveEnergy(5_000, false);
                int buffer = fabricator.storedEnergy();
                GameTestPack.HELD_DUST.put(source, new ConcurrentHashMap<>(Map.of(DustKinds.METALLIC, 50f)));
                GameTestPack.AFTER_DUST_PAID.put(source, chest::clearContent);
                fabricator.savePattern(DUSTY, 16);
                Result refused = StorageCrafting.craft(level, fabricator, DUSTY, true);
                helper.assertTrue(refused == Result.MISSING_ITEMS && fabricator.storedEnergy() == buffer && fabricator.jobs().isEmpty()
                                && GameTestPack.HELD_DUST.get(source).get(DustKinds.METALLIC) == 50f,
                        "a craft whose items went: " + refused + " (want MISSING_ITEMS), buffer " + fabricator.storedEnergy() + " (want " + buffer + "), jobs " + fabricator.jobs().size()
                                + ", dust " + GameTestPack.HELD_DUST.get(source).get(DustKinds.METALLIC) + " (want 50)");
                chest.setItem(0, new ItemStack(Items.IRON_INGOT, 4));
                var tree = StorageCrafting.queueTree(level, fabricator, CHAIN, 1);
                helper.assertTrue(tree instanceof Fabricator.TreeOutcome.Refused refusedTree && refusedTree.reason() == Result.MISSING_ITEMS && fabricator.storedEnergy() == buffer
                                && fabricator.jobs().isEmpty() && GameTestPack.HELD_DUST.get(source).get(DustKinds.METALLIC) == 50f,
                        "a tree whose items went: " + tree + ", buffer " + fabricator.storedEnergy() + " (want " + buffer + "), dust " + GameTestPack.HELD_DUST.get(source).get(DustKinds.METALLIC)
                                + " (want 50)");
                // Nothing meddles: the same craft is paid.
                GameTestPack.AFTER_DUST_PAID.remove(source);
                chest.setItem(0, new ItemStack(Items.IRON_INGOT, 4));
                Result paid = StorageCrafting.craft(level, fabricator, DUSTY, true);
                helper.assertTrue(paid == Result.QUEUED && fabricator.jobs().size() == 1 && fabricator.storedEnergy() < buffer
                                && GameTestPack.HELD_DUST.get(source).get(DustKinds.METALLIC) == 45f,
                        "the same craft with the chest left alone: " + paid + ", jobs " + fabricator.jobs().size() + ", buffer " + fabricator.storedEnergy() + " (want under " + buffer
                                + "), dust " + GameTestPack.HELD_DUST.get(source).get(DustKinds.METALLIC) + " (want 45)");
            } finally {
                Config.FABRICATOR_FE_PER_ENERGY.set(was);
                GameTestPack.AFTER_DUST_PAID.remove(source);
                GameTestPack.HELD_DUST.remove(source);
            }
            tidy(level, pos, pos.east(), source);
            helper.succeed();
        });
    }

    /**
     * A store offered on more than one of the faces touching the Fabricator (a multiblock battery gives the same one on every block it
     * has) is counted once: what the Fabricator can pay with is what the store holds, not that much for each face, and a job it can't
     * pay is refused with nothing taken.
     */
    @GameTest(template = "empty", timeoutTicks = 200, batch = "fabricator_fe_shared")
    public static void aBatteryOfferedOnTwoFacesIsCountedOnce(GameTestHelper helper) {
        BlockPos pos = new BlockPos(606_200, 80, 0);
        TestAreas.inLoadedArea(helper, pos, 3, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            FabricatorBlockEntity fabricator = fabricatorAt(level, pos);
            chestWith(level, pos.east(), new ItemStack(Items.OAK_PLANKS, 16));
            BlockPos north = pos.north();
            BlockPos south = pos.south();
            level.setBlock(north, Blocks.LODESTONE.defaultBlockState(), 2);
            level.setBlock(south, Blocks.LODESTONE.defaultBlockState(), 2);
            var one = GameTestPack.battery(north);
            GameTestPack.ONE_BATTERY.put(north, one);
            GameTestPack.ONE_BATTERY.put(south, one);
            GameTestPack.HELD_ENERGY.put(north, 1000);
            int was = Config.FABRICATOR_FE_PER_ENERGY.get();
            try {
                Config.FABRICATOR_FE_PER_ENERGY.set(1500);
                helper.assertTrue(fabricator.availableEnergy() == 1000, "one store of 1,000 offered on two faces: " + fabricator.availableEnergy());
                Result poor = StorageCrafting.craft(level, fabricator, STICK, true);
                helper.assertTrue(poor == Result.LOW_POWER && GameTestPack.HELD_ENERGY.get(north) == 1000 && fabricator.storedEnergy() == 0 && fabricator.jobs().isEmpty(),
                        "a job of 1,500 against one store of 1,000: " + poor + ", store " + GameTestPack.HELD_ENERGY.get(north) + " (want 1000), buffer " + fabricator.storedEnergy() + " (want 0)");
                Config.FABRICATOR_FE_PER_ENERGY.set(600);
                Result paid = StorageCrafting.craft(level, fabricator, STICK, true);
                helper.assertTrue(paid == Result.QUEUED && GameTestPack.HELD_ENERGY.get(north) == 400 && fabricator.storedEnergy() == 0,
                        "a job of 600 against it: " + paid + ", store " + GameTestPack.HELD_ENERGY.get(north) + " (want 400), buffer " + fabricator.storedEnergy());
            } finally {
                Config.FABRICATOR_FE_PER_ENERGY.set(was);
                GameTestPack.ONE_BATTERY.remove(north);
                GameTestPack.ONE_BATTERY.remove(south);
                GameTestPack.HELD_ENERGY.remove(north);
            }
            tidy(level, pos, pos.east(), north, south);
            helper.succeed();
        });
    }
}
