package com.voidreclaimer.gametest.ships;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.VoidReclaimerRegistries;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.hint.HintData;
import com.voidreclaimer.hint.Hints;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.registry.ModDataComponents;
import com.voidreclaimer.registry.ModItems;
import com.voidreclaimer.shipcam.CameraLink;
import com.voidreclaimer.shipcam.HullCameraBlock;
import com.voidreclaimer.shipcam.HullCameraBlockEntity;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The ship cameras' hint cards ({@code cam-help}; docs/design/ui.md, "Hints"): each of the Hull Camera, the Feed Card and the Video Screen
 * brings its own card the first time it reaches the inventory, and what the three cards (and the Ponder scene {@code camera_feed}) say holds.
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class CameraHintGameTests {
    private CameraHintGameTests() {}

    /** Each piece brings its own card and no other's; a stick brings none. */
    @GameTest(template = "empty")
    public static void eachCameraPieceBringsItsOwnHint(GameTestHelper helper) {
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, 941_000.5, 80, 0.5);
        try {
            List<ItemStack> pieces = List.of(new ItemStack(ModItems.HULL_CAMERA.get()), new ItemStack(ModItems.FEED_CARD.get()),
                    new ItemStack(ModItems.VIDEO_SCREEN.get()));
            List<ResourceLocation> hints = List.of(VoidReclaimer.id("hull_camera"), VoidReclaimer.id("feed_card"), VoidReclaimer.id("video_screen"));
            for (int i = 0; i < pieces.size(); i++) {
                ResourceLocation hint = hints.get(i);
                onlyLeave(player, hint);
                player.getInventory().clearContent();
                player.getInventory().setItem(3, new ItemStack(Items.STICK));
                for (int other = 0; other < pieces.size(); other++) {
                    if (other != i) {
                        player.getInventory().setItem(10 + other, pieces.get(other).copy());
                    }
                }
                Hints.check(player);
                helper.assertTrue(Hints.showing(player).id() == null, "a stick and the other pieces brought " + Hints.showing(player) + ", not " + hint);
                player.getInventory().setItem(20, pieces.get(i).copy());
                Hints.check(player);
                helper.assertTrue(hint.equals(Hints.showing(player).id()), pieces.get(i) + " in the inventory did not bring " + hint + ": " + Hints.showing(player));
                helper.assertTrue(Hints.data(player).has(hint), hint + " was not remembered");
            }
        } finally {
            TestPlayers.remove(player);
        }
        helper.succeed();
    }

    /**
     * What the cards say, in a player's order: a Hull Camera looks out from the face it is placed on and has a number of its own; a Feed
     * Card used on it keeps that number; used on a Video Screen it shows that camera there and keeps it, so one card sets up two screens
     * that are not joined.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void whatTheCameraHintsSayHolds(GameTestHelper helper) {
        BlockPos pos = new BlockPos(942_000, 120, 0);
        TestAreas.inLoadedArea(helper, pos, 6, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            BlockPos wall = pos.west(), cameraAt = pos, first = pos.north(3), second = pos.north(3).east(3);
            for (BlockPos p : new BlockPos[] {wall, cameraAt, first, second}) {
                level.setBlock(p, Blocks.AIR.defaultBlockState(), 3);
            }
            level.setBlock(wall, Blocks.STONE.defaultBlockState(), 3);
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 0.5, pos.getY() + 2, pos.getZ() + 2.5);
            try {
                // The camera placed by a click on the wall's east face.
                player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.HULL_CAMERA.get()));
                player.gameMode.useItemOn(player, level, player.getMainHandItem(), InteractionHand.MAIN_HAND,
                        new BlockHitResult(Vec3.atCenterOf(wall).relative(Direction.EAST, 0.5), Direction.EAST, wall, false));
                BlockState placed = level.getBlockState(cameraAt);
                helper.assertTrue(placed.is(ModBlocks.HULL_CAMERA.get()), "the click placed " + placed + ", not a Hull Camera");
                helper.assertTrue(placed.getValue(HullCameraBlock.FACING) == Direction.EAST,
                        "placed on the east face, the camera looks " + placed.getValue(HullCameraBlock.FACING));
                int id = ((HullCameraBlockEntity) level.getBlockEntity(cameraAt)).id();
                helper.assertTrue(id > 0, "the placed camera has no number: " + id);

                player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.FEED_CARD.get()));
                FeedCardGameTests.useOn(player, cameraAt);
                CameraLink link = player.getMainHandItem().get(ModDataComponents.CAMERA_LINK.get());
                helper.assertTrue(link != null && link.camera() == id, "the card used on camera " + id + " holds " + link);

                VideoScreenGameTests.place(level, first, Direction.SOUTH);
                VideoScreenGameTests.place(level, second, Direction.SOUTH);
                FeedCardGameTests.useOn(player, first);
                FeedCardGameTests.useOn(player, second);
                for (BlockPos screen : new BlockPos[] {first, second}) {
                    int feed = VideoScreenGameTests.screen(level, screen).feed();
                    helper.assertTrue(feed == id, "the screen at " + screen + " shows camera " + feed + ", not " + id);
                }
                CameraLink after = player.getMainHandItem().get(ModDataComponents.CAMERA_LINK.get());
                helper.assertTrue(link.equals(after), "the card held " + link + " and holds " + after + " after setting two screens");
            } finally {
                TestPlayers.remove(player);
                for (BlockPos p : new BlockPos[] {wall, cameraAt, first, second}) {
                    level.setBlock(p, Blocks.AIR.defaultBlockState(), 3);
                }
            }
            helper.succeed();
        });
    }

    /** Marks every hint seen but {@code ids}, and ends the card on show. */
    private static void onlyLeave(ServerPlayer player, ResourceLocation... ids) {
        Set<ResourceLocation> seen = new LinkedHashSet<>();
        player.registryAccess().registryOrThrow(VoidReclaimerRegistries.HINT).keySet().forEach(seen::add);
        List.of(ids).forEach(seen::remove);
        player.setData(ModAttachments.HINTS, new HintData(seen));
        player.setData(ModAttachments.HINT_SHOWING, Hints.Showing.NONE);
    }
}
