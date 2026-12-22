package com.voidreclaimer.link;

import com.voidreclaimer.network.ShellListPayload;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * The shell picker from inside a shell (the Antenna page, 2026-11-16: "a key opens the shell picker from inside a shell"): the Uplink key
 * while linked lists the shells a hop can reach ({@link Signal#hopRows}), and a pick asks for {@link Links#hop}. Out of a shell the same
 * key opens the body's own picker ({@link BodyUplink#showPicker}).
 */
public final class HopPicker {
    private HopPicker() {}

    /** Opens the hop picker for {@code player}, or says why a hop can't be made from here. Nothing while not linked. */
    public static void show(ServerPlayer player) {
        Optional<LinkState.Link> link = Links.state(player).link();
        if (link.isEmpty()) {
            return;
        }
        if (!Links.mayHop(player.server, link.get())) {
            player.displayClientMessage(failed(Links.Result.NOT_AT_STATION), true);
            return;
        }
        if (Links.state(player).link().flatMap(LinkState.Link::reach).isPresent()) {
            BodyUplink.noteLoaded(player);
        }
        List<ShellRow> rows = Signal.hopRows(player);
        if (rows.isEmpty()) {
            player.displayClientMessage(Component.translatable("message.void_reclaimer.uplink.no_other_shell"), true);
        } else {
            PacketDistributor.sendToPlayer(player, new ShellListPayload(Optional.empty(), rows, true));
        }
    }

    /** A shell picked in the hop picker. A client can send anything: {@link Links#requestHop} makes every check again. */
    public static void pick(ServerPlayer player, UUID shell) {
        Links.requestHop(player, shell, result -> {
            if (result != Links.Result.LINKED) {
                player.displayClientMessage(failed(result), true);
            }
        });
    }

    private static Component failed(Links.Result result) {
        return Component.translatable("message.void_reclaimer.uplink.failed", result.text());
    }
}
