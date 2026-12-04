package com.voidreclaimer.gametest.cc;

import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.dust.DustTankBlockEntity;
import com.voidreclaimer.gametest.api.KeptItemsGameTests;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.registry.ModDataComponents;
import com.voidreclaimer.registry.ModItems;
import com.voidreclaimer.relic.RelicCoreBlockEntity;
import com.voidreclaimer.replicator.DustCost;
import com.voidreclaimer.salvage.Salvage;
import dan200.computercraft.api.turtle.ITurtleAccess;
import dan200.computercraft.api.turtle.ITurtleUpgrade;
import dan200.computercraft.api.turtle.TurtleCommandResult;
import dan200.computercraft.api.turtle.TurtleSide;
import dan200.computercraft.api.turtle.TurtleVerb;
import dan200.computercraft.api.upgrades.UpgradeData;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * CC track, item 3: the Salvage Turtle. A real CC: Tweaked turtle carries the Salvage Tool, and its dig takes apart a salvageable block: the dust
 * the Salvage Tool refunds goes into a Dust Tank that touches the turtle, a Data Core cut out of a wreck goes into the turtle's inventory, the dig
 * burns fuel, and each way it can fail says why and changes nothing.
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class CCSalvageTurtleGameTests {
    private static final ResourceLocation KIND = ResourceLocation.fromNamespaceAndPath("void_reclaimer_test", "a_kind");

    private CCSalvageTurtleGameTests() {}

    private static DustTankBlockEntity tank(ServerLevel level, BlockPos at) {
        level.setBlock(at, Blocks.AIR.defaultBlockState(), 3);
        level.setBlock(at, ModBlocks.DUST_TANK.get().defaultBlockState(), 3);
        return (DustTankBlockEntity) level.getBlockEntity(at);
    }

    private static TurtleCommandResult use(ITurtleAccess turtle, TurtleVerb verb, Direction direction) {
        ITurtleUpgrade upgrade = turtle.getUpgrade(TurtleSide.RIGHT);
        return upgrade.useTool(turtle, TurtleSide.RIGHT, verb, direction);
    }

    private static String refused(TurtleCommandResult result) {
        return result.isSuccess() ? "(it worked)" : String.valueOf(result.getErrorMessage());
    }

    private static void refusedWith(GameTestHelper helper, String reason, TurtleCommandResult result, String what) {
        helper.assertTrue(reason.equals(refused(result)), what + ": " + refused(result));
    }

    private static void done(GameTestHelper helper, TurtleCommandResult result, String what) {
        helper.assertTrue(result.isSuccess(), what + ": " + refused(result));
    }

    /** A plain salvageable block (no block entity) that gives some dust back. */
    private static BlockState withARefund(ServerLevel level) {
        for (var holder : BuiltInRegistries.BLOCK.getTag(ModBlocks.SALVAGEABLE).orElseThrow()) {
            BlockState state = holder.value().defaultBlockState();
            if (!(holder.value() instanceof EntityBlock) && !Salvage.refundOf(level, state).isFree()) {
                return state;
            }
        }
        throw new IllegalStateException("no salvageable block gives dust back");
    }

    private static int held(ITurtleAccess turtle, ItemStack kind) {
        int count = 0;
        for (int slot = 0; slot < turtle.getInventory().getContainerSize(); slot++) {
            ItemStack stack = turtle.getInventory().getItem(slot);
            if (ItemStack.isSameItem(stack, kind)) {
                count += stack.getCount();
            }
        }
        return count;
    }

    /**
     * A turtle with the Salvage Tool takes the block in front of it apart for the config's fuel, with no drop, and the dust the Salvage Tool refunds
     * goes into the Dust Tank behind it; something that is not salvageable is no work for it, and a turtle with no fuel, with no tank touching it
     * and with a full one is each refused with a reason, the block left where it was and no fuel burnt.
     */
    @GameTest(template = "empty", timeoutTicks = 200, batch = "cc_salvage_turtle")
    public static void aTurtleWithTheSalvageToolTakesABlockApartIntoATankBesideIt(GameTestHelper helper) {
        BlockPos pos = new BlockPos(521_400, 80, 0);
        TestAreas.inLoadedArea(helper, pos, 4, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            var salvage = CCTurtleGameTests.upgrade(level, VoidReclaimer.id("salvage_tool"));
            helper.assertTrue(salvage != null, "CC has no turtle upgrade void_reclaimer:salvage_tool: the datapack entry is not loaded");
            helper.assertTrue(ItemStack.isSameItem(salvage.value().getCraftingItem(), new ItemStack(ModItems.SALVAGE_TOOL.get())),
                    "the upgrade's item is not the Salvage Tool: " + salvage.value().getCraftingItem());
            ITurtleAccess turtle;
            try {
                turtle = CCTurtleGameTests.turtle(level, pos);
            } catch (ReflectiveOperationException e) {
                helper.fail("no CC turtle to test with: " + e);
                return;
            }
            turtle.setUpgrade(TurtleSide.RIGHT, UpgradeData.ofDefault(salvage));
            int cost = Config.SALVAGE_TURTLE_FUEL.get();
            helper.assertTrue(cost > 0 && turtle.isFuelNeeded(), "a dig costing " + cost + " fuel, with fuel needed: " + turtle.isFuelNeeded());
            BlockPos target = pos.north();
            BlockState block = withARefund(level);
            DustCost refund = Salvage.refundOf(level, block);

            refusedWith(helper, "Nothing to salvage here", use(turtle, TurtleVerb.DIG, Direction.NORTH), "air");
            level.setBlock(target, Blocks.STONE.defaultBlockState(), 3);
            refusedWith(helper, "Nothing to salvage here", use(turtle, TurtleVerb.DIG, Direction.NORTH), "stone");
            helper.assertTrue(level.getBlockState(target).is(Blocks.STONE), "the Salvage Tool dug stone");
            helper.assertTrue(!use(turtle, TurtleVerb.ATTACK, Direction.NORTH).isSuccess(), "the Salvage Tool attacked");

            level.setBlock(target, block, 3);
            DustTankBlockEntity tank = tank(level, pos.south());
            refusedWith(helper, "Out of fuel", use(turtle, TurtleVerb.DIG, Direction.NORTH), "a turtle with no fuel");
            helper.assertTrue(level.getBlockState(target).equals(block) && tank.held().total() == 0f, "a refused dig changed the block or the tank");

            turtle.setFuelLevel(3 * cost);
            level.removeBlock(pos.south(), false);
            refusedWith(helper, "No Dust Tank with room for the dust", use(turtle, TurtleVerb.DIG, Direction.NORTH), "no tank");
            helper.assertTrue(level.getBlockState(target).equals(block) && turtle.getFuelLevel() == 3 * cost, "a dig with no tank changed the block or burnt fuel");

            DustTankBlockEntity behind = tank(level, pos.south());

            // A claim that vetoes a player's break of the block vetoes the turtle's dig too, and nothing is taken.
            Consumer<BlockEvent.BreakEvent> claim = event -> {
                if (event.getPos().equals(target)) {
                    event.setCanceled(true);
                }
            };
            NeoForge.EVENT_BUS.addListener(claim);
            try {
                refusedWith(helper, "Unbreakable block detected", use(turtle, TurtleVerb.DIG, Direction.NORTH), "a claimed block");
            } finally {
                NeoForge.EVENT_BUS.unregister(claim);
            }
            helper.assertTrue(level.getBlockState(target).equals(block) && turtle.getFuelLevel() == 3 * cost && behind.held().total() == 0f,
                    "a vetoed dig changed the block, the fuel or the tank");

            done(helper, use(turtle, TurtleVerb.DIG, Direction.NORTH), "the dig");
            helper.assertTrue(level.getBlockState(target).isAir(), "the block is still there");
            helper.assertTrue(turtle.getFuelLevel() == 2 * cost, "the dig did not burn " + cost + " fuel: " + turtle.getFuelLevel() + " left");
            helper.assertTrue(held(turtle, new ItemStack(block.getBlock())) == 0, "the block came out whole into the turtle");
            for (Map.Entry<ResourceLocation, Float> share : refund.amounts().entrySet()) {
                helper.assertTrue(Math.abs(behind.held().get(share.getKey()) - share.getValue()) < 1.0E-4f,
                        "the tank holds " + behind.held().get(share.getKey()) + " of " + share.getKey() + ", not " + share.getValue());
            }

            // A tank that cannot take the whole refund is no tank for it.
            level.setBlock(target, block, 3);
            Map<ResourceLocation, Float> brim = new HashMap<>();
            for (ResourceLocation kind : refund.amounts().keySet()) {
                brim.put(kind, DustTankBlockEntity.capacity() - behind.held().get(kind));
            }
            helper.assertTrue(behind.dustSource().give(brim, false), "the tank could not be filled to the brim");
            refusedWith(helper, "No Dust Tank with room for the dust", use(turtle, TurtleVerb.DIG, Direction.NORTH), "a full tank");
            helper.assertTrue(level.getBlockState(target).equals(block) && turtle.getFuelLevel() == 2 * cost, "a dig into a full tank changed the block or burnt fuel");

            level.removeBlock(target, false);
            level.removeBlock(pos.south(), false);
            level.removeBlock(pos, false);
            helper.succeed();
        });
    }

    /** A Data Core is cut out of its wreck whole, with its kind, into the turtle's inventory, and what the block refunds goes to the tank as for any block. */
    @GameTest(template = "empty", timeoutTicks = 200, batch = "cc_salvage_turtle")
    public static void aTurtleWithTheSalvageToolCutsACoreOutWholeIntoItsInventory(GameTestHelper helper) {
        BlockPos pos = new BlockPos(521_800, 80, 0);
        TestAreas.inLoadedArea(helper, pos, 4, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            var salvage = CCTurtleGameTests.upgrade(level, VoidReclaimer.id("salvage_tool"));
            helper.assertTrue(salvage != null, "CC has no turtle upgrade void_reclaimer:salvage_tool");
            ITurtleAccess turtle;
            try {
                turtle = CCTurtleGameTests.turtle(level, pos);
            } catch (ReflectiveOperationException e) {
                helper.fail("no CC turtle to test with: " + e);
                return;
            }
            turtle.setUpgrade(TurtleSide.RIGHT, UpgradeData.ofDefault(salvage));
            turtle.setFuelLevel(5);
            BlockPos core = pos.north();
            level.setBlock(core, ModBlocks.RELIC_CORE.get().defaultBlockState(), 3);
            ((RelicCoreBlockEntity) level.getBlockEntity(core)).setKind(KIND);
            DustTankBlockEntity tank = tank(level, pos.south());
            DustCost refund = Salvage.refundOf(level, level.getBlockState(core));
            done(helper, use(turtle, TurtleVerb.DIG, Direction.NORTH), "the dig");
            helper.assertTrue(level.getBlockState(core).isAir(), "the core is still there");
            ItemStack carried = ItemStack.EMPTY;
            for (int slot = 0; slot < turtle.getInventory().getContainerSize(); slot++) {
                if (turtle.getInventory().getItem(slot).is(ModItems.DATA_CORE.get())) {
                    carried = turtle.getInventory().getItem(slot);
                }
            }
            helper.assertTrue(KIND.equals(carried.get(ModDataComponents.RELIC_KIND.get())), "the Data Core came out as " + carried);
            helper.assertTrue(turtle.getFuelLevel() == 5 - Config.SALVAGE_TURTLE_FUEL.get(), "the dig burnt " + (5 - turtle.getFuelLevel()) + " fuel");
            for (Map.Entry<ResourceLocation, Float> share : refund.amounts().entrySet()) {
                helper.assertTrue(Math.abs(tank.held().get(share.getKey()) - share.getValue()) < 1.0E-4f, "the core's refund of " + share.getKey() + " is not in the tank");
            }
            // Its loot (a Data Shard) is the block itself, which came out whole: nothing of it drops beside the turtle (Salvage.letsGoOf).
            var near = level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, new net.minecraft.world.phys.AABB(core).inflate(3.0));
            helper.assertTrue(near.stream().noneMatch(item -> item.getItem().is(ModItems.DATA_SHARD.get())),
                    "a core cut out whole dropped its shard too: " + near.stream().map(item -> item.getItem().toString()).toList());
            near.forEach(net.minecraft.world.entity.Entity::discard);
            level.removeBlock(pos.south(), false);
            level.removeBlock(pos, false);
            helper.succeed();
        });
    }

    /**
     * A turtle takes apart a Relay (salvageable in the GameTest pack only) and its ion shields, fitted and kept, drop beside it as a hand break
     * drops them, where they were deleted before (saves-1, the 12-03 audit); no Relay comes out of it.
     */
    @GameTest(template = "empty", timeoutTicks = 200, batch = "cc_salvage_turtle")
    public static void aTurtleTakingARelayApartLetsGoOfItsShields(GameTestHelper helper) {
        BlockPos pos = new BlockPos(522_700, 80, 0);
        TestAreas.inLoadedArea(helper, pos, 4, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            var registries = level.registryAccess();
            var salvage = CCTurtleGameTests.upgrade(level, VoidReclaimer.id("salvage_tool"));
            helper.assertTrue(salvage != null, "CC has no turtle upgrade void_reclaimer:salvage_tool");
            ITurtleAccess turtle;
            try {
                turtle = CCTurtleGameTests.turtle(level, pos);
            } catch (ReflectiveOperationException e) {
                helper.fail("no CC turtle to test with: " + e);
                return;
            }
            turtle.setUpgrade(TurtleSide.RIGHT, UpgradeData.ofDefault(salvage));
            turtle.setFuelLevel(5 * Config.SALVAGE_TURTLE_FUEL.get());
            BlockPos relay = pos.north();
            tank(level, pos.south());
            level.setBlock(relay, Blocks.AIR.defaultBlockState(), 3);
            level.setBlock(relay, ModBlocks.RELAY.get().defaultBlockState(), 3);
            java.util.UUID id = ((com.voidreclaimer.link.RelayBlockEntity) level.getBlockEntity(relay)).id();
            net.minecraft.nbt.CompoundTag saved = new net.minecraft.nbt.CompoundTag();
            saved.put("ion_shield", new ItemStack(net.minecraft.world.item.Items.DIAMOND).save(registries));
            net.minecraft.nbt.ListTag kept = new net.minecraft.nbt.ListTag();
            kept.add(new ItemStack(net.minecraft.world.item.Items.EMERALD).save(registries));
            saved.put("kept_ion_shields", kept);
            level.getBlockEntity(relay).loadCustomOnly(saved, registries);
            try {
                done(helper, use(turtle, TurtleVerb.DIG, Direction.NORTH), "the dig");
                var near = level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, new net.minecraft.world.phys.AABB(relay).inflate(3.0));
                List<String> names = near.stream().map(item -> item.getItem().toString()).toList();
                helper.assertTrue(level.getBlockState(relay).isAir(), "the relay is still there");
                helper.assertTrue(near.stream().filter(item -> item.getItem().is(net.minecraft.world.item.Items.DIAMOND)).count() == 1
                        && near.stream().filter(item -> item.getItem().is(net.minecraft.world.item.Items.EMERALD)).count() == 1,
                        "taken apart, the relay lost its shields: dropped " + names);
                helper.assertTrue(near.stream().noneMatch(item -> item.getItem().is(ModItems.RELAY.get())) && held(turtle, new ItemStack(ModItems.RELAY.get())) == 0,
                        "a relay came out of it: dropped " + names);
                near.forEach(net.minecraft.world.entity.Entity::discard);
            } finally {
                level.setData(com.voidreclaimer.registry.ModAttachments.RELAYS, com.voidreclaimer.link.Relays.of(level).without(id));
            }
            level.removeBlock(relay, false);
            level.removeBlock(pos.south(), false);
            level.removeBlock(pos, false);
            helper.succeed();
        });
    }

    /**
     * A turtle passes by a Relic Locker that keeps a stack it can't read, as the Salvage Tool does: taken apart, what it keeps would be lost
     * with no item to carry it. The dig says why and changes nothing (the owner's answer of 2026-11-28, {@code n1128q-ingredient-carrying}).
     */
    @GameTest(template = "empty", timeoutTicks = 200, batch = "cc_salvage_turtle")
    public static void aTurtleNeverTakesApartALockerThatKeepsWhatItCantRead(GameTestHelper helper) {
        BlockPos pos = new BlockPos(476_000, 80, 0);
        TestAreas.inLoadedArea(helper, pos, 4, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            var salvage = CCTurtleGameTests.upgrade(level, VoidReclaimer.id("salvage_tool"));
            helper.assertTrue(salvage != null, "CC has no turtle upgrade void_reclaimer:salvage_tool: the datapack entry is not loaded");
            ITurtleAccess turtle;
            try {
                turtle = CCTurtleGameTests.turtle(level, pos);
            } catch (ReflectiveOperationException e) {
                helper.fail("no CC turtle to test with: " + e);
                return;
            }
            turtle.setUpgrade(TurtleSide.RIGHT, UpgradeData.ofDefault(salvage));
            turtle.setFuelLevel(5 * Config.SALVAGE_TURTLE_FUEL.get());
            BlockPos locker = pos.north();
            DustTankBlockEntity tank = tank(level, pos.south());
            level.setBlock(locker, ModBlocks.RELIC_LOCKER.get().defaultBlockState(), 3);
            level.getBlockEntity(locker).loadCustomOnly(KeptItemsGameTests.plainSaved(level.registryAccess()), level.registryAccess());
            int fuel = turtle.getFuelLevel();
            refusedWith(helper, "It keeps items no mod can read", use(turtle, TurtleVerb.DIG, Direction.NORTH), "a locker keeping a gone mod's item");
            helper.assertTrue(level.getBlockState(locker).is(ModBlocks.RELIC_LOCKER.get()) && turtle.getFuelLevel() == fuel && tank.held().total() == 0f,
                    "a refused dig changed the locker, the fuel or the tank");
            ((net.minecraft.world.Container) level.getBlockEntity(locker)).clearContent();
            level.removeBlock(locker, false);
            level.removeBlock(pos.south(), false);
            level.removeBlock(pos, false);
            level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, new net.minecraft.world.phys.AABB(pos).inflate(4.0))
                    .forEach(net.minecraft.world.entity.Entity::discard);
            helper.succeed();
        });
    }

    /**
     * A turtle passes by a filled shulker box (salvageable in the GameTest pack only): its own item carries what it holds, so taken apart its
     * contents would go into dust with it. The dig says why and changes nothing, as for a block keeping what no mod can read.
     */
    @GameTest(template = "empty", timeoutTicks = 200, batch = "cc_salvage_turtle")
    public static void aTurtleNeverTakesApartABoxWhoseItemCarriesWhatItHolds(GameTestHelper helper) {
        BlockPos pos = new BlockPos(476_300, 80, 0);
        TestAreas.inLoadedArea(helper, pos, 4, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            var salvage = CCTurtleGameTests.upgrade(level, VoidReclaimer.id("salvage_tool"));
            helper.assertTrue(salvage != null, "CC has no turtle upgrade void_reclaimer:salvage_tool: the datapack entry is not loaded");
            ITurtleAccess turtle;
            try {
                turtle = CCTurtleGameTests.turtle(level, pos);
            } catch (ReflectiveOperationException e) {
                helper.fail("no CC turtle to test with: " + e);
                return;
            }
            turtle.setUpgrade(TurtleSide.RIGHT, UpgradeData.ofDefault(salvage));
            turtle.setFuelLevel(5 * Config.SALVAGE_TURTLE_FUEL.get());
            BlockPos box = pos.north();
            level.setBlock(box, Blocks.AIR.defaultBlockState(), 3);
            level.setBlock(box, Blocks.SHULKER_BOX.defaultBlockState(), 3);
            ((net.minecraft.world.Container) level.getBlockEntity(box)).setItem(0, new ItemStack(net.minecraft.world.item.Items.DIAMOND, 3));
            int fuel = turtle.getFuelLevel();
            refusedWith(helper, "Its item carries what it keeps", use(turtle, TurtleVerb.DIG, Direction.NORTH), "a filled shulker box");
            helper.assertTrue(level.getBlockState(box).is(Blocks.SHULKER_BOX) && turtle.getFuelLevel() == fuel
                            && ((net.minecraft.world.Container) level.getBlockEntity(box)).getItem(0).getCount() == 3,
                    "a refused dig changed the box or the fuel");
            ((net.minecraft.world.Container) level.getBlockEntity(box)).clearContent();
            level.removeBlock(box, false);
            level.removeBlock(pos, false);
            level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, new net.minecraft.world.phys.AABB(pos).inflate(4.0))
                    .forEach(net.minecraft.world.entity.Entity::discard);
            helper.succeed();
        });
    }
}
