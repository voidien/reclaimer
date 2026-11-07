package com.voidreclaimer.earth;

import com.voidreclaimer.monolith.MonolithList;
import com.voidreclaimer.terraform.SpireList;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/**
 * What stands on the planet, one bit per {@link Sectors sector} for each kind (UI 6.4): the sectors whose Spire tower is charging or
 * pulsing, those that hold an assembled tower, and those that hold a raised Data Monolith. The Planetary Grid carries it in its
 * {@code planet_marks} component beside the restored map, refreshed once a second, and a Holo Projector's Earth globe in its progress. Pure.
 *
 * @param working   sectors with a tower charging or pulsing
 * @param towers    sectors with an assembled tower
 * @param monoliths sectors with a raised Data Monolith
 */
public record PlanetMarks(int working, int towers, int monoliths) {
    public static final PlanetMarks NONE = new PlanetMarks(0, 0, 0);
    private static final int ALL = (1 << Sectors.COUNT) - 1;
    public static final StreamCodec<ByteBuf, PlanetMarks> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, PlanetMarks::working,
            ByteBufCodecs.VAR_INT, PlanetMarks::towers,
            ByteBufCodecs.VAR_INT, PlanetMarks::monoliths,
            PlanetMarks::new);
    /** As a Holo Projector's Earth globe keeps it with its picture (UI 6.4d): only a copy, sampled again on the globe's beat. */
    public static final Codec<PlanetMarks> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.INT.optionalFieldOf("working", 0).forGetter(PlanetMarks::working),
            Codec.INT.optionalFieldOf("towers", 0).forGetter(PlanetMarks::towers),
            Codec.INT.optionalFieldOf("monoliths", 0).forGetter(PlanetMarks::monoliths)
    ).apply(instance, PlanetMarks::new));

    public PlanetMarks {
        working &= ALL;
        towers &= ALL;
        monoliths &= ALL;
    }

    /**
     * The marks for the planet's towers and Monoliths: a tower at work counts only over a sector not yet restored, and a Monolith only once
     * it has risen.
     */
    public static PlanetMarks of(SpireList spires, MonolithList monoliths, SectorMap map) {
        int raised = 0;
        for (MonolithList.Entry entry : monoliths.monoliths()) {
            int sector = entry.sector();
            if (entry.raised() && sector >= 0 && sector < Sectors.COUNT) {
                raised |= 1 << sector;
            }
        }
        return new PlanetMarks(spires.working() & ~map.restored(), spires.towers(), raised);
    }

    /** Whether a tower in {@code sector} is charging or pulsing. */
    public boolean isWorking(int sector) {
        return has(working, sector);
    }

    /** Whether {@code sector} holds an assembled tower. */
    public boolean hasTower(int sector) {
        return has(towers, sector);
    }

    /** Whether {@code sector} holds a raised Data Monolith. */
    public boolean hasMonolith(int sector) {
        return has(monoliths, sector);
    }

    /** How many sectors are being restored now. */
    public int inProgress() {
        return Integer.bitCount(working);
    }

    private static boolean has(int bits, int sector) {
        return sector >= 0 && sector < Sectors.COUNT && (bits >> sector & 1) != 0;
    }
}
