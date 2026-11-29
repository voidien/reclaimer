package com.voidreclaimer.debug;

import com.voidreclaimer.link.BodyHost;
import com.voidreclaimer.link.LinkState;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.tether.TetherData;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.RegistryOps;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;

/**
 * {@code /void_reclaimer tether who <pos>}: read-only, everything seen that keeps the tether anchor at one place as its recall point,
 * clipped or not: each player online (the body they wear now), the frames docked into their body ({@link LinkState.Dock#frameTether}),
 * the saved copies their link holds (the main body's tag while linked, {@link LinkState.Link#home}, and each outbox's body), and every
 * loaded body host. A body in a chunk that is not loaded and a player offline are not seen, and the readout says so. Built for the
 * anchor-removed work (the owner's answer n1128p-anchor-removed-offline): before it, which bodies a broken anchor should free could be
 * read only in a test or the player file. It reads attachments with {@code getExistingDataOrNull}, so it stores no default, and loads no chunk.
 */
public final class TetherWho {
    private TetherWho() {
    }

    /** One body or saved copy that keeps a tether, named as the readout shows it. */
    public record Holder(String who, TetherData tether) {
    }

    /**
     * The lines for {@code tether who} at {@code anchor}, at game time {@code now}; {@code block} says what stands at the place (its id,
     * or why it can't be looked at). Only the holders that keep this anchor are listed.
     */
    public static List<String> lines(GlobalPos anchor, String block, List<Holder> holders, long now) {
        List<String> lines = new ArrayList<>();
        BlockPos pos = anchor.pos();
        lines.add("At " + pos.getX() + " " + pos.getY() + " " + pos.getZ() + " in " + anchor.dimension().location() + ": " + block);
        List<Holder> here = holders.stream().filter(holder -> holder.tether().isAnchoredAt(anchor)).toList();
        if (here.isEmpty()) {
            lines.add("Nothing seen keeps it as a recall point");
        } else {
            long clipped = here.stream().filter(holder -> holder.tether().clipped()).count();
            lines.add(here.size() + " seen keep it as a recall point, " + clipped + " of them clipped:");
            for (Holder holder : here) {
                lines.add("  " + holder.who() + ": " + DocksReadout.tether(holder.tether(), now));
            }
        }
        lines.add("Not seen: players offline, and bodies in chunks not loaded");
        return lines;
    }

    /** The lines for {@code tether who} at {@code anchor}, from what the server holds now. */
    public static List<String> lines(MinecraftServer server, GlobalPos anchor) {
        RegistryOps<Tag> ops = server.registryAccess().createSerializationContext(NbtOps.INSTANCE);
        List<Holder> holders = new ArrayList<>();
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            String name = player.getGameProfile().getName();
            TetherData own = player.getExistingDataOrNull(ModAttachments.TETHER);
            if (own != null) {
                holders.add(new Holder(name + " (the body worn now)", own));
            }
            LinkState state = player.getExistingDataOrNull(ModAttachments.LINK);
            if (state == null) {
                continue;
            }
            state.link().flatMap(link -> saved(link.home(), ops)).ifPresent(tether -> holders.add(new Holder(name + "'s main body, saved while linked", tether)));
            for (LinkState.Outbox outbox : state.outboxes()) {
                saved(outbox.body(), ops).ifPresent(tether -> holders.add(new Holder(name + "'s outbox copy of shell " + brief(outbox.shell()), tether)));
            }
            for (LinkState.Dock dock : state.docks()) {
                holders.add(new Holder(name + "'s docked frame " + brief(dock.frame()) + " (kept for its undock)", dock.frameTether()));
            }
        }
        for (ServerLevel level : server.getAllLevels()) {
            for (Entity entity : level.getAllEntities()) {
                if (entity instanceof BodyHost host) {
                    TetherData tether = host.getExistingDataOrNull(ModAttachments.TETHER);
                    if (tether != null) {
                        BlockPos at = host.blockPosition();
                        holders.add(new Holder(host.role().name().toLowerCase(java.util.Locale.ROOT) + " " + brief(host.getUUID()) + " at " + at.getX() + " "
                                + at.getY() + " " + at.getZ() + " in " + level.dimension().location(), tether));
                    }
                }
            }
        }
        return lines(anchor, block(server, anchor), holders, server.overworld().getGameTime());
    }

    /** What stands at the anchor's place: its block id, or why it can't be looked at without loading a chunk. */
    private static String block(MinecraftServer server, GlobalPos anchor) {
        ServerLevel level = server.getLevel(anchor.dimension());
        if (level == null) {
            return "no such level";
        }
        if (!level.isLoaded(anchor.pos())) {
            return "its chunk is not loaded";
        }
        return "the block there is " + BuiltInRegistries.BLOCK.getKey(level.getBlockState(anchor.pos()).getBlock());
    }

    /** The tether a saved body's tag keeps, as {@code BodySnapshot.save} wrote it; empty when it keeps none or it can't be read. */
    static Optional<TetherData> saved(CompoundTag body, RegistryOps<Tag> ops) {
        Tag tether = body.get("tether");
        return tether == null ? Optional.empty() : TetherData.CODEC.parse(ops, tether).result();
    }

    private static String brief(UUID id) {
        return id.toString().substring(0, 8);
    }
}
