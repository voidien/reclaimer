package com.voidreclaimer.railgun;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.voidreclaimer.registry.ModAttachments;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.server.level.ServerLevel;

/** Where a level's Railgun Crates were last seen: one in an unloaded chunk can't be found any other way. */
public final class CrateList {
    /**
     * A crate as last seen.
     *
     * @param id     its entity id
     * @param at     where it was
     * @param stacks how many stacks it held
     * @param owner  whoever is to fetch it
     */
    public record Row(UUID id, BlockPos at, int stacks, Optional<UUID> owner) {
        public static final Codec<Row> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                UUIDUtil.CODEC.fieldOf("id").forGetter(Row::id),
                BlockPos.CODEC.fieldOf("at").forGetter(Row::at),
                Codec.INT.fieldOf("stacks").forGetter(Row::stacks),
                UUIDUtil.CODEC.optionalFieldOf("owner").forGetter(Row::owner)
        ).apply(instance, Row::new));
    }

    private CrateList() {}

    public static List<Row> of(ServerLevel level) {
        return level.getData(ModAttachments.CARGO_CRATES);
    }

    static void note(ServerLevel level, CargoCrate crate) {
        Row row = new Row(crate.getUUID(), crate.blockPosition(), crate.load(), Optional.ofNullable(crate.owner()));
        List<Row> rows = new ArrayList<>(of(level));
        boolean same = rows.remove(row);
        rows.removeIf(other -> other.id().equals(row.id()));
        rows.add(row);
        if (!same) {
            level.setData(ModAttachments.CARGO_CRATES, List.copyOf(rows));
        }
    }

    /** Takes {@code id} off {@code level}'s list: it is gone from there for good. */
    public static void forget(ServerLevel level, UUID id) {
        if (of(level).stream().anyMatch(row -> row.id().equals(id))) {
            level.setData(ModAttachments.CARGO_CRATES, of(level).stream().filter(row -> !row.id().equals(id)).toList());
        }
    }
}
