package com.voidreclaimer.debug.showcase.factory;

import com.simibubi.create.AllRecipeTypes;
import com.simibubi.create.content.kinetics.deployer.DeployerApplicationRecipe;
import com.simibubi.create.content.kinetics.millstone.MillstoneBlockEntity;
import com.simibubi.create.content.kinetics.motor.CreativeMotorBlockEntity;
import com.simibubi.create.content.logistics.depot.DepotBlockEntity;
import com.simibubi.create.content.processing.burner.BlazeBurnerBlock;
import com.simibubi.create.content.processing.recipe.HeatCondition;
import com.simibubi.create.content.processing.recipe.ProcessingRecipe;
import com.simibubi.create.content.processing.sequenced.SequencedAssemblyRecipe;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.debug.showcase.Exhibit;
import com.voidreclaimer.debug.showcase.Showcase;
import com.voidreclaimer.debug.showcase.ShowcaseBuilder;
import com.voidreclaimer.debug.showcase.ShowcaseGrid;
import com.voidreclaimer.debug.showcase.Site;
import com.voidreclaimer.fabricator.FabricatorBlockEntity;
import com.voidreclaimer.registry.ModMaterials;
import com.voidreclaimer.space.ModDimensions;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;
import java.util.function.Function;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestGenerator;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestFunction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.crafting.SizedFluidIngredient;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemHandlerHelper;

/**
 * Each factory exhibit works once a visitor starts it: built through the real showcase builder, its motors scrolled up as its label
 * says, fed where its label says to feed it (a chest, a Depot, a tank, a Deployer's hand), until it makes what it should. The generated
 * {@code showcase_<id>} tests prove it is built idle and the same every time; these prove the idle machine is one that runs. Run them
 * with {@code tools/gametest.sh main FactoryRun}.
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
public final class FactoryRunGameTests {
    /** Far from the generated tests' grids, which run along z 0. */
    private static final ShowcaseGrid GRID = new ShowcaseGrid(new BlockPos(400_000, 600, 40_000));
    private static final int RPM = 64;
    private static final int BUILD_TICKS = 400;

    private FactoryRunGameTests() {}

    /**
     * How a visitor runs one exhibit. {@code speeds} are the motors scrolled to other than {@link #RPM}, from the rig's corner;
     * {@code start} feeds it; {@code made} is null until it has made something, then an empty text, or what is wrong.
     */
    private record Run(String id, int limit, Map<BlockPos, Integer> speeds, Consumer<Site> start, Function<Site, String> made) {
        Run(String id, int limit, Consumer<Site> start, Function<Site, String> made) {
            this(id, limit, Map.of(), start, made);
        }
    }

    private static List<Run> runs() {
        // Whether the frame's base is on the belt yet: the belt sets itself up over a few ticks, so it goes on once there is one.
        boolean[] onBelt = {false};
        return List.of(
                new Run("electrolyzer", 600, site -> fluids(site, 2, 1, 4).fill(new FluidStack(net.minecraft.world.level.material.Fluids.WATER, 4_000), IFluidHandler.FluidAction.EXECUTE),
                        site -> fluids(site, 2, 1, 0).getFluidInTank(0).isEmpty() ? null : ""),
                new Run("spinner", 400, site -> insert(items(site, 2, 4, 2), new ItemStack(ModMaterials.HIGH_PURITY_GRAPHITE.get(), 4)),
                        site -> holds(items(site, 2, 1, 3), ModMaterials.CARBON_THREAD.get())),
                new Run("cloud_siphon", 900, site -> {}, site -> items(site, 2, 1, 3).getStackInSlot(0).isEmpty() ? null : ""),
                basin("heater", new BlockPos(3, 3, 2), new BlockPos(2, 2, 2), site -> Machines.mixing(site.level(), HeatCondition.HEATED),
                        site -> insert(items(site, 2, 1, 2), new ItemStack(ModMaterials.CARBON_FLAKES.get(), 2))),
                new Run("fabricator", 200, site -> ((FabricatorBlockEntity) site.level().getBlockEntity(site.at(0, 1, 0))).output().insertItem(0, new ItemStack(Items.IRON_INGOT), false),
                        site -> holds(level(site).getCapability(Capabilities.ItemHandler.BLOCK, site.at(1, 0, 0), null), Items.IRON_INGOT)),
                depot("press", AllRecipeTypes.PRESSING.getType(), new BlockPos(2, 1, 2), site -> {}),
                depot("fan", AllRecipeTypes.SPLASHING.getType(), new BlockPos(3, 1, 2), site -> level(site).setBlock(corner(site, 2, 1, 2), Blocks.WATER.defaultBlockState(), 3)),
                basin("mixer", new BlockPos(3, 2, 2), new BlockPos(2, 1, 2), site -> Machines.mixing(site.level(), HeatCondition.NONE), site -> {}),
                basin("mixer_heated", new BlockPos(3, 3, 2), new BlockPos(2, 2, 2), site -> Machines.mixing(site.level(), HeatCondition.HEATED), site -> {
                    BlockPos burner = corner(site, 2, 1, 2);
                    BlazeBurnerBlock.tryInsert(level(site).getBlockState(burner), level(site), burner, new ItemStack(Items.COAL_BLOCK), false, true, false);
                }),
                basin("compactor", new BlockPos(3, 2, 2), new BlockPos(2, 1, 2), site -> RecipeSupplies.ours(site.level(), AllRecipeTypes.COMPACTING.getType()), site -> {}),
                new Run("millstone", 400, site -> insert(items(site, 2, 4, 2), input(first(site, AllRecipeTypes.MILLING.getType()))),
                        site -> {
                            ItemStack made = ((MillstoneBlockEntity) level(site).getBlockEntity(corner(site, 2, 2, 2))).outputInv.getStackInSlot(0);
                            return made.isEmpty() ? null : sameAs(made, result(site, first(site, AllRecipeTypes.MILLING.getType())));
                        }),
                new Run("crusher", 400, Map.of(new BlockPos(3, 2, 3), -RPM), site -> insert(items(site, 2, 4, 2), input(first(site, AllRecipeTypes.CRUSHING.getType()))),
                        site -> {
                            ItemStack made = depotAt(site, new BlockPos(2, 1, 2)).getHeldItem();
                            return made.isEmpty() ? null : sameAs(made, result(site, first(site, AllRecipeTypes.CRUSHING.getType())));
                        }),
                depot("deployer", AllRecipeTypes.DEPLOYING.getType(), new BlockPos(2, 1, 2), site -> {
                    DeployerApplicationRecipe recipe = (DeployerApplicationRecipe) first(site, AllRecipeTypes.DEPLOYING.getType()).value();
                    items(site, 2, 3, 2).insertItem(0, recipe.getRequiredHeldItem().getItems()[0].copyWithCount(1), false);
                }),
                new Run("assembly", 900, site -> {
                    // The runs are made once for a server, and a warm server runs this one again: nothing is on the new room's belt.
                    onBelt[0] = false;
                    startAssembly(site);
                }, site -> {
                    SequencedAssemblyRecipe recipe = AssemblyExhibit.recipe(level(site));
                    if (!onBelt[0]) {
                        onBelt[0] = putOnBelt(site, recipe);
                        return null;
                    }
                    ItemStack made = ((DepotBlockEntity) level(site).getBlockEntity(site.at(AssemblyExhibit.START.offset(AssemblyExhibit.steps(recipe).size() + 2, 1, 0)))).getHeldItem();
                    return made.isEmpty() ? null : sameAs(made, recipe.getResultItem(level(site).registryAccess()));
                }));
    }

    /** A Basin rig: the first of {@code recipes}' items into the chest over its hopper, its fluids poured into the Basin. */
    private static Run basin(String id, BlockPos chest, BlockPos basin, Function<Site, List<RecipeHolder<?>>> recipes, Consumer<Site> heat) {
        return new Run(id, 600, site -> {
            heat.accept(site);
            ProcessingRecipe<?, ?> recipe = (ProcessingRecipe<?, ?>) recipes.apply(site).get(0).value();
            IItemHandler feed = items(site, chest.getX(), chest.getY(), chest.getZ());
            for (Ingredient ingredient : recipe.getIngredients()) {
                insert(feed, ingredient.getItems()[0].copy());
            }
            IFluidHandler tank = fluids(site, basin.getX(), basin.getY(), basin.getZ());
            for (SizedFluidIngredient fluid : recipe.getFluidIngredients()) {
                tank.fill(fluid.getFluids()[0].copy(), IFluidHandler.FluidAction.EXECUTE);
            }
        }, site -> {
            // What it makes, not what it was given: fed one item at a time a Basin may run another recipe of the chain first, as a
            // player's would (pure silicon dust melts before the carbon powder comes).
            ProcessingRecipe<?, ?> recipe = (ProcessingRecipe<?, ?>) recipes.apply(site).get(0).value();
            IItemHandler items = items(site, basin.getX(), basin.getY(), basin.getZ());
            for (int slot = 0; slot < items.getSlots(); slot++) {
                ItemStack held = items.getStackInSlot(slot);
                if (!held.isEmpty() && recipe.getIngredients().stream().noneMatch(input -> input.test(held))) {
                    return "";
                }
            }
            IFluidHandler fluids = fluids(site, basin.getX(), basin.getY(), basin.getZ());
            for (int tank = 0; tank < fluids.getTanks(); tank++) {
                FluidStack held = fluids.getFluidInTank(tank);
                if (!held.isEmpty() && recipe.getFluidIngredients().stream().noneMatch(input -> input.test(held))) {
                    return "";
                }
            }
            return null;
        });
    }

    /** A Depot rig: the first recipe's input on the Depot, until its result is there. */
    private static Run depot(String id, RecipeType<?> type, BlockPos depot, Consumer<Site> start) {
        return new Run(id, 400, site -> {
            start.accept(site);
            depotAt(site, depot).setHeldItem(input(first(site, type)));
        }, site -> {
            ItemStack held = depotAt(site, depot).getHeldItem();
            ItemStack wanted = result(site, first(site, type));
            return ItemStack.isSameItem(held, wanted) ? "" : null;
        });
    }

    /** Each Deployer gets its step's part, as the label says, and the base goes on the belt's start. */
    private static void startAssembly(Site site) {
        SequencedAssemblyRecipe recipe = AssemblyExhibit.recipe(level(site));
        List<Recipe<?>> steps = AssemblyExhibit.steps(recipe);
        for (int i = 0; i < steps.size(); i++) {
            if (steps.get(i) instanceof DeployerApplicationRecipe deploying) {
                level(site).getCapability(Capabilities.ItemHandler.BLOCK, site.at(AssemblyExhibit.START.offset(1 + i, 3, 0)), null)
                        .insertItem(0, deploying.getRequiredHeldItem().getItems()[0].copyWithCount(4), false);
            }
        }
    }

    /** Puts the base on the belt's first block, as a right-click does, once the belt has set itself up; false until then. */
    private static boolean putOnBelt(Site site, SequencedAssemblyRecipe recipe) {
        if (!(level(site).getBlockEntity(site.at(AssemblyExhibit.START.offset(0, 1, 0))) instanceof com.simibubi.create.content.kinetics.belt.BeltBlockEntity start)
                || start.getControllerBE() == null) {
            return false;
        }
        var belt = start.getControllerBE();
        if (belt.getMovementFacing() != Direction.EAST) {
            throw new IllegalStateException("at " + RPM + " RPM, as its label says, the belt runs " + belt.getMovementFacing() + ", away from its machines");
        }
        var item = new com.simibubi.create.content.kinetics.belt.transport.TransportedItemStack(recipe.getIngredient().getItems()[0].copyWithCount(1));
        item.beltPosition = 0.5f;
        item.prevBeltPosition = 0.5f;
        belt.getInventory().addItem(item);
        return true;
    }

    @GameTestGenerator
    public static Collection<TestFunction> tests() {
        List<TestFunction> tests = new ArrayList<>();
        for (Run run : runs()) {
            String name = "factory_run_" + run.id();
            tests.add(new TestFunction(name, name, VoidReclaimer.MOD_ID + ":empty", BUILD_TICKS + run.limit() + 100, 0L, true, helper -> run(helper, run)));
        }
        return tests;
    }

    private static void run(GameTestHelper helper, Run run) {
        ServerLevel level = helper.getLevel().getServer().getLevel(ModDimensions.DEEP_SPACE);
        Exhibit exhibit = FactoryWing.exhibits().stream().filter(e -> e.id().equals(run.id())).findFirst().orElseThrow();
        Site site = Showcase.site(level.getServer(), exhibit, GRID, null, Set.of());
        BoundingBox box = site.bounds();
        hold(level, box, true);
        AtomicReference<String> built = new AtomicReference<>();
        ShowcaseBuilder.build(site, text -> {
            if (text.startsWith("Built ") || text.startsWith("Could not build ")) {
                built.set(text);
            }
        });
        waitFor(helper, () -> built.get(), BUILD_TICKS, () -> "the build", said -> {
            helper.assertTrue(said.startsWith("Built "), said);
            // A second for belts to find their controller and wheels their gap, as a visitor takes longer than that to get there.
            helper.runAfterDelay(20, () -> {
            scroll(site, run.speeds(), RPM);
            run.start().accept(site);
            waitFor(helper, () -> run.made().apply(site), run.limit(), () -> run.id() + " making something (" + state(site) + ")", made -> {
                helper.assertTrue(made.isEmpty(), run.id() + ": " + made);
                // Left idle, as it was built: a machine still turning in the run's world would go on working for later tests.
                scroll(site, java.util.Map.of(), 0);
                hold(level, box, false);
                helper.succeed();
            });
            });
        });
    }

    private static void waitFor(GameTestHelper helper, java.util.function.Supplier<String> result, int left, java.util.function.Supplier<String> what, Consumer<String> then) {
        String said = result.get();
        if (said != null) {
            then.accept(said);
        } else if (left <= 0) {
            helper.fail("gave up waiting for " + what.get());
        } else {
            helper.runAfterDelay(1, () -> waitFor(helper, result, left - 1, what, then));
        }
    }

    /** Scrolls every creative motor in the room to {@code rpm}, or to its own speed in {@code speeds}. */
    private static void scroll(Site site, Map<BlockPos, Integer> speeds, int rpm) {
        BoundingBox box = site.bounds();
        BlockPos.betweenClosed(box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ()).forEach(at -> {
            if (level(site).getBlockEntity(at) instanceof CreativeMotorBlockEntity motor) {
                BlockPos rel = at.subtract(site.at(FactoryExhibit.CORNER));
                motor.generatedSpeed.setValue(speeds.getOrDefault(rel, rpm));
            }
        });
    }

    /** What the machines in the room are doing, for a failure: each one's speed, and what each block that holds things holds. */
    private static String state(Site site) {
        List<String> seen = new ArrayList<>();
        BoundingBox box = site.bounds();
        BlockPos.betweenClosed(box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ()).forEach(at -> {
            var entity = level(site).getBlockEntity(at);
            if (entity == null || seen.size() >= 24) {
                return;
            }
            String name = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(level(site).getBlockState(at).getBlock()).getPath() + " "
                    + at.subtract(site.at(FactoryExhibit.CORNER)).toShortString();
            List<String> facts = new ArrayList<>();
            if (entity instanceof com.simibubi.create.content.kinetics.base.KineticBlockEntity kinetic) {
                facts.add(kinetic.getSpeed() + " rpm");
            }
            if (entity instanceof com.simibubi.create.content.kinetics.belt.BeltBlockEntity belt && belt.isController()) {
                belt.getInventory().getTransportedItems().forEach(item -> facts.add(item.stack + " at " + item.beltPosition));
            }
            IItemHandler items = level(site).getCapability(Capabilities.ItemHandler.BLOCK, at.immutable(), null);
            if (items != null) {
                for (int slot = 0; slot < items.getSlots(); slot++) {
                    if (!items.getStackInSlot(slot).isEmpty()) {
                        facts.add(items.getStackInSlot(slot).toString());
                    }
                }
            }
            IFluidHandler fluids = level(site).getCapability(Capabilities.FluidHandler.BLOCK, at.immutable(), null);
            if (fluids != null) {
                for (int tank = 0; tank < fluids.getTanks(); tank++) {
                    if (!fluids.getFluidInTank(tank).isEmpty()) {
                        facts.add(fluids.getFluidInTank(tank).getAmount() + " " + fluids.getFluidInTank(tank).getFluid());
                    }
                }
            }
            var state = level(site).getBlockState(at);
            if (state.hasProperty(BlazeBurnerBlock.HEAT_LEVEL)) {
                facts.add("heat " + state.getValue(BlazeBurnerBlock.HEAT_LEVEL));
            }
            if (!facts.isEmpty()) {
                seen.add(name + ": " + String.join(" ", facts));
            }
        });
        level(site).getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, net.minecraft.world.phys.AABB.of(box).inflate(8))
                .forEach(item -> seen.add("loose " + item.getItem() + " at " + item.blockPosition().subtract(site.at(FactoryExhibit.CORNER)).toShortString()));
        BlockPos middle = site.at(FactoryExhibit.CORNER.offset(2, 1, 2));
        seen.add("ticking " + level(site).shouldTickBlocksAt(middle) + ", forced " + level(site).getForcedChunks().contains(net.minecraft.world.level.ChunkPos.asLong(middle))
                + ", time " + level(site).getGameTime());
        return String.join("; ", seen);
    }

    private static void hold(ServerLevel level, BoundingBox box, boolean held) {
        for (int x = box.minX() >> 4; x <= box.maxX() >> 4; x++) {
            for (int z = box.minZ() >> 4; z <= box.maxZ() >> 4; z++) {
                level.setChunkForced(x, z, held);
            }
        }
    }

    private static ServerLevel level(Site site) {
        return site.level();
    }

    private static BlockPos corner(Site site, int x, int y, int z) {
        return site.at(FactoryExhibit.CORNER.offset(x, y, z));
    }

    private static IItemHandler items(Site site, int x, int y, int z) {
        return level(site).getCapability(Capabilities.ItemHandler.BLOCK, corner(site, x, y, z), Direction.UP);
    }

    private static IFluidHandler fluids(Site site, int x, int y, int z) {
        return level(site).getCapability(Capabilities.FluidHandler.BLOCK, corner(site, x, y, z), null);
    }

    private static DepotBlockEntity depotAt(Site site, BlockPos at) {
        return (DepotBlockEntity) level(site).getBlockEntity(corner(site, at.getX(), at.getY(), at.getZ()));
    }

    private static void insert(IItemHandler handler, ItemStack stack) {
        ItemStack left = ItemHandlerHelper.insertItem(handler, stack, false);
        if (!left.isEmpty()) {
            throw new IllegalStateException("no room for " + left);
        }
    }

    /** Empty when {@code handler} holds {@code item}, else null, so it reads as still working. */
    @Nullable
    private static String holds(@Nullable IItemHandler handler, Item item) {
        if (handler == null) {
            return "nothing to look in";
        }
        for (int slot = 0; slot < handler.getSlots(); slot++) {
            if (handler.getStackInSlot(slot).is(item)) {
                return "";
            }
        }
        return null;
    }

    private static RecipeHolder<?> first(Site site, RecipeType<?> type) {
        return RecipeSupplies.ours(site.level(), type).get(0);
    }

    private static ItemStack input(RecipeHolder<?> holder) {
        return holder.value().getIngredients().get(0).getItems()[0].copy();
    }

    private static ItemStack result(Site site, RecipeHolder<?> holder) {
        return holder.value().getResultItem(site.level().registryAccess());
    }

    private static String sameAs(ItemStack made, ItemStack wanted) {
        return ItemStack.isSameItem(made, wanted) ? "" : "made " + made + ", wanted " + wanted;
    }
}
