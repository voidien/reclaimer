package com.voidreclaimer.body;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.voidreclaimer.registry.ModCodecs;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.UnaryOperator;
import java.util.stream.Stream;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * A saved body design (the {@code void_reclaimer:blueprint} component): which item goes in each socket and on each
 * mount, plus the looks. Only item types are kept, not conditions or other item data.
 *
 * <p>The items are kept by id and looked up when the design is used ({@link #item}), so a part from a mod that has gone costs that
 * part alone: the design still loads, its id is written back as it was saved, and the part comes back when its mod does
 * (extensibility rule 9). Building, the missing list and the markers pass over a part they can't look up. The saved text is
 * what the strict item codec wrote before: {@code "sections": {"socket": "mod:item"}} and {@code "modules": [{"mount": ..., "item": "mod:item"}]},
 * with a bare id now read as ours. An id the item registry knows under another name (a mod renamed the item and left an alias, as
 * {@code ModItems} does for the old frames) is read as the item's current name, so the design is written back under it, as the strict
 * codec did; an id no mod knows is kept exactly as saved.
 */
public record Blueprint(String coreSocket, Map<String, ResourceLocation> sections, Map<BodyData.Mount, ResourceLocation> modules,
                        Cosmetics cosmetics) {
    private record ModuleEntry(BodyData.Mount mount, ResourceLocation item) {
        static Codec<ModuleEntry> codec(Codec<ResourceLocation> itemId) {
            return RecordCodecBuilder.create(instance -> instance.group(
                    BodyData.Mount.CODEC.fieldOf("mount").forGetter(ModuleEntry::mount),
                    itemId.fieldOf("item").forGetter(ModuleEntry::item)
            ).apply(instance, ModuleEntry::new));
        }

        static final StreamCodec<RegistryFriendlyByteBuf, ModuleEntry> STREAM_CODEC = StreamCodec.composite(
                BodyData.Mount.STREAM_CODEC, ModuleEntry::mount,
                ResourceLocation.STREAM_CODEC, ModuleEntry::item,
                ModuleEntry::new);
    }

    /** The saved design, its item ids read as the items' current names ({@link #codec}). */
    public static final Codec<Blueprint> CODEC = codec(id -> BuiltInRegistries.ITEM.resolve(id));

    /**
     * The saved design, with {@code currentName} giving an item id's current name: the item registry follows a mod's aliases and
     * gives back an id it doesn't know unchanged. A stand-in in the unit tests, which run without the game's registries.
     */
    static Codec<Blueprint> codec(UnaryOperator<ResourceLocation> currentName) {
        Codec<ResourceLocation> itemId = ModCodecs.ID.xmap(currentName, id -> id);
        return RecordCodecBuilder.create(instance -> instance.group(
                Codec.STRING.fieldOf("core_socket").forGetter(Blueprint::coreSocket),
                Codec.unboundedMap(Codec.STRING, itemId).fieldOf("sections").forGetter(Blueprint::sections),
                ModuleEntry.codec(itemId).listOf().fieldOf("modules").forGetter(Blueprint::moduleEntries),
                Cosmetics.CODEC.optionalFieldOf("cosmetics", Cosmetics.DEFAULT).forGetter(Blueprint::cosmetics)
        ).apply(instance, (core, sections, modules, looks) -> new Blueprint(core, sections, toMap(modules), looks)));
    }

    /** Ids, not registry numbers, so a client never meets a number it can't look up. */
    public static final StreamCodec<RegistryFriendlyByteBuf, Blueprint> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.STRING_UTF8, Blueprint::coreSocket,
            ByteBufCodecs.<RegistryFriendlyByteBuf, String, ResourceLocation, Map<String, ResourceLocation>>map(LinkedHashMap::new,
                    ByteBufCodecs.STRING_UTF8, ResourceLocation.STREAM_CODEC), Blueprint::sections,
            ModuleEntry.STREAM_CODEC.apply(ByteBufCodecs.list()), Blueprint::moduleEntries,
            Cosmetics.STREAM_CODEC, Blueprint::cosmetics,
            (core, sections, modules, looks) -> new Blueprint(core, sections, toMap(modules), looks));

    /** Keeps the order it is given, so a design is written back in the order it was read. */
    public Blueprint {
        sections = Collections.unmodifiableMap(new LinkedHashMap<>(sections));
        modules = Collections.unmodifiableMap(new LinkedHashMap<>(modules));
    }

    /** The design of {@code body}. */
    public static Blueprint of(BodyData body) {
        Map<String, ResourceLocation> sections = new LinkedHashMap<>();
        body.sections().forEach((socket, stack) -> sections.put(socket, BuiltInRegistries.ITEM.getKey(stack.getItem())));
        Map<BodyData.Mount, ResourceLocation> modules = new LinkedHashMap<>();
        body.modules().forEach((mount, stack) -> modules.put(mount, BuiltInRegistries.ITEM.getKey(stack.getItem())));
        return new Blueprint(body.coreSocket(), sections, modules, body.cosmetics());
    }

    /** The item {@code id} names, or none when no mod registers it now (its mod has gone) or it names air. */
    public static Optional<Item> item(ResourceLocation id) {
        return BuiltInRegistries.ITEM.getOptional(id).filter(item -> item != Items.AIR);
    }

    /** The core section's item, or none when the design has none or it can't be looked up. */
    public Optional<Item> core() {
        return Optional.ofNullable(sections.get(coreSocket)).flatMap(Blueprint::item);
    }

    /**
     * The core section's id when no loaded mod registers it (its mod has gone), or none: a design with a gone core can't be built until that
     * mod is back, so Queue missing spends nothing on it ({@code Blueprints.queueMissing}).
     */
    public Optional<ResourceLocation> goneCore() {
        return goneCore(id -> BuiltInRegistries.ITEM.getOptional(id).isPresent());
    }

    /** The same, with {@code registered} saying whether a mod registers an id: a stand-in in the unit tests, which run without the game's registries. */
    Optional<ResourceLocation> goneCore(java.util.function.Predicate<ResourceLocation> registered) {
        return Optional.ofNullable(sections.get(coreSocket)).filter(id -> !registered.test(id));
    }

    /** The sections whose items can be looked up, in the design's order; the core's socket among them. */
    public Map<String, Item> sectionItems() {
        Map<String, Item> items = new LinkedHashMap<>();
        sections.forEach((socket, id) -> item(id).ifPresent(item -> items.put(socket, item)));
        return items;
    }

    /** The modules whose items can be looked up, in the design's order. */
    public Map<BodyData.Mount, Item> moduleItems() {
        Map<BodyData.Mount, Item> items = new LinkedHashMap<>();
        modules.forEach((mount, id) -> item(id).ifPresent(item -> items.put(mount, item)));
        return items;
    }

    /**
     * The parts no loaded mod registers (their mod has gone), by id, with how many: the sections in the design's order (the core's among
     * them), then the modules. Building passes over them and the design keeps them.
     */
    public Map<ResourceLocation, Integer> goneParts() {
        Map<ResourceLocation, Integer> gone = new LinkedHashMap<>();
        Stream.concat(sections.values().stream(), modules.values().stream())
                .filter(id -> BuiltInRegistries.ITEM.getOptional(id).isEmpty())
                .forEach(id -> gone.merge(id, 1, Integer::sum));
        return gone;
    }

    private List<ModuleEntry> moduleEntries() {
        return modules.entrySet().stream().map(e -> new ModuleEntry(e.getKey(), e.getValue())).toList();
    }

    private static Map<BodyData.Mount, ResourceLocation> toMap(List<ModuleEntry> entries) {
        Map<BodyData.Mount, ResourceLocation> map = new LinkedHashMap<>();
        entries.forEach(e -> map.put(e.mount(), e.item()));
        return map;
    }

    /** Whether {@code stack} is the item the design wants. */
    static boolean wants(Item wanted, ItemStack stack) {
        return !stack.isEmpty() && stack.is(wanted);
    }

    /** The sockets whose section, or a module on them, differs from this design. A part that can't be looked up is passed over. */
    public java.util.Set<String> differsFrom(com.voidreclaimer.body.BodyData body) {
        // The assembly view asks this every frame, so it looks the parts up in place rather than building the maps of sectionItems().
        java.util.Set<String> sockets = new java.util.LinkedHashSet<>();
        sections.forEach((socket, id) -> item(id).ifPresent(item -> {
            if (!wants(item, socket.equals(coreSocket) ? body.core() : body.section(socket))) {
                sockets.add(socket);
            }
        }));
        modules.forEach((mount, id) -> item(id).ifPresent(item -> {
            if (!wants(item, body.module(mount))) {
                sockets.add(mount.socket());
            }
        }));
        return sockets;
    }
}
