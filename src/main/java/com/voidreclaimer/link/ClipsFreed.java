package com.voidreclaimer.link;

import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.tether.TetherData;
import java.util.List;
import net.minecraft.core.GlobalPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;

/**
 * A tether anchor gone ({@code Tether.onAnchorRemoved}) frees the bodies nobody is in that were clipped to it as well as the players: every
 * loaded body host that keeps a tether (a parked shell) and every docked frame's own tether that a player online keeps for its undock
 * ({@link LinkState.Dock#frameTether}). Each forgets the anchor as its recall point too, as a player does. Before this a stale clip waited
 * in them until the body was worn again and the anchor's chunk was loaded, or a recall found the anchor gone (the owner's answer of
 * 2026-11-28, {@code n1128p-anchor-removed-offline}). A body in a chunk that is not loaded, and the saved copies of one (an outbox, the
 * main body's tag while linked, {@link LinkState.Link#home}), keep theirs as before: the player's check drops it once worn near the
 * anchor's place (known issue {@code anchor-removed-saved-copies}). A drone body keeps no tether. Moving an anchor (a ship assembled
 * around it, a piston, a contraption) removes it as breaking does.
 */
public final class ClipsFreed {
    private ClipsFreed() {}

    /** Frees what is clipped to {@code anchor}, as above; how many bodies and frames it freed. */
    public static int anchorRemoved(MinecraftServer server, GlobalPos anchor) {
        int freed = 0;
        for (ServerLevel level : server.getAllLevels()) {
            for (Entity entity : level.getAllEntities()) {
                if (entity instanceof BodyHost host && host.getData(ModAttachments.TETHER).isAnchoredAt(anchor)) {
                    host.setData(ModAttachments.TETHER, freed(host.getData(ModAttachments.TETHER)));
                    freed++;
                }
            }
        }
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            LinkState state = Links.state(player);
            if (state.docks().stream().noneMatch(dock -> dock.frameTether().isAnchoredAt(anchor))) {
                continue;
            }
            List<LinkState.Dock> docks = state.docks().stream().map(dock -> dock.frameTether().isAnchoredAt(anchor)
                    ? dock.withFrameTether(freed(dock.frameTether())) : dock).toList();
            freed += (int) state.docks().stream().filter(dock -> dock.frameTether().isAnchoredAt(anchor)).count();
            player.setData(ModAttachments.LINK, state.withDocks(docks));
        }
        return freed;
    }

    /** No clip and no recall point, the recall's cooldown kept: as a player's tether is freed. */
    static TetherData freed(TetherData tether) {
        return TetherData.NONE.withTeleportReadyAt(tether.teleportReadyAt());
    }
}
