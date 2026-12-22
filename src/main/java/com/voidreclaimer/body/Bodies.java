package com.voidreclaimer.body;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.VoidReclaimerRegistries;
import com.voidreclaimer.api.body.BodyStats;
import com.voidreclaimer.api.body.Casing;
import com.voidreclaimer.api.body.Chassis;
import com.voidreclaimer.api.body.ModuleKind;
import com.voidreclaimer.api.body.ModuleStats;
import com.voidreclaimer.api.body.SectionStats;
import com.voidreclaimer.api.body.Socket;
import com.voidreclaimer.api.body.SizeClass;
import javax.annotation.Nullable;
import com.voidreclaimer.api.body.Trail;
import com.voidreclaimer.api.event.BodyChangedEvent;
import com.voidreclaimer.api.event.BodyStatsEvent;
import com.voidreclaimer.dust.DustData;
import com.voidreclaimer.energy.Energy;
import com.voidreclaimer.replicator.DustCost;
import com.voidreclaimer.energy.EnergyData;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.registry.ModItems;
import com.voidreclaimer.registry.OrderedRegistry;
import com.voidreclaimer.replicator.Replicator;
import com.voidreclaimer.replicator.ReplicatorData;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.function.Supplier;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Server side of the modular body: the starter body, installing and removing sections and modules (items move
 * between the body and the inventory), and applying the body's stats (scale, max health, reach, energy capacity).
 * Flight, dust and energy read {@link #stats} directly.
 *
 * <p>Reading a body ({@link #data}, {@link #stats}, {@link #view}, {@link #apply}) works for any living entity that
 * has the body attachment, so helper drones (Phase 8) can share it; editing is through a player's inventory.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID)
public final class Bodies {
    private static final ResourceLocation SCALE = VoidReclaimer.id("body_scale");
    private static final ResourceLocation HEALTH = VoidReclaimer.id("body_health");
    private static final ResourceLocation BLOCK_REACH = VoidReclaimer.id("body_block_reach");
    private static final ResourceLocation ENTITY_REACH = VoidReclaimer.id("body_entity_reach");
    private static final ResourceLocation STEP = VoidReclaimer.id("body_step");
    /** The walking pace's modifier on {@code generic.movement_speed}, which the client takes back out of the view's widening. */
    public static final ResourceLocation PACE = VoidReclaimer.id("body_pace");
    private static final float VANILLA_MAX_HEALTH = 20f;

    private Bodies() {}

    /**
     * What every AI starts as: a complete Drone with a Mk I core and one Mk I thruster. Every part is {@linkplain IssuedParts issued}, so
     * a wreck leaves them out and dying in a new body never makes parts.
     */
    public static BodyData starter() {
        return starter(0);
    }

    /** {@link #starter()}, its parts issued under starter body number {@code issue} ({@link IssuedParts#issueStarter}). */
    public static BodyData starter(int issue) {
        return starter(stack -> IssuedParts.issue(stack, issue));
    }

    /**
     * A new starter shell's body, for a body lost while the main body in the link can't be read ({@code link.Links}): {@link
     * #starter(int)}, each part also marked as the shell's own ({@link IssuedParts#starterShell}), so a lost one's wreck leaves them out.
     */
    public static BodyData starterShell(int issue) {
        return starter(stack -> IssuedParts.starterShell(IssuedParts.issue(stack, issue)));
    }

    private static BodyData starter(java.util.function.UnaryOperator<ItemStack> mark) {
        Map<String, ItemStack> sections = BodyMigration.basicSections(BuiltinBodies.DRONE);
        sections.replaceAll((socket, stack) -> mark.apply(stack));
        return new BodyData("hull", sections, Map.of(
                new BodyData.Mount("hull", ModuleKind.CORE, 0), mark.apply(new ItemStack(ModItems.CORE_MK1.get())),
                new BodyData.Mount("rotor_front_left", ModuleKind.THRUSTER, 0), mark.apply(new ItemStack(ModItems.THRUSTER_MK1.get()))),
                0, Cosmetics.DEFAULT, List.of());
    }

    /**
     * A complete body of a built-in chassis: every socket filled with its basic section, a Mk I core (the Mech: Mk II), and a Mk I thruster
     * and storage pod on every mount that takes one. For tests and the {@code /void_reclaimer body preset} command.
     */
    public static BodyData preset(ResourceKey<Chassis> key) {
        return preset(key, false);
    }

    /**
     * {@link #preset(ResourceKey)}, and with {@code full} also the rest of the modules, to see them on the body: a Mk II core,
     * Mk I and Mk II storage pods in turn, the sensor modules in turn on the sensor mounts (the Dust Sensor first, then the Ore Prospector,
     * the Wreck Finder, the Relic Scanner, and so on: a body takes each sensor once, n1123r-preset-full-one-of-each-sensor), and the four
     * tool modules in turn on the tool mounts.
     */
    public static BodyData preset(ResourceKey<Chassis> key, boolean full) {
        ResourceKey<Chassis> chassisKey = BuiltinBodies.CHASSIS.containsKey(key) ? key : BuiltinBodies.DRONE;
        Chassis chassis = BuiltinBodies.CHASSIS.get(chassisKey);
        Map<String, ItemStack> sections = BodyMigration.basicSections(chassisKey);
        if (chassisKey.equals(BuiltinBodies.MECH)) {
            sections.put("back", new ItemStack(ModItems.ROTOR_ARM.get())); // the jetpack: a Drone rotor arm
        }
        return withModules(chassis, sections, new ItemStack(presetCore(chassisKey, full)), full);
    }

    /**
     * The basic body {@code chassis} declares in its data ({@link Chassis.BasicBody}), with a Mk I thruster and storage pod on every
     * mount that takes one, as {@link #preset(ResourceKey)} gives a built-in chassis; null if it declares none.
     */
    @javax.annotation.Nullable
    public static BodyData basic(Chassis chassis) {
        return basic(chassis, false);
    }

    /** {@link #basic(Chassis)}, and with {@code full} also the rest of the modules, as {@link #preset(ResourceKey, boolean)} fits them; its core stays the declared one. */
    @javax.annotation.Nullable
    public static BodyData basic(Chassis chassis, boolean full) {
        if (chassis.basicBody().isEmpty()) {
            return null;
        }
        Chassis.BasicBody basic = chassis.basicBody().get();
        Map<String, ItemStack> sections = new java.util.LinkedHashMap<>();
        for (Socket socket : chassis.sockets()) {
            ItemStack section = basic.sections().get(socket.id());
            if (section != null) {
                sections.put(socket.id(), section.copyWithCount(1));
            }
        }
        ItemStack core = basic.core().map(stack -> stack.copyWithCount(1)).orElseGet(() -> new ItemStack(ModItems.CORE_MK1.get()));
        return withModules(chassis, sections, core, full);
    }

    /**
     * The sensor modules a full preset fits in turn on a body's sensor mounts, every one the mod has: the Dust Sensor first, then the three
     * a look at a sensor's HUD wants most (the Ore Prospector, the Wreck Finder, the Relic Scanner), then the rest. A chassis has only a few
     * sensor mounts, so it shows the first few.
     */
    public static List<net.minecraft.world.item.Item> presetSensors() {
        return List.of(ModItems.DUST_SENSOR.get(), ModItems.ORE_PROSPECTOR.get(), ModItems.WRECK_FINDER.get(), ModItems.RELIC_SCANNER.get(),
                ModItems.GRAVIMETER.get(), ModItems.STORM_SCANNER.get(), ModItems.SIGNAL_MAPPER.get(), ModItems.RANGE_MODULE.get(),
                ModItems.MINDS_EYE.get(), ModItems.SWARM_UPLINK.get());
    }

    /** {@code sections} on {@code chassis} with {@code core} on its core mounts and Mk I thrusters and storage pods (with {@code full}, the rest too). */
    private static BodyData withModules(Chassis chassis, Map<String, ItemStack> sections, ItemStack core, boolean full) {
        List<Supplier<? extends net.minecraft.world.item.Item>> tools = List.of(ModItems.MECHANICAL_DRILL, ModItems.MATTER_HARVESTER,
                ModItems.SALVAGE_TOOL, ModItems.NANITE_SWARM);
        List<net.minecraft.world.item.Item> sensors = presetSensors();
        int storage = 0;
        int sensor = 0;
        int tool = 0;
        Map<BodyData.Mount, ItemStack> modules = new java.util.LinkedHashMap<>();
        for (Socket socket : chassis.sockets()) {
            SectionStats section = Parts.section(sections.getOrDefault(socket.id(), ItemStack.EMPTY));
            if (section == null) {
                continue;
            }
            for (int i = 0; i < section.mounts(ModuleKind.CORE); i++) {
                modules.put(new BodyData.Mount(socket.id(), ModuleKind.CORE, i), core.copy());
            }
            for (int i = 0; i < section.mounts(ModuleKind.THRUSTER); i++) {
                modules.put(new BodyData.Mount(socket.id(), ModuleKind.THRUSTER, i), new ItemStack(ModItems.THRUSTER_MK1.get()));
            }
            for (int i = 0; i < section.mounts(ModuleKind.STORAGE); i++) {
                boolean mk2 = full && storage++ % 2 == 1;
                modules.put(new BodyData.Mount(socket.id(), ModuleKind.STORAGE, i),
                        new ItemStack(mk2 ? ModItems.STORAGE_MK2.get() : ModItems.STORAGE_MK1.get()));
            }
            if (full) {
                for (int i = 0; i < section.mounts(ModuleKind.SENSOR); i++) {
                    modules.put(new BodyData.Mount(socket.id(), ModuleKind.SENSOR, i), new ItemStack(sensors.get(sensor++ % sensors.size())));
                }
                for (int i = 0; i < section.mounts(ModuleKind.TOOL); i++) {
                    modules.put(new BodyData.Mount(socket.id(), ModuleKind.TOOL, i), new ItemStack(tools.get(tool++ % tools.size()).get()));
                }
            }
        }
        return new BodyData(chassis.coreSocket(), sections, modules, 0, Cosmetics.DEFAULT, List.of());
    }

    /** The core module a preset carries: one the chassis' sections can be installed under (Mech: Mk II, Ship, Shuttle and Colossus: Mk III, Titan: Mk IV). */
    private static net.minecraft.world.item.Item presetCore(ResourceKey<Chassis> chassis, boolean full) {
        if (chassis.equals(BuiltinBodies.TITAN)) {
            return ModItems.CORE_MK4.get();
        }
        if (chassis.equals(BuiltinBodies.SHIP) || chassis.equals(BuiltinBodies.SHUTTLE) || chassis.equals(BuiltinBodies.COLOSSUS)) {
            return ModItems.CORE_MK3.get();
        }
        // The Mech's own parts are tier 2; its data declares the same core (ModDatapackProvider.mechBasicBody).
        return (full || chassis.equals(BuiltinBodies.MECH) ? ModItems.CORE_MK2 : ModItems.CORE_MK1).get();
    }

    public static BodyData data(LivingEntity entity) {
        return entity.getData(ModAttachments.BODY);
    }

    /** Valid on both sides (the owner's client has the synced body). Cached until the body changes. */
    public static BodyStats stats(LivingEntity entity) {
        BodyData body = data(entity);
        BodyStats cached = body.cachedStats();
        if (cached != null) {
            return cached;
        }
        BodyStats computed = compute(body, entity.registryAccess());
        computed = NeoForge.EVENT_BUS.post(new BodyStatsEvent(entity, body, computed)).getStats();
        body.cacheStats(computed);
        return computed;
    }

    /** The body with its layout and the lookups the rules need. */
    public static BodyView view(LivingEntity entity) {
        RegistryAccess access = entity.registryAccess();
        BodyData body = data(entity);
        return new BodyView(body, chassis(access, body), stats(entity), sizes(access), layouts(access));
    }

    /** The body this one would become with {@code stack} in {@code socket}, for a preview: nothing is changed. */
    public static BodyView withSection(BodyView view, String socket, ItemStack stack, RegistryAccess access) {
        return preview(BodyRules.installSection(view, socket, stack.copyWithCount(1)).body(), access);
    }

    /** The body this one would become with {@code stack} on {@code mount}, for a preview: nothing is changed. */
    public static BodyView withModule(BodyView view, BodyData.Mount mount, ItemStack stack, RegistryAccess access) {
        return preview(view.data().withModule(mount, stack.copyWithCount(1)), access);
    }

    /** A body that is not on anyone. Its stats are not passed through {@code BodyStatsEvent}: there is no entity to pass. */
    public static BodyView preview(BodyData body, RegistryAccess access) {
        return new BodyView(body, chassis(access, body), compute(body, access), sizes(access), layouts(access));
    }

    /** How much of a body's health is the hull under its plating: harm goes by a share of this, so plating soaks a hit up instead of growing it. */
    public static float healthUnderPlating(LivingEntity entity) {
        float plating = 0f;
        BodyData body = data(entity);
        for (Docking.Fitted module : Docking.working(body)) {
            ModuleStats stats = Parts.module(module.stack());
            if (stats != null && stats.plating().isPresent()) {
                // Worn plating adds less to the body's health (BodyStatsMath.computeWorn), so it takes less away here too.
                plating += stats.plating().get().health() * module.effect();
            }
        }
        return Math.max(entity.getMaxHealth() - plating, 1f);
    }

    /** The active tool module, or empty. */
    public static ItemStack activeTool(LivingEntity entity) {
        return view(entity).activeTool();
    }

    static BodyStats compute(BodyData body, RegistryAccess access) {
        Chassis chassis = chassis(access, body);
        SizeClass size = sizes(access).apply(chassis.sizeClass());
        if (size == null) {
            size = BuiltinBodies.SIZE_CLASSES.get(BuiltinBodies.DRONE_SIZE);
        }
        List<BodyStatsMath.Installed<SectionStats>> sections = new ArrayList<>();
        for (ItemStack stack : body.sections().values()) {
            SectionStats section = Parts.section(stack);
            if (section != null) {
                sections.add(new BodyStatsMath.Installed<>(section, Wear.efficiency(Wear.condition(stack))));
            }
        }
        List<BodyStatsMath.Installed<ModuleStats>> modules = new ArrayList<>();
        for (Docking.Fitted fitted : Docking.working(body)) {
            ModuleStats module = Parts.module(fitted.stack());
            if (module != null) {
                modules.add(new BodyStatsMath.Installed<>(module, fitted.effect()));
            }
        }
        // A body docked inside is carried: all of it weighs, though only what Docking.working names works. Its own idle core is in the frame's mass.
        float carried = body.docked() == null ? 0f : compute(body.docked(), access).mass() - workingMass(body.docked());
        float idle = body.docked() == null ? 0f : idleMass(body);
        return BodyStatsMath.computeWorn(chassis.sizeClass(), size, sections, modules, carried + idle);
    }

    /** The mass of {@code body}'s modules that work in the frame it is docked in: they are counted among the frame's modules already. */
    private static float workingMass(BodyData docked) {
        float mass = 0f;
        for (Docking.Fitted fitted : Docking.working(docked)) {
            ModuleStats module = Parts.module(fitted.stack());
            if (module != null && Docking.ADDS.contains(fitted.mount().kind())) {
                mass += module.mass();
            }
        }
        return mass;
    }

    /** The mass of the frame's own idle cores, which {@link Docking#working} leaves out but the frame still carries. */
    private static float idleMass(BodyData frame) {
        float mass = 0f;
        for (Map.Entry<BodyData.Mount, ItemStack> entry : frame.modules().entrySet()) {
            ModuleStats module = Parts.module(entry.getValue());
            if (module != null && entry.getKey().kind() == com.voidreclaimer.api.body.ModuleKind.CORE) {
                mass += module.mass();
            }
        }
        return mass;
    }

    /** Whether the body has legs: where gravity is back it walks and fires thrusters only when asked (see {@code Chassis.walks}). */
    public static boolean walks(LivingEntity entity) {
        return chassis(entity.registryAccess(), data(entity)).walks();
    }

    /** The layout named by the core section; the built-in Drone if it is missing or unknown. */
    public static Chassis chassis(RegistryAccess access, BodyData body) {
        SectionStats core = Parts.section(body.core());
        if (core != null && core.chassis().isPresent()) {
            Chassis chassis = layouts(access).apply(core.chassis().get());
            if (chassis != null) {
                return chassis;
            }
        }
        return halfOn(access, body.coreSocket()).orElse(BuiltinBodies.CHASSIS.get(BuiltinBodies.DRONE));
    }

    /**
     * The chassis {@code body}'s core section names, if it names one: what a frame's {@code docks} list is read against (the modular body). A
     * half of a bigger body names none.
     */
    public static java.util.Optional<ResourceKey<Chassis>> chassisKey(BodyData body) {
        SectionStats core = Parts.section(body.core());
        return core == null ? java.util.Optional.empty() : core.chassis();
    }

    /** The part that can fly apart from {@code body}, if a body of its kind has one. */
    public static java.util.Optional<Chassis> half(RegistryAccess access, BodyData body) {
        com.voidreclaimer.api.body.SectionStats core = Parts.section(body.section(body.coreSocket()));
        if (core == null || core.chassis().isEmpty()) {
            return java.util.Optional.empty();
        }
        String whole = core.chassis().get().location().getPath();
        return access.registry(com.voidreclaimer.api.VoidReclaimerRegistries.CHASSIS).stream().flatMap(net.minecraft.core.Registry::stream)
                .filter(chassis -> chassis.halfOf().filter(whole::equals).isPresent()).findFirst();
    }

    /** The part of a bigger body whose core socket is {@code socket}: a part has no core section to say what it is. */
    private static java.util.Optional<Chassis> halfOn(RegistryAccess access, String socket) {
        return access.registry(com.voidreclaimer.api.VoidReclaimerRegistries.CHASSIS).stream().flatMap(net.minecraft.core.Registry::stream)
                .filter(chassis -> chassis.halfOf().isPresent() && chassis.coreSocket().equals(socket)).findFirst();
    }

    static Function<ResourceKey<SizeClass>, SizeClass> sizes(RegistryAccess access) {
        return key -> OrderedRegistry.get(access, VoidReclaimerRegistries.SIZE_CLASS, key);
    }

    static Function<ResourceKey<Chassis>, Chassis> layouts(RegistryAccess access) {
        return key -> OrderedRegistry.get(access, VoidReclaimerRegistries.CHASSIS, key);
    }

    public static void store(ServerPlayer player, BodyData body) {
        BodyData previous = data(player);
        // Setting it sends it to the client: a sync after it sent the whole of it a second time (2026-12-01).
        player.setData(ModAttachments.BODY, body);
        apply(player);
        if (!previous.equals(body)) {
            NeoForge.EVENT_BUS.post(new BodyChangedEvent(player, previous, body));
        }
    }

    /** Pushes the body's stats into attributes and, for players, energy capacity. */
    public static void apply(LivingEntity entity) {
        BodyStats stats = stats(entity);
        modifier(entity, Attributes.SCALE, SCALE, stats.scale() - 1.0);
        // Permanent, so it is in the saved attributes: vanilla clamps the saved health to the max health it finds at load,
        // before PlayerLoggedInEvent, and a transient modifier would cut a bigger body's health back to 20 on every relog.
        AttributeInstance health = entity.getAttribute(Attributes.MAX_HEALTH);
        if (health != null) {
            health.addOrReplacePermanentModifier(
                    new AttributeModifier(HEALTH, stats.maxHealth() - VANILLA_MAX_HEALTH, AttributeModifier.Operation.ADD_VALUE));
        }
        modifier(entity, Attributes.BLOCK_INTERACTION_RANGE, BLOCK_REACH, stats.reach());
        modifier(entity, Attributes.ENTITY_INTERACTION_RANGE, ENTITY_REACH, stats.reach());
        walking(entity, sizes(entity.level().registryAccess()).apply(stats.size()));
        if (entity.getHealth() > entity.getMaxHealth()) {
            entity.setHealth(entity.getMaxHealth());
        }
        if (entity instanceof ServerPlayer player) {
            EnergyData energy = player.getData(ModAttachments.ENERGY);
            if (energy.capacity() != stats.energyCapacity()) {
                Energy.update(player, new EnergyData(Math.min(energy.energy(), stats.energyCapacity()), stats.energyCapacity(),
                        energy.lowPower()), true);
            }
        }
    }

    /**
     * The size class's step and walking pace ({@link SizeClass#stepHeight}, {@link SizeClass#walkPace}), which {@code generic.scale} does not
     * scale: a step of its own replaces the body's base step, and the pace multiplies its walking speed, on the ground and on a deck. A size
     * class that is gone from the registry (a removed datapack) walks as a player.
     */
    private static void walking(LivingEntity entity, @Nullable SizeClass size) {
        AttributeInstance step = entity.getAttribute(Attributes.STEP_HEIGHT);
        if (step != null) {
            double own = size == null ? 0.0 : size.stepHeight().map(height -> height - step.getBaseValue()).orElse(0.0);
            step.addOrUpdateTransientModifier(new AttributeModifier(STEP, own, AttributeModifier.Operation.ADD_VALUE));
        }
        AttributeInstance pace = entity.getAttribute(Attributes.MOVEMENT_SPEED);
        if (pace != null) {
            double times = size == null ? 1.0 : size.walkPace();
            pace.addOrUpdateTransientModifier(new AttributeModifier(PACE, times - 1.0, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
        }
    }

    private static void modifier(LivingEntity entity, Holder<Attribute> attribute, ResourceLocation id, double amount) {
        AttributeInstance instance = entity.getAttribute(attribute);
        if (instance != null) {
            instance.addOrUpdateTransientModifier(new AttributeModifier(id, amount, AttributeModifier.Operation.ADD_VALUE));
        }
    }

    // ---- sections -----------------------------------------------------------------------------------------

    /** Installs the section from inventory slot {@code inventorySlot} into {@code socket}. */
    public static BodyRules.Check installSection(ServerPlayer player, String socket, int inventorySlot) {
        ItemStack source = inventoryStack(player, inventorySlot);
        if (source == null) {
            return reply(player, BodyRules.Check.EMPTY);
        }
        BodyRules.Check issued = IssuedParts.refusal(player, source);
        if (issued != null) {
            return reply(player, issued);
        }
        BodyView view = view(player);
        BodyRules.Check check = BodyRules.canInstallSection(view, socket, source);
        if (check != BodyRules.Check.OK) {
            return reply(player, check);
        }
        BodyRules.Change change = BodyRules.installSection(view, socket, source.copyWithCount(1));
        // The Mech step: the old Drone stays beside the player as a shell of its own parts, issued ones and all, not loose parts.
        BodyData oldDrone = null;
        if (leavesTheDrone(player, view, socket, change.body())) {
            BodyRules.Change left = BodyRules.leftBehind(view.data(), view.chassis(), change.body());
            oldDrone = left.body();
            change = new BodyRules.Change(change.body(), left.returned());
        }
        // The names first: giving a stack back moves it into the inventory and leaves this one empty, and an empty stack reads as Air.
        List<ItemStack> modules = BodyRules.modulesAmong(change.returned());
        List<Component> names = BodyRules.namesGrouped(modules.stream().map(ItemStack::getHoverName).toList());
        BodyRules.Check done = commit(player, change, source, inventorySlot);
        if (done == BodyRules.Check.OK && oldDrone != null) {
            com.voidreclaimer.link.BodyHost.shellAhead(player, oldDrone);
            // The Replicator's screen hides the shell as it appears: say it is there, with what it keeps and how to get it back.
            List<Component> kept = BodyRules.namesGrouped(oldDrone.modules().values().stream().filter(stack -> !stack.isEmpty())
                    .map(ItemStack::getHoverName).toList());
            sayNamed(player, BodyRules.droneShellLeftKey(kept.size()), kept);
        }
        String line = done == BodyRules.Check.OK ? BodyRules.modulesReturnedKey(names.size()) : null;
        if (line != null) {
            sayNamed(player, line, names);
        }
        return done;
    }

    /**
     * A grey chat line naming up to {@link BodyRules#MODULES_NAMED} of {@code count} modules, then the count of the rest. Chat, not the
     * action bar: three names are wider than the action bar, which does not wrap, and chat can be read again.
     */
    private static void sayNamed(ServerPlayer player, String key, List<Component> names) {
        player.displayClientMessage(Component.translatable(key, BodyRules.namedLineArgs(names)).withStyle(ChatFormatting.GRAY), false);
    }

    /**
     * Whether a core section into {@code socket} takes the player's main body from a Drone to a bigger size class, which leaves the old
     * Drone as a shell ({@link BodyRules#leftBehind}). Not in a shell, which keeps the parts that come off as before.
     */
    private static boolean leavesTheDrone(ServerPlayer player, BodyView view, String socket, BodyData next) {
        if (!socket.equals(view.chassis().coreSocket()) || !BuiltinBodies.DRONE_SIZE.equals(view.chassis().sizeClass())
                || IssuedParts.inShell(player) || view.data().docked() != null) {
            return false;
        }
        SizeClass from = view.sizes().apply(view.chassis().sizeClass());
        SizeClass to = view.sizes().apply(chassis(player.registryAccess(), next).sizeClass());
        return from != null && to != null && to.rank() > from.rank();
    }

    /** Takes a section (and the modules on it) off the body into the inventory. */
    public static BodyRules.Check removeSection(ServerPlayer player, String socket) {
        BodyView view = view(player);
        BodyRules.Check check = BodyRules.canRemoveSection(view, socket);
        if (check != BodyRules.Check.OK) {
            return reply(player, check);
        }
        return commit(player, BodyRules.removeSection(view, socket), null, -1);
    }

    // ---- modules ------------------------------------------------------------------------------------------

    /** Mounts the module from inventory slot {@code inventorySlot} on {@code mount}. */
    public static BodyRules.Check installModule(ServerPlayer player, BodyData.Mount mount, int inventorySlot) {
        ItemStack source = inventoryStack(player, inventorySlot);
        if (source == null) {
            return reply(player, BodyRules.Check.EMPTY);
        }
        BodyRules.Check issued = IssuedParts.refusal(player, source);
        if (issued != null) {
            return reply(player, issued);
        }
        BodyView view = view(player);
        BodyRules.Check check = BodyRules.canInstallModule(view, mount, source);
        if (check != BodyRules.Check.OK) {
            return reply(player, check);
        }
        BodyData body = view.data();
        ItemStack old = body.module(mount);
        List<ItemStack> returned = old.isEmpty() ? List.of() : List.of(old);
        BodyRules.Change change = new BodyRules.Change(body.withModule(mount, source.copyWithCount(1)), returned);
        // A core swapped for another hands its HUD Link on to the new one.
        if (mount.kind() == com.voidreclaimer.api.body.ModuleKind.CORE) {
            change = HudLinks.keepOnSwap(body, change, mount);
        }
        return commit(player, change, source, inventorySlot);
    }

    /** Takes a module off the body into the inventory. */
    public static BodyRules.Check removeModule(ServerPlayer player, BodyData.Mount mount) {
        BodyView view = view(player);
        BodyRules.Check check = BodyRules.canRemoveModule(view, mount);
        if (check != BodyRules.Check.OK) {
            return reply(player, check);
        }
        BodyData body = view.data();
        return commit(player, new BodyRules.Change(body.withModule(mount, ItemStack.EMPTY), List.of(body.module(mount))), null, -1);
    }

    /**
     * Applies a change: takes one item from {@code source} (if any), stores the body and hands back what left it.
     * Refused when the inventory can't take the returned items.
     */
    private static BodyRules.Check commit(ServerPlayer player, BodyRules.Change change, ItemStack source, int sourceSlot) {
        // Room is counted under the new body's slot limit: removing a storage module locks its own rows again.
        int newSlots = compute(change.body(), player.registryAccess()).inventorySlots();
        int room = freeSlots(player, newSlots)
                + (source != null && source.getCount() == 1 && !InventoryLock.isLocked(player, sourceSlot, newSlots) ? 1 : 0);
        if (room < change.returned().size()) {
            reply(player, "message.void_reclaimer.body.inventory_full");
            return BodyRules.Check.EMPTY;
        }
        if (source != null) {
            source.shrink(1);
        }
        store(player, change.body());
        for (ItemStack returned : change.returned()) {
            giveBack(player, sourceSlot, returned);
        }
        return BodyRules.Check.OK;
    }

    /** Repairs the section in {@code socket} and the modules on it to full condition, paying {@link Wear#repairCost} from the dust reserve. */
    public static boolean repair(ServerPlayer player, String socket) {
        BodyData body = data(player);
        if (body.section(socket).isEmpty() || Wear.lowest(body, socket) >= 1f) {
            reply(player, "message.void_reclaimer.body.not_worn");
            return false;
        }
        DustCost cost = Wear.repairCost(player.serverLevel().getRecipeManager(), body, socket);
        DustData dust = player.getData(ModAttachments.DUST);
        if (!cost.canAfford(dust)) {
            reply(player, "message.void_reclaimer.body.repair_dust");
            return false;
        }
        player.setData(ModAttachments.DUST, cost.takeFrom(dust));
        store(player, Wear.mended(body, socket));
        return true;
    }

    // ---- looks and tools ----------------------------------------------------------------------------------

    /** Applies a look if its casing and trail are registered and unlocked; otherwise keeps the old one. */
    public static void setCosmetics(ServerPlayer player, Cosmetics cosmetics) {
        RegistryAccess access = player.registryAccess();
        ReplicatorData replicator = Replicator.data(player);
        Casing casing = OrderedRegistry.get(access, VoidReclaimerRegistries.CASING, cosmetics.casing());
        Trail trail = OrderedRegistry.get(access, VoidReclaimerRegistries.TRAIL, cosmetics.trail());
        if (casing == null || trail == null || !Cosmetics.isAvailable(casing, replicator::isUnlocked)
                || !Cosmetics.isAvailable(trail, replicator::isUnlocked)) {
            return;
        }
        for (Cosmetics.SectionPaint paint : cosmetics.sections().values()) {
            if (paint.casing().isPresent()) {
                Casing override = OrderedRegistry.get(access, VoidReclaimerRegistries.CASING, paint.casing().get());
                if (override == null || !Cosmetics.isAvailable(override, replicator::isUnlocked)) {
                    return;
                }
            }
        }
        store(player, data(player).withCosmetics(cosmetics));
    }

    public static void selectTool(ServerPlayer player, int index) {
        if (index >= 0 && index < view(player).toolMounts().size()) {
            store(player, data(player).withActiveTool(index));
        }
    }

    // ---- inventory helpers --------------------------------------------------------------------------------

    private static ItemStack inventoryStack(ServerPlayer player, int slot) {
        Inventory inventory = player.getInventory();
        if (slot < 0 || slot >= inventory.items.size() || inventory.items.get(slot).isEmpty()) {
            return null;
        }
        return inventory.items.get(slot);
    }

    /** Puts {@code stack} into {@code preferredSlot} if it is empty, otherwise anywhere; drops it if all else fails. */
    static void giveBack(ServerPlayer player, int preferredSlot, ItemStack stack) {
        Inventory inventory = player.getInventory();
        if (preferredSlot >= 0 && preferredSlot < inventory.items.size() && inventory.items.get(preferredSlot).isEmpty()
                && !InventoryLock.isLocked(player, preferredSlot)) {
            inventory.items.set(preferredSlot, stack);
        } else if (!inventory.add(stack)) {
            player.drop(stack, false);
        }
    }

    private static int freeSlots(ServerPlayer player, int slots) {
        Inventory inventory = player.getInventory();
        int free = 0;
        for (int i = 0; i < inventory.items.size(); i++) {
            if (inventory.items.get(i).isEmpty() && !InventoryLock.isLocked(player, i, slots)) {
                free++;
            }
        }
        return free;
    }

    private static BodyRules.Check reply(ServerPlayer player, BodyRules.Check check) {
        String key = BodyRules.messageKey(check);
        if (key != null) {
            reply(player, key);
        }
        return check;
    }

    private static void reply(ServerPlayer player, String key) {
        player.displayClientMessage(Component.translatable(key).withStyle(ChatFormatting.GRAY), true);
    }

    // ---- lifecycle ----------------------------------------------------------------------------------------

    /** Fits the body to its layout (datapacks may have changed it) and applies it. */
    @SubscribeEvent
    static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            BodyData body = data(player);
            BodyRules.Change normalized = BodyRules.normalize(body, chassis(player.registryAccess(), body));
            if (!normalized.returned().isEmpty()) {
                store(player, normalized.body().plusPending(normalized.returned()));
            }
            apply(player);
        }
    }

    @SubscribeEvent
    static void onRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            apply(player);
            player.setHealth(player.getMaxHealth());
        }
    }

    /** Hands out items that left the body without an inventory at hand (save migration, layout changes). */
    @SubscribeEvent
    static void onPlayerTick(PlayerTickEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer player && !data(player).pending().isEmpty()) {
            BodyData body = data(player);
            store(player, body.withPending(List.of()));
            for (ItemStack stack : body.pending()) {
                giveBack(player, -1, stack.copy());
            }
            player.displayClientMessage(Component.translatable("message.void_reclaimer.body.returned").withStyle(ChatFormatting.GRAY), true);
        }
    }
}
