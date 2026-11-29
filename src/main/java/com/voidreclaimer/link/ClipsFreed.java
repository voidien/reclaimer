package com.voidreclaimer.link;

import com.mojang.serialization.DynamicOps;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.tether.TetherData;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.GlobalPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.RegistryOps;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;

/**
 * A tether anchor gone ({@code Tether.onAnchorRemoved}) frees the bodies nobody is in that were clipped to it as well as the players: every
 * loaded body host that keeps a tether (a parked shell), every docked frame's own tether that a player online keeps for its undock
 * ({@link LinkState.Dock#frameTether}), and the saved copies of a body a player online's link holds: the main body's tag while linked
 * ({@link LinkState.Link#home}) and each outbox's body. Each forgets the anchor as its recall point too, as a player does. Before this a
 * stale clip waited in them until the body was worn again and the anchor's chunk was loaded, or a recall found the anchor gone (the owner's
 * answer of 2026-11-28, {@code n1128p-anchor-removed-offline}). In a saved copy only the {@code tether} key is written again, and only when
 * it reads as clipped or anchored to that anchor: the rest of the tag stays as saved, what no mod can read in it too (link/CLAUDE.md). A
 * body in a chunk that is not loaded, and a player offline, keep theirs as before: the player's check drops it once worn near the anchor's
 * place (known issue {@code anchor-removed-saved-copies}). A drone body keeps no tether. Moving an anchor (a ship assembled around it, a
 * piston, a contraption) removes it as breaking does.
 */
public final class ClipsFreed {
    private ClipsFreed() {}

    /** Frees what is clipped to {@code anchor}, as above; how many bodies, frames and saved copies it freed. */
    public static int anchorRemoved(MinecraftServer server, GlobalPos anchor) {
        int freed = 0;
        for (ServerLevel level : server.getAllLevels()) {
            for (Entity entity : level.getAllEntities()) {
                // getExistingDataOrNull: asking every host by getData would store a default tether on each one that keeps none.
                TetherData tether = entity instanceof BodyHost host ? host.getExistingDataOrNull(ModAttachments.TETHER) : null;
                if (tether != null && tether.isAnchoredAt(anchor)) {
                    entity.setData(ModAttachments.TETHER, freed(tether));
                    freed++;
                }
            }
        }
        // As BodySnapshot.save writes a body's tag: through the registries.
        DynamicOps<Tag> ops = RegistryOps.create(NbtOps.INSTANCE, server.registryAccess());
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            Freed in = freedIn(Links.state(player), anchor, ops);
            if (in.count() > 0) {
                player.setData(ModAttachments.LINK, in.state());
                freed += in.count();
            }
        }
        return freed;
    }

    /** A link state with what was clipped to an anchor freed, and how many docks and saved copies that was. */
    record Freed(LinkState state, int count) {
    }

    /**
     * {@code state} with every dock's frame tether, the main body's tag while linked and each outbox's body that keeps {@code anchor}
     * freed, the rest as it is (the same object when nothing keeps it). A saved tag is read and written by {@code ops}, as
     * {@code BodySnapshot.save} writes it.
     */
    static Freed freedIn(LinkState state, GlobalPos anchor, DynamicOps<Tag> ops) {
        int count = 0;
        LinkState next = state;
        if (state.docks().stream().anyMatch(dock -> dock.frameTether().isAnchoredAt(anchor))) {
            List<LinkState.Dock> docks = new ArrayList<>();
            for (LinkState.Dock dock : state.docks()) {
                if (dock.frameTether().isAnchoredAt(anchor)) {
                    docks.add(dock.withFrameTether(freed(dock.frameTether())));
                    count++;
                } else {
                    docks.add(dock);
                }
            }
            next = next.withDocks(docks);
        }
        if (state.link().isPresent()) {
            Optional<CompoundTag> home = freedTag(state.link().get().home(), anchor, ops);
            if (home.isPresent()) {
                next = next.withLink(state.link().get().withHome(home.get()));
                count++;
            }
        }
        List<LinkState.Outbox> outboxes = new ArrayList<>();
        boolean changed = false;
        for (LinkState.Outbox outbox : state.outboxes()) {
            Optional<CompoundTag> body = freedTag(outbox.body(), anchor, ops);
            outboxes.add(body.map(outbox::withBody).orElse(outbox));
            if (body.isPresent()) {
                changed = true;
                count++;
            }
        }
        if (changed) {
            next = next.withOutboxes(outboxes);
        }
        return new Freed(next, count);
    }

    /**
     * A copy of a saved body's tag with its {@code tether} key freed, or empty when it keeps no tether, keeps one it can't read, or keeps
     * another anchor: only that key is written again, by {@code ops} as {@code BodySnapshot.save} writes it. A freed tether that can't be
     * written leaves the tag as it was: this runs as the anchor's block is removed, which must not throw.
     */
    static Optional<CompoundTag> freedTag(CompoundTag body, GlobalPos anchor, DynamicOps<Tag> ops) {
        Tag saved = body.get("tether");
        if (saved == null) {
            return Optional.empty();
        }
        Optional<TetherData> tether = TetherData.CODEC.parse(ops, saved).result();
        if (tether.isEmpty() || !tether.get().isAnchoredAt(anchor)) {
            return Optional.empty();
        }
        Optional<Tag> written = TetherData.CODEC.encodeStart(ops, freed(tether.get())).result();
        if (written.isEmpty()) {
            return Optional.empty();
        }
        CompoundTag copy = body.copy();
        copy.put("tether", written.get());
        return Optional.of(copy);
    }

    /** No clip and no recall point, the recall's cooldown kept: as a player's tether is freed. */
    static TetherData freed(TetherData tether) {
        return TetherData.NONE.withTeleportReadyAt(tether.teleportReadyAt());
    }
}
