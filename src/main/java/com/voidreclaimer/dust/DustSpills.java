package com.voidreclaimer.dust;

import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.event.DustSpillEvent;
import com.voidreclaimer.link.Links;
import com.voidreclaimer.registry.ModAttachments;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.RegistryAccess;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * A level's dust spills ({@link DustSpill}): a broken Dust Tank's dust, let out where it stood (the owner's answer of 2026-11-14, row
 * {@code n1114e-dust-tank-broken}). A body inside a puff gathers it as it would a cloud's, {@code dust.spillRichness} times as fast, until
 * none is left. The dust was gathered once already, so it counts toward no milestone ({@link DustLedger}), a Collector makes nothing of
 * it and no {@code DustGainEvent} is told.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID)
public final class DustSpills {
    private static final int PERIODIC_SYNC_TICKS = 20;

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
     * Lets {@code dust} out at {@code at}, from the tank that stood at {@code block}. The puff reaches the disk at once: the tank's chunk can
     * save without it long before an autosave, and the dust would be gone with neither.
     */
    public static void spill(ServerLevel level, BlockPos block, Vec3 at, DustData dust) {
        if (dust.amounts().isEmpty()) {
            return;
        }
        DustSpillEvent event = NeoForge.EVENT_BUS.post(new DustSpillEvent(level, block, at, dust.amounts()));
        if (event.isCanceled() || event.getDust().isEmpty()) {
            return;
        }
        store(level, DustSpill.add(of(level), at, new DustData(event.getDust()), radius()));
        Links.saveLevelDataNow(level);
    }

    /** Takes away every puff that holds {@code point}, gathered or not: for a test's tidy-up. */
    public static void forget(ServerLevel level, Vec3 point) {
        double radius = radius();
        store(level, of(level).stream().filter(spill -> !spill.holds(point, radius)).toList());
    }

    @SubscribeEvent
    static void onPlayerTick(PlayerTickEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer player && !player.isSpectator() && player.serverLevel().hasData(ModAttachments.DUST_SPILLS)) {
            gather(player, player.serverLevel());
        }
    }

    /** {@code player} gathers from the first puff that holds the middle of its box and has dust left, if any. */
    private static void gather(ServerPlayer player, ServerLevel level) {
        List<DustSpill> spills = of(level);
        Vec3 middle = player.getBoundingBox().getCenter();
        double radius = radius();
        for (int i = 0; i < spills.size(); i++) {
            DustSpill spill = spills.get(i);
            if (spill.empty() || !spill.holds(middle, radius)) {
                continue;
            }
            double speed = player.getData(ModAttachments.FLIGHT_TRACKER).lastSpeed();
            float perKind = DustSpill.perTick(speed, Config.DUST_TRICKLE.get(), Config.DUST_SCOOP.get(), Config.DUST_SPILL_RICHNESS.get())
                    * com.voidreclaimer.body.Bodies.stats(player).dustIntake();
            DustData old = player.getData(ModAttachments.DUST);
            float reserve = DustData.capacity(player);
            RegistryAccess access = level.registryAccess();
            Map<ResourceLocation, Float> taken = DustSpill.gathered(spill.dust(), old, kind -> DustKinds.get(access, kind) != null, perKind, reserve);
            if (taken.isEmpty()) {
                return;
            }
            DustData updated = DustTransfer.plus(old, taken, reserve);
            player.setData(ModAttachments.DUST, updated);
            List<DustSpill> now = new ArrayList<>(spills);
            now.set(i, spill.takenBy(player.getUUID(), taken));
            store(level, now);
            boolean wholeChanged = taken.keySet().stream().anyMatch(kind -> Mth.floor(updated.get(kind)) != Mth.floor(old.get(kind)));
            if (wholeChanged || player.tickCount % PERIODIC_SYNC_TICKS == 0) {
                player.syncData(ModAttachments.DUST);
            }
            return;
        }
    }

    /** {@code player}'s file now holds what they gathered: their part of every puff is no longer kept back for a crash. */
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
            }
        }
    }
}
