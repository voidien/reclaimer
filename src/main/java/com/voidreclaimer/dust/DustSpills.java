package com.voidreclaimer.dust;

import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.event.DustSpillEvent;
import com.voidreclaimer.body.Bodies;
import com.voidreclaimer.link.Links;
import com.voidreclaimer.registry.ModAttachments;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.RegistryAccess;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * A level's dust spills ({@link DustSpill}): a broken Dust Tank's dust, let out where it stood (the owner's answer of 2026-11-14, row
 * {@code n1114e-dust-tank-broken}). A body whose box reaches into a puff gathers it as it would a cloud's, {@code dust.spillRichness} times
 * as fast, until none is left. The dust was gathered once already, so it counts toward no milestone ({@link DustLedger}), a Collector makes
 * nothing of it and no {@code DustGainEvent} is told.
 *
 * <p>A change the disk must have soon (a new spill, or a player's part let go once their file is saved) saves the level's data at the
 * level's next tick edge ({@link #saveSoon}): once a tick at most, however many tanks break together, and never inside another system's
 * block removal. A level's chunks save in its tick between its scheduled block ticks and its entities, so a tank broken by a player, an
 * entity or a block entity is on the disk before its chunk's next save; one broken by a scheduled block tick, just before the chunks save
 * in the same tick, can miss that save by one tick.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID)
public final class DustSpills {
    /** Levels whose spills changed in a way the disk must have soon: saved at the level's next tick edge. */
    private static final Set<ResourceKey<Level>> SAVE_SOON = new HashSet<>();

    private DustSpills() {}

    public static List<DustSpill> of(ServerLevel level) {
        return level.getData(ModAttachments.DUST_SPILLS);
    }

    private static void store(ServerLevel level, List<DustSpill> spills) {
        level.setData(ModAttachments.DUST_SPILLS, List.copyOf(spills));
    }

    /** How far from its middle a puff reaches. */
    public static double radius() {
        return Config.DUST_SPILL_RADIUS.get();
    }

    /**
     * Lets {@code dust} out at {@code at}, from the tank that stood at {@code block}. The puff reaches the disk at the level's next tick edge
     * ({@link #saveSoon}): the tank's chunk can save without it long before an autosave, and the dust would be gone with neither. Returns
     * how much dust went out, all kinds together, after the {@link DustSpillEvent}'s listeners: 0 when they stopped it.
     */
    public static float spill(ServerLevel level, BlockPos block, Vec3 at, DustData dust) {
        if (dust.amounts().isEmpty()) {
            return 0f;
        }
        DustSpillEvent event = NeoForge.EVENT_BUS.post(new DustSpillEvent(level, block, at, dust.amounts()));
        if (event.isCanceled() || event.getDust().isEmpty()) {
            return 0f;
        }
        DustData out = new DustData(event.getDust());
        store(level, DustSpill.add(of(level), at, out, radius()));
        saveSoon(level);
        return out.total();
    }

    /** Takes away every puff that holds {@code point}, gathered or not: for a test's tidy-up. */
    public static void forget(ServerLevel level, Vec3 point) {
        double radius = radius();
        store(level, of(level).stream().filter(spill -> !spill.holds(point, radius)).toList());
    }

    /** Saves {@code level}'s data at its next tick edge, before or after its tick, once however many ask. */
    static void saveSoon(ServerLevel level) {
        SAVE_SOON.add(level.dimension());
    }

    @SubscribeEvent
    static void beforeLevelTick(LevelTickEvent.Pre event) {
        long framed = com.voidreclaimer.debug.FrameCost.start();
        beforeLevelTickTimed(event);
        com.voidreclaimer.debug.FrameCost.end(com.voidreclaimer.debug.FrameCost.DUST_SPILLS_LEVEL_START_ON_CLIENT, framed);
    }

    private static void beforeLevelTickTimed(LevelTickEvent.Pre event) {
        saveIfAsked(event.getLevel());
    }

    @SubscribeEvent
    static void afterLevelTick(LevelTickEvent.Post event) {
        long framed = com.voidreclaimer.debug.FrameCost.start();
        afterLevelTickTimed(event);
        com.voidreclaimer.debug.FrameCost.end(com.voidreclaimer.debug.FrameCost.DUST_SPILLS_LEVEL_END_ON_CLIENT, framed);
    }

    private static void afterLevelTickTimed(LevelTickEvent.Post event) {
        saveIfAsked(event.getLevel());
    }

    private static void saveIfAsked(Level level) {
        if (level instanceof ServerLevel server && SAVE_SOON.remove(server.dimension())) {
            Links.saveLevelDataNow(server);
        }
    }

    @SubscribeEvent
    static void onServerStopped(ServerStoppedEvent event) {
        // The stop saved every level's data.
        SAVE_SOON.clear();
    }

    @SubscribeEvent
    static void onPlayerTick(PlayerTickEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer player && !player.isSpectator() && player.serverLevel().hasData(ModAttachments.DUST_SPILLS)) {
            gather(player, player.serverLevel());
        }
    }

    /** {@code player} gathers from the first puff its box reaches into that gives it anything, if any. */
    private static void gather(ServerPlayer player, ServerLevel level) {
        List<DustSpill> spills = of(level);
        AABB box = player.getBoundingBox();
        double radius = radius();
        float perKind = -1f;
        for (int i = 0; i < spills.size(); i++) {
            DustSpill spill = spills.get(i);
            if (spill.empty() || !spill.reaches(box, radius)) {
                continue;
            }
            if (perKind < 0f) {
                double speed = player.getData(ModAttachments.FLIGHT_TRACKER).lastSpeed();
                perKind = DustSpill.perTick(speed, Config.DUST_TRICKLE.get(), Config.DUST_SCOOP.get(), Config.DUST_SPILL_RICHNESS.get(),
                        Bodies.stats(player).dustIntake());
            }
            DustData old = player.getData(ModAttachments.DUST);
            float reserve = DustData.capacity(player);
            RegistryAccess access = level.registryAccess();
            Map<ResourceLocation, Float> taken = DustSpill.gathered(spill.dust(), old, kind -> DustKinds.get(access, kind) != null, perKind, reserve);
            if (taken.isEmpty()) {
                // Only kinds no mod knows, or only kinds this body is full of: an overlapping puff may still give something.
                continue;
            }
            DustData updated = DustTransfer.plus(old, taken, reserve);
            player.setData(ModAttachments.DUST, updated);
            List<DustSpill> now = new ArrayList<>(spills);
            now.set(i, spill.takenBy(player.getUUID(), taken));
            store(level, now);
            return;
        }
    }

    /**
     * {@code player}'s file now holds what they gathered: their part of every puff is no longer kept back for a crash. A player's file can
     * be saved alone (a link's save, a logout), and the disk's puff would then still hold their part as well, so the level's data follows
     * at the next tick edge; an autosave or a stop saves the levels' data right after the players anyway.
     */
    @SubscribeEvent
    static void onPlayerSaved(PlayerEvent.SaveToFile event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        UUID id = player.getUUID();
        for (ServerLevel level : player.server.getAllLevels()) {
            if (!level.hasData(ModAttachments.DUST_SPILLS)) {
                continue;
            }
            List<DustSpill> before = of(level);
            List<DustSpill> after = before.stream().map(spill -> spill.savedBy(id)).filter(spill -> !spill.gone()).toList();
            if (!after.equals(before)) {
                store(level, after);
                if (!player.server.isCurrentlySaving()) {
                    saveSoon(level);
                }
            }
        }
    }
}
