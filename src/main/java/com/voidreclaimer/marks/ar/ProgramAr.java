package com.voidreclaimer.marks.ar;

import com.voidreclaimer.api.display.DisplayTarget;
import com.voidreclaimer.marks.display.Displays;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.body.HudLinks;
import com.voidreclaimer.compat.cc.ComputerBoots;
import com.voidreclaimer.marks.ProgramHud;
import com.voidreclaimer.marks.ProgramRate;
import com.voidreclaimer.marks.display.DisplayChange;
import com.voidreclaimer.network.DisplayScenePayload;
import com.voidreclaimer.network.PlayerCache;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.Supplier;
import javax.annotation.Nullable;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.joml.Quaterniond;
import org.joml.Vector3d;

/**
 * What computers draw in the world for their players through the HUD Link Mk II, the {@code world} display (docs/design/ui.md, "Display
 * scene API"; the {@code ar-api} and {@code display-core} PRs), on the server: CC's global {@code display} ({@code compat/cc/DisplayApi})
 * reaches it through {@link WorldDisplay} on the server thread, and GameTests call the same. Layers are the model's groups.
 *
 * <p><b>Reach</b> is the HUD panels' ({@link ProgramHud#reach}): a computer draws only for the player it counts as, only while that player
 * is on the server, and only while their core carries a Link in {@code #void_reclaimer:ar_links} ({@link HudLinks#drawsAr}); otherwise a call
 * is refused with {@link ProgramHud#NO_PLAYER}, {@link ProgramHud#PLAYER_OFFLINE} or {@link #NO_MK2}. Only that player sees it.
 *
 * <p><b>Scenes</b> ({@link ArScene}): one a computer, a player each ({@link PlayerCache}), never saved. Each change is sent to the player
 * alone as it is made ({@link DisplayScenePayload}, one {@link DisplayChange}), never the whole scene. A computer's scene goes when the computer stops,
 * reboots, unloads or breaks (its boot count moves, {@link ComputerBoots}, looked at every tick), when it no longer counts as the player's
 * (once a second), when the Mk II leaves the core (every tick: everything the player's computers draw goes) and when the player leaves.
 *
 * <p>Every change but {@code clear} counts toward the computer's rate ({@link ProgramRate}, {@code cc.arRate} a second), refused ones too, as
 * the {@code "hud"} display counts them; reads do not.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID)
public final class ProgramAr {
    /** The player's core carries no Link in {@code #void_reclaimer:ar_links}. */
    public static final String NO_MK2 = "no_mk2";
    /** A group in a vessel's frame that names no vessel, from a computer on none. */
    public static final String NO_VESSEL = "no_vessel";
    /** How often the scenes' computers are checked to still be their player's, in ticks. */
    private static final int PLACER_CHECK = 20;

    /** One computer's scene, with the boot it was drawn in: a scene from an earlier boot is gone. */
    private record Held(long boot, ArScene scene) {}

    /** Each player's computers' scenes, by computer id in the order first drawn; forgotten as the player leaves and when the server stops. */
    private static final PlayerCache<Map<Integer, Held>> SCENES = PlayerCache.create("program ar scenes");
    private static final ProgramRate RATE = new ProgramRate();

    private ProgramAr() {}

    /** The player computer {@code id} draws for, or why none: {@link ProgramHud#NO_PLAYER}, {@link ProgramHud#PLAYER_OFFLINE} or {@link #NO_MK2}. */
    public static ProgramHud.Read<ServerPlayer> reach(MinecraftServer server, int id) {
        Optional<UUID> who = ProgramHud.placers.apply(server, id);
        if (who.isEmpty()) {
            return new ProgramHud.Read<>(null, ProgramHud.NO_PLAYER);
        }
        ServerPlayer player = server.getPlayerList().getPlayer(who.get());
        if (player == null) {
            return new ProgramHud.Read<>(null, ProgramHud.PLAYER_OFFLINE);
        }
        return HudLinks.drawsAr(player) ? new ProgramHud.Read<>(player, null) : new ProgramHud.Read<>(null, NO_MK2);
    }

    /**
     * {@link ArEdits#setGroup}: makes the layer {@code name} or changes it; {@code ownVessel} the computer's vessel's id, or null. Null
     * {@code options} are a table that was not read, refused {@code why} once the call has reached its player and passed the rate.
     */
    public static ProgramHud.Result setGroup(MinecraftServer server, ProgramHud.Caller caller, String name, @Nullable ArGroup.Options options,
            String why, Supplier<String> ownVessel) {
        return setGroup(server, caller, name, options, ArRebind.Keep.NONE, why, ownVessel);
    }

    /**
     * {@link #setGroup(MinecraftServer, ProgramHud.Caller, String, ArGroup.Options, String, Supplier)}, keeping what {@code keep} keeps
     * across a frame change ({@link ArEdits#setGroup(ArScene, int, String, ArGroup.Options, ArRebind.Keep, String, Supplier,
     * ArRebind.Frames, ArLimits, Consumer)}), from where the player's body, head and the vessels are now ({@link #frames}).
     */
    public static ProgramHud.Result setGroup(MinecraftServer server, ProgramHud.Caller caller, String name, @Nullable ArGroup.Options options,
            ArRebind.Keep keep, String why, Supplier<String> ownVessel) {
        return draw(server, caller, (player, scene) -> ArEdits.setGroup(scene, caller.id(), name, options, keep, why, ownVessel, frames(player),
                ArLimits.current(), change -> send(player, change)));
    }

    /**
     * Each frame's pose now for {@code player}, as the renderer draws them ({@link ArRebind}): the feet and the body's yaw, the eyes and the
     * look, a vessel's block coordinates through its pose in the player's level (null for a vessel not there, or an id that is no UUID).
     */
    public static ArRebind.Frames frames(ServerPlayer player) {
        return group -> switch (group.frame()) {
            case WORLD -> ArRebind.Pose.WORLD;
            case PLAYER -> group.anchor() == ArGroup.Anchor.HEAD
                    ? ArRebind.head(player.getX(), player.getEyeY(), player.getZ(), player.getYRot(), player.getXRot())
                    : ArRebind.body(player.getX(), player.getY(), player.getZ(), player.yBodyRot);
            case VESSEL -> vesselPose(player.serverLevel(), group.vessel());
        };
    }

    private static @Nullable ArRebind.Pose vesselPose(ServerLevel level, @Nullable String id) {
        UUID uuid;
        try {
            uuid = id == null ? null : UUID.fromString(id);
        } catch (IllegalArgumentException notOne) {
            return null;
        }
        SubLevelContainer container = uuid == null ? null : SubLevelContainer.getContainer(level);
        if (container == null || !(container.getSubLevel(uuid) instanceof ServerSubLevel ship) || ship.isRemoved()) {
            return null;
        }
        Vector3d origin = ship.logicalPose().transformPosition(new Vector3d());
        return new ArRebind.Pose(origin, new Quaterniond(ship.logicalPose().orientation()));
    }

    /** {@link #setGroup} with options that were read. */
    public static ProgramHud.Result setGroup(MinecraftServer server, ProgramHud.Caller caller, String name, ArGroup.Options options,
            Supplier<String> ownVessel) {
        return setGroup(server, caller, name, options, ArScene.BAD_GROUP, ownVessel);
    }

    /** {@link ArEdits#removeGroup}: takes the group {@code name} away with its shapes. */
    public static ProgramHud.Result removeGroup(MinecraftServer server, ProgramHud.Caller caller, String name) {
        return draw(server, caller, (player, scene) -> ArEdits.removeGroup(scene, caller.id(), name, change -> send(player, change)));
    }

    /** {@link ArEdits#add}: puts {@code shape} as {@code name} in the layer {@code group}; a null shape is a table not read, refused {@code why}. */
    public static ProgramHud.Result add(MinecraftServer server, ProgramHud.Caller caller, String group, String name, @Nullable ArShape shape,
            String why) {
        return draw(server, caller, (player, scene) ->
                ArEdits.add(scene, caller.id(), group, name, shape, why, ArLimits.current(), change -> send(player, change)));
    }

    /** {@link #add} with a shape that was read. */
    public static ProgramHud.Result add(MinecraftServer server, ProgramHud.Caller caller, String group, String name, ArShape shape) {
        return add(server, caller, group, name, shape, ArScene.BAD_SHAPE);
    }

    /**
     * {@link ArEdits#addAll}: puts every one of {@code objects} in the layer {@code group} as one change toward the rate, refused whole, its
     * changes sent together in one bundle. Null when done, or the refusal: the first refused object's with its id, or the call's.
     */
    public static @Nullable DisplayTarget.Refusal addAll(MinecraftServer server, ProgramHud.Caller caller, String group,
            List<ArEdits.Entry> objects) {
        DisplayTarget.Refusal[] refused = {null};
        ProgramHud.Result result = draw(server, caller, (player, scene) -> {
            List<DisplayChange> changes = new ArrayList<>();
            refused[0] = ArEdits.addAll(scene, caller.id(), group, objects, ArLimits.current(), changes::add);
            if (!changes.isEmpty()) {
                PacketDistributor.sendToPlayer(player, new DisplayScenePayload(changes.getFirst()), changes.stream().skip(1)
                        .map(DisplayScenePayload::new).toArray(DisplayScenePayload[]::new));
            }
            return refused[0] == null ? null : refused[0].why();
        });
        return result.done() ? null : refused[0] != null ? refused[0] : new DisplayTarget.Refusal(result.why(), null);
    }

    /** {@link ArEdits#remove}: takes the shape {@code name} out of the group {@code group}. */
    public static ProgramHud.Result remove(MinecraftServer server, ProgramHud.Caller caller, String group, String name) {
        return draw(server, caller, (player, scene) -> ArEdits.remove(scene, caller.id(), group, name, change -> send(player, change)));
    }

    /** Takes everything the computer draws away. Not counted toward the rate: a program can always tidy up. */
    public static ProgramHud.Result clear(MinecraftServer server, ProgramHud.Caller caller) {
        if (!ComputerBoots.sameBoot(caller.id(), caller.boot())) {
            return new ProgramHud.Result(false, ProgramHud.STOPPED);
        }
        ProgramHud.Read<ServerPlayer> reach = reach(server, caller.id());
        if (reach.value() == null) {
            return new ProgramHud.Result(false, reach.why());
        }
        Map<Integer, Held> computers = SCENES.get(reach.value().getUUID());
        Held held = computers == null ? null : computers.remove(caller.id());
        if (held != null) {
            send(reach.value(), new DisplayChange.Clear(Displays.WORLD_ID, caller.id()));
            if (computers.isEmpty()) {
                SCENES.remove(reach.value().getUUID());
            }
        }
        return ProgramHud.Result.DONE;
    }

    private interface Draw {
        @Nullable String apply(ServerPlayer player, ArScene scene);
    }

    private static ProgramHud.Result draw(MinecraftServer server, ProgramHud.Caller caller, Draw draw) {
        if (!ComputerBoots.sameBoot(caller.id(), caller.boot())) {
            return new ProgramHud.Result(false, ProgramHud.STOPPED);
        }
        ProgramHud.Read<ServerPlayer> reach = reach(server, caller.id());
        if (reach.value() == null) {
            return new ProgramHud.Result(false, reach.why());
        }
        if (!RATE.allow(caller.id(), server.getTickCount(), ArLimits.current().rate())) {
            return new ProgramHud.Result(false, ProgramHud.TOO_FAST);
        }
        ServerPlayer player = reach.value();
        Map<Integer, Held> computers = SCENES.get(player.getUUID());
        if (computers == null) {
            computers = new LinkedHashMap<>();
            SCENES.put(player.getUUID(), computers);
        }
        Held held = computers.get(caller.id());
        if (held != null && held.boot() != caller.boot()) {
            // Drawn in an earlier boot that this tick's sweep has not reached yet: it goes before the new boot draws.
            computers.remove(caller.id());
            send(player, new DisplayChange.Clear(Displays.WORLD_ID, caller.id()));
            held = null;
        }
        if (held == null) {
            held = new Held(caller.boot(), new ArScene());
            computers.put(caller.id(), held);
        }
        String refusal = draw.apply(player, held.scene());
        if (held.scene().isEmpty()) {
            computers.remove(caller.id());
            if (computers.isEmpty()) {
                SCENES.remove(player.getUUID());
            }
        }
        return refusal == null ? ProgramHud.Result.DONE : new ProgramHud.Result(false, refusal);
    }

    private static void send(ServerPlayer player, DisplayChange change) {
        PacketDistributor.sendToPlayer(player, new DisplayScenePayload(change));
    }

    /** A copy of what computer {@code computer} draws for {@code player} now, or null for nothing: for a test and a readout. */
    public static @Nullable ArScene scene(UUID player, int computer) {
        Map<Integer, Held> computers = SCENES.get(player);
        Held held = computers == null ? null : computers.get(computer);
        return held == null ? null : held.scene().copy();
    }

    /**
     * What computer {@code computer} draws for {@code player} now, the live scene and not a copy, or null for nothing. Every change to
     * the scenes runs on the server thread (the {@code display} API's drawing calls are main-thread calls), so read it there, change
     * nothing in it and keep no reference past the call: {@link com.voidreclaimer.marks.display.DisplayPoints} checks a look or a click
     * against it without copying up to the whole scene's limit for each payload (review nit 8).
     */
    public static @Nullable ArScene sceneView(UUID player, int computer) {
        Map<Integer, Held> computers = SCENES.get(player);
        Held held = computers == null ? null : computers.get(computer);
        return held == null ? null : held.scene();
    }

    /** The computers that draw something for {@code player} now. */
    public static java.util.Set<Integer> computers(UUID player) {
        Map<Integer, Held> computers = SCENES.get(player);
        return computers == null ? java.util.Set.of() : java.util.Set.copyOf(computers.keySet());
    }

    @SubscribeEvent
    static void onTick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        boolean placerCheck = server.getTickCount() % PLACER_CHECK == 0;
        for (UUID id : SCENES.players()) {
            ServerPlayer player = server.getPlayerList().getPlayer(id);
            Map<Integer, Held> computers = SCENES.get(id);
            if (player == null) {
                SCENES.remove(id);
                continue;
            }
            if (!HudLinks.drawsAr(player)) {
                SCENES.remove(id);
                send(player, new DisplayChange.ClearAll(Displays.WORLD_ID));
                continue;
            }
            computers.entrySet().removeIf(entry -> {
                int computer = entry.getKey();
                boolean gone = !ComputerBoots.sameBoot(computer, entry.getValue().boot())
                        || placerCheck && !ProgramHud.placers.apply(server, computer).equals(Optional.of(id));
                if (gone) {
                    send(player, new DisplayChange.Clear(Displays.WORLD_ID, computer));
                }
                return gone;
            });
            if (computers.isEmpty()) {
                SCENES.remove(id);
            }
        }
        if (placerCheck) {
            RATE.forgetIdle(server.getTickCount());
        }
    }

    @SubscribeEvent
    static void onServerStopped(ServerStoppedEvent event) {
        RATE.clear();
    }
}
