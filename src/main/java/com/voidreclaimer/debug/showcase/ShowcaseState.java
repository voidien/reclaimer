package com.voidreclaimer.debug.showcase;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.space.ModDimensions;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

/**
 * What the showcase has built in a world, kept on the deep space level: each exhibit's place, its room (so a rebuild clears the old room
 * if it shrank), the mod version that built it and when. Ids no exhibit has any more are kept, as saves keep what they don't know.
 */
public record ShowcaseState(Map<String, Built> built) {
    public static final ShowcaseState EMPTY = new ShowcaseState(Map.of());

    /** One built exhibit. */
    public record Built(String dimension, BlockPos anchor, BoundingBox bounds, String version, long gameTime) {
        public static final Codec<Built> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.STRING.fieldOf("dimension").forGetter(Built::dimension),
                BlockPos.CODEC.fieldOf("anchor").forGetter(Built::anchor),
                BoundingBox.CODEC.fieldOf("bounds").forGetter(Built::bounds),
                Codec.STRING.fieldOf("version").forGetter(Built::version),
                Codec.LONG.fieldOf("game_time").forGetter(Built::gameTime)).apply(instance, Built::new));
    }

    public static final Codec<ShowcaseState> CODEC = Codec.unboundedMap(Codec.STRING, Built.CODEC).xmap(ShowcaseState::new, ShowcaseState::built);

    public ShowcaseState {
        built = Map.copyOf(built);
    }

    public Optional<Built> of(String id) {
        return Optional.ofNullable(built.get(id));
    }

    public ShowcaseState with(String id, Built entry) {
        Map<String, Built> next = new HashMap<>(built);
        next.put(id, entry);
        return new ShowcaseState(next);
    }

    /** The state in {@code server}'s world. */
    public static ShowcaseState of(MinecraftServer server) {
        ServerLevel space = server.getLevel(ModDimensions.DEEP_SPACE);
        return space == null ? EMPTY : space.getData(ModAttachments.SHOWCASE);
    }

    /** Records an exhibit as built. */
    public static void record(MinecraftServer server, String id, Built entry) {
        ServerLevel space = server.getLevel(ModDimensions.DEEP_SPACE);
        if (space != null) {
            space.setData(ModAttachments.SHOWCASE, space.getData(ModAttachments.SHOWCASE).with(id, entry));
        }
    }
}
