package com.voidreclaimer.monolith;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.voidreclaimer.earth.Sectors;
import com.voidreclaimer.registry.ModCodecs;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;

/**
 * The Data Monoliths of a level, as the server last saw them. It is saved with the level, so one in an unloaded chunk still counts: it still
 * holds its sector, and the Climate Shield can ask whether one stands. {@link Monoliths} keeps it current. Only the server has it.
 */
public record MonolithList(List<Entry> monoliths) {
    public static final MonolithList EMPTY = new MonolithList(List.of());

    /**
     * One Monolith.
     *
     * @param pos    where its block is
     * @param lit    whether it had power when last seen
     * @param raised whether its whole shape has been filled
     */
    public record Entry(BlockPos pos, boolean lit, boolean raised) {
        public static final Codec<Entry> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                BlockPos.CODEC.fieldOf("pos").forGetter(Entry::pos),
                Codec.BOOL.optionalFieldOf("lit", false).forGetter(Entry::lit),
                Codec.BOOL.optionalFieldOf("raised", false).forGetter(Entry::raised)
        ).apply(instance, Entry::new));

        public int sector() {
            return Sectors.at(pos.getX(), pos.getZ());
        }
    }

    /** A row that cannot be read costs that row alone, and the Monolith writes it again when it next ticks. */
    public static final Codec<MonolithList> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            ModCodecs.eachOnItsOwn(Entry.CODEC, "a monolith").lenientOptionalFieldOf("monoliths", List.of()).forGetter(MonolithList::monoliths)
    ).apply(instance, MonolithList::new));

    public MonolithList {
        monoliths = List.copyOf(monoliths);
    }

    /** The Monolith standing in {@code sector}. */
    public Optional<Entry> in(int sector) {
        return monoliths.stream().filter(entry -> entry.sector() == sector).findFirst();
    }

    /** This list with {@code entry}'s row in place of any row for the same block. */
    public MonolithList with(Entry entry) {
        List<Entry> rows = new ArrayList<>(without(entry.pos()).monoliths());
        rows.add(entry);
        return new MonolithList(rows);
    }

    public MonolithList without(BlockPos pos) {
        return new MonolithList(monoliths.stream().filter(entry -> !entry.pos().equals(pos)).toList());
    }
}
