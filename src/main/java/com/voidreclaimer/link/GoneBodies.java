package com.voidreclaimer.link;

import com.voidreclaimer.body.Bodies;
import com.voidreclaimer.body.BodyData;
import com.voidreclaimer.body.IssuedParts;
import com.voidreclaimer.energy.Energy;
import com.voidreclaimer.energy.EnergyData;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.tether.TetherData;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

/**
 * A main body nobody can say the kind of any more ({@link Bodies#coreGone}): its core section, or the chassis that names, went with the
 * mod or datapack that had it. Such a body has no core and no thrust, and takes no new part either, so the player could do nothing in it.
 * They go on in a new starter Drone, and the body is left parked beside them, whole and as it was saved: it is itself again when its mod
 * comes back, and until then a scrap gives back what the game still knows of it. Asked as a player logs in, wakes and undocks.
 */
@EventBusSubscriber(modid = com.voidreclaimer.VoidReclaimer.MOD_ID)
public final class GoneBodies {
    static final String LEFT = "message.void_reclaimer.link.body_unreadable";
    static final String NOTHING_LEFT = "message.void_reclaimer.link.body_unreadable_empty";
    static final String FRAME = "message.void_reclaimer.link.frame_unreadable";
    static final String SHELL = "message.void_reclaimer.link.shell_unreadable";
    /** How far to the player's side the body is left, in blocks, where there is room. */
    private static final double BESIDE = 2.0;

    private GoneBodies() {}

    /** One in a shell that is gone goes home, and what stands there is asked about as at any wake. */
    @SubscribeEvent
    static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !gone(player)) {
            return;
        }
        if (Links.state(player).linked()) {
            Links.requestWake(player, result -> player.displayClientMessage(result == Links.Result.WOKEN ? Component.translatable(SHELL) : result.text(), false));
        } else {
            goOn(player);
        }
    }

    static boolean gone(ServerPlayer player) {
        return Bodies.coreGone(player.registryAccess(), Bodies.data(player));
    }

    /**
     * Puts {@code player} in a new starter Drone if their main body is gone, and leaves that body parked beside them. A frame that is gone
     * with a body docked in it is undocked from instead: the docked body is the one to go on in. A body that is not gone is left alone, so
     * asking twice leaves one body.
     */
    static void goOn(ServerPlayer player) {
        if (!Links.present(player) || !gone(player)) {
            return;
        }
        if (Bodies.data(player).docked() != null) {
            // Undocking asks here again, for a docked body that is gone too.
            Links.Result result = Docks.undock(player);
            if (result == Links.Result.UNDOCKED) {
                player.displayClientMessage(Component.translatable(FRAME), false);
            } else {
                Docks.say(player, result);
            }
            return;
        }
        if (Bodies.coreGone(player.registryAccess(), Bodies.starter())) {
            return;
        }
        // Closes the screen, and what was on its cursor goes into the inventory or the body.
        BodySnapshot.take(player);
        BodyData body = Bodies.data(player);
        List<Integer> leaving = new ArrayList<>();
        ListTag left = Docks.beyond(player, Bodies.preview(Bodies.starter(), player.registryAccess()).stats().inventorySlots(), leaving);
        // Such as a body saved before there were sections: nothing of it is read, and nothing kept.
        boolean nothing = body.sections().isEmpty() && body.modules().isEmpty() && body.pending().isEmpty()
                && body.unread().equals(BodyData.Unread.NONE) && left.isEmpty();
        if (!nothing && !park(player, body, left)) {
            return;
        }
        Inventory inventory = player.getInventory();
        leaving.forEach(slot -> inventory.setItem(slot, ItemStack.EMPTY));
        // A new issue, as after a death: the body left behind may be built of issued parts, and they must not come out as a second set.
        IssuedParts.issueStarter(player);
        EnergyData energy = player.getData(ModAttachments.ENERGY);
        Energy.update(player, new EnergyData(energy.capacity(), energy.capacity(), false), true);
        // Its anchor goes on with the player, to recall to; a leash the old body held may be longer than the Drone's.
        player.setData(ModAttachments.TETHER, player.getData(ModAttachments.TETHER).withClipped(false).withRecalling(false));
        player.setHealth(player.getMaxHealth());
        player.inventoryMenu.sendAllDataToRemote();
        Links.settle(player);
        Links.saveNow(player.server);
        player.displayClientMessage(Component.translatable(nothing ? NOTHING_LEFT : LEFT), false);
    }

    /** Leaves {@code body} in the world as a shell of the player's, with {@code items}; in the outbox and on the list first, as an undocked frame is. */
    private static boolean park(ServerPlayer player, BodyData body, ListTag items) {
        BodySnapshot snapshot = new BodySnapshot(body, player.getData(ModAttachments.ENERGY), TetherData.NONE, items, 0, player.getHealth(), new ListTag());
        CompoundTag tag = Links.saved(snapshot, player);
        if (tag == null) {
            return false;
        }
        UUID id = UUID.randomUUID();
        LinkState.Place here = Links.place(player);
        Vec3 side = Vec3.directionFromRotation(0f, here.yaw() + 90f).scale(BESIDE);
        boolean room = player.level().noCollision(player, player.getBoundingBox().move(side));
        LinkState.Place at = Links.inWorld(player.serverLevel(),
                new LinkState.Place(here.dimension(), room ? here.position().add(side) : here.position(), here.yaw(), here.pitch()));
        player.setData(ModAttachments.LINK, Links.state(player).withOutbox(new LinkState.Outbox(id, Links.FIRST_EPOCH, tag, at, false))
                .withKnown(new LinkState.KnownShell(id, Links.FIRST_EPOCH, at, false, false)));
        Optional<BodyHost> parked = Links.restored(player.serverLevel(), at, id, Links.FIRST_EPOCH, snapshot, player);
        parked.ifPresentOrElse(host -> {
            Outboxes.settled(id);
            Links.movesWithItsShip(host, Links.HeldOn.of(player));
        }, () -> Outboxes.lookAgain(id));
        return true;
    }
}
