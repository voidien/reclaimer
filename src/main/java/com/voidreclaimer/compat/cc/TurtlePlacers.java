package com.voidreclaimer.compat.cc;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.UUIDUtil;

/**
 * The real player who last placed each turtle by hand, by the turtle's CC computer id ({@link ComputerPlacers}): kept on the overworld as
 * the {@code void_reclaimer:turtle_placers} attachment, since a turtle that moves is a new block entity, which keeps its computer id and
 * nothing of ours. A machine's placing (a fake player, any other entity, or none) takes its row away, so a turtle a Deployer placed is
 * nobody's even when CC recorded the Deployer's owner as its owner (the review's must-fix of {@code cc-computer-placer}). Holds no CC
 * class, so it loads without CC.
 */
public record TurtlePlacers(Map<Integer, UUID> placers) {
    public static final TurtlePlacers NONE = new TurtlePlacers(Map.of());

    private record Row(int id, UUID player) {
        static final Codec<Row> CODEC = RecordCodecBuilder.create(row -> row.group(
                Codec.INT.fieldOf("id").forGetter(Row::id),
                UUIDUtil.CODEC.fieldOf("player").forGetter(Row::player)).apply(row, Row::new));
    }

    /** A list of rows; a row that can't be read is dropped alone, and said (it can only make a turtle count as nobody). */
    public static final Codec<TurtlePlacers> CODEC = com.voidreclaimer.registry.ModCodecs.eachOnItsOwn(Row.CODEC, "turtle placer").xmap(rows -> {
        Map<Integer, UUID> out = new HashMap<>();
        rows.forEach(row -> out.put(row.id(), row.player()));
        return new TurtlePlacers(out);
    }, kept -> kept.placers.entrySet().stream().map(e -> new Row(e.getKey(), e.getValue())).toList());

    public TurtlePlacers {
        placers = Map.copyOf(placers);
    }

    /** The real player who placed the turtle of computer id {@code id} by hand, if one did and no machine placed it since. */
    public Optional<UUID> of(int id) {
        return Optional.ofNullable(placers.get(id));
    }

    /** With {@code player} as the placer of turtle {@code id}, or with no placer for it when {@code player} is null. */
    public TurtlePlacers with(int id, @Nullable UUID player) {
        Map<Integer, UUID> next = new HashMap<>(placers);
        if (player == null) {
            next.remove(id);
        } else {
            next.put(id, player);
        }
        return new TurtlePlacers(next);
    }
}
