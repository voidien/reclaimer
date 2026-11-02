package com.voidreclaimer.monolith;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.voidreclaimer.registry.ModCodecs;
import java.util.ArrayList;
import java.util.List;
import java.util.OptionalInt;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;

/**
 * The houses around a Data Monolith. Saved in the Monolith's block entity.
 *
 * @param houses      in the order they were begun
 * @param nextHouseAt the game time a new house can start
 * @param arrivals    how many villagers have come, those since replaced not counted again
 * @param replaceAt   the game time another comes for one who has died, or 0
 */
public record Village(List<House> houses, long nextHouseAt, int arrivals, long replaceAt) {
    public static final Village NONE = new Village(List.of(), 0L, 0, 0L);

    /**
     * One house.
     *
     * @param corner   its corner at the floor, the north-west one
     * @param design   a {@code void_reclaimer:house_design}
     * @param placed   how many of its cells have been seen to
     * @param finished whether it stands whole
     */
    public record House(BlockPos corner, ResourceLocation design, int placed, boolean finished) {
        public static final Codec<House> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                BlockPos.CODEC.fieldOf("corner").forGetter(House::corner),
                ModCodecs.ID.fieldOf("design").forGetter(House::design),
                Codec.INT.optionalFieldOf("placed", 0).forGetter(House::placed),
                Codec.BOOL.optionalFieldOf("finished", false).forGetter(House::finished)
        ).apply(instance, House::new));
    }

    public static final Codec<Village> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            ModCodecs.eachOnItsOwn(House.CODEC, "a house").lenientOptionalFieldOf("houses", List.of()).forGetter(Village::houses),
            Codec.LONG.optionalFieldOf("next_house_at", 0L).forGetter(Village::nextHouseAt),
            Codec.INT.optionalFieldOf("arrivals", 0).forGetter(Village::arrivals),
            Codec.LONG.optionalFieldOf("replace_at", 0L).forGetter(Village::replaceAt)
    ).apply(instance, Village::new));

    public Village {
        houses = List.copyOf(houses);
    }

    /** Which house is going up. One at a time. */
    public OptionalInt building() {
        for (int i = 0; i < houses.size(); i++) {
            if (!houses.get(i).finished()) {
                return OptionalInt.of(i);
            }
        }
        return OptionalInt.empty();
    }

    public int finished() {
        return (int) houses.stream().filter(House::finished).count();
    }

    public Village with(House house) {
        List<House> all = new ArrayList<>(houses);
        all.add(house);
        return new Village(all, nextHouseAt, arrivals, replaceAt);
    }

    public Village withHouse(int index, House house) {
        List<House> all = new ArrayList<>(houses);
        all.set(index, house);
        return new Village(all, nextHouseAt, arrivals, replaceAt);
    }

    public Village nextAt(long time) {
        return new Village(houses, time, arrivals, replaceAt);
    }

    public Village arrived() {
        return new Village(houses, nextHouseAt, arrivals + 1, replaceAt);
    }

    public Village replacingAt(long time) {
        return new Village(houses, nextHouseAt, arrivals, time);
    }
}
