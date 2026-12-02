package com.voidreclaimer.client.debug;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.debug.FrameCost;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.replicator.ReplicatorData;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.attachment.IAttachmentHolder;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterClientCommandsEvent;

/**
 * A debug lag for Replicator syncs (i187, 2026-11-12): {@code /vrphoto synclag <ms>} keeps each sync from the server back that long
 * before this client sees it, so what a slow link does to the screen (a click on a design the server has already finished, a queue that
 * is fuller than it looks) can be tried by hand and in client tests. The server is untouched and what the client sends is not delayed.
 * A first sync (joining, coming back, changing dimension) is never held, and drops what waits: it is newer and whole.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID, value = Dist.CLIENT)
public final class ReplicatorLag {
    private ReplicatorLag() {}

    /** The longest lag the command takes, in milliseconds. */
    private static final int MAX_MILLIS = 10_000;

    private record Sync(IAttachmentHolder holder, ReplicatorData data) {}

    private static final SyncLag<Sync> LAG = new SyncLag<>();

    /** Installed as {@link com.voidreclaimer.replicator.ReplicatorSync#clientDelay}. */
    public static boolean hold(IAttachmentHolder holder, ReplicatorData data, boolean initialSync) {
        if (initialSync) {
            LAG.clear();
            return false;
        }
        return LAG.hold(System.nanoTime(), new Sync(holder, data));
    }

    @SubscribeEvent
    static void onClientTick(ClientTickEvent.Post event) {
        long started = FrameCost.start();
        clientTick(event);
        FrameCost.end(FrameCost.REPLICATOR_LAG_TICK, started);
    }

    private static void clientTick(ClientTickEvent.Post event) {
        for (Sync sync : LAG.due(System.nanoTime())) {
            if (sync.holder() instanceof Entity entity && entity.isRemoved()) {
                continue;
            }
            ReplicatorData previous = sync.holder().getData(ModAttachments.REPLICATOR);
            sync.holder().setData(ModAttachments.REPLICATOR, sync.data());
            ReplicatorData.clientSyncListener.accept(previous, sync.data());
        }
    }

    @SubscribeEvent
    static void onLoggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
        LAG.clear();
        LAG.setMillis(0);
    }

    @SubscribeEvent
    static void onRegisterCommands(RegisterClientCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("vrphoto").then(Commands.literal("synclag")
                .executes(c -> {
                    c.getSource().sendSuccess(() -> Component.literal("Replicator syncs are held " + LAG.millis() + " ms; "
                            + LAG.waiting() + " waiting"), false);
                    return LAG.millis();
                })
                .then(Commands.argument("ms", IntegerArgumentType.integer(0, MAX_MILLIS)).executes(c -> {
                    int millis = IntegerArgumentType.getInteger(c, "ms");
                    LAG.setMillis(millis);
                    c.getSource().sendSuccess(() -> Component.literal(millis == 0
                            ? "Replicator syncs are no longer held; " + LAG.waiting() + " still to come, in order"
                            : "Replicator syncs are held " + millis + " ms from now until you leave the world"), false);
                    return millis;
                }))));
    }
}
