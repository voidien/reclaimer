package com.voidreclaimer.gametest.machines;

import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.link.Signal;
import com.voidreclaimer.railgun.CargoRailgunBlockEntity;
import com.voidreclaimer.railgun.RailgunCatcherBlockEntity;
import com.voidreclaimer.railgun.RailgunEnd;
import com.voidreclaimer.railgun.SensorCardItem;
import com.voidreclaimer.railgun.SensorLink;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.registry.ModDataComponents;
import com.voidreclaimer.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** The two ends of a railgun, and the card that links them. */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class RailgunGameTests {
    private RailgunGameTests() {}

    private static CargoRailgunBlockEntity gun(ServerLevel level, BlockPos pos) {
        level.setBlock(pos, ModBlocks.CARGO_RAILGUN.get().defaultBlockState(), 3);
        return (CargoRailgunBlockEntity) level.getBlockEntity(pos);
    }

    private static RailgunCatcherBlockEntity catcher(ServerLevel level, BlockPos pos) {
        level.setBlock(pos, ModBlocks.RAILGUN_CATCHER.get().defaultBlockState(), 3);
        return (RailgunCatcherBlockEntity) level.getBlockEntity(pos);
    }

    /** The card reads the Catcher and gives it to the railgun, in that order, and the railgun keeps it through a save. */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void aCardLinksARailgunToItsCatcher(GameTestHelper helper) {
        BlockPos pos = new BlockPos(212_000, 80, 0);
        TestAreas.inLoadedArea(helper, pos, 12, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            CargoRailgunBlockEntity gun = gun(level, pos);
            RailgunCatcherBlockEntity catcher = catcher(level, pos.east(10));
            ItemStack card = new ItemStack(ModItems.SENSOR_CARD.get());
            SensorCardItem.use(level, card, gun);
            helper.assertTrue(gun.target() == null, "an empty card linked it to " + gun.target());
            SensorCardItem.use(level, card, catcher);
            SensorCardItem.use(level, card, gun);
            helper.assertTrue(gun.target() != null && pos.east(10).equals(gun.target().catcher().pos()), "it linked to " + gun.target());
            helper.assertTrue(Math.abs(gun.distanceTo(gun.target()) - 10.0) < 0.01, "the Catcher is " + gun.distanceTo(gun.target()) + " blocks off");
            helper.assertTrue(card.get(ModDataComponents.SENSOR_LINK.get()) != null, "the card forgot the Catcher, and a second railgun needs it");

            var saved = gun.saveWithoutMetadata(level.registryAccess());
            CargoRailgunBlockEntity loaded = new CargoRailgunBlockEntity(pos, gun.getBlockState());
            loaded.loadWithComponents(saved, level.registryAccess());
            helper.assertTrue(gun.target().equals(loaded.target()), "after a save it is linked to " + loaded.target());
            helper.succeed();
        });
    }

    /** Past its range, or in another world, a railgun stays as it was. Its range is a share of a relay's, so it grows with each Dyson tier. */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void aRailgunLinksOnlyWithinItsRange(GameTestHelper helper) {
        BlockPos pos = new BlockPos(212_400, 80, 0);
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            CargoRailgunBlockEntity gun = gun(level, pos);
            double range = Signal.relayRange(level.getServer()) * Config.RAILGUN_RANGE_SHARE.get();
            helper.assertTrue(Math.abs(gun.range() - range) < 0.01, "it reaches " + gun.range() + ", not " + range);

            Vec3 here = Vec3.atCenterOf(pos);
            ItemStack card = new ItemStack(ModItems.SENSOR_CARD.get());
            GlobalPos far = GlobalPos.of(level.dimension(), pos.east(9_000_000));
            card.set(ModDataComponents.SENSOR_LINK.get(), new SensorLink(far, here.add(range + 1.0, 0.0, 0.0)));
            SensorCardItem.use(level, card, gun);
            helper.assertTrue(gun.target() == null, "it linked past its range");

            card.set(ModDataComponents.SENSOR_LINK.get(), new SensorLink(GlobalPos.of(Level.OVERWORLD, pos), here));
            SensorCardItem.use(level, card, gun);
            helper.assertTrue(gun.target() == null, "it linked to another world");

            card.set(ModDataComponents.SENSOR_LINK.get(), new SensorLink(far, here.add(range - 1.0, 0.0, 0.0)));
            SensorCardItem.use(level, card, gun);
            helper.assertTrue(gun.target() != null, "it refused a Catcher in range");
            helper.succeed();
        });
    }

    /** Pipes load a railgun and empty a Catcher. A Catcher takes nothing from them, or a full one couldn't catch. Both take energy from any side. */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void pipesFillOneEndAndEmptyTheOther(GameTestHelper helper) {
        BlockPos pos = new BlockPos(212_800, 80, 0);
        TestAreas.inLoadedArea(helper, pos, 4, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            CargoRailgunBlockEntity gun = gun(level, pos);
            RailgunCatcherBlockEntity catcher = catcher(level, pos.east(2));

            var into = level.getCapability(Capabilities.ItemHandler.BLOCK, pos, null);
            helper.assertTrue(into != null && into.getSlots() == RailgunEnd.SLOTS, "a railgun offers pipes " + into);
            for (int slot = 0; slot < RailgunEnd.SLOTS; slot++) {
                helper.assertTrue(into.insertItem(slot, new ItemStack(Items.STONE, 64), false).isEmpty(), "slot " + slot + " refused a stack");
            }
            helper.assertTrue(gun.load() == RailgunEnd.SLOTS, "it holds " + gun.load());

            var out = level.getCapability(Capabilities.ItemHandler.BLOCK, pos.east(2), null);
            ItemStack stone = new ItemStack(Items.STONE, 8);
            helper.assertTrue(out.insertItem(0, stone, false).getCount() == 8 && catcher.load() == 0, "a pipe filled a Catcher");
            catcher.crate().setItem(0, stone.copy());
            helper.assertTrue(out.extractItem(0, 8, false).getCount() == 8 && catcher.load() == 0, "a pipe couldn't empty a Catcher");

            for (BlockPos end : java.util.List.of(pos, pos.east(2))) {
                var power = level.getCapability(Capabilities.EnergyStorage.BLOCK, end, null);
                helper.assertTrue(power != null && power.receiveEnergy(500, false) == 500 && power.extractEnergy(500, false) == 0, "the energy at " + end + " is wrong");
            }
            helper.assertTrue(gun.storedEnergy() == 500 && catcher.storedEnergy() == 500, "they hold " + gun.storedEnergy() + " and " + catcher.storedEnergy());
            helper.succeed();
        });
    }

    /** Taking an end away leaves what it held in a crate, because a stack on the floor despawns. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void breakingAnEndGivesBackWhatItHeld(GameTestHelper helper) {
        BlockPos pos = new BlockPos(213_200, 80, 0);
        TestAreas.inEntityTickingArea(helper, pos, 3, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            catcher(level, pos).crate().setItem(5, new ItemStack(Items.DIAMOND, 7));
            level.destroyBlock(pos, false);
            helper.succeedWhen(() -> {
                var crates = level.getEntitiesOfClass(com.voidreclaimer.railgun.CargoCrate.class, new AABB(pos).inflate(4.0));
                helper.assertTrue(crates.size() == 1 && crates.get(0).load() == 1, "it left " + crates);
                crates.forEach(com.voidreclaimer.railgun.CargoCrate::discard);
            });
        });
    }
}
