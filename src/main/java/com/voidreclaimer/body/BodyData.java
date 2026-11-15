package com.voidreclaimer.body;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.voidreclaimer.api.body.BodyParts;
import com.voidreclaimer.api.body.BodyStats;
import com.voidreclaimer.api.body.ModuleKind;
import com.voidreclaimer.registry.ModCodecs;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;
import javax.annotation.Nullable;
import net.minecraft.nbt.Tag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;

/**
 * The AI's assembled body: section items per socket (the core section in {@link #coreSocket()}), module items per
 * mount, the active tool module, its looks, and items waiting to be handed back. Immutable; every change makes a new
 * instance.
 *
 * <p>The data doesn't depend on the chassis registry: which sockets and mounts are valid is checked against the
 * layout by {@link BodyRules} ({@link BodyRules#normalize} moves misfits to {@link #pending()}).
 *
 * <p>Saves from before body sections (a {@code frame} and {@code parts} per kind) migrate on load
 * ({@link BodyMigration}).
 */
public final class BodyData implements BodyParts {
    /** A module position: mount {@code index} of {@code kind} on the section in {@code socket}. */
    public record Mount(String socket, ModuleKind kind, int index) {
        public static final Codec<Mount> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.STRING.fieldOf("socket").forGetter(Mount::socket),
                ModuleKind.CODEC.fieldOf("kind").forGetter(Mount::kind),
                Codec.INT.fieldOf("index").forGetter(Mount::index)
        ).apply(instance, Mount::new));

        public static final StreamCodec<io.netty.buffer.ByteBuf, Mount> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.STRING_UTF8, Mount::socket,
                ModuleKind.STREAM_CODEC, Mount::kind,
                ByteBufCodecs.VAR_INT, Mount::index,
                Mount::new);
    }

    private record SectionEntry(String socket, ItemStack item) {
        static final Codec<SectionEntry> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.STRING.fieldOf("socket").forGetter(SectionEntry::socket),
                // Strict: an entry whose item can't be read, such as one from a removed mod, is kept as saved (BodyData.Unread).
                ItemStack.OPTIONAL_CODEC.optionalFieldOf("item", ItemStack.EMPTY).forGetter(SectionEntry::item)
        ).apply(instance, SectionEntry::new));
        static final StreamCodec<RegistryFriendlyByteBuf, SectionEntry> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.STRING_UTF8, SectionEntry::socket,
                ItemStack.OPTIONAL_STREAM_CODEC, SectionEntry::item,
                SectionEntry::new);
    }

    private record ModuleEntry(Mount mount, ItemStack item) {
        static final Codec<ModuleEntry> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Mount.CODEC.fieldOf("mount").forGetter(ModuleEntry::mount),
                ItemStack.OPTIONAL_CODEC.optionalFieldOf("item", ItemStack.EMPTY).forGetter(ModuleEntry::item)
        ).apply(instance, ModuleEntry::new));
        static final StreamCodec<RegistryFriendlyByteBuf, ModuleEntry> STREAM_CODEC = StreamCodec.composite(
                Mount.STREAM_CODEC, ModuleEntry::mount,
                ItemStack.OPTIONAL_STREAM_CODEC, ModuleEntry::item,
                ModuleEntry::new);
    }

    public static final Codec<BodyData> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.STRING.optionalFieldOf("core_socket", "").forGetter(BodyData::coreSocket),
            ModCodecs.keepingUnread(SectionEntry.CODEC, "a body's section").lenientOptionalFieldOf("sections", ModCodecs.Kept.none())
                    .forGetter(data -> new ModCodecs.Kept<>(data.sectionEntries(), data.unread.sections())),
            ModCodecs.keepingUnread(ModuleEntry.CODEC, "a body's module").lenientOptionalFieldOf("modules", ModCodecs.Kept.none())
                    .forGetter(data -> new ModCodecs.Kept<>(data.moduleEntries(), data.unread.modules())),
            Codec.INT.optionalFieldOf("active_tool", 0).forGetter(BodyData::activeTool),
            Cosmetics.CODEC.lenientOptionalFieldOf("cosmetics", Cosmetics.DEFAULT).forGetter(BodyData::cosmetics),
            ModCodecs.keepingUnread(ItemStack.OPTIONAL_CODEC, "an item a body was handing back").lenientOptionalFieldOf("pending", ModCodecs.Kept.none())
                    .forGetter(data -> new ModCodecs.Kept<>(data.pending, data.unread.pending())),
            // Pre-section saves. Never written (defaults are omitted).
            ItemStack.OPTIONAL_CODEC.lenientOptionalFieldOf("frame", ItemStack.EMPTY).forGetter(data -> ItemStack.EMPTY),
            Codec.unboundedMap(ModuleKind.CODEC, ItemStack.OPTIONAL_CODEC.listOf()).lenientOptionalFieldOf("parts", Map.of())
                    .forGetter(data -> Map.of()),
            // Always written, so a save without it is from before FORMAT.
            Codec.INT.optionalFieldOf("format", 0).forGetter(data -> BodyData.FORMAT)
    ).apply(instance, BodyData::decode));

    public static final StreamCodec<RegistryFriendlyByteBuf, BodyData> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.STRING_UTF8, BodyData::coreSocket,
            SectionEntry.STREAM_CODEC.apply(ByteBufCodecs.list()), BodyData::sectionEntries,
            ModuleEntry.STREAM_CODEC.apply(ByteBufCodecs.list()), BodyData::moduleEntries,
            ByteBufCodecs.VAR_INT, BodyData::activeTool,
            Cosmetics.STREAM_CODEC, BodyData::cosmetics,
            ItemStack.OPTIONAL_STREAM_CODEC.apply(ByteBufCodecs.list()), BodyData::pending,
            (core, sections, modules, tool, looks, pending) -> new BodyData(core, toSectionMap(sections), toModuleMap(modules), tool, looks, pending));

    public static final BodyData EMPTY = new BodyData("", Map.of(), Map.of(), 0, Cosmetics.DEFAULT, List.of());

    /**
     * The save format. 1 since a Titan's neck took a second core mount (the owner's answer, 2026-11-12): a body saved before it has that
     * mount empty, which a core mount never is, so {@link #withCoresFilled} puts a Core Mk I there once, as it loads.
     */
    static final int FORMAT = 1;

    /**
     * Saved entries that couldn't be read, such as parts from a mod that has gone, each as it was saved: kept and written back, so they
     * come back when their mod does (extensibility rule 9). Nothing in the game sees them, and the client never gets them.
     */
    public record Unread(List<Tag> sections, List<Tag> modules, List<Tag> pending) {
        public static final Unread NONE = new Unread(List.of(), List.of(), List.of());

        public Unread {
            sections = sections.stream().map(Tag::copy).toList();
            modules = modules.stream().map(Tag::copy).toList();
            pending = pending.stream().map(Tag::copy).toList();
        }

        /** Both bodies' unread entries, as when a body's halves join again. */
        public Unread plus(Unread other) {
            return new Unread(both(sections, other.sections), both(modules, other.modules), both(pending, other.pending));
        }

        private static List<Tag> both(List<Tag> a, List<Tag> b) {
            List<Tag> all = new ArrayList<>(a);
            all.addAll(b);
            return all;
        }
    }

    private final String coreSocket;
    private final Map<String, ItemStack> sections;
    private final Map<Mount, ItemStack> modules;
    private final int activeTool;
    private final Cosmetics cosmetics;
    private final List<ItemStack> pending;
    private final Unread unread;
    @Nullable
    private volatile BodyStats stats;

    public BodyData(String coreSocket, Map<String, ItemStack> sections, Map<Mount, ItemStack> modules, int activeTool,
                    Cosmetics cosmetics, List<ItemStack> pending) {
        this(coreSocket, sections, modules, activeTool, cosmetics, pending, Unread.NONE);
    }

    /** With {@code unread}, entries kept as saved: whatever makes a body from another body passes them on, or they go. */
    public BodyData(String coreSocket, Map<String, ItemStack> sections, Map<Mount, ItemStack> modules, int activeTool,
                    Cosmetics cosmetics, List<ItemStack> pending, Unread unread) {
        this.coreSocket = coreSocket;
        this.unread = unread;
        Map<String, ItemStack> s = new LinkedHashMap<>();
        sections.forEach((socket, stack) -> {
            if (!stack.isEmpty()) {
                s.put(socket, stack.copy());
            }
        });
        Map<Mount, ItemStack> m = new LinkedHashMap<>();
        modules.forEach((mount, stack) -> {
            if (!stack.isEmpty()) {
                m.put(mount, stack.copy());
            }
        });
        this.sections = Collections.unmodifiableMap(s);
        this.modules = Collections.unmodifiableMap(m);
        this.activeTool = Math.max(0, activeTool);
        this.cosmetics = cosmetics;
        this.pending = pending.stream().filter(stack -> !stack.isEmpty()).map(ItemStack::copy).toList();
    }

    private static BodyData decode(String coreSocket, ModCodecs.Kept<SectionEntry> sections, ModCodecs.Kept<ModuleEntry> modules,
                                   int activeTool, Cosmetics cosmetics, ModCodecs.Kept<ItemStack> pending, ItemStack legacyFrame,
                                   Map<ModuleKind, List<ItemStack>> legacyParts, int format) {
        BodyData body = read(coreSocket, sections, modules, activeTool, cosmetics, pending, legacyFrame, legacyParts);
        return format < 1 ? withCoresFilled(body) : body;
    }

    private static BodyData read(String coreSocket, ModCodecs.Kept<SectionEntry> sections, ModCodecs.Kept<ModuleEntry> modules,
                                 int activeTool, Cosmetics cosmetics, ModCodecs.Kept<ItemStack> pending, ItemStack legacyFrame,
                                 Map<ModuleKind, List<ItemStack>> legacyParts) {
        if (sections.read().isEmpty() && sections.unread().isEmpty() && !legacyFrame.isEmpty()) {
            return BodyMigration.fromFrame(legacyFrame, legacyParts, activeTool, cosmetics);
        }
        // Two entries for one socket or mount: a part kept as saved while its mod was gone, read again now, where another part went
        // meanwhile. The first keeps its place and the other is handed back, never lost.
        List<ItemStack> handBack = new ArrayList<>(pending.read());
        Map<String, ItemStack> sectionMap = new LinkedHashMap<>();
        sections.read().forEach(e -> {
            if (!e.item().isEmpty() && sectionMap.containsKey(e.socket())) {
                handBack.add(e.item());
            } else if (!e.item().isEmpty()) {
                sectionMap.put(e.socket(), e.item());
            }
        });
        Map<Mount, ItemStack> moduleMap = new LinkedHashMap<>();
        modules.read().forEach(e -> {
            if (!e.item().isEmpty() && moduleMap.containsKey(e.mount())) {
                handBack.add(e.item());
            } else if (!e.item().isEmpty()) {
                moduleMap.put(e.mount(), e.item());
            }
        });
        return new BodyData(coreSocket, sectionMap, moduleMap, activeTool, cosmetics, handBack,
                new Unread(sections.unread(), modules.unread(), pending.unread()));
    }

    /**
     * {@code body} with a Core Mk I on each empty core mount of a Titan neck (socket type {@code titan_neck}), the one section that gained a
     * core mount with format 1: an old Titan's neck, or an old drive half's, whose core socket is the neck. A mount that a part kept as saved
     * names (its mod gone) is left for that part, which takes it back when its mod does. Every other section is left alone: an empty core
     * mount elsewhere (a datapack section with two) held nothing before cores added up and must not gain a Mk I now, since the weakest core
     * sets the tier.
     */
    static BodyData withCoresFilled(BodyData body) {
        java.util.Set<Mount> waiting = new java.util.HashSet<>();
        body.unread.modules().forEach(tag -> {
            if (tag instanceof net.minecraft.nbt.CompoundTag entry && entry.contains("mount")) {
                Mount.CODEC.parse(net.minecraft.nbt.NbtOps.INSTANCE, entry.get("mount")).result().ifPresent(waiting::add);
            }
        });
        Map<Mount, ItemStack> modules = new LinkedHashMap<>(body.modules);
        body.sections.forEach((socket, stack) -> {
            com.voidreclaimer.api.body.SectionStats section = Parts.section(stack);
            if (section == null || !section.socketType().equals(BuiltinBodies.TITAN_NECK)) {
                return;
            }
            for (int i = 0; i < section.mounts(ModuleKind.CORE); i++) {
                Mount mount = new Mount(socket, ModuleKind.CORE, i);
                if (!modules.containsKey(mount) && !waiting.contains(mount)) {
                    modules.put(mount, new ItemStack(com.voidreclaimer.registry.ModItems.CORE_MK1.get()));
                }
            }
        });
        return modules.size() == body.modules.size() ? body
                : new BodyData(body.coreSocket, body.sections, modules, body.activeTool, body.cosmetics, body.pending, body.unread);
    }

    private static Map<String, ItemStack> toSectionMap(List<SectionEntry> entries) {
        Map<String, ItemStack> map = new LinkedHashMap<>();
        entries.forEach(e -> map.put(e.socket(), e.item()));
        return map;
    }

    private static Map<Mount, ItemStack> toModuleMap(List<ModuleEntry> entries) {
        Map<Mount, ItemStack> map = new LinkedHashMap<>();
        entries.forEach(e -> map.put(e.mount(), e.item()));
        return map;
    }

    /** Saved entries that couldn't be read, kept as saved. */
    public Unread unread() {
        return unread;
    }

    private List<SectionEntry> sectionEntries() {
        return sections.entrySet().stream().map(e -> new SectionEntry(e.getKey(), e.getValue())).toList();
    }

    private List<ModuleEntry> moduleEntries() {
        return modules.entrySet().stream().map(e -> new ModuleEntry(e.getKey(), e.getValue())).toList();
    }

    // ---- reading ------------------------------------------------------------------------------------------

    /** Id of the socket holding the core section ("" for an empty body). */
    @Override
    public String coreSocket() {
        return coreSocket;
    }

    /** The core section (copy), or empty. */
    @Override
    public ItemStack core() {
        return section(coreSocket);
    }

    /** The section in {@code socket} (copy), or empty. */
    @Override
    public ItemStack section(String socket) {
        ItemStack stack = sections.get(socket);
        return stack == null ? ItemStack.EMPTY : stack.copy();
    }

    /** Installed sections by socket, without copying (read-only use). */
    @Override
    public Map<String, ItemStack> sections() {
        return sections;
    }

    /** The module on {@code mount} (copy), or empty. */
    public ItemStack module(Mount mount) {
        ItemStack stack = modules.get(mount);
        return stack == null ? ItemStack.EMPTY : stack.copy();
    }

    /** Installed modules by mount, without copying (read-only use). */
    public Map<Mount, ItemStack> modules() {
        return modules;
    }

    @Override
    public int activeTool() {
        return activeTool;
    }

    public Cosmetics cosmetics() {
        return cosmetics;
    }

    /** Items that left the body while no inventory was at hand (save migration); handed out on the next tick. */
    public List<ItemStack> pending() {
        return pending;
    }

    /** Every module fitted, of any kind. */
    @Override
    public java.util.Collection<ItemStack> fittedModules() {
        return modules.values();
    }

    @Override
    public boolean hasInstalled(ModuleKind kind, Predicate<ItemStack> test) {
        for (Map.Entry<Mount, ItemStack> entry : modules.entrySet()) {
            if (entry.getKey().kind() == kind && test.test(entry.getValue())) {
                return true;
            }
        }
        return false;
    }

    // ---- stats cache --------------------------------------------------------------------------------------

    @Nullable
    BodyStats cachedStats() {
        return stats;
    }

    void cacheStats(BodyStats value) {
        stats = value;
    }

    // ---- edits --------------------------------------------------------------------------------------------

    public BodyData withSection(String socket, ItemStack stack) {
        Map<String, ItemStack> copy = new LinkedHashMap<>(sections);
        copy.put(socket, com.voidreclaimer.relic.Artifact.seen(stack));
        return new BodyData(coreSocket, copy, modules, activeTool, cosmetics, pending, unread);
    }

    public BodyData withCoreSocket(String socket) {
        return new BodyData(socket, sections, modules, activeTool, cosmetics, pending, unread);
    }

    public BodyData withModule(Mount mount, ItemStack stack) {
        Map<Mount, ItemStack> copy = new LinkedHashMap<>(modules);
        copy.put(mount, com.voidreclaimer.relic.Artifact.seen(stack));
        return new BodyData(coreSocket, sections, copy, activeTool, cosmetics, pending, unread);
    }

    public BodyData withActiveTool(int index) {
        return new BodyData(coreSocket, sections, modules, index, cosmetics, pending, unread);
    }

    public BodyData withCosmetics(Cosmetics value) {
        return new BodyData(coreSocket, sections, modules, activeTool, value, pending, unread);
    }

    public BodyData withPending(List<ItemStack> value) {
        return new BodyData(coreSocket, sections, modules, activeTool, cosmetics, value, unread);
    }

    /** With {@code value} as the entries kept as saved, as when a wreck takes them into its loot. */
    public BodyData withUnread(Unread value) {
        return new BodyData(coreSocket, sections, modules, activeTool, cosmetics, pending, value);
    }

    /** With {@code more} kept as saved among what it hands back: items that can't be read whole (a mod gone), which come back with their mod. */
    public BodyData plusUnreadPending(List<Tag> more) {
        return more.isEmpty() ? this : withUnread(unread.plus(new Unread(List.of(), List.of(), more)));
    }

    public BodyData plusPending(List<ItemStack> more) {
        List<ItemStack> all = new ArrayList<>(pending);
        all.addAll(more);
        return withPending(all);
    }

    /** Same content (item stacks compared by item, count and components). */
    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof BodyData other)) {
            return false;
        }
        return coreSocket.equals(other.coreSocket) && activeTool == other.activeTool && cosmetics.equals(other.cosmetics)
                && sameStacks(sections, other.sections) && sameStacks(modules, other.modules)
                && ItemStack.listMatches(pending, other.pending) && unread.equals(other.unread);
    }

    private static <K> boolean sameStacks(Map<K, ItemStack> a, Map<K, ItemStack> b) {
        if (!a.keySet().equals(b.keySet())) {
            return false;
        }
        for (Map.Entry<K, ItemStack> entry : a.entrySet()) {
            if (!ItemStack.matches(entry.getValue(), b.get(entry.getKey()))) {
                return false;
            }
        }
        return true;
    }

    @Override
    public int hashCode() {
        return new HashMap<>(Map.of("core", coreSocket, "sections", sections.keySet(), "modules", modules.keySet())).hashCode();
    }
}
