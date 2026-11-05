package com.voidreclaimer.debug.showcase.earth;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.debug.showcase.Site;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

/** A word to whoever asked for an exhibit's build, and to the log, as the showcase's builder says how a build went. */
final class Say {
    private Say() {}

    static void to(Site site, String text) {
        ServerPlayer player = site.owner() == null ? null : site.level().getServer().getPlayerList().getPlayer(site.owner());
        if (player != null) {
            player.sendSystemMessage(Component.literal(text));
        }
        VoidReclaimer.LOGGER.info("Showcase: {}", text);
    }
}
