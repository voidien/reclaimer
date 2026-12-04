package com.voidreclaimer.gametest.replicator;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.dust.DustKinds;
import com.voidreclaimer.fabricator.DustLinks;
import com.voidreclaimer.fabricator.FabricatorBlockEntity;
import com.voidreclaimer.fabricator.FabricatorRules.Result;
import com.voidreclaimer.fabricator.StorageCrafting;
import com.voidreclaimer.gametest.GameTestPack;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.ship.Ships;
import dev.ryanhcode.sable.api.SubLevelAssemblyHelper;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.storage.SubLevelRemovalReason;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * A computer's job, and a standing order's, pays the dust of one of the Fabricator's own recipes from the dust sources touching the
 * Fabricator or aboard its ship (the owner's answer of 2026-11-14), and gives it back to them on a cancel or a break. The stand-in
 * source is a enchanting table holding what {@code GameTestPack.HELD_DUST} says.
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public class FabricatorDustSourcesGameTests {
    /** Two iron ingots and five Metallic dust make two chains, with no milestone ({@code gametest_pack}). */
    private static final ResourceLocation DUSTY = ResourceLocation.fromNamespaceAndPath(GameTestPack.NAMESPACE, "fabricator/dusty");

    private static float held(BlockPos source) {
        return GameTestPack.HELD_DUST.getOrDefault(source, Map.of()).getOrDefault(DustKinds.METALLIC, 0f);
    }

    private static void fill(BlockPos source, float metallic) {
        GameTestPack.HELD_DUST.put(source, new HashMap<>(Map.of(DustKinds.METALLIC, metallic)));
    }

    private static ChestBlockEntity chestWithIron(ServerLevel level, BlockPos at, int iron) {
        level.setBlock(at, Blocks.CHEST.defaultBlockState(), 2);
        ChestBlockEntity chest = (ChestBlockEntity) level.getBlockEntity(at);
        chest.clearContent();
        chest.setItem(0, new ItemStack(Items.IRON_INGOT, iron));
        return chest;
    }

    /**
     * A source touching the Fabricator pays the job's dust and a chest its iron; with too little dust nothing is taken; a cancel by a
     * computer puts the dust back (refused when the source has no room), and so does a break.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aComputersJobPaysItsDustFromASourceTouchingTheFabricator(GameTestHelper helper) {
        BlockPos pos = new BlockPos(286_200, 80, 0);
        TestAreas.inLoadedArea(helper, pos, 3, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            level.setBlock(pos, ModBlocks.FABRICATOR.get().defaultBlockState(), 2);
            FabricatorBlockEntity fabricator = (FabricatorBlockEntity) level.getBlockEntity(pos);
            BlockPos source = pos.west();
            level.setBlock(source, Blocks.ENCHANTING_TABLE.defaultBlockState(), 2);
            ChestBlockEntity chest = chestWithIron(level, pos.east(), 2);
            fill(source, 3f);
            Result poor = StorageCrafting.craft(level, fabricator, DUSTY, true);
            helper.assertTrue(poor == Result.MISSING_DUST && held(source) == 3f && chest.getItem(0).getCount() == 2 && fabricator.jobs().isEmpty(),
                    "with 3 Metallic in the source: " + poor + ", dust " + held(source) + ", iron " + chest.getItem(0).getCount());
            fill(source, 20f);
            Result paid = StorageCrafting.craft(level, fabricator, DUSTY, false);
            helper.assertTrue(paid == Result.QUEUED && held(source) == 20f, "a question paid: " + paid + ", dust " + held(source));
            paid = StorageCrafting.craft(level, fabricator, DUSTY, true);
            helper.assertTrue(paid == Result.QUEUED && held(source) == 15f && chest.getItem(0).isEmpty() && fabricator.jobs().size() == 1
                            && fabricator.jobs().get(0).owner().isEmpty(),
                    "the job: " + paid + ", dust " + held(source) + " (want 15), iron " + chest.getItem(0).getCount() + ", jobs " + fabricator.jobs().size());
            // A source with no room for the dust back refuses the cancel and keeps the job.
            fill(source, GameTestPack.DUST_ROOM - 1f);
            helper.assertTrue(!fabricator.cancelIntoOutput(0) && fabricator.jobs().size() == 1, "a cancel went through with no room for the dust");
            fill(source, 15f);
            helper.assertTrue(fabricator.cancelIntoOutput(0) && held(source) == 20f && fabricator.jobs().isEmpty(),
                    "a cancel should put the dust back: " + held(source));
            // A break gives the dust of a job no body paid for back to the source too.
            fill(source, 20f);
            chest.setItem(0, new ItemStack(Items.IRON_INGOT, 2));
            helper.assertTrue(StorageCrafting.craft(level, fabricator, DUSTY, true) == Result.QUEUED && held(source) == 15f, "the second job was not paid");
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
            helper.assertTrue(held(source) == 20f, "a break should put the dust back: " + held(source));
            GameTestPack.HELD_DUST.remove(source);
            for (BlockPos at : new BlockPos[] {source, pos.east()}) {
                level.setBlock(at, Blocks.AIR.defaultBlockState(), 2);
            }
            level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, new net.minecraft.world.phys.AABB(pos).inflate(5)).forEach(net.minecraft.world.entity.Entity::discard);
            helper.succeed();
        });
    }

    /** What a test found aboard its ship. */
    private record Aboard(ServerLevel space, FabricatorBlockEntity fabricator, List<BlockPos> sources) {}

    /**
     * A deck of iron with a Fabricator on its middle, a chest of two iron ingots at one corner and an enchanting table (the stand-in
     * dust source) at each of {@code sourceOffsets} (from the deck's middle), made a ship. {@code then} gets what is aboard once it is,
     * and the ship is taken down after it.
     */
    private static void aboardAShip(GameTestHelper helper, BlockPos pos, List<BlockPos> sourceOffsets, Consumer<Aboard> then) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        TestAreas.inEntityTickingArea(helper, space, pos, 4, () -> {
            for (BlockPos at : BlockPos.betweenClosed(pos.offset(-2, 0, -2), pos.offset(2, 0, 2))) {
                space.setBlock(at, Blocks.IRON_BLOCK.defaultBlockState(), 2);
            }
            space.setBlock(pos.above(), ModBlocks.FABRICATOR.get().defaultBlockState(), 2);
            for (BlockPos offset : sourceOffsets) {
                space.setBlock(pos.offset(offset), Blocks.ENCHANTING_TABLE.defaultBlockState(), 2);
            }
            chestWithIron(space, pos.offset(-2, 1, -2), 2);
            var gathered = SubLevelAssemblyHelper.gatherConnectedBlocks(pos, space, 100, null);
            ServerSubLevel ship = SubLevelAssemblyHelper.assembleBlocks(space, pos, gathered.blocks(), gathered.boundingBox());
            helper.assertTrue(ship != null, "the deck was not made a ship");
            helper.runAfterDelay(3, () -> {
                FabricatorBlockEntity fabricator = null;
                List<BlockPos> sources = new ArrayList<>();
                for (BlockPos at : Ships.blocksOf(space, ship)) {
                    if (space.getBlockEntity(at) instanceof FabricatorBlockEntity found) {
                        fabricator = found;
                    }
                    if (space.getBlockState(at).is(Blocks.ENCHANTING_TABLE)) {
                        sources.add(at.immutable());
                    }
                }
                helper.assertTrue(fabricator != null && sources.size() == sourceOffsets.size(), "the Fabricator or a source is not aboard the ship: " + sources);
                then.accept(new Aboard(space, fabricator, sources));
                sources.forEach(GameTestPack.HELD_DUST::remove);
                SubLevelContainer.getContainer(space).removeSubLevel(ship, SubLevelRemovalReason.REMOVED);
                helper.succeed();
            });
        });
    }

    /** Aboard a ship, a source and a chest that touch nothing still pay a computer's job. */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aComputersJobPaysItsDustFromASourceAboardTheShip(GameTestHelper helper) {
        aboardAShip(helper, new BlockPos(286_600, 80, 0), List.of(new BlockPos(2, 1, 2)), aboard -> {
            BlockPos source = aboard.sources().get(0);
            fill(source, 20f);
            Result paid = StorageCrafting.craft(aboard.space(), aboard.fabricator(), DUSTY, true);
            helper.assertTrue(paid == Result.QUEUED && held(source) == 15f, "a job aboard: " + paid + ", dust " + held(source));
        });
    }

    /**
     * A source touching a ship's Fabricator is found twice, touching it and aboard, and counts once: two sources holding 3 Metallic
     * each pay a job of 5 (a source counted twice is asked for the dust it has already given, and the job is refused).
     */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aSourceTouchingAShipsFabricatorIsCountedOnce(GameTestHelper helper) {
        aboardAShip(helper, new BlockPos(286_800, 80, 0), List.of(new BlockPos(1, 1, 0), new BlockPos(2, 1, 2)), aboard -> {
            helper.assertTrue(DustLinks.around(aboard.space(), aboard.fabricator().getBlockPos()).size() == 2,
                    "two sources were found as " + DustLinks.around(aboard.space(), aboard.fabricator().getBlockPos()).size());
            aboard.sources().forEach(source -> fill(source, 3f));
            Result paid = StorageCrafting.craft(aboard.space(), aboard.fabricator(), DUSTY, true);
            float left = aboard.sources().stream().map(FabricatorDustSourcesGameTests::held).reduce(0f, Float::sum);
            helper.assertTrue(paid == Result.QUEUED && left == 1f, "the job: " + paid + ", dust left " + left + " (want 1 of 6)");
        });
    }
}
