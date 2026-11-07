package com.voidreclaimer.relic;

import com.voidreclaimer.Config;
import com.voidreclaimer.api.event.RelicLogDecodedEvent;
import com.voidreclaimer.api.milestone.Milestone;
import com.voidreclaimer.earth.RuinedEarth;
import com.voidreclaimer.monolith.MonolithBlockEntity;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.registry.ModDataComponents;
import com.voidreclaimer.registry.ModTags;
import com.voidreclaimer.replicator.MilestoneCriteria;
import com.voidreclaimer.replicator.Milestones;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import javax.annotation.Nullable;
import net.minecraft.core.RegistryAccess;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.NeoForge;

/**
 * Decoding what comes out of a wreck, at any raised and lit Monolith. A log is a milestone with a {@code log_decoded} criterion, so it reaches the
 * Codex's Journal and its toast like any other, and a pack adds one with a data file. The clock is the world's, so a decode finishes even if you left.
 */
public final class Archives {
    private static final int TICKS_PER_SECOND = 20;

    /** What a Monolith's archive slot is doing, for its screen. */
    public enum State { IDLE, DECODING, NEEDS_SHARDS, NOTHING_NEW, DARK }

    /** A log, in the order it comes. */
    public record Log(ResourceKey<Milestone> key, ResourceLocation kind, int order) {}

    private Archives() {}

    /** The world's archive, kept on Earth, where the Monoliths stand. */
    public static Archive of(MinecraftServer server) {
        ServerLevel earth = server.getLevel(RuinedEarth.DIMENSION);
        return earth == null ? Archive.EMPTY : earth.getData(ModAttachments.ARCHIVE);
    }

    public static List<Log> logs(RegistryAccess access) {
        return Milestones.all(access).stream()
                .filter(entry -> entry.milestone().criterion() instanceof MilestoneCriteria.LogDecoded)
                .map(entry -> {
                    MilestoneCriteria.LogDecoded log = (MilestoneCriteria.LogDecoded) entry.milestone().criterion();
                    return new Log(entry.key(), log.kind(), log.order());
                })
                .sorted(Comparator.comparing((Log log) -> log.kind().toString()).thenComparingInt(Log::order)).toList();
    }

    /** The log that comes next of {@code kind}, if any is left. */
    public static Optional<Log> next(RegistryAccess access, Archive archive, ResourceLocation kind) {
        return logs(access).stream().filter(log -> log.kind().equals(kind) && log.order() > archive.count(kind)).findFirst();
    }

    /** Whether every log there is has been decoded. */
    public static boolean complete(RegistryAccess access, Archive archive) {
        List<Log> logs = logs(access);
        return !logs.isEmpty() && logs.stream().allMatch(log -> archive.count(log.kind()) >= log.order());
    }

    /** How many of {@code stack} make one log. */
    public static int cost(ItemStack stack) {
        return stack.is(ModTags.DATA_SHARDS) ? Config.RELIC_SHARDS_A_LOG.get() : 1;
    }

    @Nullable
    private static ResourceLocation kindOf(ItemStack stack) {
        return stack.get(ModDataComponents.RELIC_KIND.get());
    }

    public static State state(ServerLevel level, MonolithBlockEntity monolith) {
        ItemStack held = monolith.archive().getStackInSlot(0);
        ResourceLocation kind = kindOf(held);
        if (kind == null) {
            return State.IDLE;
        }
        if (next(level.registryAccess(), of(level.getServer()), kind).isEmpty()) {
            return State.NOTHING_NEW;
        }
        if (held.getCount() < cost(held)) {
            return State.NEEDS_SHARDS;
        }
        return monolith.isLit() ? State.DECODING : State.DARK;
    }

    /** How far the decode has got, from 0 to 100. */
    public static int percent(MonolithBlockEntity monolith, long now) {
        long done = monolith.decodedAt();
        if (done == 0L) {
            return 0;
        }
        long ticks = Config.RELIC_DECODE_SECONDS.get() * (long) TICKS_PER_SECOND;
        return (int) Math.clamp(100L - (done - now) * 100L / Math.max(1L, ticks), 0L, 100L);
    }

    /**
     * Called about once a second by a raised Monolith, lit or not. A loaded dark Monolith pushes its finish back a second, so power matters. The chunk
     * unloaded, nothing calls this and the clock runs on, which is what lets you leave, the same as a village's houses.
     */
    public static void tick(ServerLevel level, MonolithBlockEntity monolith, long now, boolean lit) {
        ItemStack held = monolith.archive().getStackInSlot(0);
        ResourceLocation kind = kindOf(held);
        Archive archive = of(level.getServer());
        Optional<Log> log = kind == null ? Optional.empty() : next(level.registryAccess(), archive, kind);
        if (log.isEmpty() || held.getCount() < cost(held)) {
            monolith.setDecodedAt(0L);
            return;
        }
        if (!lit) {
            monolith.setDecodedAt(monolith.decodedAt() == 0L ? 0L : monolith.decodedAt() + TICKS_PER_SECOND);
            return;
        }
        if (monolith.decodedAt() == 0L) {
            monolith.setDecodedAt(now + Config.RELIC_DECODE_SECONDS.get() * (long) TICKS_PER_SECOND);
            return;
        }
        if (now >= monolith.decodedAt()) {
            monolith.setDecodedAt(0L);
            if (NeoForge.EVENT_BUS.post(new RelicLogDecodedEvent(level, monolith.getBlockPos(), kind, log.get().key())).isCanceled()) {
                return;
            }
            monolith.archive().extractItem(0, cost(held), false);
            level.getServer().getLevel(RuinedEarth.DIMENSION).setData(ModAttachments.ARCHIVE, archive.at(kind, log.get().order()));
            level.playSound(null, monolith.getBlockPos(), SoundEvents.BEACON_POWER_SELECT, SoundSource.BLOCKS, 0.8f, 1.4f);
        }
    }
}
