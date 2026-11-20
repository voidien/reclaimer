package com.voidreclaimer.client;

import com.mojang.brigadier.context.CommandContext;
import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.body.ShipMotion;
import com.voidreclaimer.network.ShipSpinsPayload;
import com.voidreclaimer.space.SpinFields;
import com.voidreclaimer.space.SpinSync;
import dev.ryanhcode.sable.companion.SableCompanion;
import dev.ryanhcode.sable.companion.SubLevelAccess;
import dev.ryanhcode.sable.companion.math.BoundingBox3d;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * The spins of the vessels near the player that the server sent this client (i084, gravity sync PR 3, {@link SpinSync}), by vessel, kept
 * with the dimension they were sent for. The player's own level's spin gravity goes by them ({@link #forLevel}, installed as
 * {@link SpinFields#clientSpins}). {@code /vrphoto spins} sets each nearby vessel's spin as the server sent it beside the one this game
 * reads from the poses it has seen (the owner's idea n1119f-debug-spins).
 */
public final class ClientShipSpins {
    private static Map<UUID, SpinSync.Spin> sent = Map.of();
    @Nullable
    private static ResourceKey<Level> sentFor;

    static {
        ClientResets.registerSent("ship spins from the server", () -> sent.size(), () -> ClientGravityFields.waiting(sentFor == null ? null : sentFor.location(), ClientGravityFields.here()), () -> {
            sent = Map.of();
            sentFor = null;
        });
    }

    private ClientShipSpins() {}

    /** Installed as {@link ShipSpinsPayload#clientHandler}: kept for the dimension the player is in now. */
    public static void onSpins(ShipSpinsPayload payload) {
        Minecraft mc = Minecraft.getInstance();
        Map<UUID, SpinSync.Spin> spins = new LinkedHashMap<>();
        payload.spins().forEach(spin -> spins.put(spin.ship(), spin));
        sent = Map.copyOf(spins);
        sentFor = mc.level == null ? null : mc.level.dimension();
    }

    /**
     * Installed as {@link SpinFields#clientSpins}: the spins the server last sent, for the player's own level when they were sent for its
     * dimension. Null for any other level and until the server's first list for this dimension comes, when the spins are read from the
     * poses this game has seen, as before.
     */
    @Nullable
    public static Map<UUID, SpinSync.Spin> forLevel(Level level) {
        return ClientGravityFields.goesBy(level == Minecraft.getInstance().level, sentFor, level.dimension()) ? sent : null;
    }

    /**
     * One vessel in {@code /vrphoto spins}: its spin as the server sent it ({@code sentSpin}, null when none was sent) with the point it
     * turns on in the world ({@code sentCentre}, null when this game hasn't got the vessel to place it by) and its pull at the player,
     * and its spin as this game reads it from the poses it has seen ({@code posesSpin}, null when this game hasn't got the vessel) with
     * the point its pose turns on and that pull.
     */
    record Seen(UUID ship, @Nullable Vec3 sentSpin, @Nullable Vec3 sentCentre, Vec3 sentPull, @Nullable Vec3 posesSpin,
            @Nullable Vec3 posesCentre, Vec3 posesPull) {}

    /**
     * {@code /vrphoto spins}: each vessel near the player whose spin the server sent or whose poses this game sees turning, the spin
     * both ways with the point it turns on and its pull at the player, which of the two flight reads, and the spin throw flight feels,
     * in chat and the log (registered with {@code /vrphoto fields} in {@link ClientGravityFields}).
     */
    static int compare(CommandContext<CommandSourceStack> context) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) {
            return 0;
        }
        Level level = mc.level;
        Vec3 at = mc.player.position();
        double threshold = Config.SPIN_GRAVITY_THRESHOLD.get();
        Map<UUID, SpinSync.Spin> server = forLevel(level);
        Map<UUID, SubLevelAccess> loaded = new LinkedHashMap<>();
        SableCompanion.INSTANCE.getAllIntersecting(level, new BoundingBox3d(mc.player.getBoundingBox().inflate(SpinSync.NEAR + SpinSync.KEEP)))
                .forEach(access -> loaded.put(access.getUniqueId(), access));
        Set<UUID> ids = new LinkedHashSet<>(server == null ? Set.of() : server.keySet());
        int turning = 0;
        for (SubLevelAccess ship : loaded.values()) {
            if (ShipMotion.spin(level, ship).length() > threshold) {
                ids.add(ship.getUniqueId());
                turning++;
            }
        }
        List<String> lines = new ArrayList<>();
        lines.add(header(server == null ? 0 : server.size(), turning, loaded.size()));
        lines.add(server != null ? "Flight reads the server's spins." : "Flight reads the spins your game sees in the poses: no list from the server for this dimension yet.");
        for (UUID id : ids) {
            SpinSync.Spin spin = server == null ? null : server.get(id);
            SubLevelAccess ship = loaded.get(id);
            lines.add(line(new Seen(id, spin == null ? null : spin.spin(),
                    spin == null || ship == null ? null : ship.logicalPose().transformPosition(spin.centre()),
                    ship == null ? Vec3.ZERO : SpinFields.fromSent(spin, ship, at, threshold), ship == null ? null : ShipMotion.spin(level, ship),
                    ship == null ? null : SpinFields.turnsOn(ship), ship == null ? Vec3.ZERO : SpinFields.fromPoses(level, ship, at, threshold))));
        }
        lines.add("Spin throw flight feels at you: " + ClientGravityFields.pull(SpinFields.pull(level, at)));
        for (String line : lines) {
            mc.gui.getChat().addMessage(Component.literal(line));
            VoidReclaimer.LOGGER.info("[spins] {}", line);
        }
        return 1;
    }

    /** The first line of {@code /vrphoto spins}. */
    static String header(int sent, int turning, int vessels) {
        return String.format(Locale.ROOT, "Spins near you: the server sent %d; your game sees %d turning in their poses, of %d vessels within %d blocks",
                sent, turning, vessels, (int) (SpinSync.NEAR + SpinSync.KEEP));
    }

    /** One vessel's line of {@code /vrphoto spins}. */
    static String line(Seen seen) {
        String sent = seen.sentSpin() == null ? "none sent"
                : spin(seen.sentSpin()) + (seen.sentCentre() == null ? ", not placed: the vessel is not in your game" : " round " + point(seen.sentCentre()));
        String poses = seen.posesSpin() == null ? "unknown (the vessel is not in your game)"
                : spin(seen.posesSpin()) + (seen.posesCentre() == null ? "" : " round " + point(seen.posesCentre()));
        return "  vessel " + seen.ship().toString().substring(0, 8) + ": the server's " + sent + "; the poses' " + poses + "; pull at you: the server's "
                + ClientGravityFields.pull(seen.sentPull()) + ", the poses' " + ClientGravityFields.pull(seen.posesPull());
    }

    /** A spin as "1.500 rad/s about (0.00, 1.00, 0.00)", or "still". */
    static String spin(Vec3 spin) {
        double rate = spin.length();
        if (!(rate > 1.0E-6)) {
            return "still";
        }
        Vec3 axis = spin.scale(1.0 / rate);
        return String.format(Locale.ROOT, "%.3f rad/s about (%.2f, %.2f, %.2f)", rate, axis.x, axis.y, axis.z);
    }

    private static String point(Vec3 point) {
        return String.format(Locale.ROOT, "(%.1f, %.1f, %.1f)", point.x, point.y, point.z);
    }
}
