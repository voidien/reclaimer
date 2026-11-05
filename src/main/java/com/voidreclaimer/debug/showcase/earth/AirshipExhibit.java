package com.voidreclaimer.debug.showcase.earth;

import com.simibubi.create.AllBlocks;
import com.simibubi.create.content.kinetics.base.DirectionalKineticBlock;
import com.simibubi.create.content.kinetics.motor.CreativeMotorBlockEntity;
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
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.registry.ModFluids;
import com.voidreclaimer.ship.HelmBlock;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import org.joml.Vector3dc;

/**
 * An airship of our kit on healed Earth, near the village: a shell of Airship Envelope over an Aeronautics Hot Air Burner, a Gondola Hull
 * deck, two Airship Propellers and a Bio Engine at the stern on stopped creative motors, and a Helm at the bow. It is assembled a block
 * above a slag cradle and settles onto it, since Earth has gravity. Built idle: the burner's lever off, the engine dry, the motors at 0 RPM.
 */
final class AirshipExhibit implements Exhibit {
    /** Its spot: in sector 10, north of the village, on the way from the gate. */
    static final BlockPos SPOT = new BlockPos(128, RuinedTerrain.BASE_Y + 1, 56);
    private static final ResourceLocation BURNER = ResourceLocation.parse("aeronautics:adjustable_burner");
    /** The deck's level, a block above the cradle's top so the cradle is not assembled with it. */
    static final int DECK = 3;
    private static final int CRADLE_TOP = DECK - 2;
    /** The deck runs along x, the bow east. */
    private static final int DECK_HALF_LENGTH = 6;
    private static final int DECK_HALF_WIDTH = 2;
    /** The balloon: a hollow box of envelope on the deck, nine across and seven tall. */
    private static final int ENVELOPE_HALF = 4;
    private static final int ENVELOPE_TOP = DECK + 7;
    /** The burner sits in the deck's north row, under a hole in the envelope's floor, and its lever hangs from the envelope beside it. */
    static final BlockPos BURNER_AT = new BlockPos(0, DECK, -DECK_HALF_WIDTH);
    static final BlockPos LEVER = BURNER_AT.north();
    static final BlockPos ENGINE = new BlockPos(-DECK_HALF_LENGTH - 1, DECK, 0);
    static final BlockPos ENGINE_MOTOR = ENGINE.east();
    static final BlockPos HELM = new BlockPos(DECK_HALF_LENGTH - 1, DECK + 1, 0);
    private static final List<BlockPos> PROPELLER_MOTORS = List.of(new BlockPos(-DECK_HALF_LENGTH - 1, DECK, -DECK_HALF_WIDTH),
            new BlockPos(-DECK_HALF_LENGTH - 1, DECK, DECK_HALF_WIDTH));
    private static final int MOST_BLOCKS = 4096;

    @Override
    public String id() {
        return "earth_airship";
    }

    @Override
    public Wing wing() {
        return Wing.EARTH;
    }

    @Override
    public int slot() {
        return 4;
    }

    @Override
    public ResourceKey<Level> dimension() {
        return RuinedEarth.DIMENSION;
    }

    @Override
    public boolean needsSable() {
        return true;
    }

    @Override
    public Footprint bounds() {
        return new Footprint(-12, -8, -10, 12, ENVELOPE_TOP + 4, 10);
    }

    @Override
    public BlockPos slotAnchor(ShowcaseGrid grid) {
        return SPOT;
    }

    @Override
    public BlockPos anchor(ServerLevel level, BlockPos slotAnchor) {
        return slotAnchor.atY(EarthGround.surface(level, slotAnchor.getX(), slotAnchor.getZ()) + 1);
    }

    @Override
    public List<String> label() {
        return List.of("Airship: our envelope, gondola hull, propellers",
                "and Bio Engine round an Aeronautics burner",
                "Flip the lever under the balloon: it fills",
                "Scroll the motors up: the propellers push",
                "Pipe slurry into the Bio Engine (tank, pump,",
                "pipes and a motor in the chest), then sit at",
                "the Helm: it steers with the engine");
    }

    @Override
    public List<ItemStack> supplies(ServerLevel level) {
        List<ItemStack> supplies = new ArrayList<>(Supplies.buckets(ModFluids.BIO_NUTRIENT_SLURRY.source().get(), 4));
        supplies.add(Supplies.of("create:fluid_tank", 1));
        supplies.add(Supplies.of("create:mechanical_pump", 1));
        supplies.add(Supplies.of("create:fluid_pipe", 8));
        supplies.add(Supplies.creativeMotor(1));
        return supplies;
    }

    static BlockState motor(Direction shaft) {
        return AllBlocks.CREATIVE_MOTOR.get().defaultBlockState().setValue(DirectionalKineticBlock.FACING, shaft);
    }

    /** The ship's blocks from the anchor, before it is assembled, and the cradle under it. */
    static List<Placed> blocks() {
        List<Placed> blocks = new ArrayList<>();
        BlockState slag = ModBlocks.ASHEN_SLAG.get().defaultBlockState();
        for (int x : new int[] {-ENVELOPE_HALF, ENVELOPE_HALF}) {
            for (int z = -DECK_HALF_WIDTH; z <= DECK_HALF_WIDTH; z++) {
                for (int y = 0; y <= CRADLE_TOP; y++) {
                    blocks.add(new Placed(new BlockPos(x, y, z), slag));
                }
            }
        }
        BlockState hull = ModBlocks.GONDOLA_HULL.get().defaultBlockState();
        for (int x = -DECK_HALF_LENGTH; x <= DECK_HALF_LENGTH; x++) {
            for (int z = -DECK_HALF_WIDTH; z <= DECK_HALF_WIDTH; z++) {
                BlockPos at = new BlockPos(x, DECK, z);
                if (!at.equals(BURNER_AT) && !at.equals(ENGINE_MOTOR)) {
                    blocks.add(new Placed(at, hull));
                }
            }
        }
        blocks.add(new Placed(BURNER_AT, BuiltInRegistries.BLOCK.get(BURNER).defaultBlockState()));
        BlockState envelope = ModBlocks.AIRSHIP_ENVELOPE.get().defaultBlockState();
        for (int x = -ENVELOPE_HALF; x <= ENVELOPE_HALF; x++) {
            for (int y = DECK + 1; y <= ENVELOPE_TOP; y++) {
                for (int z = -ENVELOPE_HALF; z <= ENVELOPE_HALF; z++) {
                    boolean shell = Math.abs(x) == ENVELOPE_HALF || Math.abs(z) == ENVELOPE_HALF || y == DECK + 1 || y == ENVELOPE_TOP;
                    if (shell && !new BlockPos(x, y, z).equals(BURNER_AT.above())) {
                        blocks.add(new Placed(new BlockPos(x, y, z), envelope));
                    }
                }
            }
        }
        // Off, hanging from the envelope's floor beside the burner: a lever powers what it touches.
        blocks.add(new Placed(LEVER, Blocks.LEVER.defaultBlockState().setValue(LeverBlock.FACE, AttachFace.CEILING)
                .setValue(LeverBlock.FACING, Direction.NORTH).setValue(LeverBlock.POWERED, false)));
        // The stern: the engine's nozzle and both propellers face west, so they push east; each turns on a motor of its own.
        blocks.add(new Placed(ENGINE_MOTOR, motor(Direction.WEST)));
        blocks.add(new Placed(ENGINE, ModBlocks.BIO_ENGINE.get().defaultBlockState().setValue(DirectionalKineticBlock.FACING, Direction.WEST)));
        for (BlockPos at : PROPELLER_MOTORS) {
            blocks.add(new Placed(at, motor(Direction.WEST)));
            blocks.add(new Placed(at.west(), ModBlocks.AIRSHIP_PROPELLER.get().defaultBlockState().setValue(DirectionalKineticBlock.FACING, Direction.WEST)));
        }
        blocks.add(new Placed(HELM, ModBlocks.HELM.get().defaultBlockState().setValue(HelmBlock.FACING, Direction.EAST)));
        return blocks;
    }

    @Override
    public void plan(Site site, Plan plan) {
        EarthGround.regrow(plan, site, EarthGround.levelled(site, site.anchor().getY() - 1, new BlockPos(-12, 0, -10), new BlockPos(12, 0, 10)));
        plan.blocks(blocks());
        plan.then("stop the motors", at -> Plan.stopMotors(at, new BlockPos(-DECK_HALF_LENGTH - 2, DECK, -DECK_HALF_WIDTH), new BlockPos(DECK_HALF_LENGTH, DECK, DECK_HALF_WIDTH)));
        plan.assemble(site.shipName(0), new BlockPos(1, DECK, 0), MOST_BLOCKS, null);
        // It falls the block onto its cradle.
        plan.waitTicks(40);
    }

    @Override
    public TestScenes.View view(Site site) {
        return EarthGround.standing(site, 0, bounds().minZ() - 8, 0f, -10f);
    }

    @Nullable
    static ServerSubLevel ship(Site site) {
        SubLevelContainer container = SubLevelContainer.getContainer(site.level());
        if (container == null) {
            return null;
        }
        for (Object any : container.getAllSubLevels()) {
            if (any instanceof ServerSubLevel ship && !ship.isRemoved() && site.shipName(0).equals(ship.getName())) {
                return ship;
            }
        }
        return null;
    }

    @Override
    public List<String> check(Site site) {
        List<String> problems = new ArrayList<>(EarthGround.problems(site));
        ServerSubLevel ship = ship(site);
        if (ship == null) {
            problems.add("no ship named " + site.shipName(0));
            return problems;
        }
        int envelope = 0;
        int propellers = 0;
        List<String> parts = new ArrayList<>();
        for (BlockPos at : com.voidreclaimer.station.StationAssembly.blocksOf(site.level(), ship)) {
            BlockState state = site.level().getBlockState(at);
            if (state.is(ModBlocks.AIRSHIP_ENVELOPE.get())) {
                envelope++;
            } else if (state.is(ModBlocks.AIRSHIP_PROPELLER.get())) {
                propellers++;
            } else if (state.is(ModBlocks.BIO_ENGINE.get())) {
                parts.add("engine");
            } else if (state.is(ModBlocks.HELM.get())) {
                parts.add("helm");
            } else if (state.is(BuiltInRegistries.BLOCK.get(BURNER))) {
                parts.add("burner");
                if (state.hasProperty(BlockStateProperties.POWERED) && state.getValue(BlockStateProperties.POWERED)) {
                    problems.add("the burner is lit");
                }
            } else if (state.is(Blocks.LEVER) && state.getValue(LeverBlock.POWERED)) {
                problems.add("the burner's lever is on");
            }
            if (site.level().getBlockEntity(at) instanceof CreativeMotorBlockEntity motor && motor.generatedSpeed.getValue() != 0) {
                problems.add("a motor aboard runs at " + motor.generatedSpeed.getValue() + " RPM");
            }
            if (site.level().getBlockEntity(at) instanceof com.voidreclaimer.ship.ChemicalThrusterBlockEntity engine && engine.tank().getFluidAmount() > 0) {
                problems.add("the engine is fuelled");
            }
        }
        if (envelope < 100 || propellers != PROPELLER_MOTORS.size() || !parts.containsAll(List.of("engine", "helm", "burner"))) {
            problems.add("the ship is missing parts: " + envelope + " envelope, " + propellers + " propellers, " + parts);
        }
        Vector3dc at = ship.logicalPose().position();
        double dx = at.x() - (site.anchor().getX() + 0.5);
        double dz = at.z() - (site.anchor().getZ() + 0.5);
        double dy = at.y() - site.anchor().getY();
        if (Math.abs(dx) > 8 || Math.abs(dz) > 5 || dy < -1 || dy > ENVELOPE_TOP + 2) {
            problems.add("the ship is not resting on its cradle: it is at " + at + " for an anchor at " + site.anchor().toShortString());
        }
        return problems;
    }
}
