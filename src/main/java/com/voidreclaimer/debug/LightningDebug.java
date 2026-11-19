package com.voidreclaimer.debug;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.earth.Lightning;
import java.util.Locale;
import java.util.Optional;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/**
 * {@code weather lightning}: one strike now from where you stand, storm or not, ruin or not, by the config's numbers ({@link Lightning}):
 * what it hit, where, and what took it instead; a survival body in flight that calls it is the highest thing there, and is struck. To see a strike, its flash and its wear, and a rod or a Monolith take one, without
 * waiting for a Thunderstorm.
 */
public final class LightningDebug {
    private LightningDebug() {}

    public static int strike(CommandSourceStack source) {
        if (!(source.getEntity() instanceof ServerPlayer player)) {
            source.sendFailure(Component.literal("Only a player can call a strike: it lands near them"));
            return 0;
        }
        Vec3 spot = player.position();
        Optional<Lightning.Strike> strike = Lightning.strike(source.getLevel(), player, spot, Lightning.Settings.fromConfig());
        String line = strike.map(found -> String.format(Locale.ROOT, "Lightning struck %s at %.1f, %.1f, %.1f (block %s%s%s)",
                        found.target().name().toLowerCase(Locale.ROOT), found.at().x, found.at().y, found.at().z, found.block().toShortString(),
                        found.ship() == null ? "" : " of vessel " + found.ship().getUniqueId(),
                        found.body() == null ? "" : ", " + found.body().getGameProfile().getName() + "'s section " + found.section()))
                .orElse("No strike: nothing loaded to hit near you, or an addon stopped it");
        VoidReclaimer.LOGGER.info("[lightning] {}", line);
        source.sendSuccess(() -> Component.literal(line), false);
        return strike.isPresent() ? 1 : 0;
    }
}
