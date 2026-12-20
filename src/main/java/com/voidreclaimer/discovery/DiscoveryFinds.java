package com.voidreclaimer.discovery;

import com.mojang.serialization.Codec;
import com.voidreclaimer.api.discovery.Discovery;
import com.voidreclaimer.api.discovery.DiscoveryRun;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.registry.ModCodecs;
import com.voidreclaimer.registry.ModRegistries;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/**
 * The kinds of discovery a player has found ({@link ModAttachments#DISCOVERY_FINDS}): the ids of {@code void_reclaimer:discovery_type}s,
 * in the order found. A player finds one by being within {@link #RANGE} blocks of a run of it while it is under way (where the run is now,
 * {@code DiscoveryType.Settings.where}), and past its entry's milestone. Saved and kept on death; an id no mod registers any more is kept,
 * as saved. The milestone criterion {@code discovered} reads it, so Codex pages gate on what a player has found.
 *
 * @param types the discovery types found, each once
 */
public record DiscoveryFinds(List<ResourceLocation> types) {
    public static final DiscoveryFinds NONE = new DiscoveryFinds(List.of());
    public static final Codec<DiscoveryFinds> CODEC = ModCodecs.eachOnItsOwn(ModCodecs.ID, "found discovery").xmap(DiscoveryFinds::new, DiscoveryFinds::types);

    /** How near a run a player must come to find it, in blocks. */
    public static final double RANGE = 256.0;

    public DiscoveryFinds {
        types = List.copyOf(types);
    }

    public boolean has(ResourceLocation type) {
        return types.contains(type);
    }

    /** These finds with {@code type} added at the end; the same record if it is there already. */
    public DiscoveryFinds with(ResourceLocation type) {
        if (has(type)) {
            return this;
        }
        List<ResourceLocation> list = new ArrayList<>(types);
        list.add(type);
        return new DiscoveryFinds(list);
    }

    /** Whether a player at {@code player} is near enough a run now at {@code where} to find it. */
    public static boolean near(Vec3 player, Vec3 where) {
        return player.distanceToSqr(where) <= RANGE * RANGE;
    }

    /**
     * Records {@code run}'s type for every player in {@code level} who may see its entry and is near where it is now. Only records: the
     * periodic milestone check grants what it opens, as it does for a dimension set foot in.
     */
    public static void note(ServerLevel level, DiscoveryRun run, Discovery entry) {
        ResourceLocation type = ModRegistries.DISCOVERY_TYPES.getKey(entry.settings().type());
        if (type == null) {
            return;
        }
        Vec3 where = entry.settings().where(level, run, entry);
        for (ServerPlayer player : DiscoveryTicker.eligible(level, entry)) {
            if (near(player.position(), where)) {
                DiscoveryFinds finds = player.getData(ModAttachments.DISCOVERY_FINDS);
                DiscoveryFinds now = finds.with(type);
                if (now != finds) {
                    player.setData(ModAttachments.DISCOVERY_FINDS, now);
                }
            }
        }
    }
}
