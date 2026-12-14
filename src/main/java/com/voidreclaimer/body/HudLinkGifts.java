package com.voidreclaimer.body;

import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.body.HudLink;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.registry.ModItems;
import com.voidreclaimer.replicator.Milestones;
import com.voidreclaimer.replicator.Replicator;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * The free HUD Link for a world from before it (docs/design/ui.md, "HUD Link", "Old worlds and a switch"): at the first login on a build
 * with the HUD Link, a player past First Dust who owns no Link (none on a core of the body, none in the inventory, loose or on a core
 * item) is owed one, once ({@link HudLinkGift}). It goes into the inventory; with no room it stays owed, looked for once a second and at
 * every login, and comes as soon as a slot is free. Each player on their own.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID)
public final class HudLinkGifts {
    /** Said in chat as the Link comes. */
    public static final String GIVEN = "message.void_reclaimer.hud_link.gift_given";
    /** Said in chat at a login while the Link waits for room. */
    public static final String WAITING = "message.void_reclaimer.hud_link.gift_waiting";
    /** How often an owed Link looks for room, in ticks. */
    static final int LOOK_TICKS = 20;

    private HudLinkGifts() {}

    /** {@code player}'s saved gift state. */
    public static HudLinkGift of(ServerPlayer player) {
        return player.getData(ModAttachments.HUD_LINK_GIFT);
    }

    /** Whether {@code player} owns a HUD Link: on a core of the body (an idle one or a docked body's too), or in the inventory, loose or on a core. */
    public static boolean ownsLink(ServerPlayer player) {
        if (HudLinks.carried(Bodies.data(player)).isPresent()) {
            return true;
        }
        Inventory inventory = player.getInventory();
        for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
            ItemStack stack = inventory.getItem(slot);
            if (HudLink.isLink(stack) || HudLink.carries(stack)) {
                return true;
            }
        }
        return HudLink.isLink(player.containerMenu.getCarried()) || HudLink.carries(player.containerMenu.getCarried());
    }

    /** Looks at {@code player} as at a login: owes a Link if {@link HudLinkGift#atLogin} says so, then gives an owed one if there is room. */
    public static void look(ServerPlayer player) {
        HudLinkGift before = of(player);
        boolean away = player.getData(ModAttachments.LINK).link().isPresent();
        HudLinkGift after = before.atLogin(Config.HUD_NEEDS_LINK.get(), away, Replicator.data(player).isUnlocked(Milestones.FIRST_DUST),
                !before.looked() && !away && ownsLink(player));
        if (!after.equals(before)) {
            player.setData(ModAttachments.HUD_LINK_GIFT, after);
            if (after.owed()) {
                VoidReclaimer.LOGGER.info("{} is past First Dust from before the HUD Link and owns none: one is owed", player.getScoreboardName());
            }
        }
        if (after.owed() && !giveOwed(player)) {
            player.sendSystemMessage(Component.translatable(WAITING).withStyle(ChatFormatting.GRAY));
        }
    }

    /**
     * Puts {@code player}'s owed Link in the inventory if a slot is free, the player is alive and the mind is home, and says so. Whether it
     * went in; false when none is owed.
     */
    public static boolean giveOwed(ServerPlayer player) {
        HudLinkGift gift = of(player);
        // Not to a dead player (death empties the inventory and the respawn does not copy it), not into a shell the mind is in, and only
        // into a free slot (a creative player's add "takes" an item that does not fit): the Link stays owed until it can really be kept.
        if (!gift.owed() || !player.isAlive() || player.getData(ModAttachments.LINK).link().isPresent()
                || player.getInventory().getFreeSlot() < 0) {
            return false;
        }
        ItemStack link = new ItemStack(ModItems.HUD_LINK.get());
        if (!player.getInventory().add(link) || !link.isEmpty()) {
            return false;
        }
        player.setData(ModAttachments.HUD_LINK_GIFT, gift.given());
        player.inventoryMenu.broadcastChanges();
        player.sendSystemMessage(Component.translatable(GIVEN).withStyle(ChatFormatting.GRAY));
        VoidReclaimer.LOGGER.info("{} was given the HUD Link owed from before it", player.getScoreboardName());
        return true;
    }

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            look(player);
        }
    }

    @SubscribeEvent
    public static void onTick(PlayerTickEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer player && player.tickCount % LOOK_TICKS == 0 && !player.isSpectator()) {
            if (player.getExistingData(ModAttachments.HUD_LINK_GIFT).filter(HudLinkGift::owed).isPresent()) {
                giveOwed(player);
            }
        }
    }
}
