package com.voidreclaimer.gametest;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.energy.EnergyData;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.ship.TractorBeam;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** What a Tractor Beam draws in. Dragging ships is tested with the ships, in the Aeronautics suite. */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class TractorBeamGameTests {
    private TractorBeamGameTests() {}

    private static ItemEntity item(ServerLevel level, Vec3 at, int delay) {
        ItemEntity item = new ItemEntity(level, at.x, at.y, at.z, new ItemStack(Items.IRON_INGOT));
        item.setDeltaMovement(Vec3.ZERO);
        item.setPickUpDelay(delay);
        level.addFreshEntity(item);
        return item;
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void aBeamDrawsInItemsNearAndForEnergy(GameTestHelper helper) {
        BlockPos origin = new BlockPos(187_600, 300, 0);
        NaniteGameTests.inEntityTickingArea(helper, origin, 2, () -> {
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, origin.getX() + 0.5, origin.getY(), origin.getZ() + 0.5);
            ServerLevel space = player.serverLevel();
            Vec3 middle = player.getBoundingBox().getCenter();
            ItemEntity near = item(space, middle.add(10.0, 0.0, 0.0), 0);
            ItemEntity far = item(space, middle.add(0.0, 0.0, 20.0), 0);
            ItemEntity dropped = item(space, middle.add(-10.0, 0.0, 0.0), 40);
            float energy = player.getData(ModAttachments.ENERGY).energy();

            helper.assertTrue(TractorBeam.draw(player) == 1, "it should draw only the near item");
            helper.assertTrue(near.getDeltaMovement().x < -0.3, "the near item did not come in: " + near.getDeltaMovement());
            helper.assertTrue(far.getDeltaMovement().lengthSqr() == 0.0, "it reached past its range");
            helper.assertTrue(dropped.getDeltaMovement().lengthSqr() == 0.0, "it took an item just dropped");
            helper.assertTrue(player.getData(ModAttachments.ENERGY).energy() < energy, "it drew for nothing");

            near.discard();
            energy = player.getData(ModAttachments.ENERGY).energy();
            helper.assertTrue(TractorBeam.draw(player) == 0, "it found something else");
            helper.assertTrue(player.getData(ModAttachments.ENERGY).energy() == energy, "it spent energy with nothing to draw");

            ItemEntity again = item(space, middle.add(10.0, 0.0, 0.0), 0);
            EnergyData full = player.getData(ModAttachments.ENERGY);
            player.setData(ModAttachments.ENERGY, new EnergyData(0f, full.capacity(), true));
            helper.assertTrue(TractorBeam.draw(player) == 0, "it drew with no power");
            for (ItemEntity left : java.util.List.of(far, dropped, again)) {
                left.discard();
            }
            TestPlayers.remove(player);
            helper.succeed();
        });
    }
}
