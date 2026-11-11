package com.voidreclaimer.terraform;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.earth.PlanetMarks;
import com.voidreclaimer.earth.RuinedEarth;
import com.voidreclaimer.earth.SectorMap;
import com.voidreclaimer.earth.Sectors;
import com.voidreclaimer.monolith.Monoliths;
import com.voidreclaimer.registry.ModAttachments;
import java.util.Optional;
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
 *
 * <p>It also keeps the level's {@link SpireClaims}, which are saved: the sector a paid pulse is restoring stays held while its tower's
 * chunk is unloaded, so no second tower pays for the same sector.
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

    /** Forgets the tower at {@code pos}: its Spire was broken or replaced. Its pulse went with it, so it holds no sector either. */
    public static void forget(ServerLevel level, BlockPos pos) {
        SpireList list = of(level);
        if (list.at(pos).isPresent()) {
            level.setData(ModAttachments.SPIRES, list.without(pos));
        }
        release(level, pos);
    }

    /** The saved claims of {@code level}: which Spire is pulsing over each sector. */
    public static SpireClaims claims(ServerLevel level) {
        return level.getData(ModAttachments.SPIRE_CLAIMS);
    }

    /**
     * Holds {@code sector} for the pulse of the Spire at {@code pos}, on the planet only. The first to claim keeps it: a second pulse
     * over the same sector (a debug pulse, or two that an older save already had running) takes nothing from the first.
     */
    public static void claim(ServerLevel level, int sector, BlockPos pos) {
        // Only a Spire on the planet's ground holds a sector: one carried off in a ship's plot would hold it from where nothing loads again.
        if (!RuinedEarth.is(level) || sector < 0 || sector >= Sectors.COUNT || !com.voidreclaimer.earth.RuinedTerrain.onPlanet(pos.getX(), pos.getZ())) {
            return;
        }
        SpireClaims claims = claims(level);
        if (claims.holder(sector).isEmpty()) {
            level.setData(ModAttachments.SPIRE_CLAIMS, claims.with(sector, pos));
        }
    }

    /** Lets go of whatever the Spire at {@code pos} holds: its pulse ended, or the block is gone. */
    public static void release(ServerLevel level, BlockPos pos) {
        // Asked of any level a Spire stands in, so one that never had a claim is not given an empty list to save.
        SpireClaims claims = level.getExistingDataOrNull(ModAttachments.SPIRE_CLAIMS);
        if (claims == null) {
            return;
        }
        SpireClaims kept = claims.withoutHolder(pos);
        if (kept.claims().size() != claims.claims().size()) {
            level.setData(ModAttachments.SPIRE_CLAIMS, kept);
        }
    }

    /**
     * Whether a Spire other than the one at {@code self} holds {@code sector} with a pulse. A holder in an unloaded chunk is taken at
     * the saved claim's word: that is what the claim is for. A holder in a loaded chunk is read live, and a claim it does not bear out
     * (no Spire there, or one that is not pulsing over this sector) is dropped, so a stale claim lasts only until its chunk loads. A
     * holder off the planet (a claim an older build let a Spire in a ship's plot make) is dropped too.
     */
    public static boolean heldByOther(ServerLevel level, int sector, BlockPos self) {
        SpireClaims claims = level.getExistingDataOrNull(ModAttachments.SPIRE_CLAIMS);
        Optional<BlockPos> holder = claims == null ? Optional.empty() : claims.holder(sector);
        if (holder.isEmpty() || holder.get().equals(self)) {
            return false;
        }
        BlockPos at = holder.get();
        if (com.voidreclaimer.earth.RuinedTerrain.onPlanet(at.getX(), at.getZ())) {
            // Never loads a chunk to find out, and off the server thread reads as unloaded, so a claim is never dropped by mistake.
            net.minecraft.world.level.chunk.LevelChunk chunk = level.getChunkSource().getChunkNow(at.getX() >> 4, at.getZ() >> 4);
            if (chunk == null) {
                return true;
            }
            if (chunk.getBlockEntity(at) instanceof SpireBlockEntity other && !other.isRemoved() && other.pulseSector() == sector) {
                return true;
            }
        }
        level.setData(ModAttachments.SPIRE_CLAIMS, claims.without(sector));
        return false;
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
