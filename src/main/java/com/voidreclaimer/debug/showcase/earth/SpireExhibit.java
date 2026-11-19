package com.voidreclaimer.debug.showcase.earth;

import com.simibubi.create.AllBlocks;
import com.simibubi.create.content.kinetics.base.DirectionalKineticBlock;
import com.voidreclaimer.Config;
import com.voidreclaimer.debug.TestScenes;
import com.voidreclaimer.debug.showcase.Exhibit;
import com.voidreclaimer.debug.showcase.Footprint;
import com.voidreclaimer.debug.showcase.Placed;
import com.voidreclaimer.debug.showcase.Plan;
import com.voidreclaimer.debug.showcase.ShowcaseGrid;
import com.voidreclaimer.debug.showcase.Site;
import com.voidreclaimer.debug.showcase.Supplies;
import com.voidreclaimer.debug.showcase.Wing;
import com.voidreclaimer.earth.RuinedEarth;
import com.voidreclaimer.earth.RuinedTerrain;
import com.voidreclaimer.earth.SectorMap;
import com.voidreclaimer.earth.Sectors;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.registry.ModFluids;
import com.voidreclaimer.registry.ModMaterials;
import com.voidreclaimer.terraform.SpireAssembly;
import com.voidreclaimer.terraform.SpireBlockEntity;
import com.voidreclaimer.terraform.SpireTower;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

/**
 * A Terraforming Spire on ruined Earth, its tower assembled by the mod's own code ({@link SpireAssembly}) and idle: its motor stopped and
 * nothing in it, the cost of one pulse in its chest. It stands in the middle of sector 9, or of the first sector still ruined once 9 has
 * been healed (by this Spire), so it always has ground to heal; a rebuild then moves it and says so.
 */
final class SpireExhibit implements Exhibit {
    /** The sector it stands in while that is still ruined. */
    static final int SECTOR = 9;
    private static final int HALF = 8;
    /** The Spire, on the near edge of its tower, the tower's centre at the anchor. */
    static final BlockPos SPIRE = new BlockPos(0, 0, -SpireTower.HALF);
    static final Direction FACING = Direction.SOUTH;
    /** The motor on the Spire's back, its shaft into it. */
    static final BlockPos MOTOR = SPIRE.north();

    @Override
    public String id() {
        return "earth_spire";
    }

    @Override
    public Wing wing() {
        return Wing.EARTH;
    }

    @Override
    public int slot() {
        return 2;
    }

    @Override
    public ResourceKey<Level> dimension() {
        return RuinedEarth.DIMENSION;
    }

    @Override
    public Footprint bounds() {
        return new Footprint(-HALF, -24, -HALF, HALF, 12, HALF);
    }

    /** The middle of sector 9; {@link #anchor} moves it on if that sector is healed. */
    @Override
    public BlockPos slotAnchor(ShowcaseGrid grid) {
        return centre(SECTOR, RuinedTerrain.BASE_Y + 1);
    }

    @Override
    public BlockPos anchor(ServerLevel level, BlockPos slotAnchor) {
        int sector = sector(SectorMap.of(level));
        BlockPos centre = centre(sector, 0);
        return centre.atY(EarthGround.surface(level, centre.getX(), centre.getZ()) + 1);
    }

    /** Sector 9 while it is ruined, else the first ruined sector, else 9 still. Pure. */
    static int sector(SectorMap map) {
        if (!map.isRestored(SECTOR)) {
            return SECTOR;
        }
        for (int sector = 0; sector < Sectors.COUNT; sector++) {
            if (!map.isRestored(sector)) {
                return sector;
            }
        }
        return SECTOR;
    }

    static BlockPos centre(int sector, int y) {
        return new BlockPos(Sectors.minX(sector) + Sectors.SIZE / 2, y, Sectors.minZ(sector) + Sectors.SIZE / 2);
    }

    @Override
    public List<String> label() {
        return List.of("Terraforming Spire, on ruined ground",
                "Load it from the chest: right-click it with",
                "the catalyst core and every bucket",
                "Scroll the motor behind it to 32 RPM or more",
                "Right-click the Spire: it charges, then fires",
                "A wave heals this sector, ground and sky",
                "Goggles show its charge and what it lacks");
    }

    @Override
    public List<ItemStack> supplies(ServerLevel level) {
        List<ItemStack> supplies = new ArrayList<>();
        supplies.add(new ItemStack(ModMaterials.ATMOSPHERIC_CATALYST_CORE.get(), Math.max(1, Config.SPIRE_CATALYSTS.get())));
        supplies.addAll(Supplies.buckets(ModFluids.PURIFIED_WATER.source().get(), buckets(Config.SPIRE_WATER.get())));
        supplies.addAll(Supplies.buckets(ModFluids.BIO_NUTRIENT_SLURRY.source().get(), buckets(Config.SPIRE_SLURRY.get())));
        supplies.addAll(Supplies.buckets(ModFluids.OXYGEN_GAS.source().get(), buckets(Config.SPIRE_OXYGEN.get())));
        supplies.add(Supplies.of("create:goggles", 1));
        return supplies;
    }

    private static int buckets(int millibuckets) {
        return (millibuckets + 999) / 1000;
    }

    @Override
    public void plan(Site site, Plan plan) {
        // The whole room level with the tower's floor, so its column is free and the label stands on the ground.
        EarthGround.regrow(plan, site, EarthGround.levelled(site, site.anchor().getY() - 1, new BlockPos(-HALF, 0, -HALF), new BlockPos(HALF, 0, HALF)));
        List<Placed> blocks = new ArrayList<>();
        blocks.add(new Placed(SPIRE, ModBlocks.TERRAFORMING_SPIRE.get().defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, FACING)));
        BlockState frame = ModBlocks.SCAFFOLD.get().defaultBlockState();
        for (BlockPos cell : SpireTower.frame(SPIRE, FACING)) {
            blocks.add(new Placed(cell, frame));
        }
        blocks.add(new Placed(MOTOR, AllBlocks.CREATIVE_MOTOR.get().defaultBlockState().setValue(DirectionalKineticBlock.FACING, FACING)));
        plan.blocks(blocks);
        plan.then("stop the motor", at -> Plan.stopMotors(at, MOTOR, MOTOR));
        plan.then("assemble the tower", at -> {
            if (!(at.level().getBlockEntity(at.at(SPIRE)) instanceof SpireBlockEntity spire)) {
                throw new IllegalStateException("no Spire at " + at.at(SPIRE));
            }
            SpireAssembly.Result result = SpireAssembly.assemble(spire);
            if (result != SpireAssembly.Result.ASSEMBLED) {
                throw new IllegalStateException("the tower did not assemble: " + result);
            }
        });
        int sector = Sectors.at(site.anchor().getX(), site.anchor().getZ());
        if (sector != SECTOR) {
            plan.then("say where it went", at -> Say.to(at, at.exhibit().id() + ": sector " + SECTOR + " is healed, so the Spire stands in sector " + sector));
        }
    }

    @Override
    public TestScenes.View view(Site site) {
        return EarthGround.standing(site, 0, bounds().minZ() - 6, 0f, -12f);
    }

    @Override
    public List<String> check(Site site) {
        List<String> problems = new ArrayList<>(EarthGround.problems(site));
        if (!(site.level().getBlockEntity(site.at(SPIRE)) instanceof SpireBlockEntity spire)) {
            problems.add("no Spire at " + site.at(SPIRE).toShortString());
            return problems;
        }
        if (!spire.assembled()) {
            problems.add("the Spire's tower is not assembled");
        }
        if (SectorMap.of(site.level()).isRestored(spire.sector())) {
            problems.add("the Spire stands in sector " + spire.sector() + ", which is healed already");
        }
        if (spire.charging() || spire.running() || !spire.catalyst().getStackInSlot(0).isEmpty() || spire.waterTank().getFluidAmount() > 0
                || spire.slurryTank().getFluidAmount() > 0 || spire.oxygenTank().getFluidAmount() > 0) {
            problems.add("the Spire is not idle and empty");
        }
        return problems;
    }
}
