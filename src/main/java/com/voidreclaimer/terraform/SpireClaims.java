package com.voidreclaimer.terraform;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.voidreclaimer.registry.ModCodecs;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;

/**
 * Which Terraforming Spire is pulsing over each sector of a level: one row per sector with a paid pulse under way. Unlike
 * {@link SpireList} it is saved with the level, so a pulsing tower in an unloaded chunk still holds its sector and a second tower there
 * does not pay as well. {@link Spires} keeps it: a tower claims its sector when its pulse leaves and lets go when the pulse ends or the
 * Spire is broken. Only the server has it. Pure.
 */
public record SpireClaims(List<Entry> claims) {
    public static final SpireClaims EMPTY = new SpireClaims(List.of());

    /**
     * One sector's claim.
     *
     * @param sector the sector the pulse restores
     * @param pos    where the pulsing Spire block is
     */
    public record Entry(int sector, BlockPos pos) {
        public static final Codec<Entry> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.INT.fieldOf("sector").forGetter(Entry::sector),
                BlockPos.CODEC.fieldOf("pos").forGetter(Entry::pos)
        ).apply(instance, Entry::new));
    }

    /** A row that cannot be read costs that row alone, and the pulsing Spire writes it again when its chunk next loads. */
    public static final Codec<SpireClaims> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            ModCodecs.eachOnItsOwn(Entry.CODEC, "a spire's claim").lenientOptionalFieldOf("claims", List.of()).forGetter(SpireClaims::claims)
    ).apply(instance, SpireClaims::new));

    public SpireClaims {
        claims = List.copyOf(claims);
    }

    /** The Spire holding {@code sector}. */
    public Optional<BlockPos> holder(int sector) {
        return claims.stream().filter(entry -> entry.sector() == sector).map(Entry::pos).findFirst();
    }

    /** This with {@code sector} held by the Spire at {@code pos}, in place of any other holder. */
    public SpireClaims with(int sector, BlockPos pos) {
        List<Entry> rows = new ArrayList<>(without(sector).claims());
        rows.add(new Entry(sector, pos.immutable()));
        return new SpireClaims(rows);
    }

    /** This with nobody holding {@code sector}. */
    public SpireClaims without(int sector) {
        return new SpireClaims(claims.stream().filter(entry -> entry.sector() != sector).toList());
    }

    /** This with nothing held by the Spire at {@code pos}. */
    public SpireClaims withoutHolder(BlockPos pos) {
        return new SpireClaims(claims.stream().filter(entry -> !entry.pos().equals(pos)).toList());
    }
}
