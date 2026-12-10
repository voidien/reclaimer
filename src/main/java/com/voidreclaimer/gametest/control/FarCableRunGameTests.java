package com.voidreclaimer.gametest.control;

import com.voidreclaimer.gametest.WaitSpots;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.fabricator.FabricatorMenu;
import com.voidreclaimer.fabricator.StorageLinks;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.link.FarMenus;
import com.voidreclaimer.link.FarScreenPlaces;
import com.voidreclaimer.link.FarScreens;
import com.voidreclaimer.link.RelayList;
import com.voidreclaimer.link.Relays;
import com.voidreclaimer.link.Signal;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.registry.ModBlocks;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * A far Fabricator's screen reaches a container at the far end of a long Storage Link Cable run (known issue of 2026-11-17: the run
 * left the chunks the screen held, its walk stopped at the first one not loaded, and the container was not counted). Only a restart
 * leaves the run's chunks unloaded with their blocks on the disk: the GameTest server writes no chunks, so a run let go there would come
 * back as the generator made it.
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class FarCableRunGameTests {
    private FarCableRunGameTests() {}

    private static final BlockPos FABRICATOR = new BlockPos(614_000, 80, 0);
    /** Cables east of the Fabricator, ending three chunks past its own: outside the two chunks its screen holds. */
    private static final int RUN = 60;
    private static final BlockPos CHEST = FABRICATOR.east(RUN + 1);
    private static final int DIAMONDS = 7;
    private static final UUID NEAR_ROW = new UUID(614_000L, 1L);
    private static final UUID FAR_ROW = new UUID(614_000L, 2L);

    /** The Fabricator, its run and the chest at the end, saved by a clean stop. */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aFarFabricatorReachesTheEndOfItsCableRunBeforeRestart(GameTestHelper helper) {
        ServerLevel level = TestPlayers.deepSpace(helper);
        for (int x = 0; x <= RUN + 1; x++) {
            level.setBlock(FABRICATOR.east(x), Blocks.AIR.defaultBlockState(), 3);
        }
        level.setBlock(FABRICATOR, ModBlocks.FABRICATOR.get().defaultBlockState(), 3);
        for (int x = 1; x <= RUN; x++) {
            level.setBlock(FABRICATOR.east(x), ModBlocks.STORAGE_LINK_CABLE.get().defaultBlockState(), 3);
        }
        level.setBlock(CHEST, Blocks.CHEST.defaultBlockState(), 3);
        ((ChestBlockEntity) level.getBlockEntity(CHEST)).setItem(0, new ItemStack(Items.DIAMOND, DIAMONDS));
        helper.assertTrue(StorageLinks.count(level, FABRICATOR, stack -> stack.is(Items.DIAMOND)) == DIAMONDS,
                "the run does not reach the chest even with every chunk loaded");
        helper.succeed();
    }

    /** From afar, with nothing of the run loaded, the screen comes to count the chest at its end. */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aFarFabricatorReachesTheEndOfItsCableRunAfterRestart(GameTestHelper helper) {
        ServerLevel level = TestPlayers.deepSpace(helper);
        WaitSpots.waitsOn(helper, level, CHEST, "unloaded chest");
        helper.assertFalse(level.isLoaded(CHEST), "the chest's chunk was loaded before the screen opened");
        double r = Signal.relayRange(level.getServer());
        Vec3 body = Vec3.atCenterOf(FABRICATOR).add(0, 0, -1.5 * r);
        BlockPos unloaded = new BlockPos(FABRICATOR.getX(), 80, 900_000);
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, body.x, body.y, body.z);
        player.setData(ModAttachments.FAR_SCREENS, FarScreens.NONE);
        Relays.note(level, new RelayList.Entry(NEAR_ROW, unloaded, body.add(0, 0, 0.4 * r), true, Optional.empty()));
        Relays.note(level, new RelayList.Entry(FAR_ROW, unloaded.east(), body.add(0, 0, 1.1 * r), true, Optional.empty()));
        Runnable cleanup = () -> {
            player.closeContainer();
            TestPlayers.remove(player);
            level.setData(ModAttachments.RELAYS, Relays.of(level).without(NEAR_ROW).without(FAR_ROW));
        };
        GlobalPos place = GlobalPos.of(level.dimension(), FABRICATOR);
        FarScreenPlaces.note(player, place);
        Component refusal = FarMenus.open(player, place);
        if (refusal != null || !(player.containerMenu instanceof FabricatorMenu)) {
            cleanup.run();
            helper.fail("the Fabricator did not open from afar: " + refusal);
            return;
        }
        watch(helper, level, player, cleanup, 0);
    }

    /** Each tick the screen's own check runs, as a server player's tick does; a fresh lambda asks for the next. */
    private static void watch(GameTestHelper helper, ServerLevel level, ServerPlayer player, Runnable cleanup, int tick) {
        boolean open;
        long counted;
        try {
            open = player.containerMenu.stillValid(player);
            counted = StorageLinks.count(level, FABRICATOR, stack -> stack.is(Items.DIAMOND));
        } catch (RuntimeException e) {
            // The relay rows and the player go whatever happens: a later test on this server would read the rows.
            cleanup.run();
            throw e;
        }
        if (counted == DIAMONDS) {
            cleanup.run();
            helper.succeed();
            return;
        }
        if (!open || tick >= 300) {
            cleanup.run();
            helper.fail("the far screen counts " + counted + " of the " + DIAMONDS + " diamonds at the end of its run after " + tick + " ticks (screen "
                    + (open ? "open" : "closed") + ", the chest's chunk " + (level.isLoaded(CHEST) ? "loaded" : "not loaded") + ", the run found "
                    + StorageLinks.cablesAt(level, FABRICATOR).cables().size() + " of " + RUN + " cables)");
            return;
        }
        helper.runAfterDelay(1, () -> watch(helper, level, player, cleanup, tick + 1));
    }
}
