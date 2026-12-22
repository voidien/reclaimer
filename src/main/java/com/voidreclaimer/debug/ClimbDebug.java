package com.voidreclaimer.debug;

import com.voidreclaimer.link.BodyHost;
import com.voidreclaimer.link.Climbs;
import com.voidreclaimer.link.LeftDust;
import com.voidreclaimer.link.Links;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;

/**
 * {@code /void_reclaimer link climb <player> [shell]}: climbs {@code player} into the shell named, or the nearest parked one of theirs, by
 * the very move a right-click makes ({@link Climbs#climb}), and says what came of it: the result, what a refusal measured, the two bodies'
 * ids and the dust left behind.
 */
public final class ClimbDebug {
    /** How far, box to box, a shell is looked for when none is named: past the reach, so the refusal can say how far it is. */
    static final double SEARCH = 64.0;

    private ClimbDebug() {}

    /** The lines the command prints. {@code named} null looks for the nearest. */
    public static List<String> climb(ServerPlayer player, @Nullable Entity named) {
        String who = player.getGameProfile().getName();
        Optional<BodyHost> shell = named == null ? Climbs.nearest(player, SEARCH) : named instanceof BodyHost host ? Optional.of(host) : Optional.empty();
        if (shell.isEmpty()) {
            return List.of(named == null ? "No parked shell of " + who + "'s within " + (int) SEARCH + " blocks" : "That is not a shell");
        }
        UUID entered = shell.get().getUUID();
        Climbs.Gate gate = Climbs.gate(player, shell.get());
        Links.Result result = Climbs.climb(player, shell.get());
        List<String> lines = new ArrayList<>();
        lines.add(who + " into shell " + shortId(entered) + ": " + result.name().toLowerCase(Locale.ROOT) + ", " + result.text().getString()
                + (Double.isNaN(gate.measured()) ? "" : String.format(Locale.ROOT, " (%.2f, the most %.2f)", gate.measured(), gate.most())));
        if (result == Links.Result.CLIMBED) {
            var shells = Links.state(player).shells();
            UUID left = shells.get(shells.size() - 1).shell();
            float dust = player.serverLevel().getEntity(left) instanceof BodyHost host ? LeftDust.in(host).total() : 0f;
            lines.add("  the old body is shell " + shortId(left) + String.format(Locale.ROOT, ", with %.1f dust left in it", dust));
        }
        return lines;
    }

    private static String shortId(UUID id) {
        return id.toString().substring(0, 8);
    }
}
