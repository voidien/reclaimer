package com.voidreclaimer.body;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.voidreclaimer.registry.ModCodecs;
import io.netty.buffer.ByteBuf;
import java.util.ArrayList;
import java.util.List;
import java.util.function.IntFunction;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.ByIdMap;
import net.minecraft.util.StringRepresentable;

/**
 * Every system that has come online in a player's body, the first time ever, in the order it came: each frame size class and each sensor
 * (docs/design/ui.md, "Systems online"), each with the game time it came at. The Codex's Journal shows one row for each, so the AI's line
 * about it can be read again. Saved,
 * kept on death and synced to the owner. An id nothing has any more is kept, so a pack that comes back doesn't log its sensor again
 * (CLAUDE.md, "Extensibility", rule 9); an entry that can't be read at all costs only itself.
 */
public record OnlineSystems(List<Entry> online) {
    public static final OnlineSystems EMPTY = new OnlineSystems(List.of());

    /** What came online: a frame of a size class, or a sensor, the two things the HUD's boot plays for. Saved by name. */
    public enum Kind implements StringRepresentable {
        FRAME("frame"),
        SENSOR("sensor");

        public static final Codec<Kind> CODEC = StringRepresentable.fromEnum(Kind::values);
        private static final IntFunction<Kind> BY_ID = ByIdMap.continuous(Enum::ordinal, values(), ByIdMap.OutOfBoundsStrategy.ZERO);
        public static final StreamCodec<ByteBuf, Kind> STREAM_CODEC = ByteBufCodecs.idMapper(BY_ID, Enum::ordinal);

        private final String name;

        Kind(String name) {
            this.name = name;
        }

        @Override
        public String getSerializedName() {
            return name;
        }
    }

    /**
     * One system: a size class's id for a frame, an item's id for a sensor, and the game time (the server's ticks) it came online at.
     * A time of {@link #UNKNOWN} is an entry logged before times were saved (2026-11-12); it is not written. The time is no part of which
     * system this is: see {@link #is}.
     */
    public record Entry(Kind kind, ResourceLocation id, long time) {
        public static final long UNKNOWN = 0L;

        public static final Codec<Entry> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Kind.CODEC.fieldOf("kind").forGetter(Entry::kind),
                ModCodecs.ID.fieldOf("id").forGetter(Entry::id),
                Codec.LONG.optionalFieldOf("time", UNKNOWN).forGetter(Entry::time)
        ).apply(instance, Entry::new));

        public static final StreamCodec<ByteBuf, Entry> STREAM_CODEC = StreamCodec.composite(
                Kind.STREAM_CODEC, Entry::kind,
                ResourceLocation.STREAM_CODEC, Entry::id,
                ByteBufCodecs.VAR_LONG, Entry::time,
                Entry::new);

        public Entry {
            time = Math.max(UNKNOWN, time);
        }

        /** An entry whose time is not known. */
        public Entry(Kind kind, ResourceLocation id) {
            this(kind, id, UNKNOWN);
        }

        /** Whether this is the system {@code id} of {@code kind}, whenever it came. */
        public boolean is(Kind kind, ResourceLocation id) {
            return this.kind == kind && this.id.equals(id);
        }

        /** This entry without its time, to compare which systems two logs hold. */
        public Entry untimed() {
            return time == UNKNOWN ? this : new Entry(kind, id);
        }
    }

    public static final Codec<OnlineSystems> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            ModCodecs.eachOnItsOwn(Entry.CODEC, "A system in the online log").optionalFieldOf("online", List.of()).forGetter(OnlineSystems::online)
    ).apply(instance, OnlineSystems::new));

    public static final StreamCodec<ByteBuf, OnlineSystems> STREAM_CODEC = Entry.STREAM_CODEC.apply(ByteBufCodecs.list())
            .map(OnlineSystems::new, OnlineSystems::online);

    public OnlineSystems {
        online = List.copyOf(online);
    }

    public boolean has(Kind kind, ResourceLocation id) {
        return has(online, kind, id);
    }

    private static boolean has(List<Entry> list, Kind kind, ResourceLocation id) {
        for (Entry entry : list) {
            if (entry.is(kind, id)) {
                return true;
            }
        }
        return false;
    }

    /** The systems in order, without their times. */
    public List<Entry> untimed() {
        return online.stream().map(Entry::untimed).toList();
    }

    /**
     * This log after a look at a body of the size class {@code frame} with {@code sensors} fitted: whatever of them is not in it yet goes at
     * the end with the time {@code now}, the frame first, then the sensors in the order given. What is new is always the tail of the result,
     * and what was there keeps its own time. The same log when nothing is new.
     */
    public OnlineSystems after(ResourceLocation frame, List<ResourceLocation> sensors, long now) {
        List<Entry> more = new ArrayList<>(online);
        add(more, new Entry(Kind.FRAME, frame, now));
        for (ResourceLocation sensor : sensors) {
            add(more, new Entry(Kind.SENSOR, sensor, now));
        }
        return more.size() == online.size() ? this : new OnlineSystems(more);
    }

    /**
     * This log without any entry whose id is {@code id}, frame or sensor ({@code /void_reclaimer systems forget}): the next look logs it
     * again if the body still has it, as the first time. The same log when nothing has that id.
     */
    public OnlineSystems without(ResourceLocation id) {
        List<Entry> kept = online.stream().filter(entry -> !entry.id().equals(id)).toList();
        return kept.size() == online.size() ? this : new OnlineSystems(kept);
    }

    private static void add(List<Entry> list, Entry entry) {
        if (!has(list, entry.kind(), entry.id())) {
            list.add(entry);
        }
    }
}
