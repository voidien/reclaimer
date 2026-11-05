package com.voidreclaimer.debug.showcase.bodies;

import com.voidreclaimer.debug.showcase.Footprint;
import com.voidreclaimer.debug.showcase.Plan;
import com.voidreclaimer.debug.showcase.Site;
import com.voidreclaimer.debug.showcase.Supplies;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.registry.ModItems;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;

/**
 * One block of the wing standing on its own, usually as its Ponder scene lays it out ({@link Plan#rig}), with what it needs in the chest:
 * the Backup Core, the Tether Anchor and the Probe Launcher.
 */
final class RigExhibit extends BodiesExhibit {
    private final BiConsumer<Site, Plan> build;
    private final BlockPos main;
    private final Supplier<? extends Block> block;
    private final String name;
    private final Supplier<List<ItemStack>> supplies;
    private final List<String> label;

    private RigExhibit(String id, int slot, BiConsumer<Site, Plan> build, BlockPos main, Supplier<? extends Block> block, String name,
                       Supplier<List<ItemStack>> supplies, List<String> label) {
        super(id, slot);
        this.build = build;
        this.main = main;
        this.block = block;
        this.name = name;
        this.supplies = supplies;
        this.label = label;
    }

    /** The backup_core rig raised on a pale platform: its core stands at 0 1 0. */
    static RigExhibit backupCore() {
        return new RigExhibit("backup_core", 10, (site, plan) -> {
            plan.floor(8, 8);
            plan.fill(new BlockPos(-3, 0, -3), new BlockPos(3, 0, 3), pale());
            plan.rig("backup_core", new BlockPos(-2, 0, -2));
        }, new BlockPos(0, 1, 0), () -> ModBlocks.BACKUP_CORE.get(), "Backup Core",
                () -> List.of(new ItemStack(ModItems.BACKUP_CORE.get())),
                List.of("Backup Core: where you come back after dying.",
                        "Place the one from the chest: it is yours.",
                        "Up to 3, each holding 0 to 3 charges.",
                        "Right-click it to rename it, or to charge it",
                        "for 10 Metallic and 10 Silicate dust;",
                        "sunlight charges it slowly too. On death,",
                        "pick it on the death screen: it spends a",
                        "charge. The deep space spawn is always free."));
    }

    /** A Tether Anchor on a two-block post. */
    static RigExhibit tether() {
        return new RigExhibit("tether", 11, (site, plan) -> {
            plan.floor(8, 8);
            plan.block(0, 0, 0, pale()).block(0, 1, 0, pale());
            plan.block(0, 2, 0, ModBlocks.TETHER_ANCHOR.get().defaultBlockState());
        }, new BlockPos(0, 2, 0), () -> ModBlocks.TETHER_ANCHOR.get(), "Tether Anchor",
                () -> List.of(new ItemStack(ModItems.TETHER_ANCHOR.get())),
                List.of("Tether Anchor: right-click it to clip on,",
                        "and again to let go. Clipped, you drift up to",
                        "16 blocks, then it pulls you back gently.",
                        "Hold G to recall: within 256 blocks it pulls",
                        "you home; farther, a 3 second hold brings",
                        "you back (25 energy, once a minute).",
                        "Take one from the chest for your own base."));
    }

    /** The probe_launcher rig, its motor stopped: a launcher facing east, so a blind shot flies along the row. */
    static RigExhibit probeLauncher() {
        return new RigExhibit("probe_launcher", 13, (site, plan) -> {
            plan.floor(8, 8);
            plan.rig("probe_launcher", new BlockPos(-2, -1, -2));
        }, new BlockPos(0, 0, 0), () -> ModBlocks.PROBE_LAUNCHER.get(), "Probe Launcher",
                () -> List.of(new ItemStack(ModItems.PROBE_CASING.get(), 16), new ItemStack(ModItems.LAUNCHER_COIL.get()),
                        new ItemStack(ModItems.LAUNCHER_COIL.get()), new ItemStack(ModItems.LAUNCHER_COIL.get()),
                        new ItemStack(ModItems.LAUNCHER_COIL.get()), new ItemStack(ModItems.DRONE_SHELL.get()),
                        new ItemStack(ModItems.RELAY.get()), Supplies.creativeEnergy(1)),
                List.of("Probe Launcher: fires a Remote Shell or a",
                        "Relay to a far place. Right-click it to load",
                        "one, a Probe Casing a shot, and up to 12",
                        "Launcher Coils (250 blocks bare, +500 each).",
                        "Set the creative energy block next to it and",
                        "scroll the motor up to 64 RPM. Aim on the",
                        "map, by coordinates, or blind (it faces east)."));
    }

    @Override
    public Footprint bounds() {
        return new Footprint(-10, -2, -10, 9, 8, 9);
    }

    @Override
    public List<String> label() {
        return label;
    }

    @Override
    public List<ItemStack> supplies(ServerLevel level) {
        return supplies.get();
    }

    @Override
    public void plan(Site site, Plan plan) {
        build.accept(site, plan);
    }

    @Override
    public List<String> check(Site site) {
        List<String> problems = new ArrayList<>();
        expect(site, main, block, name, problems);
        return problems;
    }
}
