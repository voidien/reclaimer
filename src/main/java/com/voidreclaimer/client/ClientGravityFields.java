package com.voidreclaimer.client;

import com.mojang.brigadier.context.CommandContext;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.network.GravityFieldsPayload;
import com.voidreclaimer.space.GravityField;
import com.voidreclaimer.space.GravityFields;
import com.voidreclaimer.space.GravitySync;
import com.voidreclaimer.space.NaturalFields;
import com.voidreclaimer.space.SpinFields;
import dev.ryanhcode.sable.companion.math.Pose3dc;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterClientCommandsEvent;

/**
 * The gravity fields the server sent this client (i084, {@link GravitySync}): the placed sources near the player, in their vessels' own
 * blocks, kept with the dimension they were sent for. Gravity sync PR 2: the player's own level flies by them ({@link #forLevel},
 * installed as {@link GravityFields#clientSent}), and {@code /vrphoto fields} sets them beside the fields this game's own loaded
 * generators would make.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID, value = Dist.CLIENT)
public final class ClientGravityFields {
    private static List<GravitySync.Sent> sent = List.of();
    /** The places the server sent with them of vessels outside the chunks this game is sent, by vessel. */
    private static Map<UUID, Pose3dc> far = Map.of();
    @Nullable
    private static ResourceKey<Level> sentFor;

    static {
        ClientResets.registerSent("gravity fields from the server", () -> sent.size() + far.size(), () -> waiting(sentFor == null ? null : sentFor.location(), here()), () -> {
            sent = List.of();
            far = Map.of();
            sentFor = null;
        });
    }

    private ClientGravityFields() {}

    /** Installed as {@link GravityFieldsPayload#clientHandler}: kept for the dimension the player is in now, and the fields made anew. */
    public static void onFields(GravityFieldsPayload payload) {
        Minecraft mc = Minecraft.getInstance();
        sent = payload.fields();
        Map<UUID, Pose3dc> places = new HashMap<>();
        payload.far().forEach(one -> places.put(one.ship(), one.pose()));
        far = Map.copyOf(places);
        sentFor = mc.level == null ? null : mc.level.dimension();
        GravityFields.changed(mc.level);
    }

    /**
     * Installed as {@link GravityFields#clientSent}: the fields the server last sent, for the player's own level when they were sent for
     * its dimension. Null for any other level (Ponder's, a render world) and until the server's first list for this dimension comes,
     * when this game's own loaded generators make the fields, as before gravity sync.
     */
    @Nullable
    public static List<GravitySync.Sent> forLevel(Level level) {
        return goesBy(level == Minecraft.getInstance().level, sentFor, level.dimension()) ? sent : null;
    }

    /**
     * Installed as {@link GravityFields#clientFarPose}: the place the server last sent of vessel {@code id}, which this game may not have,
     * or null.
     */
    @Nullable
    public static Pose3dc farPose(UUID id) {
        return far.get(id);
    }

    /** Whether a level flies by the list the server sent for {@code sentFor} (null: none came yet): the player's own, in that dimension. */
    static <D> boolean goesBy(boolean ownLevel, @Nullable D sentFor, D dimension) {
        return ownLevel && sentFor != null && sentFor.equals(dimension);
    }

    /**
     * For {@code /vrclient statics}, which would read 0 for no list as for an empty one: "no list yet" until the server's first list,
     * "no list yet for this dimension" while the last one is for another, or null when the player's level goes by it.
     */
    @Nullable
    static <D> String waiting(@Nullable D sentFor, @Nullable D here) {
        if (sentFor == null) {
            return "no list yet";
        }
        return here == null || sentFor.equals(here) ? null : "no list yet for this dimension (the last was for " + sentFor + ")";
    }

    /** The dimension of the player's own level, or null outside a world (or with no game, as in a unit test). */
    @Nullable
    static ResourceLocation here() {
        Minecraft mc = Minecraft.getInstance();
        Level level = mc == null ? null : mc.level;
        return level == null ? null : level.dimension().location();
    }

    /** The fields the server last sent. */
    public static List<GravitySync.Sent> sent() {
        return sent;
    }

    @SubscribeEvent
    static void onRegisterCommands(RegisterClientCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("vrphoto").then(Commands.literal("fields").executes(ClientGravityFields::compare))
                .then(Commands.literal("spins").executes(ClientShipSpins::compare)));
    }

    /**
     * {@code /vrphoto fields}: the server's list beside the one this game's own loaded generators would make for the same place (the
     * placed sources whose fields come within {@link GravitySync#NEAR} blocks of the player), each field only one of them has, and
     * which of the two flight reads, in chat and the log; then the pull each list gives at the player, and a spinning vessel's throw
     * (the owner, 2026-11-19, n1119f-fields-pull).
     */
    private static int compare(CommandContext<CommandSourceStack> context) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) {
            return 0;
        }
        Level level = mc.level;
        List<String> lines = new ArrayList<>(lines(sent, GravitySync.near(GravityFields.ownFields(mc.level), mc.player.position()),
                field -> GravityFields.placedBy(level, field)));
        lines.add(forLevel(mc.level) != null ? "Flight reads the server's fields." : "Flight reads your game's own fields: no list from the server for this dimension yet.");
        Vec3 at = mc.player.position();
        Vec3 own = Vec3.ZERO;
        for (GravityFields.Field field : GravityFields.ownFields(mc.level)) {
            if (field.holds(at)) {
                own = GravityField.add(own, field.pull(at));
            }
        }
        for (GravityFields.Field field : NaturalFields.at(mc.level, at)) {
            own = GravityField.add(own, field.pull(at));
        }
        lines.addAll(pullLines(forLevel(mc.level) != null ? GravityFields.fieldsOnly(mc.level, at) : null, own, SpinFields.pull(mc.level, at),
                GravityFields.pull(mc.level, at)));
        for (String line : lines) {
            mc.gui.getChat().addMessage(Component.literal(line));
            VoidReclaimer.LOGGER.info("[fields] {}", line);
        }
        return 1;
    }

    /**
     * The list lines of {@code /vrphoto fields}: how many fields each side has and which only one has, then what placed the server's
     * ({@code placedBy}, {@link GravityFields#placedBy}): its vessel as this game sees it, the place the server sent of a vessel this game
     * hasn't got, the world, or nothing, so it is left out (n1127d-photo-fields-pose). A server-only row says it too.
     */
    static List<String> lines(List<GravitySync.Sent> server, List<GravitySync.Sent> own, Function<GravitySync.Sent, String> placedBy) {
        Set<GravitySync.Sent> onlyServer = new LinkedHashSet<>(server);
        own.forEach(onlyServer::remove);
        Set<GravitySync.Sent> onlyOwn = new LinkedHashSet<>(own);
        server.forEach(onlyOwn::remove);
        List<String> out = new ArrayList<>();
        out.add(String.format(Locale.ROOT, "Fields near you: the server sent %d, your game has %d; only the server's: %d, only yours: %d",
                server.size(), own.size(), onlyServer.size(), onlyOwn.size()));
        if (!server.isEmpty()) {
            Map<String, Integer> by = new HashMap<>();
            server.forEach(field -> by.merge(placedBy.apply(field), 1, Integer::sum));
            out.add(String.format(Locale.ROOT, "The server's fields are placed: %d by your game's view of their vessels, %d by the place the server sent"
                    + " (vessels your game hasn't got), %d in the world, %d not at all (left out)", by.getOrDefault(GravityFields.BY_OWN, 0),
                    by.getOrDefault(GravityFields.BY_SERVER, 0), by.getOrDefault(GravityFields.BY_WORLD, 0), by.getOrDefault(GravityFields.BY_NONE, 0)));
        }
        onlyServer.forEach(field -> out.add("  server only: " + describe(field) + "; " + placedWords(placedBy.apply(field))));
        onlyOwn.forEach(field -> out.add("  yours only: " + describe(field)));
        return out;
    }

    /**
     * The pull lines of {@code /vrphoto fields}: what the server's fields ({@code server}, null with no list for here) and this game's own
     * give at the player, a spinning vessel's throw there, and what flight feels of them all, each as a share of normal gravity and the
     * way it pulls.
     */
    static List<String> pullLines(@Nullable Vec3 server, Vec3 own, Vec3 spin, Vec3 felt) {
        return List.of("Pull at you, fields only: the server's " + (server == null ? "unknown (no list yet)" : pull(server)) + "; yours "
                + pull(own), "Spin throw at you: " + pull(spin) + "; flight feels " + pull(felt));
    }

    /** A pull as "0.5 g toward (0.00, -1.00, 0.00)", or "none" where nothing can be felt ({@link GravityField#shown}). */
    static String pull(Vec3 pull) {
        String shown = GravityField.shown(pull);
        if (shown == null) {
            return "none";
        }
        Vec3 way = pull.normalize();
        return String.format(Locale.ROOT, "%s g toward (%.2f, %.2f, %.2f)", shown, way.x, way.y, way.z);
    }

    /** A field's placing as a server-only row says it. */
    static String placedWords(String by) {
        return switch (by) {
            case GravityFields.BY_OWN -> "placed by your game's view of its vessel";
            case GravityFields.BY_SERVER -> "placed by the place the server sent";
            case GravityFields.BY_WORLD -> "in the world";
            default -> "not placed: your game has neither its vessel nor a place for it";
        };
    }

    private static String describe(GravitySync.Sent field) {
        return String.format(Locale.ROOT, "%s at (%.1f, %.1f, %.1f) %s, facing %s, reach %.1f, strength %.4f%s", field.mode().id(),
                field.localCentre().x, field.localCentre().y, field.localCentre().z,
                field.ship().map(id -> "on vessel " + id.toString().substring(0, 8)).orElse("in the world"), field.facing().getName(),
                field.radius(), field.strength(),
                field.box().map(box -> String.format(Locale.ROOT, ", box %.0f x %.0f x %.0f", box.x, box.y, box.z)).orElse(""));
    }
}
