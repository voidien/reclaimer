package com.voidreclaimer.link;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.event.ShellLinkEvent;
import com.voidreclaimer.body.Bodies;
import com.voidreclaimer.body.BodyData;
import com.voidreclaimer.body.Wear;
import com.voidreclaimer.network.ShellListPayload;
import com.voidreclaimer.registry.ModTags;
import com.voidreclaimer.ship.motion.ShipHistory;
import com.voidreclaimer.ship.motion.ShipKinematics;
import com.voidreclaimer.space.hold.Hold;
import com.voidreclaimer.space.hold.Holds;
import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.SubLevel;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * A seat a body carries, from any module in {@code void_reclaimer:uplink_modules}. It is a seat in all but the block: the player's own id
 * stands for the seat, so a link from it has a signal and a charge like any other, and reaches a seat's range from where the body was left.
 * The body stays there as a mirror, as it does at a seat. Nothing in the world holds it, so the mirror is rebuilt when its chunk is loaded,
 * and never saved.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID)
public final class BodyUplink {
    private static final int CHECK_TICKS = 20;
    /**
     * Under this speed where the body stands, in blocks a second, its ship is parked and a link from it is allowed: Sable's own rest
     * line ({@link ShipKinematics#HELD_SPEED}), under which a held ship comes to rest and sleeps.
     */
    public static final double PARKED_SPEED = ShipKinematics.HELD_SPEED;
    /** By player. Lives on the server thread. */
    private static final Map<UUID, BodyHost> MIRRORS = new HashMap<>();

    private BodyUplink() {}

    /** Whether {@code body} carries a seat that works: one on a section worn right out does nothing until it is repaired. */
    public static boolean has(LivingEntity body) {
        BodyData data = Bodies.data(body);
        return data.modules().entrySet().stream().anyMatch(entry -> entry.getValue().is(ModTags.UPLINK_MODULES)
                && Wear.effect(data, entry.getKey()) > 0f);
    }

    /**
     * Whether {@code player} can leave their body from here, telling them why not when they ride something or a moving ship. A seat aboard
     * a ship rides with it and keeps the ship loaded; a body doesn't, so a body aboard stays: stepping out of a moving ship would leave the
     * body where the ship was. A parked ship is fine (the owner's answer of 2026-11-14, Running page row {@code n1113h-i046-aboard}).
     */
    private static boolean free(ServerPlayer player) {
        if (!has(player) || Links.state(player).linked()) {
            return false;
        }
        if (player.isPassenger() || onMovingShip(player)) {
            player.displayClientMessage(Component.translatable("message.void_reclaimer.uplink.aboard"), true);
            return false;
        }
        return true;
    }

    /**
     * Whether {@code player} rides a ship: a passenger (a seat, or anything else ridden), held to a ship's deck by its pull or Mag Boots
     * (i046; a hold among the world's own blocks doesn't move, so it doesn't count), or carried by Sable as it stands on one.
     */
    public static boolean aboard(ServerPlayer player) {
        Hold hold = Holds.of(player);
        return player.isPassenger() || hold != null && !Holds.WORLD.equals(hold.ship) || Sable.HELPER.getTrackingSubLevel(player) != null;
    }

    /**
     * Whether {@code player} stands aboard a ship that moves (held to its deck, or carried by Sable as it stands on one): the ship's speed
     * where the body stands, its turning included ({@link ShipHistory#pointVelocity}), is at least {@link #PARKED_SPEED}. A hold on a
     * ship that can't be found counts as moving, so a body is never left behind on a guess.
     */
    public static boolean onMovingShip(ServerPlayer player) {
        Hold hold = Holds.of(player);
        SubLevel ship = null;
        if (hold != null && !Holds.WORLD.equals(hold.ship)) {
            SubLevelContainer container = SubLevelContainer.getContainer(player.serverLevel());
            ship = container == null ? null : container.getSubLevel(hold.ship);
            if (ship == null || ship.isRemoved()) {
                return true;
            }
        }
        if (ship == null) {
            ship = Sable.HELPER.getTrackingSubLevel(player);
        }
        return ship instanceof ServerSubLevel server && ShipHistory.pointVelocity(server, player.position()).length() >= PARKED_SPEED;
    }

    /** Opens the picker for {@code player}, or tells them why not. A body with no Uplink hears nothing: the key does nothing for it. */
    public static void showPicker(ServerPlayer player) {
        if (!free(player)) {
            return;
        }
        List<ShellRow> rows = Signal.rows(player);
        if (rows.isEmpty()) {
            player.displayClientMessage(Component.translatable("message.void_reclaimer.uplink.no_shell"), true);
        } else {
            PacketDistributor.sendToPlayer(player, new ShellListPayload(Optional.empty(), rows));
        }
    }

    /** Takes {@code player} to {@code shell}, or tells them why not: false when it was refused here, before any link was asked for. */
    public static boolean connect(ServerPlayer player, UUID shell) {
        if (!free(player)) {
            return false;
        }
        Links.requestLink(player, shell, player.getUUID(), result -> {
            if (result != Links.Result.LINKED) {
                player.displayClientMessage(Component.translatable("message.void_reclaimer.uplink.failed", result.text()), true);
            }
        });
        return true;
    }

    @SubscribeEvent
    static void onServerTick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        if (server.getTickCount() % CHECK_TICKS == 0) {
            for (ServerPlayer player : server.getPlayerList().getPlayers()) {
                keepMirror(player);
            }
            MIRRORS.keySet().removeIf(id -> {
                boolean offline = server.getPlayerList().getPlayer(id) == null;
                if (offline) {
                    MIRRORS.get(id).discard();
                }
                return offline;
            });
        }
    }

    private static void keepMirror(ServerPlayer player) {
        UUID id = player.getUUID();
        Optional<LinkState.Link> link = Links.state(player).link().filter(found -> found.seat().filter(id::equals).isPresent());
        BodyHost mirror = MIRRORS.get(id);
        ServerLevel level = link.map(found -> player.server.getLevel(found.from().dimension())).orElse(null);
        if (link.isEmpty() || level == null) {
            drop(id);
        } else if ((mirror == null || mirror.isRemoved()) && level.hasChunkAt(BlockPos.containing(link.get().from().position()))) {
            LinkState.Place at = link.get().from();
            BodySnapshot.load(link.get().home(), level.registryAccess()).ifPresent(home -> {
                BodyHost made = BodyHost.spawn(level, at.position(), HostRole.MIRROR, home.body(), id);
                made.setYRot(at.yaw());
                made.setXRot(at.pitch());
                made.setYBodyRot(at.yaw());
                MIRRORS.put(id, made);
            });
        }
    }

    private static void drop(UUID player) {
        BodyHost mirror = MIRRORS.remove(player);
        if (mirror != null) {
            mirror.discard();
        }
    }

    /** At once: the body is about to stand where its mirror does. */
    @SubscribeEvent
    static void onLinkEnded(ShellLinkEvent.Ended event) {
        drop(event.getPlayer().getUUID());
    }

    @SubscribeEvent
    static void onServerStopped(ServerStoppedEvent event) {
        MIRRORS.clear();
    }
}
