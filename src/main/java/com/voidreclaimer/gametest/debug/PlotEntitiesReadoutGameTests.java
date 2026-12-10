package com.voidreclaimer.gametest.debug;

import com.simibubi.create.AllBlocks;
import com.simibubi.create.content.contraptions.actors.seat.SeatBlock;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.gametest.HeldDecks;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestCommands;
import com.voidreclaimer.gametest.TestPlayers;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Cow;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.joml.Quaterniond;

/**
 * {@code debug plot entities [ship]} read from a real level (row n1128o-debug-plot-entities): a cow sat on a Create seat aboard a deck puts
 * the seat's entity in the deck's plot, where no box search reaches it, and the readout lists it, with the cow it carries.
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class PlotEntitiesReadoutGameTests {
    private PlotEntitiesReadoutGameTests() {}

    @GameTest(template = "empty", timeoutTicks = 300)
    public static void debugPlotEntitiesListsTheSeatInTheDecksPlotAndWhatRidesIt(GameTestHelper helper) {
        BlockPos pos = new BlockPos(711_000, 230, 0);
        ServerLevel space = TestPlayers.deepSpace(helper);
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, pos, 2, new Quaterniond(),
                    (level, top) -> level.setBlock(top, AllBlocks.SEATS.get(DyeColor.WHITE).get().defaultBlockState(), 3));
            helper.runAfterDelay(5, () -> {
                BlockPos seatPos = BlockPos.containing(deck.top().add(0.0, 0.5, 0.0));
                helper.assertTrue(space.getBlockState(seatPos).getBlock() instanceof SeatBlock, "no seat in the deck's plot: " + space.getBlockState(seatPos));
                Cow cow = EntityType.COW.create(space);
                Vec3 world = deck.ship().logicalPose().transformPosition(Vec3.atBottomCenterOf(seatPos));
                cow.moveTo(world.x, world.y, world.z, 0, 0);
                space.addFreshEntity(cow);
                SeatBlock.sitDown(space, seatPos, cow);
                Entity seat = cow.getVehicle();
                helper.assertTrue(seat != null, "the cow did not sit on the seat");
                try {
                    String name = "Held deck " + pos.getX();
                    List<String> lines = TestCommands.run(space.getServer().createCommandSourceStack().withLevel(space)
                            .withPosition(Vec3.atCenterOf(pos)).withPermission(4), "void_reclaimer debug plot entities " + name);
                    String seatLine = "  create:seat #" + seat.getId() + " at ";
                    helper.assertTrue(!lines.isEmpty() && lines.get(0).startsWith("Plot of " + name + " (") && lines.get(0).contains(" loaded chunk"),
                            "the head line: " + lines);
                    String row = lines.stream().filter(line -> line.startsWith(seatLine)).findFirst().orElse(null);
                    helper.assertTrue(row != null, "the seat in the deck's plot is not listed: " + lines);
                    helper.assertTrue(row.endsWith(", carries minecraft:cow #" + cow.getId()), "the seat's row does not name the cow it carries: " + row);
                    Vec3 seatWorld = deck.ship().logicalPose().transformPosition(seat.position());
                    helper.assertTrue(row.contains(String.format(java.util.Locale.ROOT, ", world %.1f %.1f %.1f", seatWorld.x, seatWorld.y, seatWorld.z)),
                            "the seat's row does not give its world place " + seatWorld + ": " + row);
                } finally {
                    cow.discard();
                    seat.discard();
                    deck.remove(space);
                }
                helper.succeed();
            });
        });
    }
}
