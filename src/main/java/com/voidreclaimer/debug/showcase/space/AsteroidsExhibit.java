package com.voidreclaimer.debug.showcase.space;

import com.voidreclaimer.api.VoidReclaimerRegistries;
import com.voidreclaimer.api.asteroid.AsteroidVein;
import com.voidreclaimer.asteroid.AsteroidBody;
import com.voidreclaimer.asteroid.AsteroidChunkGenerator;
import com.voidreclaimer.asteroid.AsteroidVeins;
import com.voidreclaimer.debug.showcase.Exhibit;
import com.voidreclaimer.debug.showcase.Footprint;
import com.voidreclaimer.debug.showcase.Labels;
import com.voidreclaimer.debug.showcase.Placed;
import com.voidreclaimer.debug.showcase.Plan;
import com.voidreclaimer.debug.showcase.Site;
import com.voidreclaimer.debug.showcase.Supplies;
import com.voidreclaimer.debug.showcase.Wing;
import com.voidreclaimer.display.HoloProjectorBlockEntity;
import com.voidreclaimer.dust.DustKinds;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.registry.ModItems;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * Asteroids, made up but written block by block as the deep space generator writes them ({@link AsteroidChunkGenerator#fillAsteroids}): a
 * small rock of each dust kind, and a large metallic one cut in half, so its veins of ore, stone and rich rock show on the cut face.
 */
public final class AsteroidsExhibit implements Exhibit {
    public static final AsteroidsExhibit INSTANCE = new AsteroidsExhibit();
    private static final Footprint BOUNDS = new Footprint(-60, -2, -20, 59, 52, 32);

    /** A rock of the exhibit, around a place from the anchor, and whether it is cut open to show its inside to the front. */
    record Rock(String name, AsteroidBody body, boolean cut) {}

    private AsteroidsExhibit() {}

    @Override
    public String id() {
        return "asteroids";
    }

    @Override
    public Wing wing() {
        return Wing.SPACE;
    }

    @Override
    public int slot() {
        return 0;
    }

    @Override
    public int span() {
        return 2;
    }

    @Override
    public Footprint bounds() {
        return BOUNDS;
    }

    @Override
    public List<String> label() {
        return List.of("Asteroids: a small rock of each dust kind,",
                "and a big metallic one cut open to show",
                "its veins of ore, stone and rich rock",
                "Rock breaks only with drill-type tools:",
                "the Drill, the Harvester or the Mining Laser",
                "Drill too much in one spot and the rock",
                "fractures: it carves a loose slab off",
                "The Ore Prospector marks the nearest ore");
    }

    @Override
    public List<ItemStack> supplies(ServerLevel level) {
        return List.of(new ItemStack(ModItems.MECHANICAL_DRILL.get()), new ItemStack(ModItems.MATTER_HARVESTER.get()),
                new ItemStack(ModItems.ORE_PROSPECTOR.get()), new ItemStack(ModItems.MINING_LASER.get()));
    }

    /** The rocks, from the anchor: fixed sizes and seeds, so every build is the same. */
    static List<Rock> rocks() {
        List<Rock> rocks = new ArrayList<>();
        String[] names = {"Silicate", "Ice", "Carbon", "Metallic"};
        var kinds = List.of(DustKinds.SILICATE, DustKinds.ICE, DustKinds.CARBON, DustKinds.METALLIC);
        for (int i = 0; i < kinds.size(); i++) {
            Vec3 middle = new Vec3(-50 + 14 * i, 9, 0);
            rocks.add(new Rock(names[i] + " rock", new AsteroidBody(middle, 5, 4.4, 4.7, kinds.get(i), 0x5C0A_0001L + i, AsteroidBody.Size.SMALL), false));
        }
        rocks.add(new Rock("Metallic, cut open: ore, stone and rich rock",
                new AsteroidBody(new Vec3(29, 26, 4), 22, 18, 20, DustKinds.METALLIC, 0x5C0A_0B16L, AsteroidBody.Size.LARGE), true));
        return rocks;
    }

    /** Every block of the rocks from the anchor, as the generator chooses them: its rock, or the vein at each block. */
    static Map<BlockPos, BlockState> blocks(Collection<AsteroidVein> veins) {
        Map<BlockPos, BlockState> blocks = new LinkedHashMap<>();
        for (Rock rock : rocks()) {
            AsteroidBody body = rock.body();
            BlockState stone = AsteroidChunkGenerator.blockFor(body.kind());
            List<AsteroidVein> here = AsteroidVeins.of(body, veins);
            double reach = body.maxExtent();
            Vec3 c = body.center();
            for (int x = Mth.floor(c.x - reach); x <= Mth.ceil(c.x + reach); x++) {
                for (int y = Mth.floor(c.y - reach); y <= Mth.ceil(c.y + reach); y++) {
                    for (int z = Mth.floor(c.z - reach); z <= Mth.ceil(c.z + reach); z++) {
                        if (rock.cut() && z + 0.5 < c.z || !body.contains(x + 0.5, y + 0.5, z + 0.5)) {
                            continue;
                        }
                        AsteroidVein vein = AsteroidVeins.at(body, here, x + 0.5, y + 0.5, z + 0.5);
                        BlockState state = vein == null ? stone
                                : BuiltInRegistries.BLOCK.getOptional(vein.block()).map(Block::defaultBlockState).orElse(stone);
                        blocks.put(new BlockPos(x, y, z), state);
                    }
                }
            }
        }
        return blocks;
    }

    private static List<AsteroidVein> veins(ServerLevel level) {
        return level.registryAccess().registryOrThrow(VoidReclaimerRegistries.ASTEROID_VEIN).stream().toList();
    }

    @Override
    public void plan(Site site, Plan plan) {
        SpaceParts.walkway(plan, BOUNDS);
        List<Placed> rock = new ArrayList<>();
        blocks(veins(site.level())).forEach((at, state) -> rock.add(new Placed(at, state)));
        plan.blocks(rock);
        plan.then("name the rocks", at -> {
            for (Rock each : rocks()) {
                Vec3 c = each.body().center();
                HoloProjectorBlockEntity holo = Labels.projector(at, at.at(Mth.floor(c.x), 0, BOUNDS.minZ() + SpaceParts.WALK_DEPTH + 2));
                holo.setLines(List.of(each.name()));
                holo.setBillboard(true);
            }
        });
    }

    @Override
    public List<String> check(Site site) {
        List<String> problems = new ArrayList<>();
        ServerLevel level = site.level();
        int wrong = 0;
        int ores = 0;
        int rich = 0;
        BlockPos first = null;
        for (Map.Entry<BlockPos, BlockState> block : blocks(veins(level)).entrySet()) {
            BlockState there = level.getBlockState(site.at(block.getKey()));
            if (!there.is(block.getValue().getBlock())) {
                wrong++;
                first = first == null ? block.getKey() : first;
            } else if (there.is(ModBlocks.ASTEROID_ORES)) {
                ores++;
            } else if (there.is(ModBlocks.RICH_ROCK)) {
                rich++;
            }
        }
        if (wrong > 0) {
            problems.add(wrong + " blocks of the rocks are not what the generator would put there, the first at " + first);
        }
        if (ores == 0 || rich == 0) {
            problems.add("the rocks show " + ores + " ore and " + rich + " rich rock blocks: the cut should show both");
        }
        for (Rock each : rocks()) {
            Vec3 c = each.body().center();
            if (!(level.getBlockEntity(site.at(Mth.floor(c.x), 0, BOUNDS.minZ() + SpaceParts.WALK_DEPTH + 2)) instanceof HoloProjectorBlockEntity)) {
                problems.add("no name under " + each.name());
            }
        }
        return problems;
    }
}
