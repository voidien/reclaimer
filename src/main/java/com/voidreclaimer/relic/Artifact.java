package com.voidreclaimer.relic;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.voidreclaimer.api.relic.ArtifactStat;
import com.voidreclaimer.registry.ModCodecs;
import com.voidreclaimer.registry.ModDataComponents;
import io.netty.buffer.ByteBuf;
import java.util.List;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

/**
 * What makes a part from a wreck one of a kind, on its stack. Its numbers are kept here, as rolled, so a pack that changes a trait later doesn't
 * change a part already found. Stats a part already has are rolled into its own components; these are the ones the game has to ask about as it runs.
 *
 * @param tier        from 1 for Worn to 5 for Ancient
 * @param good        the buffs it rolled
 * @param bad         the debuffs it rolled
 * @param multipliers what each stat is multiplied by
 * @param seen        whether its traits are known: they show once it has been fitted
 */
public record Artifact(int tier, List<ResourceLocation> good, List<ResourceLocation> bad, Map<ArtifactStat, Float> multipliers, boolean seen) {
    public static final Codec<Artifact> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.INT.fieldOf("tier").forGetter(Artifact::tier),
            ModCodecs.ID.listOf().fieldOf("good").forGetter(Artifact::good),
            ModCodecs.ID.listOf().fieldOf("bad").forGetter(Artifact::bad),
            Codec.unboundedMap(ArtifactStat.CODEC, Codec.FLOAT).fieldOf("multipliers").forGetter(Artifact::multipliers),
            Codec.BOOL.optionalFieldOf("seen", false).forGetter(Artifact::seen)
    ).apply(instance, Artifact::new));
    public static final StreamCodec<ByteBuf, Artifact> STREAM_CODEC = ByteBufCodecs.fromCodec(CODEC);

    public Artifact {
        tier = net.minecraft.util.Mth.clamp(tier, ArtifactRolls.WORN, ArtifactRolls.ANCIENT);
        good = List.copyOf(good);
        bad = List.copyOf(bad);
        multipliers = Map.copyOf(multipliers);
    }

    @Nullable
    public static Artifact of(ItemStack stack) {
        return stack.isEmpty() ? null : stack.get(ModDataComponents.ARTIFACT.get());
    }

    /** What {@code stack} multiplies {@code stat} by: 1 for anything that isn't an artifact. */
    public static float multiplier(ItemStack stack, ArtifactStat stat) {
        Artifact artifact = of(stack);
        return artifact == null ? 1f : artifact.multipliers().getOrDefault(stat, 1f);
    }

    /** {@code stack} with its traits known, which happens as it is fitted. Anything else comes back as it is. */
    public static ItemStack seen(ItemStack stack) {
        Artifact artifact = of(stack);
        if (artifact == null || artifact.seen()) {
            return stack;
        }
        ItemStack known = stack.copy();
        known.set(ModDataComponents.ARTIFACT.get(), new Artifact(artifact.tier(), artifact.good(), artifact.bad(), artifact.multipliers(), true));
        return known;
    }
}
