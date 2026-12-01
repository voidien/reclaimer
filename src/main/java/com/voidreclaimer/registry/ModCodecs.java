package com.voidreclaimer.registry;

import com.mojang.datafixers.util.Pair;
import com.mojang.logging.LogUtils;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.DynamicOps;
import com.mojang.serialization.ListBuilder;
import com.voidreclaimer.VoidReclaimer;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import javax.annotation.Nullable;
import net.minecraft.core.Registry;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import org.slf4j.Logger;

/** Codecs shared by saves and data files. */
public final class ModCodecs {
    private static final Logger LOGGER = LogUtils.getLogger();

    /**
     * A resource id where a bare name means our namespace: {@code "metallic"} reads as {@code void_reclaimer:metallic}.
     * Saves and recipes from before the registries wrote bare names.
     */
    public static final Codec<ResourceLocation> ID = Codec.STRING.comapFlatMap(
            s -> ResourceLocation.read(s.indexOf(':') >= 0 ? s : VoidReclaimer.MOD_ID + ":" + s),
            ResourceLocation::toString);

    private ModCodecs() {}

    /**
     * An entry of a code registry, read by its id with {@link #ID}: {@code "dust_collected"} names {@code void_reclaimer:dust_collected}.
     * Written with its full id. An id the registry lacks is an error, as with {@link Registry#byNameCodec()}.
     */
    public static <T> Codec<T> byName(Registry<T> registry) {
        return ID.flatXmap(
                id -> registry.getOptional(id).map(DataResult::success)
                        .orElseGet(() -> DataResult.error(() -> "Unknown " + registry.key().location() + " entry: " + id)),
                value -> Optional.ofNullable(registry.getKey(value)).map(DataResult::success)
                        .orElseGet(() -> DataResult.error(() -> "Unregistered " + registry.key().location() + " entry: " + value)));
    }

    /** A registry entry key read with {@link #ID}. */
    public static <T> Codec<ResourceKey<T>> key(ResourceKey<? extends Registry<T>> registry) {
        return ID.xmap(id -> ResourceKey.create(registry, id), ResourceKey::location);
    }

    /**
     * A list where an entry that cannot be read costs that entry alone, and says so: the rest of it may be someone's only copy of a body
     * or their items. Plain {@code listOf} loses the whole list to one bad entry, such as an item from a mod that has gone.
     */
    public static <T> Codec<List<T>> eachOnItsOwn(Codec<T> entry, String what) {
        Codec<List<T>> whole = entry.listOf();
        return new Codec<>() {
            @Override
            public <O> DataResult<Pair<List<T>, O>> decode(DynamicOps<O> ops, O input) {
                return ops.getStream(input).map(items -> {
                    List<T> kept = new ArrayList<>();
                    items.forEach(item -> entry.parse(ops, item)
                            .resultOrPartial(error -> LOGGER.error("{} cannot be read and is dropped: {}", what, error))
                            .ifPresent(kept::add));
                    return Pair.of(List.copyOf(kept), ops.empty());
                });
            }

            @Override
            public <O> DataResult<O> encode(List<T> input, DynamicOps<O> ops, O prefix) {
                return whole.encode(input, ops, prefix);
            }
        };
    }

    /**
     * A list read as {@link #eachOnItsOwn} does, but where an entry that cannot be read stays in its place as an empty one, for a list
     * whose entries pair by place with another list's: dropping it would shift every later entry onto the wrong partner. It writes the
     * entries that are there, as a plain list does.
     */
    public static <T> Codec<List<Optional<T>>> eachInItsPlace(Codec<T> entry, String what) {
        Codec<List<T>> whole = entry.listOf();
        return new Codec<>() {
            @Override
            public <O> DataResult<Pair<List<Optional<T>>, O>> decode(DynamicOps<O> ops, O input) {
                return ops.getStream(input).map(items -> {
                    List<Optional<T>> read = new ArrayList<>();
                    items.forEach(item -> read.add(entry.parse(ops, item)
                            .resultOrPartial(error -> LOGGER.error("{} cannot be read and is dropped: {}", what, error))));
                    return Pair.of(List.copyOf(read), ops.empty());
                });
            }

            @Override
            public <O> DataResult<O> encode(List<Optional<T>> input, DynamicOps<O> ops, O prefix) {
                return whole.encode(input.stream().flatMap(Optional::stream).toList(), ops, prefix);
            }
        };
    }

    /**
     * A map where an entry whose key or value cannot be read costs that entry alone, and says so, as {@link #eachOnItsOwn} does for a
     * list. Plain {@code unboundedMap} fails the whole map at one bad entry, and with it whatever holds the map.
     */
    public static <K, V> Codec<Map<K, V>> eachEntryOnItsOwn(Codec<K> key, Codec<V> value, String what) {
        Codec<Map<K, V>> whole = Codec.unboundedMap(key, value);
        return new Codec<>() {
            @Override
            public <O> DataResult<Pair<Map<K, V>, O>> decode(DynamicOps<O> ops, O input) {
                return ops.getMapValues(input).map(entries -> {
                    Map<K, V> kept = new LinkedHashMap<>();
                    entries.forEach(entry -> key.parse(ops, entry.getFirst())
                            .flatMap(k -> value.parse(ops, entry.getSecond()).map(v -> Pair.of(k, v)))
                            .resultOrPartial(error -> LOGGER.error("{} cannot be read and is dropped: {}", what, error))
                            .ifPresent(pair -> kept.put(pair.getFirst(), pair.getSecond())));
                    return Pair.of(Map.copyOf(kept), ops.empty());
                });
            }

            @Override
            public <O> DataResult<O> encode(Map<K, V> input, DynamicOps<O> ops, O prefix) {
                return whole.encode(input, ops, prefix);
            }
        };
    }

    /**
     * A list read entry by entry, where an entry that can't be read, such as an item from a mod that has gone, is kept as it was saved
     * ({@link Kept#unread}) and written back after the rest, so it comes back when its mod does (extensibility rule 9).
     */
    public static <T> Codec<Kept<T>> keepingUnread(Codec<T> entry, String what) {
        return new Codec<>() {
            @Override
            public <O> DataResult<Pair<Kept<T>, O>> decode(DynamicOps<O> ops, O input) {
                return ops.getStream(input).map(items -> {
                    List<T> read = new ArrayList<>();
                    List<Tag> unread = new ArrayList<>();
                    items.forEach(item -> {
                        DataResult<T> result = entry.parse(ops, item);
                        if (result.result().isPresent()) {
                            read.add(result.result().get());
                        } else {
                            LOGGER.warn("{} cannot be read and is kept as saved: {}", what, result.error().map(e -> e.message()).orElse(""));
                            unread.add(ops.convertTo(NbtOps.INSTANCE, item));
                        }
                    });
                    return Pair.of(new Kept<>(List.copyOf(read), List.copyOf(unread)), ops.empty());
                });
            }

            @Override
            public <O> DataResult<O> encode(Kept<T> input, DynamicOps<O> ops, O prefix) {
                ListBuilder<O> list = ops.listBuilder();
                input.read().forEach(value -> list.add(entry.encodeStart(ops, value)));
                input.unread().forEach(raw -> list.add(NbtOps.INSTANCE.convertTo(ops, raw)));
                return list.build(prefix);
            }
        };
    }

    /**
     * A list that holds one value at most, as a frame's docked body: the first entry that can be read is the value ({@link Kept#read}, none
     * or one), and every other entry, one that can't be read or one more after the first (a hand edit), is kept as it was saved and written
     * back after it, so none is ever lost (extensibility rule 9). A value saved where the list was (a hand edit of the one entry) is one
     * entry, as {@link #entriesOf} reads it, and is written back in a list.
     */
    public static <T> Codec<Kept<T>> keepingFirst(Codec<T> entry, String what) {
        Codec<Kept<T>> writer = keepingUnread(entry, what);
        return new Codec<>() {
            @Override
            public <O> DataResult<Pair<Kept<T>, O>> decode(DynamicOps<O> ops, O input) {
                return DataResult.success(ops.getStream(input).result().orElseGet(() -> java.util.stream.Stream.of(input))).map(items -> {
                    List<T> read = new ArrayList<>();
                    List<Tag> unread = new ArrayList<>();
                    items.forEach(item -> {
                        DataResult<T> result = read.isEmpty() ? entry.parse(ops, item) : DataResult.error(() -> "one is read already");
                        if (result.result().isPresent()) {
                            read.add(result.result().get());
                        } else {
                            LOGGER.warn("{} is kept as saved: {}", what, result.error().map(e -> e.message()).orElse(""));
                            unread.add(ops.convertTo(NbtOps.INSTANCE, item));
                        }
                    });
                    return Pair.of(new Kept<>(List.copyOf(read), List.copyOf(unread)), ops.empty());
                });
            }

            @Override
            public <O> DataResult<O> encode(Kept<T> input, DynamicOps<O> ops, O prefix) {
                return writer.encode(input, ops, prefix);
            }
        };
    }

    /**
     * Tags of any kinds as one list that can be saved. A plain {@link net.minecraft.nbt.ListTag} holds a single kind and its {@code add}
     * throws at an entry of another kind, which in a block's {@code saveAdditional} stops its whole chunk from saving. {@link NbtOps}
     * writes such a list the way the codecs here do ({@link #keepingUnread}): an entry that doesn't fit is wrapped in a compound, and
     * reading the list with {@code getStream} (every codec does) unwraps it again. An entry kept as saved ({@link Kept#unread}) can be of
     * any kind, since a hand edit or a later format may have put a string where a compound was, so a block that writes its list entry
     * by entry writes it through here.
     */
    public static Tag listOf(List<Tag> entries) {
        return NbtOps.INSTANCE.mergeToList(NbtOps.INSTANCE.empty(), entries).getOrThrow();
    }

    /**
     * The entries {@link #listOf} was given, back from what it wrote, as copies: the wrapper it put round an entry that didn't fit is taken
     * off again. A tag that is not a list is one entry, kept whole (a hand edit put a value where the list was), and none at all is no
     * entries. A block reads a list it wrote entry by entry through here, so an entry of another kind than a compound is not lost.
     */
    public static List<Tag> entriesOf(@Nullable Tag saved) {
        if (saved == null) {
            return List.of();
        }
        return NbtOps.INSTANCE.getStream(saved).result().map(entries -> entries.map(Tag::copy).toList()).orElseGet(() -> List.of(saved.copy()));
    }

    /** What {@link #keepingUnread} read: the entries it could, and the rest as they were saved, which nothing but saving touches. */
    public record Kept<T>(List<T> read, List<Tag> unread) {
        public Kept {
            read = List.copyOf(read);
            unread = unread.stream().map(Tag::copy).toList();
        }

        public static <T> Kept<T> none() {
            return new Kept<>(List.of(), List.of());
        }
    }
}
