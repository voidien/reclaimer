package com.voidreclaimer.gametest;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.VoidReclaimerRegistries;
import com.voidreclaimer.api.body.ToolModuleType;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.registries.RegisterEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.PackSource;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.AddPackFindersEvent;
import net.neoforged.neoforge.gametest.GameTestHooks;

/**
 * Adds {@code resources/gametest_pack} on the GameTest server only: data in another namespace
 * ({@code void_reclaimer_test}) that uses the extension points the way an addon or datapack would.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID, bus = EventBusSubscriber.Bus.MOD)
public final class GameTestPack {
    public static final String NAMESPACE = "void_reclaimer_test";

    /** A tool module type an addon might register: counts its uses per player. */
    public static final ResourceKey<ToolModuleType> MARKER = ResourceKey.create(VoidReclaimerRegistries.TOOL_MODULE_TYPE,
            ResourceLocation.fromNamespaceAndPath(NAMESPACE, "marker"));
    public static final Map<UUID, Integer> MARKER_USES = new ConcurrentHashMap<>();
    /** A mining tool an addon might register: it takes ore whole and is none of ours. */
    public static final ResourceKey<ToolModuleType> ORE_TAKER = ResourceKey.create(VoidReclaimerRegistries.TOOL_MODULE_TYPE,
            ResourceLocation.fromNamespaceAndPath(NAMESPACE, "ore_taker"));
    /** A grinding drill an addon might register (n1201a-x-addon-drill): it grinds rock to dust as our drill does, for {@link #GRINDER_ENERGY} a block. */
    public static final ResourceKey<ToolModuleType> GRINDER = ResourceKey.create(VoidReclaimerRegistries.TOOL_MODULE_TYPE,
            ResourceLocation.fromNamespaceAndPath(NAMESPACE, "grinder"));
    /** The energy {@link #GRINDER} spends on each block, none of our tools' numbers. */
    public static final float GRINDER_ENERGY = 3.25f;
    /** A grinder whose energy cost is NaN, an addon's bad sum: a break costs nothing rather than spoiling the body's energy. */
    public static final ResourceKey<ToolModuleType> NAN_GRINDER = ResourceKey.create(VoidReclaimerRegistries.TOOL_MODULE_TYPE,
            ResourceLocation.fromNamespaceAndPath(NAMESPACE, "nan_grinder"));

    private static ToolModuleType grinder(float energy) {
        return new ToolModuleType() {
            @Override
            public boolean grindsRock() {
                return true;
            }

            @Override
            public float energyPerBreak(float drillEnergy) {
                return energy;
            }
        };
    }
    /** A readout kind an addon might register: one line with the number a test put at the projector's position. */
    public static final ResourceKey<com.voidreclaimer.api.holo.HoloReadout<?>> GAUGE = ResourceKey.create(VoidReclaimerRegistries.HOLO_READOUT,
            ResourceLocation.fromNamespaceAndPath(NAMESPACE, "gauge"));
    public static final Map<net.minecraft.core.BlockPos, Integer> GAUGE_READINGS = new ConcurrentHashMap<>();
    /**
     * What the gauge reads from a block given it in the {@code void_reclaimer:readout} data map (a Target, in the test pack): its own
     * {@code sampleBlock}, as an addon's kind that searches for its block would override it; with no number there it reads nothing.
     */
    public static final Map<net.minecraft.core.BlockPos, Integer> GAUGE_BLOCK_READINGS = new ConcurrentHashMap<>();
    /**
     * Two readout kinds an addon might register, each showing the lines a test put at a block ({@link #STATUS_LINES}): {@code status}
     * made with the two-argument constructor, so it says nothing of a title, and {@code titled_status}, which says its first line is
     * one. The test pack maps a Cartography Table to the first and a Stonecutter to the second.
     */
    public static final ResourceKey<com.voidreclaimer.api.holo.HoloReadout<?>> STATUS = ResourceKey.create(VoidReclaimerRegistries.HOLO_READOUT,
            ResourceLocation.fromNamespaceAndPath(NAMESPACE, "status"));
    public static final ResourceKey<com.voidreclaimer.api.holo.HoloReadout<?>> TITLED_STATUS = ResourceKey.create(VoidReclaimerRegistries.HOLO_READOUT,
            ResourceLocation.fromNamespaceAndPath(NAMESPACE, "titled_status"));
    public static final Map<net.minecraft.core.BlockPos, java.util.List<String>> STATUS_LINES = new ConcurrentHashMap<>();
    /** A Holo Projector mode an addon might register: counts its own refreshes, one line, every 5 ticks. */
    public static final ResourceKey<com.voidreclaimer.api.holo.HoloMode> TALLY = ResourceKey.create(VoidReclaimerRegistries.HOLO_MODE,
            ResourceLocation.fromNamespaceAndPath(NAMESPACE, "tally"));
    public static final Map<net.minecraft.core.BlockPos, Integer> TALLIES = new ConcurrentHashMap<>();

    /**
     * Block settings an addon might register ({@code void_reclaimer:control_setting}), each on any barrel and kept by the barrel's position:
     * a toggle in {@link #BARREL_FLAGS} (off when there is none), left off the row at a position in {@link #BARREL_FLAG_HIDDEN} and greyed
     * at one in {@link #BARREL_FLAG_INACTIVE}; a choice of {@link #BARREL_MODE_OPTIONS} in {@link #BARREL_MODES} (made with the short
     * constructor: always shown and active); a slider from 0 to 10 in halves in {@link #BARREL_LEVELS}, whose setter keeps only whole
     * numbers, rounding down, so what it set is not always what was asked.
     */
    public static final ResourceKey<com.voidreclaimer.api.control.ControlSetting<?>> BARREL_FLAG = ResourceKey.create(VoidReclaimerRegistries.CONTROL_SETTING,
            ResourceLocation.fromNamespaceAndPath(NAMESPACE, "barrel_flag"));
    public static final Map<net.minecraft.core.BlockPos, Boolean> BARREL_FLAGS = new ConcurrentHashMap<>();
    public static final java.util.Set<net.minecraft.core.BlockPos> BARREL_FLAG_HIDDEN = ConcurrentHashMap.newKeySet();
    public static final java.util.Set<net.minecraft.core.BlockPos> BARREL_FLAG_INACTIVE = ConcurrentHashMap.newKeySet();
    public static final ResourceKey<com.voidreclaimer.api.control.ControlSetting<?>> BARREL_MODE = ResourceKey.create(VoidReclaimerRegistries.CONTROL_SETTING,
            ResourceLocation.fromNamespaceAndPath(NAMESPACE, "barrel_mode"));
    public static final java.util.List<String> BARREL_MODE_OPTIONS = java.util.List.of("idle", "fill", "drain");
    public static final Map<net.minecraft.core.BlockPos, String> BARREL_MODES = new ConcurrentHashMap<>();
    public static final ResourceKey<com.voidreclaimer.api.control.ControlSetting<?>> BARREL_LEVEL = ResourceKey.create(VoidReclaimerRegistries.CONTROL_SETTING,
            ResourceLocation.fromNamespaceAndPath(NAMESPACE, "barrel_level"));
    public static final double BARREL_LEVEL_MAX = 10;
    public static final Map<net.minecraft.core.BlockPos, Double> BARREL_LEVELS = new ConcurrentHashMap<>();

    /**
     * A join across a gap an addon might register ({@code void_reclaimer:grid_join}): a barrel is joined to the places a test put in
     * {@link #BARREL_JOINS} at its position, and to none when there are none.
     */
    public static final ResourceKey<com.voidreclaimer.api.control.GridJoin> BARREL_JOIN = ResourceKey.create(VoidReclaimerRegistries.GRID_JOIN,
            ResourceLocation.fromNamespaceAndPath(NAMESPACE, "barrel_join"));
    public static final Map<net.minecraft.core.BlockPos, java.util.List<net.minecraft.core.BlockPos>> BARREL_JOINS = new ConcurrentHashMap<>();

    /**
     * A kind of display an addon might register ({@code void_reclaimer:display_target}): a 2D panel of text in cells, public, reached by the
     * name {@code "panel"} from the computers whose ids a test put in {@link #PANEL_COMPUTERS} (no other computer sees it), writing each edit
     * it is asked for to {@link #PANEL_EDITS} and taking every one.
     */
    public static final ResourceKey<com.voidreclaimer.api.display.DisplayTarget> PANEL = ResourceKey.create(VoidReclaimerRegistries.DISPLAY_TARGET,
            ResourceLocation.fromNamespaceAndPath(NAMESPACE, "panel"));
    public static final java.util.Set<Integer> PANEL_COMPUTERS = ConcurrentHashMap.newKeySet();
    public static final java.util.List<String> PANEL_EDITS = java.util.Collections.synchronizedList(new java.util.ArrayList<>());

    private static final class PanelTarget implements com.voidreclaimer.api.display.DisplayTarget {
        private static final com.voidreclaimer.api.display.DisplayCapabilities CAPABILITIES = new com.voidreclaimer.api.display.DisplayCapabilities(2,
                java.util.List.of("text"), java.util.List.of("cells"), java.util.List.of("cells"), java.util.List.of(), true);

        private static Edit noted(String edit) {
            return () -> {
                PANEL_EDITS.add(edit);
                return null;
            };
        }

        @Override
        public com.voidreclaimer.api.display.DisplayCapabilities capabilities() {
            return CAPABILITIES;
        }

        @Override
        public java.util.List<String> names(com.voidreclaimer.api.display.DisplayComputer computer) {
            return PANEL_COMPUTERS.contains(computer.id()) ? java.util.List.of("panel") : java.util.List.of();
        }

        @Override
        public Map<String, Object> size(com.voidreclaimer.api.display.DisplayComputer computer, String name) {
            return Map.of("width", 20, "height", 4);
        }

        @Override
        public Map<String, Object> limits() {
            return Map.of("objects", 4);
        }

        @Override
        public Edit setLayer(com.voidreclaimer.api.display.DisplayComputer computer, String name, String layer, Map<?, ?> options) {
            return noted("setLayer " + layer + " " + (options == null ? null : options.get("frame")));
        }

        @Override
        public Edit put(com.voidreclaimer.api.display.DisplayComputer computer, String name, String layer, String id, Map<?, ?> object) {
            return noted("put " + layer + " " + id + " " + object.get("kind"));
        }

        @Override
        public Edit remove(com.voidreclaimer.api.display.DisplayComputer computer, String name, String layer, String id) {
            return noted("remove " + layer + " " + id);
        }

        @Override
        public Edit removeLayer(com.voidreclaimer.api.display.DisplayComputer computer, String name, String layer) {
            return noted("removeLayer " + layer);
        }

        @Override
        public Edit clear(com.voidreclaimer.api.display.DisplayComputer computer, String name) {
            return noted("clear");
        }
    }

    private GameTestPack() {}

    @SubscribeEvent
    static void onRegister(RegisterEvent event) {
        if (GameTestHooks.isGametestServer()) {
            event.register(VoidReclaimerRegistries.TOOL_MODULE_TYPE, helper -> helper.register(MARKER, new ToolModuleType() {
                @Override
                public boolean use(ServerPlayer player, ItemStack module, boolean onBlock) {
                    MARKER_USES.merge(player.getUUID(), 1, Integer::sum);
                    return true;
                }
            }));
            event.register(VoidReclaimerRegistries.TOOL_MODULE_TYPE, helper -> helper.register(ORE_TAKER, new ToolModuleType() {
                @Override
                public boolean takesOreWhole() {
                    return true;
                }
            }));
            event.register(VoidReclaimerRegistries.TOOL_MODULE_TYPE, helper -> {
                helper.register(GRINDER, grinder(GRINDER_ENERGY));
                helper.register(NAN_GRINDER, grinder(Float.NaN));
            });
            event.register(VoidReclaimerRegistries.HOLO_READOUT, helper -> helper.register(GAUGE,
                    new com.voidreclaimer.api.holo.HoloReadout<>(new com.voidreclaimer.api.holo.HoloReadout.Sampler<Integer>() {
                        @Override
                        public Integer sample(net.minecraft.world.level.Level level, net.minecraft.core.BlockPos pos) {
                            return GAUGE_READINGS.getOrDefault(pos, 0);
                        }

                        @Override
                        public Integer sampleBlock(net.minecraft.world.level.Level level, net.minecraft.core.BlockPos pos) {
                            return GAUGE_BLOCK_READINGS.get(pos);
                        }
                    }, reading -> java.util.List.of("gauge " + reading))));
            event.register(VoidReclaimerRegistries.HOLO_READOUT, helper -> {
                helper.register(STATUS, new com.voidreclaimer.api.holo.HoloReadout<java.util.List<String>>((level, pos) -> STATUS_LINES.get(pos),
                        lines -> lines));
                helper.register(TITLED_STATUS, new com.voidreclaimer.api.holo.HoloReadout<java.util.List<String>>((level, pos) -> STATUS_LINES.get(pos),
                        lines -> lines, true));
            });
            event.register(VoidReclaimerRegistries.CONTROL_SETTING, helper -> {
                helper.register(BARREL_FLAG, new com.voidreclaimer.api.control.ControlSetting.Toggle<>(
                        net.minecraft.world.level.block.entity.BarrelBlockEntity.class, 0,
                        barrel -> BARREL_FLAGS.getOrDefault(barrel.getBlockPos(), false),
                        (barrel, on) -> {
                            BARREL_FLAGS.put(barrel.getBlockPos().immutable(), on);
                            return on;
                        },
                        barrel -> !BARREL_FLAG_HIDDEN.contains(barrel.getBlockPos()), barrel -> !BARREL_FLAG_INACTIVE.contains(barrel.getBlockPos()),
                        barrel -> Component.literal(BARREL_FLAGS.getOrDefault(barrel.getBlockPos(), false) ? "flag up" : "flag down")));
                helper.register(BARREL_MODE, new com.voidreclaimer.api.control.ControlSetting.Choice<>(
                        net.minecraft.world.level.block.entity.BarrelBlockEntity.class, 10, BARREL_MODE_OPTIONS,
                        barrel -> BARREL_MODES.getOrDefault(barrel.getBlockPos(), "idle"),
                        (barrel, mode) -> {
                            BARREL_MODES.put(barrel.getBlockPos().immutable(), mode);
                            return mode;
                        },
                        barrel -> Component.literal(BARREL_MODES.getOrDefault(barrel.getBlockPos(), "idle"))));
                helper.register(BARREL_LEVEL, new com.voidreclaimer.api.control.ControlSetting.Slider<>(
                        net.minecraft.world.level.block.entity.BarrelBlockEntity.class, 20, barrel -> 0, barrel -> BARREL_LEVEL_MAX, 0.5, 2,
                        barrel -> BARREL_LEVELS.getOrDefault(barrel.getBlockPos(), 0.0),
                        (barrel, level) -> {
                            double kept = Math.floor(level);
                            BARREL_LEVELS.put(barrel.getBlockPos().immutable(), kept);
                            return kept;
                        },
                        barrel -> Component.literal("level " + BARREL_LEVELS.getOrDefault(barrel.getBlockPos(), 0.0))));
            });
            event.register(VoidReclaimerRegistries.GRID_JOIN, helper -> helper.register(BARREL_JOIN, com.voidreclaimer.api.control.GridJoin.of(
                    net.minecraft.world.level.block.entity.BarrelBlockEntity.class,
                    barrel -> BARREL_JOINS.getOrDefault(barrel.getBlockPos(), java.util.List.of()))));
            event.register(VoidReclaimerRegistries.DISPLAY_TARGET, helper -> helper.register(PANEL, new PanelTarget()));
            event.register(VoidReclaimerRegistries.HOLO_MODE, helper -> helper.register(TALLY, new com.voidreclaimer.api.holo.HoloMode(
                    projector -> projector.showLines(java.util.List.of("tally " + TALLIES.merge(projector.getBlockPos(), 1, Integer::sum))), () -> 5, false)));
        }
    }

    /** A stand-in addon's dust source: an enchanting table holding the dust a test put in {@link #HELD_DUST} at its position. */
    public static final Map<net.minecraft.core.BlockPos, Map<ResourceLocation, Float>> HELD_DUST = new ConcurrentHashMap<>();
    /** The most of each dust kind the stand-in source holds. */
    public static final float DUST_ROOM = 100f;

    /** A stand-in addon's battery: a lodestone holding the Forge Energy a test put in {@link #HELD_ENERGY} at its position; energy comes out and goes back in. */
    public static final Map<net.minecraft.core.BlockPos, Integer> HELD_ENERGY = new ConcurrentHashMap<>();
    /** The most Forge Energy a stand-in battery holds. */
    static final int ENERGY_ROOM = 1_000_000;
    /** Positions whose stand-in battery only gives (a generator): it refuses energy and says so ({@code canReceive} false), and is pulled from, not pushed into. */
    public static final java.util.Set<net.minecraft.core.BlockPos> GIVES_ONLY = ConcurrentHashMap.newKeySet();
    /** What a stand-in battery has given out in all (not a simulated take) since a test last cleared its position: the power handed back in is not counted out. */
    public static final Map<net.minecraft.core.BlockPos, Integer> EXTRACTED = new ConcurrentHashMap<>();
    /** Positions whose stand-in battery is one and the same object (a multiblock's store, offered on every block it has): a test puts it here. */
    public static final Map<net.minecraft.core.BlockPos, net.neoforged.neoforge.energy.IEnergyStorage> ONE_BATTERY = new ConcurrentHashMap<>();
    /** Positions whose stand-in dust source says it holds dust but takes none out: a source that breaks its word between the question and the taking. */
    public static final java.util.Set<net.minecraft.core.BlockPos> DUST_REFUSES = ConcurrentHashMap.newKeySet();
    /**
     * Positions whose stand-in dust source does something more as it pays dust out (a real take, never a question): another mod that
     * empties a chest between a job's dust being paid and its items being taken.
     */
    public static final Map<net.minecraft.core.BlockPos, Runnable> AFTER_DUST_PAID = new ConcurrentHashMap<>();

    @SubscribeEvent
    static void onCapabilities(net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent event) {
        if (GameTestHooks.isGametestServer()) {
            event.registerBlock(net.neoforged.neoforge.capabilities.Capabilities.EnergyStorage.BLOCK, (level, pos, state, entity, side) -> {
                net.minecraft.core.BlockPos at = pos.immutable();
                net.neoforged.neoforge.energy.IEnergyStorage one = ONE_BATTERY.get(at);
                return one != null ? one : battery(at);
            }, net.minecraft.world.level.block.Blocks.LODESTONE);
            event.registerBlock(com.voidreclaimer.api.dust.DustSources.BLOCK, (level, pos, state, entity, side) -> {
                net.minecraft.core.BlockPos at = pos.immutable();
                return new com.voidreclaimer.api.dust.DustSource() {
                    @Override
                    public com.voidreclaimer.api.dust.DustView held() {
                        return new com.voidreclaimer.dust.DustData(new java.util.HashMap<>(HELD_DUST.getOrDefault(at, Map.of())));
                    }

                    @Override
                    public boolean take(Map<ResourceLocation, Float> amounts, boolean simulate) {
                        if (DUST_REFUSES.contains(at)) {
                            return false;
                        }
                        Map<ResourceLocation, Float> held = HELD_DUST.computeIfAbsent(at, key -> new ConcurrentHashMap<>());
                        for (var want : amounts.entrySet()) {
                            if (held.getOrDefault(want.getKey(), 0f) < want.getValue()) {
                                return false;
                            }
                        }
                        if (!simulate) {
                            amounts.forEach((kind, amount) -> held.merge(kind, -amount, Float::sum));
                            Runnable after = AFTER_DUST_PAID.get(at);
                            if (after != null) {
                                after.run();
                            }
                        }
                        return true;
                    }

                    @Override
                    public boolean give(Map<ResourceLocation, Float> amounts, boolean simulate) {
                        Map<ResourceLocation, Float> held = HELD_DUST.computeIfAbsent(at, key -> new ConcurrentHashMap<>());
                        for (var put : amounts.entrySet()) {
                            if (held.getOrDefault(put.getKey(), 0f) + put.getValue() > DUST_ROOM) {
                                return false;
                            }
                        }
                        if (!simulate) {
                            amounts.forEach((kind, amount) -> held.merge(kind, amount, Float::sum));
                        }
                        return true;
                    }
                };
            }, net.minecraft.world.level.block.Blocks.ENCHANTING_TABLE);
        }
    }

    /** A stand-in battery that keeps its Forge Energy in {@link #HELD_ENERGY} at {@code at}: it gives energy and takes it back. */
    public static net.neoforged.neoforge.energy.IEnergyStorage battery(net.minecraft.core.BlockPos at) {
        return new net.neoforged.neoforge.energy.IEnergyStorage() {
            @Override
            public int receiveEnergy(int maxReceive, boolean simulate) {
                if (GIVES_ONLY.contains(at)) {
                    return 0;
                }
                int held = HELD_ENERGY.getOrDefault(at, 0);
                int taken = Math.max(0, Math.min(maxReceive, ENERGY_ROOM - held));
                if (!simulate && taken > 0) {
                    HELD_ENERGY.put(at, held + taken);
                }
                return taken;
            }

            @Override
            public int extractEnergy(int maxExtract, boolean simulate) {
                int held = HELD_ENERGY.getOrDefault(at, 0);
                int given = Math.max(0, Math.min(maxExtract, held));
                if (!simulate && given > 0) {
                    HELD_ENERGY.put(at, held - given);
                    EXTRACTED.merge(at, given, Integer::sum);
                }
                return given;
            }

            @Override
            public int getEnergyStored() {
                return HELD_ENERGY.getOrDefault(at, 0);
            }

            @Override
            public int getMaxEnergyStored() {
                return ENERGY_ROOM;
            }

            @Override
            public boolean canExtract() {
                return true;
            }

            @Override
            public boolean canReceive() {
                return !GIVES_ONLY.contains(at);
            }
        };
    }

    /**
     * The stand-in addon's listeners ({@link TestEventListeners}), the failure tick reporter and {@link LeftBehind}'s look at each tick's
     * start go on the game bus on the GameTest server only; there too it
     * starts watching the test vessels Sable unloads.
     */
    @SubscribeEvent
    static void onCommonSetup(FMLCommonSetupEvent event) {
        if (GameTestHooks.isGametestServer()) {
            GameTestWatchdog.start();
            // A loaded machine's disk can take over the game's quarter of a second, and a Lifter then rightly lifts nothing.
            com.voidreclaimer.link.WorldWrites.waitMs = 20_000;
            NeoForge.EVENT_BUS.register(TestEventListeners.class);
            NeoForge.EVENT_BUS.register(TickReporter.class);
            NeoForge.EVENT_BUS.register(LeftBehind.class);
            LeftBehind.watchVessels();
            // A stand-in addon's carried-entity tests: one by tag, and one that throws, which must cost only itself.
            com.voidreclaimer.api.CarriedEntities.register(ResourceLocation.fromNamespaceAndPath(NAMESPACE, "tagged"),
                    entity -> entity.getTags().contains(TestEventListeners.CARRIED));
            com.voidreclaimer.api.CarriedEntities.register(ResourceLocation.fromNamespaceAndPath(NAMESPACE, "broken"), entity -> {
                if (entity.getTags().contains(TestEventListeners.CARRIED_BROKEN)) {
                    throw new IllegalStateException("a broken carried-entity test");
                }
                return false;
            });
        }
    }

    @SubscribeEvent
    static void onAddPackFinders(AddPackFindersEvent event) {
        if (GameTestHooks.isGametestServer()) {
            event.addPackFinders(VoidReclaimer.id("gametest_pack"), PackType.SERVER_DATA,
                    Component.literal("Void Reclaimer GameTest pack"), PackSource.BUILT_IN, true, Pack.Position.TOP);
        }
    }
}
