package com.voidreclaimer.gametest.body;

import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.body.HudLink;
import com.voidreclaimer.body.Bodies;
import com.voidreclaimer.body.BodyData;
import com.voidreclaimer.body.HudLinkGift;
import com.voidreclaimer.body.HudLinkGifts;
import com.voidreclaimer.body.HudLinks;
import com.voidreclaimer.body.InventoryLock;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.registry.ModItems;
import com.voidreclaimer.replicator.Milestones;
import com.voidreclaimer.replicator.Replicator;
import java.util.List;
import net.minecraft.gametest.framework.AfterBatch;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientboundSystemChatPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The free HUD Link for a world from before it (docs/design/ui.md, "HUD Link", "Old worlds and a switch"): a player past First Dust who
 * owns none gets one at the first login since, once; one who owns one, or is before First Dust, gets none and never later; with no room it
 * stays owed until a slot frees; the flag lives through a death and the player file; with {@code hud.needsLink} off nothing is given.
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class HudLinkGiftGameTests {
    private static final String GATE_BATCH = "hud_link_gift_gate";

    private HudLinkGiftGameTests() {}

    @AfterBatch(batch = GATE_BATCH)
    public static void afterGate(ServerLevel level) {
        Config.HUD_NEEDS_LINK.set(true);
    }

    /** A player from before the HUD Link, past First Dust with none, finds exactly one in the inventory after the next login, and no more after another. */
    @GameTest(template = "empty")
    public static void anOldPlayerPastFirstDustGetsOneLinkAtLoginAndNotAgain(GameTestHelper helper) {
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, 1_651_000.5, 80, 0.5);
        helper.assertTrue(HudLinkGifts.of(player).equals(HudLinkGift.DONE), "a new player was not looked at as it joined: " + HudLinkGifts.of(player));
        helper.assertTrue(links(player) == 0, "a new player has " + links(player) + " Links");
        ServerPlayer back = TestPlayers.rejoin(helper, oldPlayer(player, true));
        helper.assertTrue(links(back) == 1, "the old player has " + links(back) + " Links after the login");
        helper.assertTrue(HudLinkGifts.of(back).equals(HudLinkGift.DONE), "after the gift the flag is " + HudLinkGifts.of(back));
        ServerPlayer again = TestPlayers.rejoin(helper, back);
        helper.assertTrue(links(again) == 1, "the next login left " + links(again) + " Links");
        TestPlayers.remove(again);
        helper.succeed();
    }

    /** A player from before, past First Dust, who holds a Link or has one fitted gets none. */
    @GameTest(template = "empty")
    public static void anOldPlayerWhoHoldsOrCarriesALinkGetsNone(GameTestHelper helper) {
        ServerPlayer holder = TestPlayers.survivalInDeepSpace(helper, 1_652_000.5, 80, 0.5);
        holder.getInventory().add(new ItemStack(ModItems.HUD_LINK.get()));
        ServerPlayer heldBack = TestPlayers.rejoin(helper, oldPlayer(holder, true));
        helper.assertTrue(links(heldBack) == 1, "a player holding a Link has " + links(heldBack) + " after the login");
        helper.assertTrue(HudLinkGifts.of(heldBack).equals(HudLinkGift.DONE), "a holder's flag is " + HudLinkGifts.of(heldBack));
        TestPlayers.remove(heldBack);

        ServerPlayer fitter = TestPlayers.survivalInDeepSpace(helper, 1_652_000.5, 80, 8.5);
        helper.assertTrue(HudLinks.fit(fitter, new ItemStack(ModItems.HUD_LINK.get())) == HudLinks.Fit.OK, "the Link did not go in the core");
        ServerPlayer fittedBack = TestPlayers.rejoin(helper, oldPlayer(fitter, true));
        helper.assertTrue(HudLinks.fitted(fittedBack), "the fitted Link did not come back with the player");
        helper.assertTrue(links(fittedBack) == 1, "a player with a Link fitted has " + links(fittedBack) + " after the login");
        TestPlayers.remove(fittedBack);
        helper.succeed();
    }

    /** A player from before who is not yet past First Dust gets none, and none at a login after reaching it: it is earned in play. */
    @GameTest(template = "empty")
    public static void anOldPlayerBeforeFirstDustGetsNoneThenOrLater(GameTestHelper helper) {
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, 1_653_000.5, 80, 0.5);
        ServerPlayer back = TestPlayers.rejoin(helper, oldPlayer(player, false));
        helper.assertTrue(links(back) == 0, "a player before First Dust has " + links(back) + " Links after the login");
        helper.assertTrue(HudLinkGifts.of(back).equals(HudLinkGift.DONE), "the player before First Dust was not looked at: " + HudLinkGifts.of(back));
        Replicator.store(back, Replicator.data(back).withUnlocked(Milestones.FIRST_DUST));
        ServerPlayer later = TestPlayers.rejoin(helper, back);
        helper.assertTrue(links(later) == 0, "after reaching First Dust a login gave " + links(later) + " Links");
        TestPlayers.remove(later);
        helper.succeed();
    }

    /** The flag, looked at and owed alike, lives through a death and through the player file. */
    @GameTest(template = "empty")
    public static void theGiftFlagLivesThroughDeathAndThePlayerFile(GameTestHelper helper) {
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, 1_654_000.5, 80, 0.5);
        ServerPlayer reborn = player.server.getPlayerList().respawn(player, false, Entity.RemovalReason.KILLED);
        helper.assertTrue(HudLinkGifts.of(reborn).equals(HudLinkGift.DONE), "a death lost the flag: " + HudLinkGifts.of(reborn));
        fill(reborn);
        reborn.setData(ModAttachments.HUD_LINK_GIFT, HudLinkGift.OWED);
        ServerPlayer back = TestPlayers.rejoin(helper, reborn);
        helper.assertTrue(HudLinkGifts.of(back).equals(HudLinkGift.OWED), "the player file lost the owed Link: " + HudLinkGifts.of(back));
        ServerPlayer again = back.server.getPlayerList().respawn(back, false, Entity.RemovalReason.KILLED);
        helper.assertTrue(HudLinkGifts.of(again).equals(HudLinkGift.OWED), "a death lost the owed Link: " + HudLinkGifts.of(again));
        TestPlayers.remove(again);
        helper.succeed();
    }

    /**
     * With no room the Link stays owed and the player is told; a creative player with no room and a dead one get nothing and it stays owed;
     * once a slot frees it comes within a second, once, and the player is told.
     */
    @GameTest(template = "empty")
    public static void aFullInventoryKeepsTheLinkOwedUntilASlotFrees(GameTestHelper helper) {
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, 1_655_000.5, 80, 0.5);
        oldPlayer(player, true);
        fill(player);
        List<Packet<?>> said = TestPlayers.recordPackets(player, ClientboundSystemChatPacket.class);
        HudLinkGifts.look(player);
        helper.assertTrue(HudLinkGifts.of(player).equals(HudLinkGift.OWED), "a full inventory did not leave the Link owed: " + HudLinkGifts.of(player));
        helper.assertTrue(links(player) == 0, "a full inventory took " + links(player) + " Links");
        helper.assertTrue(heard(said, HudLinkGifts.WAITING), "the player was not told the Link waits: " + said);
        for (int tick = 0; tick < 2 * 20; tick++) {
            player.doTick();
        }
        helper.assertTrue(links(player) == 0 && HudLinkGifts.of(player).owed(), "the Link came with no slot free");
        player.setGameMode(net.minecraft.world.level.GameType.CREATIVE);
        boolean creativeFull = HudLinkGifts.giveOwed(player);
        player.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
        helper.assertTrue(!creativeFull && HudLinkGifts.of(player).owed(), "a creative player with no slot free was given the Link: " + HudLinkGifts.of(player));
        player.getInventory().items.set(openSlot(player), ItemStack.EMPTY);
        player.setHealth(0);
        boolean dead = HudLinkGifts.giveOwed(player);
        player.setHealth(player.getMaxHealth());
        helper.assertTrue(!dead && links(player) == 0 && HudLinkGifts.of(player).owed(),
                "a dead player was given the Link (death empties the inventory): " + HudLinkGifts.of(player));
        for (int tick = 0; tick < 2 * 20; tick++) {
            player.doTick();
        }
        helper.assertTrue(links(player) == 1, "after a slot freed there are " + links(player) + " Links");
        helper.assertTrue(HudLinkGifts.of(player).equals(HudLinkGift.DONE), "after the Link came the flag is " + HudLinkGifts.of(player));
        helper.assertTrue(heard(said, HudLinkGifts.GIVEN), "the player was not told the Link came: " + said);
        TestPlayers.remove(player);
        helper.succeed();
    }

    /** With {@code hud.needsLink} off nothing needs a Link and none is given; the player stays unlooked, so turning the gate on gives it then. */
    @GameTest(template = "empty", batch = GATE_BATCH)
    public static void withTheGateOffNoLinkIsGiven(GameTestHelper helper) {
        Config.HUD_NEEDS_LINK.set(false);
        try {
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, 1_656_000.5, 80, 0.5);
            ServerPlayer back = TestPlayers.rejoin(helper, oldPlayer(player, true));
            helper.assertTrue(links(back) == 0, "with the gate off a login gave " + links(back) + " Links");
            helper.assertTrue(HudLinkGifts.of(back).equals(HudLinkGift.NOT_LOOKED), "with the gate off the flag is " + HudLinkGifts.of(back));
            Config.HUD_NEEDS_LINK.set(true);
            ServerPlayer gated = TestPlayers.rejoin(helper, back);
            helper.assertTrue(links(gated) == 1, "with the gate on again a login gave " + links(gated) + " Links");
            TestPlayers.remove(gated);
        } finally {
            Config.HUD_NEEDS_LINK.set(true);
        }
        helper.succeed();
    }

    /** {@code player} made a player from before the HUD Link: not looked at, and past First Dust when {@code pastFirstDust}. */
    private static ServerPlayer oldPlayer(ServerPlayer player, boolean pastFirstDust) {
        player.setData(ModAttachments.HUD_LINK_GIFT, HudLinkGift.NOT_LOOKED);
        if (pastFirstDust) {
            Replicator.store(player, Replicator.data(player).withUnlocked(Milestones.FIRST_DUST));
        }
        return player;
    }

    private static void fill(ServerPlayer player) {
        for (int i = 0; i < player.getInventory().items.size(); i++) {
            player.getInventory().items.set(i, new ItemStack(Items.STONE, 64));
        }
    }

    private static int openSlot(ServerPlayer player) {
        for (int i = 0; i < player.getInventory().items.size(); i++) {
            if (!InventoryLock.isLocked(player, i)) {
                return i;
            }
        }
        throw new IllegalStateException("no open slot");
    }

    private static boolean heard(List<Packet<?>> said, String key) {
        return said.stream().anyMatch(packet -> packet instanceof ClientboundSystemChatPacket chat
                && chat.content().getContents() instanceof TranslatableContents text && text.getKey().equals(key));
    }

    /** Every HUD Link the player owns: loose or on a core item in the inventory, and on every core of the body. */
    private static int links(ServerPlayer player) {
        int count = 0;
        for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++) {
            ItemStack stack = player.getInventory().getItem(slot);
            if (HudLink.isLink(stack) || HudLink.carries(stack)) {
                count += stack.getCount();
            }
        }
        for (BodyData body : Bodies.data(player).bodies()) {
            for (ItemStack module : body.modules().values()) {
                if (HudLink.carries(module)) {
                    count++;
                }
            }
        }
        return count;
    }
}
