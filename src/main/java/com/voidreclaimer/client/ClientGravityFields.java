package com.voidreclaimer.client;

import com.mojang.brigadier.context.CommandContext;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.network.GravityFieldsPayload;
import com.voidreclaimer.space.GravitySync;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterClientCommandsEvent;

/**
 * The gravity fields the server sent this client (i084, {@link GravitySync}): the placed sources near the player, in their vessels' own
 * blocks. Gravity sync PR 1: kept and shown beside the client's own list by {@code /vrphoto fields}; flight still reads the client's own.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID, value = Dist.CLIENT)
public final class ClientGravityFields {
    private static List<GravitySync.Sent> sent = List.of();

    static {
        ClientResets.register("gravity fields from the server", () -> sent.size(), () -> sent = List.of());
    }

    private ClientGravityFields() {}

    /** Installed as {@link GravityFieldsPayload#clientHandler}. */
    public static void onFields(GravityFieldsPayload payload) {
        sent = payload.fields();
    }

    /** The fields the server last sent. */
    public static List<GravitySync.Sent> sent() {
        return sent;
    }

    @SubscribeEvent
    static void onRegisterCommands(RegisterClientCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("vrphoto").then(Commands.literal("fields").executes(ClientGravityFields::compare)));
    }

    /**
     * {@code /vrphoto fields}: the server's list beside this game's own for the same place (the placed sources whose fields come within
     * {@link GravitySync#NEAR} blocks of the player), and each field only one of them has, in chat and the log.
     */
    private static int compare(CommandContext<CommandSourceStack> context) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) {
            return 0;
        }
        List<String> lines = lines(sent, GravitySync.near(mc.level, mc.player.position()));
        for (String line : lines) {
            mc.gui.getChat().addMessage(Component.literal(line));
            VoidReclaimer.LOGGER.info("[fields] {}", line);
        }
        return 1;
    }

    static List<String> lines(List<GravitySync.Sent> server, List<GravitySync.Sent> own) {
        Set<GravitySync.Sent> onlyServer = new LinkedHashSet<>(server);
        own.forEach(onlyServer::remove);
        Set<GravitySync.Sent> onlyOwn = new LinkedHashSet<>(own);
        server.forEach(onlyOwn::remove);
        List<String> out = new ArrayList<>();
        out.add(String.format(Locale.ROOT, "Fields near you: the server sent %d, your game has %d; only the server's: %d, only yours: %d",
                server.size(), own.size(), onlyServer.size(), onlyOwn.size()));
        onlyServer.forEach(field -> out.add("  server only: " + describe(field)));
        onlyOwn.forEach(field -> out.add("  yours only: " + describe(field)));
        return out;
    }

    private static String describe(GravitySync.Sent field) {
        return String.format(Locale.ROOT, "%s at (%.1f, %.1f, %.1f) %s, facing %s, reach %.1f, strength %.4f%s", field.mode().id(),
                field.localCentre().x, field.localCentre().y, field.localCentre().z,
                field.ship().map(id -> "on vessel " + id.toString().substring(0, 8)).orElse("in the world"), field.facing().getName(),
                field.radius(), field.strength(),
                field.box().map(box -> String.format(Locale.ROOT, ", box %.0f x %.0f x %.0f", box.x, box.y, box.z)).orElse(""));
    }
}
