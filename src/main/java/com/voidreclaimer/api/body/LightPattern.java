package com.voidreclaimer.api.body;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import java.util.List;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/**
 * How a body's accent lights blink (the {@code void_reclaimer:light_pattern} data component, on Running Lights).
 *
 * @param name        names it in the tooltip: {@code light_pattern.void_reclaimer.NAME}
 * @param steps       how bright each step is, 0 to 1, looping
 * @param stepSeconds how long each step lasts
 */
public record LightPattern(String name, List<Float> steps, float stepSeconds) {
    public static final Codec<LightPattern> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.STRING.fieldOf("name").forGetter(LightPattern::name),
            Codec.floatRange(0f, 1f).listOf(1, 256).fieldOf("steps").forGetter(LightPattern::steps),
            Codec.floatRange(0.01f, 60f).fieldOf("step_seconds").forGetter(LightPattern::stepSeconds)
    ).apply(instance, LightPattern::new));
    public static final StreamCodec<ByteBuf, LightPattern> STREAM_CODEC = ByteBufCodecs.fromCodec(CODEC);

    public static final LightPattern STEADY = new LightPattern("steady", List.of(1f), 1f);
    public static final LightPattern PULSE = new LightPattern("pulse", List.of(0.25f, 0.4f, 0.6f, 0.8f, 1f, 1f, 0.8f, 0.6f, 0.4f, 0.25f), 0.2f);
    public static final LightPattern DOUBLE_FLASH = new LightPattern("double_flash", List.of(1f, 0.1f, 1f, 0.1f, 0.1f, 0.1f, 0.1f, 0.1f, 0.1f, 0.1f, 0.1f, 0.1f), 0.1f);
    public static final LightPattern BEACON = new LightPattern("beacon", List.of(1f, 0.1f), 1f);
    /** What Running Lights go through, in order, each time they are used in the hand. */
    public static final List<LightPattern> ROUND = List.of(PULSE, DOUBLE_FLASH, BEACON, STEADY);

    public LightPattern {
        steps = List.copyOf(steps);
    }

    /** How bright this pattern is {@code seconds} into its loop, 0 to 1. */
    public float brightness(double seconds) {
        int step = (int) Math.floor(seconds / stepSeconds);
        return steps.get(Math.floorMod(step, steps.size()));
    }

    /** The brightest step of this pattern: what its lights hold when they must not blink. */
    public float brightest() {
        float most = 0f;
        for (float step : steps) {
            most = Math.max(most, step);
        }
        return most;
    }

    /** The next in {@link #ROUND} after this one; the first for one that isn't in it. */
    public LightPattern next() {
        return ROUND.get((ROUND.indexOf(this) + 1) % ROUND.size());
    }

    /** {@code rgb} at {@code brightness}: additive light, so darker is dimmer. */
    public static int dim(int rgb, float brightness) {
        int red = Math.round(((rgb >> 16) & 0xFF) * brightness);
        int green = Math.round(((rgb >> 8) & 0xFF) * brightness);
        int blue = Math.round((rgb & 0xFF) * brightness);
        return red << 16 | green << 8 | blue;
    }
}
