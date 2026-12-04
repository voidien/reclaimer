package com.voidreclaimer.gametest.machines;

import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.machine.SteamTurbineBlockEntity;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.registry.ModMaterials;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandler;

/** The Steam Turbine: ice and fuel turn it, a lack of either stops it, and a datapack can add ice. */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class SteamTurbineGameTests {
    private SteamTurbineGameTests() {}

    /**
     * Its own row of chunks: at z 8 the second test's turbines stood at x 327,008 and 327,011, inside the block the solar panel test
     * clears and builds on (327,001 to 327,013), so whichever ran second in a batch wiped the other's blocks.
     */
    private static final BlockPos AREA = new BlockPos(326_008, 80, 72);

    private static SteamTurbineBlockEntity place(ServerLevel level, BlockPos pos) {
        level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
        level.setBlock(pos, ModBlocks.STEAM_TURBINE.get().defaultBlockState(), 3);
        return (SteamTurbineBlockEntity) level.getBlockEntity(pos);
    }

    /** Ice and Carbon Flakes put in by a hopper's way (the item capability) turn the network at its speed with its stress. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void iceAndFuelTurnATurbine(GameTestHelper helper) {
        TestAreas.inLoadedArea(helper, AREA, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            SteamTurbineBlockEntity turbine = place(level, AREA);
            IItemHandler items = level.getCapability(Capabilities.ItemHandler.BLOCK, AREA, null);
            helper.assertTrue(items != null, "the turbine takes no items from a hopper");
            helper.assertTrue(items.insertItem(SteamTurbineBlockEntity.ICE, new ItemStack(ModMaterials.CARBON_FLAKES.get()), true).getCount() == 1,
                    "fuel went into the ice slot");
            helper.assertTrue(items.insertItem(SteamTurbineBlockEntity.FUEL, new ItemStack(Items.ICE), true).getCount() == 1,
                    "ice went into the fuel slot");
            items.insertItem(SteamTurbineBlockEntity.ICE, new ItemStack(Items.ICE, 4), false);
            helper.assertTrue(items.extractItem(SteamTurbineBlockEntity.ICE, 1, true).isEmpty(), "a hopper can take ice back out");
            items.insertItem(SteamTurbineBlockEntity.FUEL, new ItemStack(ModMaterials.CARBON_FLAKES.get(), 2), false);
            helper.runAfterDelay(10, () -> {
                helper.assertTrue(turbine.running(), "not running with ice and fuel: water " + turbine.water() + ", burning " + turbine.burningTicks());
                helper.assertTrue(turbine.getSpeed() == Config.STEAM_TURBINE_RPM.get(), "the network turns at " + turbine.getSpeed());
                float stress = turbine.calculateAddedStressCapacity() * turbine.getGeneratedSpeed();
                helper.assertTrue(Math.abs(stress - Config.STEAM_TURBINE_STRESS.get()) < 0.01f, "stress " + stress);
                helper.assertTrue(turbine.inventory().getStackInSlot(SteamTurbineBlockEntity.FUEL).getCount() == 1, "fuel left "
                        + turbine.inventory().getStackInSlot(SteamTurbineBlockEntity.FUEL));
                var toggle = Config.TOGGLES.get("steamTurbine");
                toggle.set(false);
                helper.runAfterDelay(2, () -> {
                    boolean stopped = !turbine.running() && turbine.getSpeed() == 0f;
                    toggle.set(true);
                    level.setBlock(AREA, Blocks.AIR.defaultBlockState(), 3);
                    helper.assertTrue(stopped, "turned while switched off");
                    helper.succeed();
                });
            });
        });
    }

    /** Ice alone fills the tank but turns nothing, and keeps its fuel for later; fuel alone lights nothing. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aTurbineWithoutFuelOrWaterStandsStill(GameTestHelper helper) {
        BlockPos dry = AREA.east(1_000);
        BlockPos cold = dry.east(3);
        TestAreas.inLoadedArea(helper, dry, 4, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            SteamTurbineBlockEntity iceOnly = place(level, dry);
            SteamTurbineBlockEntity fuelOnly = place(level, cold);
            iceOnly.inventory().setStackInSlot(SteamTurbineBlockEntity.ICE, new ItemStack(ModMaterials.RAW_ICE_SHARDS.get(), 2));
            fuelOnly.inventory().setStackInSlot(SteamTurbineBlockEntity.FUEL, new ItemStack(ModMaterials.CARBON_FLAKES.get(), 3));
            helper.runAfterDelay(10, () -> {
                helper.assertTrue(iceOnly.water() == 2 * SteamTurbineBlockEntity.waterOf(new ItemStack(ModMaterials.RAW_ICE_SHARDS.get())),
                        "the shards melted to " + iceOnly.water() + " mB");
                helper.assertTrue(!iceOnly.running() && iceOnly.getSpeed() == 0f, "turned with no fuel");
                helper.assertTrue(!fuelOnly.running() && fuelOnly.getSpeed() == 0f, "turned with no water");
                helper.assertTrue(fuelOnly.inventory().getStackInSlot(SteamTurbineBlockEntity.FUEL).getCount() == 3, "burnt fuel with no water");
                level.setBlock(dry, Blocks.AIR.defaultBlockState(), 3);
                level.setBlock(cold, Blocks.AIR.defaultBlockState(), 3);
                helper.succeed();
            });
        });
    }

    /** The test pack's {@code steam_water} entry makes Prismarine Crystals melt to 777 mB: a datapack adds ice without code. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aDatapackAddsIceToTheTurbine(GameTestHelper helper) {
        BlockPos pos = AREA.east(2_000);
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            SteamTurbineBlockEntity turbine = place(level, pos);
            ItemStack crystals = new ItemStack(Items.PRISMARINE_CRYSTALS);
            helper.assertTrue(SteamTurbineBlockEntity.waterOf(crystals) == 777, "the pack's ice melts to " + SteamTurbineBlockEntity.waterOf(crystals));
            helper.assertTrue(turbine.inventory().insertItem(SteamTurbineBlockEntity.ICE, crystals, false).isEmpty(), "the turbine refused the pack's ice");
            helper.runAfterDelay(5, () -> {
                helper.assertTrue(turbine.water() == 777, "the pack's ice gave " + turbine.water() + " mB");
                level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
                helper.succeed();
            });
        });
    }
}
