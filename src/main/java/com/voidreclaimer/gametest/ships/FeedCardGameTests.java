package com.voidreclaimer.gametest.ships;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.control.BlockNames;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.registry.ModDataComponents;
import com.voidreclaimer.registry.ModItems;
import com.voidreclaimer.shipcam.CameraLink;
import com.voidreclaimer.shipcam.HullCameraBlockEntity;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The Feed Card (ship cameras PR 3, {@code cam-feed-card}), used by a player as a click does: on a camera it keeps that camera's id and
 * name, on another it is linked to that one, and sneaking in the air it forgets its camera. That the camera keeps its id through a ship's
 * assembly is {@code HullCameraShipGameTests}' and {@code aFeedCardStillNamesItsCameraAboardTheShipItWasAssembledInto}'s.
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class FeedCardGameTests {
    private FeedCardGameTests() {}

    /** Link, the same camera again, relink, a plain use in the air that keeps it, and a sneaking one that clears it; the tooltip says each. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aFeedCardKeepsTheCameraItIsUsedOnAndIsRelinkedAndCleared(GameTestHelper helper) {
        BlockPos pos = new BlockPos(923_000, 120, 120);
        TestAreas.inLoadedArea(helper, pos, 4, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            BlockPos first = pos, second = pos.east(2);
            for (BlockPos p : new BlockPos[] {first, second}) {
                level.setBlock(p, Blocks.AIR.defaultBlockState(), 3);
                level.setBlock(p.below(), Blocks.STONE.defaultBlockState(), 3);
                level.setBlock(p, ModBlocks.HULL_CAMERA.get().defaultBlockState(), 3);
            }
            HullCameraBlockEntity a = (HullCameraBlockEntity) level.getBlockEntity(first);
            HullCameraBlockEntity b = (HullCameraBlockEntity) level.getBlockEntity(second);
            helper.assertTrue(BlockNames.rename(a, "Bridge", null), "the first camera took no name");
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 0.5, pos.getY() + 2, pos.getZ() - 1.5);
            ItemStack card = new ItemStack(ModItems.FEED_CARD.get());
            player.setItemInHand(InteractionHand.MAIN_HAND, card);
            try {
                helper.assertTrue(tooltip(level, card).contains("tooltip.void_reclaimer.feed_card.empty"), "a new card's tooltip: " + tooltip(level, card));

                useOn(player, first);
                assertLinked(helper, player, a.id(), Optional.of("Bridge"), "used on the named camera");
                helper.assertTrue(tooltip(level, card).contains("tooltip.void_reclaimer.feed_card.linked_named"), "a card on a named camera's tooltip: " + tooltip(level, card));
                useOn(player, first);
                assertLinked(helper, player, a.id(), Optional.of("Bridge"), "used on the same camera again");

                useOn(player, second);
                assertLinked(helper, player, b.id(), Optional.empty(), "used on the second camera");
                helper.assertTrue(tooltip(level, card).contains("tooltip.void_reclaimer.feed_card.linked"), "a card on an unnamed camera's tooltip: " + tooltip(level, card));

                TestPlayers.use(player, InteractionHand.MAIN_HAND);
                assertLinked(helper, player, b.id(), Optional.empty(), "used in the air, not sneaking");

                // Flying, Shift is the down thruster: vanilla never sees a sneak, the flight input's down does.
                player.setData(com.voidreclaimer.registry.ModAttachments.FLIGHT_INPUT, com.voidreclaimer.flight.FlightInput.of(false, false, false, false, false, true));
                TestPlayers.use(player, InteractionHand.MAIN_HAND);
                CameraLink flown = player.getMainHandItem().get(ModDataComponents.CAMERA_LINK.get());
                player.setData(com.voidreclaimer.registry.ModAttachments.FLIGHT_INPUT, com.voidreclaimer.flight.FlightInput.NONE);
                helper.assertTrue(flown == null, "used in the air holding the down thruster (a flying sneak), the card still holds " + flown);
                useOn(player, second);
                assertLinked(helper, player, b.id(), Optional.empty(), "linked again after the flying clear");

                player.setShiftKeyDown(true);
                TestPlayers.use(player, InteractionHand.MAIN_HAND);
                CameraLink left = player.getMainHandItem().get(ModDataComponents.CAMERA_LINK.get());
                helper.assertTrue(left == null, "used in the air while sneaking, the card still holds " + left);
                helper.assertTrue(tooltip(level, player.getMainHandItem()).contains("tooltip.void_reclaimer.feed_card.empty"), "a cleared card's tooltip: " + tooltip(level, player.getMainHandItem()));

                useOn(player, first);
                assertLinked(helper, player, a.id(), Optional.of("Bridge"), "used on a camera while sneaking");
            } finally {
                TestPlayers.remove(player);
                for (BlockPos p : new BlockPos[] {first, second}) {
                    level.setBlock(p, Blocks.AIR.defaultBlockState(), 3);
                    level.setBlock(p.below(), Blocks.AIR.defaultBlockState(), 3);
                }
            }
            helper.succeed();
        });
    }

    /** Uses what the player holds on the top of the camera at {@code pos}, through the server's own path for a click on a block. */
    static void useOn(ServerPlayer player, BlockPos pos) {
        player.gameMode.useItemOn(player, player.serverLevel(), player.getMainHandItem(), InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false));
    }

    static void assertLinked(GameTestHelper helper, ServerPlayer player, int id, Optional<String> label, String how) {
        CameraLink link = player.getMainHandItem().get(ModDataComponents.CAMERA_LINK.get());
        helper.assertTrue(link != null && link.camera() == id && link.label().equals(label),
                how + ", the card holds " + link + ", not camera " + id + " " + label);
    }

    /** The tooltip's lang keys, one line each. */
    static List<String> tooltip(ServerLevel level, ItemStack card) {
        List<Component> lines = new ArrayList<>();
        card.getItem().appendHoverText(card, Item.TooltipContext.of(level), lines, TooltipFlag.NORMAL);
        List<String> keys = new ArrayList<>();
        for (Component line : lines) {
            keys.add(line.getContents() instanceof net.minecraft.network.chat.contents.TranslatableContents t ? t.getKey() : line.getString());
        }
        return keys;
    }
}
