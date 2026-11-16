package com.voidreclaimer.debug.showcase.factory;

import com.simibubi.create.AllRecipeTypes;
import com.simibubi.create.content.kinetics.belt.BeltBlockEntity;
import com.simibubi.create.content.kinetics.belt.transport.TransportedItemStack;
import com.simibubi.create.content.kinetics.deployer.DeployerApplicationRecipe;
import com.simibubi.create.content.kinetics.millstone.MillstoneBlockEntity;
import com.simibubi.create.content.kinetics.motor.CreativeMotorBlockEntity;
import com.simibubi.create.content.logistics.depot.DepotBlockEntity;
import com.simibubi.create.content.processing.burner.BlazeBurnerBlock;
import com.simibubi.create.content.processing.recipe.HeatCondition;
import com.simibubi.create.content.processing.recipe.ProcessingRecipe;
import com.simibubi.create.content.processing.sequenced.SequencedAssemblyRecipe;
import com.voidreclaimer.debug.showcase.Site;
import com.voidreclaimer.fabricator.FabricatorBlockEntity;
import com.voidreclaimer.registry.ModMaterials;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Predicate;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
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
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemHandlerHelper;

/**
 * How a visitor starts each factory exhibit: its motors scrolled up as its label says, and fed where its label says to feed it (a
 * chest, a Depot, a tank, a Deployer's hand), with what it should make once it runs. {@code /void_reclaimer showcase run <exhibit>}
 * starts a built one ({@link #begin}); {@link FactoryRunGameTests} starts each one the same way on a fresh build and waits for that.
 */
public final class FactoryRuns {
    /** The speed every label asks for. */
    static final int RPM = 64;

    private FactoryRuns() {}

    /**
     * How a visitor runs one exhibit. {@code speeds} are the motors scrolled to other than {@link #RPM}, from the rig's corner;
     * {@code start} feeds it; {@code place} puts on what must wait for its machines to settle (a belt's first item), false until it
     * could; {@code made} is null until it has made something, then an empty text, or what is wrong.
     */
    record Run(String id, int limit, Map<BlockPos, Integer> speeds, Consumer<Site> start, Predicate<Site> place, Function<Site, String> made) {
        Run(String id, int limit, Map<BlockPos, Integer> speeds, Consumer<Site> start, Function<Site, String> made) {
            this(id, limit, speeds, start, site -> true, made);
        }

        Run(String id, int limit, Consumer<Site> start, Function<Site, String> made) {
            this(id, limit, Map.of(), start, made);
        }
    }

    /** Every exhibit a visitor can start, in the wing's order. */
    static List<Run> runs() {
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
                new Run("assembly", 900, Map.of(), FactoryRuns::startAssembly, site -> putOnBelt(site, AssemblyExhibit.recipe(level(site))), site -> {
                    SequencedAssemblyRecipe recipe = AssemblyExhibit.recipe(level(site));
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
    static void startAssembly(Site site) {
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
        if (!(level(site).getBlockEntity(site.at(AssemblyExhibit.START.offset(0, 1, 0))) instanceof BeltBlockEntity start)
                || start.getControllerBE() == null) {
            return false;
        }
        var belt = start.getControllerBE();
        if (belt.getMovementFacing() != Direction.EAST) {
            throw new IllegalStateException("at " + RPM + " RPM, as its label says, the belt runs " + belt.getMovementFacing() + ", away from its machines");
        }
        var item = new TransportedItemStack(recipe.getIngredient().getItems()[0].copyWithCount(1));
        item.beltPosition = 0.5f;
        item.prevBeltPosition = 0.5f;
        belt.getInventory().addItem(item);
        return true;
    }

    /** What {@link #begin} did. {@code placed} is false while something must still go on once the machines settle (a belt's first item). */
    public record Outcome(boolean started, boolean placed, String text) {}

    /** Every exhibit {@link #begin} can start, in the wing's order. */
    public static List<String> ids() {
        return runs().stream().map(Run::id).toList();
    }

    /**
     * Starts the exhibit built at {@code site} all at once, as its label tells a visitor to, and says what it did. A room that is not as
     * it was built (a block broken, a chest full) is said, not thrown.
     */
    public static Outcome begin(Site site) {
        String id = site.exhibit().id();
        Optional<Run> run = byId(id);
        if (run.isEmpty()) {
            return new Outcome(false, false, id + " has nothing to start; these do: " + String.join(", ", ids()));
        }
        try {
            start(site, run.get());
            if (!run.get().place().test(site)) {
                return new Outcome(true, false, "Started " + id + ", but its belt has not set itself up yet: put the base on its first block");
            }
            return new Outcome(true, true, "Started " + id + ": its motors scrolled up and fed as its label says");
        } catch (RuntimeException e) {
            return new Outcome(false, false, "Could not start " + id + " (" + e + "): build it again with showcase build " + id);
        }
    }

    /** The run of exhibit {@code id}, if it has one. */
    static Optional<Run> byId(String id) {
        return runs().stream().filter(run -> run.id().equals(id)).findFirst();
    }

    /** Scrolls the room's motors up and feeds it, as its label tells a visitor to. */
    static void start(Site site, Run run) {
        scroll(site, run.speeds(), RPM);
        run.start().accept(site);
    }

    /** Scrolls every creative motor in the room to {@code rpm}, or to its own speed in {@code speeds}. */
    static void scroll(Site site, Map<BlockPos, Integer> speeds, int rpm) {
        BoundingBox box = site.bounds();
        BlockPos.betweenClosed(box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ()).forEach(at -> {
            if (level(site).getBlockEntity(at) instanceof CreativeMotorBlockEntity motor) {
                BlockPos rel = at.subtract(site.at(FactoryExhibit.CORNER));
                motor.generatedSpeed.setValue(speeds.getOrDefault(rel, rpm));
            }
        });
    }

    static ServerLevel level(Site site) {
        return site.level();
    }

    static BlockPos corner(Site site, int x, int y, int z) {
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
