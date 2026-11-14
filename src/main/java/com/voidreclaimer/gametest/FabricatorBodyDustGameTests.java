package com.voidreclaimer.gametest;

import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.dust.DustData;
import com.voidreclaimer.dust.DustKinds;
import com.voidreclaimer.dust.DustTankBlockEntity;
import com.voidreclaimer.fabricator.FabricatorBlockEntity;
import com.voidreclaimer.fabricator.FabricatorRules.Result;
import com.voidreclaimer.fabricator.StorageCrafting;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.registry.ModBlocks;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * A Fabricator pays the dust of a job nobody queued by hand (a computer's, or a standing order's) from the reserve of a player standing
 * near it, after the tanks (the owner's answer of 2026-11-14: "If I am near it, it can pull from a body or shell"). The suite runs with
 * the range at 0 ({@link TestEventListeners}), so the test sets it, in a batch of its own.
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public class FabricatorBodyDustGameTests {
    /** Two iron ingots and five Metallic dust make two chains, with no milestone ({@code gametest_pack}). */
    private static final ResourceLocation DUSTY = ResourceLocation.fromNamespaceAndPath(GameTestPack.NAMESPACE, "fabricator/dusty");

    private static float body(ServerPlayer player) {
        return player.getData(ModAttachments.DUST).get(DustKinds.METALLIC);
    }

    private static void refill(ChestBlockEntity chest) {
        chest.clearContent();
        chest.setItem(0, new ItemStack(Items.IRON_INGOT, 2));
    }

    @GameTest(template = "empty", timeoutTicks = 200, batch = "fabricator_body_dust")
    public static void aPlayerStandingNearPaysTheDustOfAComputersJobAfterTheTanks(GameTestHelper helper) {
        BlockPos pos = new BlockPos(605_600, 80, 0);
        NaniteGameTests.inLoadedArea(helper, pos, 3, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            level.setBlock(pos, ModBlocks.FABRICATOR.get().defaultBlockState(), 2);
            FabricatorBlockEntity fabricator = (FabricatorBlockEntity) level.getBlockEntity(pos);
            level.setBlock(pos.east(), Blocks.CHEST.defaultBlockState(), 2);
            ChestBlockEntity chest = (ChestBlockEntity) level.getBlockEntity(pos.east());
            refill(chest);
            // A player a block and a half off, with 20 Metallic dust.
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 0.5, pos.getY() + 2, pos.getZ() + 0.5);
            player.setData(ModAttachments.DUST, DustData.of(20f, 0f, 0f, 0f));
            int was = Config.FABRICATOR_BODY_DUST_RANGE.get();
            try {
                // With the range at 0, or short of the player, a computer has no dust.
                Config.FABRICATOR_BODY_DUST_RANGE.set(0);
                Result none = StorageCrafting.craft(level, fabricator, DUSTY, true);
                helper.assertTrue(none == Result.MISSING_DUST && body(player) == 20f && chest.getItem(0).getCount() == 2, "range 0: " + none + ", dust " + body(player));
                Config.FABRICATOR_BODY_DUST_RANGE.set(1);
                helper.assertTrue(StorageCrafting.craft(level, fabricator, DUSTY, true) == Result.MISSING_DUST && body(player) == 20f, "a player 1.5 blocks off, range 1");
                // In reach, the player pays: 5 Metallic, and the question takes nothing.
                Config.FABRICATOR_BODY_DUST_RANGE.set(2);
                helper.assertTrue(StorageCrafting.craft(level, fabricator, DUSTY, false) == Result.QUEUED && body(player) == 20f, "a question took dust: " + body(player));
                Result paid = StorageCrafting.craft(level, fabricator, DUSTY, true);
                helper.assertTrue(paid == Result.QUEUED && body(player) == 15f && chest.getItem(0).isEmpty() && fabricator.jobs().size() == 1 && fabricator.jobs().get(0).owner().isEmpty(),
                        "a player in reach: " + paid + ", dust " + body(player) + " (want 15), jobs " + fabricator.jobs().size());
                // A cancel puts the dust back into the player's reserve when no tank has room for it.
                helper.assertTrue(fabricator.cancelIntoOutput(0) && body(player) == 20f && fabricator.jobs().isEmpty(), "a cancel: dust " + body(player) + " (want 20)");
                // A spectator is no source.
                refill(chest);
                player.setGameMode(GameType.SPECTATOR);
                Result spectator = StorageCrafting.craft(level, fabricator, DUSTY, true);
                player.setGameMode(GameType.SURVIVAL);
                helper.assertTrue(spectator == Result.MISSING_DUST && body(player) == 20f, "a spectator paid: " + spectator + ", dust " + body(player));
                // A tank touching the Fabricator pays first, and gets the dust back.
                level.setBlock(pos.west(), ModBlocks.DUST_TANK.get().defaultBlockState(), 2);
                DustTankBlockEntity tank = (DustTankBlockEntity) level.getBlockEntity(pos.west());
                tank.dustSource().give(Map.of(DustKinds.METALLIC, 20f), false);
                Result tanked = StorageCrafting.craft(level, fabricator, DUSTY, true);
                helper.assertTrue(tanked == Result.QUEUED && tank.held().get(DustKinds.METALLIC) == 15f && body(player) == 20f,
                        "the tank pays first: " + tanked + ", tank " + tank.held().get(DustKinds.METALLIC) + ", player " + body(player));
                helper.assertTrue(fabricator.cancelIntoOutput(0) && tank.held().get(DustKinds.METALLIC) == 20f && body(player) == 20f, "a cancel gives it back to the tank");
                // Short in the tank, the player pays the rest... all or nothing from one source at a time: 5 are asked, the tank holds 3, the player 20.
                tank.dustSource().take(Map.of(DustKinds.METALLIC, 17f), false);
                refill(chest);
                Result rest = StorageCrafting.craft(level, fabricator, DUSTY, true);
                helper.assertTrue(rest == Result.QUEUED && tank.held().get(DustKinds.METALLIC) + body(player) == 18f, "tank and player together: " + rest + ", tank " + tank.held().get(DustKinds.METALLIC) + ", player " + body(player));
            } finally {
                Config.FABRICATOR_BODY_DUST_RANGE.set(was);
            }
            level.setBlock(pos.west(), Blocks.AIR.defaultBlockState(), 2);
            level.setBlock(pos.east(), Blocks.AIR.defaultBlockState(), 2);
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
            level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, new net.minecraft.world.phys.AABB(pos).inflate(5)).forEach(net.minecraft.world.entity.Entity::discard);
            helper.succeed();
        });
    }
}
