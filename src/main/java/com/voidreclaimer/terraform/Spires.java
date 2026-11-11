package com.voidreclaimer.terraform;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.earth.PlanetMarks;
import com.voidreclaimer.earth.RuinedEarth;
import com.voidreclaimer.earth.SectorMap;
import com.voidreclaimer.earth.Sectors;
import com.voidreclaimer.monolith.Monoliths;
import com.voidreclaimer.registry.ModAttachments;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.ChunkEvent;

/**
 * Keeps each level's {@link SpireList} true (UI 6.4): a row for every assembled tower in a loaded chunk of the planet. A Spire writes its
 * own row on its tick when it is assembled or taken down, or starts or stops working; breaking or replacing the block takes the row away,
 * and so does its chunk unloading (the owner's answer of 2026-11-07: no saved list, so a far sector shows no tower).
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID)
public final class Spires {
    private Spires() {}

    public static SpireList of(ServerLevel level) {
        return level.getData(ModAttachments.SPIRES);
    }

    /** Writes {@code spire}'s row as it stands now: assembled on the planet, or none. Writes only what changed. */
    public static void note(SpireBlockEntity spire) {
        // Off the planet a tower restores nothing and is never listed, so no other level gets a list.
        if (!(spire.getLevel() instanceof ServerLevel level) || spire.isRemoved() || !RuinedEarth.is(level)) {
            return;
        }
        BlockPos pos = spire.getBlockPos();
        int sector = spire.sector();
        SpireList list = of(level);
        // A pulse carries on when its frame falls, so a pulsing tower stays listed: other towers in the sector must still see it.
        if (!spire.assembled() && !spire.running() || sector == Sectors.NONE) {
            if (list.at(pos).isPresent()) {
                level.setData(ModAttachments.SPIRES, list.without(pos));
            }
            return;
        }
        SpireList.Entry entry = new SpireList.Entry(pos.immutable(), sector, spire.charging() || spire.running());
        if (!list.at(pos).equals(java.util.Optional.of(entry))) {
            level.setData(ModAttachments.SPIRES, list.with(entry));
        }
    }

    /** Forgets the tower at {@code pos}: its Spire was broken or replaced. */
    public static void forget(ServerLevel level, BlockPos pos) {
        SpireList list = of(level);
        if (list.at(pos).isPresent()) {
            level.setData(ModAttachments.SPIRES, list.without(pos));
        }
    }

    /** What the Planetary Grid marks: towers at work, towers and raised Monoliths, from any dimension. */
    public static PlanetMarks marks(MinecraftServer server) {
        ServerLevel earth = server.getLevel(RuinedEarth.DIMENSION);
        if (earth == null) {
            return PlanetMarks.NONE;
        }
        return PlanetMarks.of(of(earth), Monoliths.of(earth), SectorMap.of(earth));
    }

    /** A chunk unloading takes its towers off the list: the grid marks only towers in loaded chunks. */
    @SubscribeEvent
    static void onChunkUnload(ChunkEvent.Unload event) {
        if (!(event.getLevel() instanceof ServerLevel level) || !RuinedEarth.is(level)) {
            return;
        }
        SpireList list = of(level);
        ChunkPos chunk = event.getChunk().getPos();
        SpireList kept = list;
        for (SpireList.Entry entry : list.spires()) {
            if (new ChunkPos(entry.pos()).equals(chunk)) {
                kept = kept.without(entry.pos());
            }
        }
        if (kept != list) {
            level.setData(ModAttachments.SPIRES, kept);
        }
    }
}
