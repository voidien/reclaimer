package com.voidreclaimer.link;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.registry.ModAttachments;
import javax.annotation.Nullable;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * Whether the main body waiting in a player's link can be read, for the HUD's line that says it can't until it is mended (the owner's
 * answer on row n1121b-lost-unreadable-home, 2026-12-03). A body lost while it can't be read goes on in a new starter shell ({@link
 * Links}), and a wake waits until a gone mod is back or the tag is mended ({@code link mend-home}). Worked out once a second, and only
 * when the link holds another tag than the one last read: a body is many stacks to read.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID)
public final class HomeReadout {
    private static final int EVERY_TICKS = 20;

    /** The tag last read for a player, by identity, and what it said: none read yet, or no link. */
    public record Read(@Nullable CompoundTag home, boolean unreadable) {
        public static final Read NONE = new Read(null, false);
    }

    private HomeReadout() {}

    @SubscribeEvent
    static void onServerTick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        if (server.getTickCount() % EVERY_TICKS == 0) {
            for (ServerPlayer player : server.getPlayerList().getPlayers()) {
                refresh(player);
            }
        }
    }

    /** Works out again whether {@code player}'s main body in the link can't be read, and tells their client when that changed. */
    public static boolean refresh(ServerPlayer player) {
        CompoundTag home = Links.state(player).link().map(LinkState.Link::home).orElse(null);
        Read last = player.getData(ModAttachments.HOME_READ);
        boolean unreadable;
        if (last.home() == home) {
            unreadable = last.unreadable();
        } else {
            unreadable = home != null && BodySnapshot.load(home, player.registryAccess()).isEmpty();
            player.setData(ModAttachments.HOME_READ, new Read(home, unreadable));
        }
        if (player.getData(ModAttachments.HOME_UNREADABLE) != unreadable) {
            player.setData(ModAttachments.HOME_UNREADABLE, unreadable);
        }
        return unreadable;
    }
}
