package com.voidreclaimer.marks;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.registry.ModCodecs;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * One of a player's waypoints (Info/GPS and the HUD Link, `docs/design/ui.md`): a named point in a dimension, with a colour and whether
 * the HUD shows it. A waypoint is also a place the player's jump drives can jump to, as the Jump Drive's marks were before they joined
 * this list (the owner's answer of 2026-12-14). Pure.
 *
 * <p>Saved with the field names the Jump Drive's marks had ({@code name}, {@code dimension}, {@code at}), the rest optional, so an old
 * mark, a saved one or one kept unread, reads as a waypoint as it is.
 *
 * @param name      the waypoint's name, kept clean ({@link #cleanName}); the list holds each name once, ignoring case
 * @param dimension where it is; a gone mod's dimension is kept as named
 * @param at        the point, in the world
 * @param colour    its colour on the HUD and in the list, as 0xRRGGBB
 * @param shown     whether the HUD shows it
 * @param source    who made it: {@link #PLAYER}, or a computer's program, {@code void_reclaimer:computer/<id>} ({@code ProgramHud}); kept as
 *                  saved for a source no mod knows now
 */
public record Waypoint(String name, ResourceKey<Level> dimension, Vec3 at, int colour, boolean shown, ResourceLocation source) {
    /** The longest name a waypoint keeps, in characters: an anvil's. */
    public static final int LONGEST_NAME = 50;
    /** The colour a waypoint takes when none is given: the HUD kit's cyan. */
    public static final int DEFAULT_COLOUR = 0x43D5EA;
    /** A waypoint the player made. */
    public static final ResourceLocation PLAYER = VoidReclaimer.id("player");

    public static final Codec<Waypoint> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.STRING.fieldOf("name").forGetter(Waypoint::name),
            ResourceKey.codec(Registries.DIMENSION).fieldOf("dimension").forGetter(Waypoint::dimension),
            Vec3.CODEC.fieldOf("at").forGetter(Waypoint::at),
            Codec.INT.lenientOptionalFieldOf("colour", DEFAULT_COLOUR).forGetter(Waypoint::colour),
            Codec.BOOL.lenientOptionalFieldOf("shown", false).forGetter(Waypoint::shown),
            ModCodecs.ID.lenientOptionalFieldOf("source", PLAYER).forGetter(Waypoint::source)
    ).apply(instance, Waypoint::new));

    private static final StreamCodec<ByteBuf, Vec3> VEC3 = StreamCodec.composite(
            ByteBufCodecs.DOUBLE, Vec3::x, ByteBufCodecs.DOUBLE, Vec3::y, ByteBufCodecs.DOUBLE, Vec3::z, Vec3::new);

    public static final StreamCodec<ByteBuf, Waypoint> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.stringUtf8(LONGEST_NAME * 4), Waypoint::name,
            ResourceKey.streamCodec(Registries.DIMENSION), Waypoint::dimension,
            VEC3, Waypoint::at,
            ByteBufCodecs.INT, Waypoint::colour,
            ByteBufCodecs.BOOL, Waypoint::shown,
            ResourceLocation.STREAM_CODEC, Waypoint::source,
            Waypoint::new);

    /** The name is kept clean ({@link #cleanName}), a long one saved before cut, never lost; the colour keeps its red, green and blue. */
    public Waypoint {
        name = cleanName(name);
        colour &= 0xFFFFFF;
    }

    /** A waypoint the player made at {@code at}, in the default colour, not shown on the HUD: what "Mark here" in the jump list makes. */
    public static Waypoint mark(String name, ResourceKey<Level> dimension, Vec3 at) {
        return new Waypoint(name, dimension, at, DEFAULT_COLOUR, false, PLAYER);
    }

    public Waypoint named(String newName) {
        return new Waypoint(newName, dimension, at, colour, shown, source);
    }

    public Waypoint at(ResourceKey<Level> newDimension, Vec3 point) {
        return new Waypoint(name, newDimension, point, colour, shown, source);
    }

    public Waypoint coloured(int newColour) {
        return new Waypoint(name, dimension, at, newColour, shown, source);
    }

    public Waypoint showing(boolean show) {
        return new Waypoint(name, dimension, at, colour, show, source);
    }

    /**
     * A name as kept: no formatting codes (a section sign and the character after it), no control characters, no spaces at either end, at
     * most {@link #LONGEST_NAME} characters. Empty for a name with nothing left, which a waypoint refuses.
     */
    public static String cleanName(String raw) {
        return clean(raw, LONGEST_NAME);
    }

    /** Plain text as {@link #cleanName} keeps a name, at most {@code longest} characters: a program's HUD lines too ({@code ProgramPanel}). */
    public static String clean(String raw, int longest) {
        StringBuilder out = new StringBuilder();
        raw.replaceAll("§.?", "").codePoints().filter(c -> !Character.isISOControl(c)).forEach(out::appendCodePoint);
        String stripped = out.toString().strip();
        return stripped.codePointCount(0, stripped.length()) <= longest ? stripped
                : stripped.substring(0, stripped.offsetByCodePoints(0, longest)).strip();
    }
}
