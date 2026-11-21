package com.voidreclaimer.debug;

import com.voidreclaimer.link.BodySnapshot;
import com.voidreclaimer.link.LinkState;
import com.voidreclaimer.link.Links;
import com.voidreclaimer.registry.ModAttachments;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

/**
 * {@code link break-home} and {@code link mend-home} (the owner's idea n1117h-break-home-debug): the refusals for a main body that
 * can't be read (the wake, a hop out of a drone body on to another drone, a Titan's rejoin; a hop out of a drone body to a shell goes)
 * could only be tested with a damaged tag built by hand. Breaking moves the main body's {@code body} out of the way, under {@link
 * #ASIDE} in the same tag, which {@code BodySnapshot.load} then refuses as it refuses a body it can't read; mending moves it back. Both
 * keep the tag in the player file, so a break outlives a restart and nothing is lost: a main body is never traded for a guess.
 */
public final class HomeBreak {
    /** Where a broken main body's own {@code body} waits in its tag until it is mended. */
    public static final String ASIDE = "vr_debug_broken_body";

    private HomeBreak() {}

    public static int breakHome(CommandSourceStack source, ServerPlayer player) {
        LinkState.Link link = Links.state(player).link().orElse(null);
        if (link == null) {
            source.sendFailure(Component.literal(player.getScoreboardName() + " is not linked: no main body waits in the link."));
            return 0;
        }
        CompoundTag home = link.home();
        if (home.contains(ASIDE) || !home.contains("body")) {
            source.sendFailure(Component.literal("The main body in the link is already broken" + (home.contains(ASIDE) ? " (link mend-home mends it)." : ", and not by link break-home.")));
            return 0;
        }
        CompoundTag broken = home.copy();
        broken.put(ASIDE, broken.get("body"));
        broken.remove("body");
        put(player, link, broken);
        source.sendSuccess(() -> Component.literal("Broke the main body in the link: it can't be read until link mend-home (its body is kept under " + ASIDE + ")."), true);
        return 1;
    }

    public static int mendHome(CommandSourceStack source, ServerPlayer player) {
        LinkState.Link link = Links.state(player).link().orElse(null);
        if (link == null) {
            source.sendFailure(Component.literal(player.getScoreboardName() + " is not linked: no main body waits in the link."));
            return 0;
        }
        CompoundTag home = link.home();
        if (!home.contains(ASIDE) || home.contains("body")) {
            source.sendFailure(Component.literal("Nothing to mend: link break-home did not break the main body in the link."));
            return 0;
        }
        CompoundTag mended = home.copy();
        mended.put("body", mended.get(ASIDE));
        mended.remove(ASIDE);
        put(player, link, mended);
        boolean reads = BodySnapshot.load(mended, player.registryAccess()).isPresent();
        source.sendSuccess(() -> Component.literal(reads ? "Mended the main body in the link: it can be read again."
                : "Put the main body's body back, but it still can't be read."), true);
        return reads ? 1 : 0;
    }

    private static void put(ServerPlayer player, LinkState.Link link, CompoundTag home) {
        LinkState.Link changed = new LinkState.Link(link.shell(), link.epoch(), home, link.from(), link.seat(), link.since(), link.shielded(), link.seatEnd(),
                link.drone(), link.aboard());
        player.setData(ModAttachments.LINK, Links.state(player).withLink(changed));
    }
}
