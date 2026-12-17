package com.voidreclaimer.gametest.ships;

import com.voidreclaimer.control.BlockNames;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.registry.ModDataComponents;
import com.voidreclaimer.registry.ModItems;
import com.voidreclaimer.ship.ShipTickets;
import com.voidreclaimer.shipcam.CameraIds;
import com.voidreclaimer.shipcam.CameraLink;
import com.voidreclaimer.shipcam.FeedCardItem;
import com.voidreclaimer.shipcam.HullCameraBlockEntity;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * A Hull Camera's id and name through its ship's assembly and a restart (ship cameras PR 2, {@code cam-block}): the plan's "a link
 * survives the camera's ship moving or being reassembled" rests on it, and on the world's counter being saved, so no id is given twice
 * after a restart; and a Feed Card's link to a camera through its ship's assembly (PR 3). Part of the Aeronautics suite; the world's camera tests are {@code HullCameraGameTests}.
 */
@GameTestHolder(AeronauticsGameTests.NAMESPACE)
@PrefixGameTestTemplate(false)
public final class HullCameraShipGameTests {
    private HullCameraShipGameTests() {}

    /** Where the deck is built, and the ticket that keeps its ship loaded over the restart. */
    private static final BlockPos RESTART_SPOT = new BlockPos(924_000, 200, 3_000);
    private static final UUID RESTART_HOLDER = new UUID(216L, 924L);
    /** A name that carries the camera's id, so the After half knows which id it had. */
    private static final String NAME_PREFIX = "cam ";

    /**
     * Before: a camera on a deck is given an id and a name with that id in it; the deck is assembled into a ship, kept loaded by a ticket,
     * and the camera aboard holds the same id and name, with no new id given.
     */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aCameraIdOutlivesAssemblyAndARestartBeforeRestart(GameTestHelper helper) {
        BlockPos pos = RESTART_SPOT;
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel space = TestPlayers.deepSpace(helper);
        int chunkX = pos.getX() >> 4, chunkZ = pos.getZ() >> 4;
        space.setChunkForced(chunkX, chunkZ, true);
        helper.runAfterDelay(5, () -> {
            AeronauticsGameTests.clearArea(server, space, pos);
            int x = pos.getX(), y = pos.getY(), z = pos.getZ();
            AeronauticsGameTests.command(server, space, pos, "fill " + x + " " + y + " " + z + " " + (x + 2) + " " + y + " " + (z + 2) + " minecraft:stone");
            BlockPos at = pos.above();
            space.setBlock(at, ModBlocks.HULL_CAMERA.get().defaultBlockState(), 3);
            HullCameraBlockEntity camera = (HullCameraBlockEntity) space.getBlockEntity(at);
            int id = camera.id();
            helper.assertTrue(BlockNames.rename(camera, NAME_PREFIX + id, null), "the camera took no name");
            int given = CameraIds.last(space);
            List<String> log = new ArrayList<>(AeronauticsGameTests.command(server, space, pos, "sable assemble connected " + x + " " + y + " " + z));
            helper.runAfterDelay(1, () -> {
                AeronauticsGameTests.nameShip(server, space, pos);
                var ship = AeronauticsGameTests.shipNamed(space, pos);
                helper.assertTrue(ship != null, "the ship was not built: " + log);
                helper.assertTrue(ShipTickets.hold(space, ship, RESTART_HOLDER), "the ticket was refused");
                space.setChunkForced(chunkX, chunkZ, false);
                helper.runAfterDelay(5, () -> {
                    helper.assertTrue(space.getBlockState(at).isAir(), "the camera is still in the world: " + space.getBlockState(at));
                    HullCameraBlockEntity aboard = StationGameTests.heartOf(space, "vr_test_" + x, HullCameraBlockEntity.class);
                    helper.assertTrue(aboard != null, "no camera aboard the ship");
                    helper.assertTrue(aboard.id() == id, "camera " + id + " reads id " + aboard.id() + " aboard");
                    helper.assertTrue((NAME_PREFIX + id).equals(BlockNames.name(aboard)), "camera " + id + " is named " + BlockNames.name(aboard) + " aboard");
                    helper.assertTrue(CameraIds.last(space) == given, "the assembly gave a new id: the counter went from " + given + " to " + CameraIds.last(space));
                    helper.succeed();
                });
            });
        });
    }

    /**
     * After: the ship back, the camera aboard holds the id its name carries, and a camera placed now gets an id past it, so the world's
     * counter was saved.
     */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aCameraIdOutlivesAssemblyAndARestartAfterRestart(GameTestHelper helper) {
        BlockPos pos = RESTART_SPOT;
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel space = TestPlayers.deepSpace(helper);
        space.setChunkForced(pos.getX() >> 4, pos.getZ() >> 4, true);
        StationGameTests.whenShip(helper, space, "vr_test_" + pos.getX(), true, 40, () -> helper.runAfterDelay(5, () -> {
            var ship = AeronauticsGameTests.shipNamed(space, pos);
            HullCameraBlockEntity aboard = StationGameTests.heartOf(space, "vr_test_" + pos.getX(), HullCameraBlockEntity.class);
            String name = aboard == null ? null : BlockNames.name(aboard);
            int id = aboard == null ? 0 : aboard.id();
            BlockPos fresh = pos.above(3);
            space.setBlock(fresh, ModBlocks.HULL_CAMERA.get().defaultBlockState(), 3);
            int next = ((HullCameraBlockEntity) space.getBlockEntity(fresh)).id();
            space.setBlock(fresh, Blocks.AIR.defaultBlockState(), 3);
            space.setChunkForced(pos.getX() >> 4, pos.getZ() >> 4, false);
            ShipTickets.release(space, ship, RESTART_HOLDER);
            AeronauticsGameTests.removeShip(server, space, pos);
            helper.assertTrue(aboard != null, "after the restart, no camera aboard the ship");
            helper.assertTrue((NAME_PREFIX + id).equals(name), "after the restart, the camera aboard is named " + name + " and reads id " + id);
            helper.assertTrue(next > id, "a camera placed after the restart got id " + next + ", not past camera " + id + "'s: the counter was not saved");
            helper.succeed();
        }));
    }
    /**
     * A Feed Card linked to a camera on a deck (ship cameras PR 3, {@code cam-feed-card}): the deck assembled into a ship, the card used
     * on the camera aboard finds it is the same camera, and the card's link is as it was.
     */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aFeedCardStillNamesItsCameraAboardTheShipItWasAssembledInto(GameTestHelper helper) {
        BlockPos pos = new BlockPos(925_000, 200, 3_000);
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel space = TestPlayers.deepSpace(helper);
        int chunkX = pos.getX() >> 4, chunkZ = pos.getZ() >> 4;
        space.setChunkForced(chunkX, chunkZ, true);
        helper.runAfterDelay(5, () -> {
            AeronauticsGameTests.clearArea(server, space, pos);
            int x = pos.getX(), y = pos.getY(), z = pos.getZ();
            AeronauticsGameTests.command(server, space, pos, "fill " + x + " " + y + " " + z + " " + (x + 2) + " " + y + " " + (z + 2) + " minecraft:stone");
            BlockPos at = pos.above();
            space.setBlock(at, ModBlocks.HULL_CAMERA.get().defaultBlockState(), 3);
            ItemStack card = new ItemStack(ModItems.FEED_CARD.get());
            FeedCardItem.link(card, (HullCameraBlockEntity) space.getBlockEntity(at));
            CameraLink linked = card.get(ModDataComponents.CAMERA_LINK.get());
            List<String> log = new ArrayList<>(AeronauticsGameTests.command(server, space, pos, "sable assemble connected " + x + " " + y + " " + z));
            helper.runAfterDelay(1, () -> {
                AeronauticsGameTests.nameShip(server, space, pos);
                helper.runAfterDelay(5, () -> {
                    HullCameraBlockEntity aboard = StationGameTests.heartOf(space, "vr_test_" + x, HullCameraBlockEntity.class);
                    String said = aboard == null ? null
                            : ((net.minecraft.network.chat.contents.TranslatableContents) FeedCardItem.link(card, aboard).getContents()).getKey();
                    CameraLink after = card.get(ModDataComponents.CAMERA_LINK.get());
                    space.setChunkForced(chunkX, chunkZ, false);
                    AeronauticsGameTests.removeShip(server, space, pos);
                    helper.assertTrue(aboard != null, "no camera aboard the ship: " + log);
                    helper.assertTrue("message.void_reclaimer.feed_card.same".equals(said), "the card used on its camera aboard the ship said " + said);
                    helper.assertTrue(linked != null && linked.equals(after), "the card held " + linked + " before the assembly and " + after + " after");
                    helper.succeed();
                });
            });
        });
    }
}
