package com.voidreclaimer.link;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.event.ShellLinkEvent;
import com.voidreclaimer.body.Bodies;
import com.voidreclaimer.body.BodyData;
import com.voidreclaimer.body.Wear;
import com.voidreclaimer.network.ShellListPayload;
import com.voidreclaimer.registry.ModTags;
import com.voidreclaimer.space.hold.Hold;
import com.voidreclaimer.space.hold.Holds;
import dev.ryanhcode.sable.Sable;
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
    /** By player. Lives on the server thread. */
    private static final Map<UUID, BodyHost> MIRRORS = new HashMap<>();

    private BodyUplink() {}

    /** Whether {@code body} carries a seat that works: one on a section worn right out does nothing until it is repaired. */
    public static boolean has(LivingEntity body) {
        BodyData data = Bodies.data(body);
        return data.modules().entrySet().stream().anyMatch(entry -> entry.getValue().is(ModTags.UPLINK_MODULES)
                && Wear.efficiency(Wear.condition(data.section(entry.getKey().socket()))) > 0f);
    }

    /**
     * Whether {@code player} can leave their body from here, telling them why not when they are aboard a ship. A seat aboard a ship rides
     * with it and keeps the ship loaded; a body doesn't, so a body aboard stays: stepping out of a moving ship would leave the body where
     * the ship was.
     */
    private static boolean free(ServerPlayer player) {
        if (!has(player) || Links.state(player).linked()) {
            return false;
        }
        if (aboard(player)) {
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

    /** Takes {@code player} to {@code shell}, or tells them why not. */
    public static void connect(ServerPlayer player, UUID shell) {
        if (!free(player)) {
            return;
        }
        Links.requestLink(player, shell, player.getUUID(), result -> {
            if (result != Links.Result.LINKED) {
                player.displayClientMessage(Component.translatable("message.void_reclaimer.uplink.failed", result.text()), true);
            }
        });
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
