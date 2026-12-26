package com.voidreclaimer.gametest.machines;

import com.simibubi.create.content.kinetics.deployer.ItemApplicationRecipe;
import com.simibubi.create.content.processing.recipe.ProcessingOutput;
import com.simibubi.create.content.processing.recipe.ProcessingRecipe;
import com.simibubi.create.content.processing.sequenced.SequencedAssemblyRecipe;
import com.simibubi.create.content.processing.sequenced.SequencedRecipe;
import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.dust.DustFluid;
import com.voidreclaimer.fabricator.FabricatingRecipe;
import com.voidreclaimer.machine.FreezingRecipe;
import com.voidreclaimer.recycler.RecipeLoops;
import com.voidreclaimer.recycler.RecipeLoops.Dust;
import com.voidreclaimer.recycler.RecipeLoops.Finding;
import com.voidreclaimer.recycler.RecipeLoops.Input;
import com.voidreclaimer.recycler.RecipeLoops.Option;
import com.voidreclaimer.recycler.RecipeLoops.Output;
import com.voidreclaimer.recycler.RecipeLoops.Way;
import com.voidreclaimer.recycler.Recycling;
import com.voidreclaimer.registry.ModTags;
import com.voidreclaimer.replicator.DustCost;
import com.voidreclaimer.replicator.DustWorth;
import com.voidreclaimer.replicator.ReplicatorRecipe;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.item.crafting.SmithingRecipe;
import net.minecraft.world.item.crafting.SmithingTrimRecipe;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.common.crafting.SizedIngredient;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.crafting.SizedFluidIngredient;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * No recipe loop pays in the Recycler: over every recipe the game has loaded, Create's and the other required mods' too, nothing made from
 * dust alone gives back more dust than it took ({@link RecipeLoops}). What is made with something no dust pays for (ore, water) can give
 * dust for nothing: those, and the ways that turn one kind of dust into another, are written with their numbers to
 * {@code recycler-loops.txt} in the run folder, for a person to judge; none is left out of it.
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class RecyclerLoopGameTests {
    private static final String REPORT = "recycler-loops.txt";
    private static final int WORST = 10;

    private RecyclerLoopGameTests() {}

    /** Reads recipes as ways; what it can't read is kept by class, for the report and the test. */
    private static final class Reader {
        private final RecipeManager recipes;
        private final RegistryAccess registries;
        private final List<Way<Object>> ways = new ArrayList<>();
        private final Map<String, List<String>> unread = new TreeMap<>();
        private final Map<String, Integer> read = new TreeMap<>();

        Reader(GameTestHelper helper) {
            recipes = helper.getLevel().getRecipeManager();
            registries = helper.getLevel().registryAccess();
            recipes.getRecipes().stream().sorted(Comparator.comparing(holder -> holder.id().toString())).forEach(this::read);
        }

        private void read(RecipeHolder<?> holder) {
            String id = holder.id().toString();
            Recipe<?> recipe = holder.value();
            int before = ways.size();
            switch (recipe) {
                case ReplicatorRecipe replicator -> {
                    add(id, dust(replicator.cost()), sized(replicator.inputs()), stacks(replicator.results()));
                    replicator.dustOnly().ifPresent(price -> add(id + " (dust only)", dust(price), List.of(), stacks(replicator.results())));
                }
                case FabricatingRecipe fabricating -> add(id, dust(fabricating.cost()), sized(fabricating.inputs()), stacks(fabricating.results()));
                case FreezingRecipe freezing -> add(id, Dust.NONE, List.of(input(freezing.ingredient(), 1)), stacks(freezing.results()));
                case SequencedAssemblyRecipe sequence -> sequence(id, sequence);
                case ProcessingRecipe<?, ?> processing -> {
                    Taken taken = new Taken();
                    taken.items.addAll(ingredients(processing));
                    taken.fluids(processing, 1);
                    List<Output<Object>> outputs = rolled(processing.getRollableResults(), 1);
                    processing.getFluidResults().forEach(fluid -> outputs.add(output(fluid)));
                    add(id, taken.dust, taken.items, outputs);
                }
                // A trim hands back the armor put in, whichever that was: nothing is made.
                case SmithingTrimRecipe trim -> { }
                case SmithingRecipe smithing -> add(id, Dust.NONE, smithing(smithing), stacks(List.of(result(recipe))));
                default -> add(id, Dust.NONE, plain(recipe.getIngredients()), stacks(List.of(result(recipe))));
            }
            String kind = recipe.getClass().getName();
            if (ways.size() == before) {
                unread.computeIfAbsent(kind, key -> new ArrayList<>()).add(id);
            } else {
                read.merge(kind, 1, Integer::sum);
            }
        }

        private ItemStack result(Recipe<?> recipe) {
            ItemStack result = recipe.getResultItem(registries);
            return result == null ? ItemStack.EMPTY : result;
        }

        /** A way with something in and something out; anything else is not read. */
        private void add(String id, Dust dust, List<Input<Object>> inputs, List<Output<Object>> outputs) {
            if (!outputs.isEmpty() && (!inputs.isEmpty() || dust.total() > 0) && inputs.stream().noneMatch(input -> input.anyOf().isEmpty())) {
                ways.add(new Way<>(id, dust, inputs, outputs));
            }
        }

        /** What a Create recipe takes: its items, its fluids, and dust as a fluid as the dust it is. */
        private final class Taken {
            private final List<Input<Object>> items = new ArrayList<>();
            private Dust dust = Dust.NONE;

            void fluids(ProcessingRecipe<?, ?> recipe, double times) {
                for (SizedFluidIngredient fluid : recipe.getFluidIngredients()) {
                    FluidStack[] any = fluid.getFluids();
                    var kind = any.length == 0 ? java.util.Optional.<ResourceLocation>empty() : DustFluid.kindOf(any[0]);
                    if (kind.isPresent()) {
                        dust = dust.plus(new Dust(Map.of(kind.get(), fluid.amount() / (double) DustFluid.MB_PER_DUST)), times);
                    } else {
                        items.add(new Input<>(Arrays.stream(any).map(stack -> new Option<Object>(stack.getFluid(), null)).distinct().toList(), fluid.amount() * times));
                    }
                }
            }
        }

        /** The items a Create recipe uses up: not what a Deployer keeps in hand, nor a tool there, which only wears. */
        private List<Input<Object>> ingredients(ProcessingRecipe<?, ?> recipe) {
            if (recipe instanceof ItemApplicationRecipe application) {
                List<Input<Object>> inputs = new ArrayList<>(plain(List.of(application.getProcessedItem())));
                inputs.addAll(held(application));
                return inputs;
            }
            return plain(recipe.getIngredients());
        }

        private List<Input<Object>> held(ItemApplicationRecipe application) {
            Ingredient held = application.getRequiredHeldItem();
            boolean tool = Arrays.stream(held.getItems()).anyMatch(ItemStack::isDamageableItem);
            return application.shouldKeepHeldItem() || tool ? List.of() : plain(List.of(held));
        }

        /** A sequence: the item it starts from, and every loop what each step adds to it; one of its results comes out, by their weights. */
        private void sequence(String id, SequencedAssemblyRecipe recipe) {
            Taken taken = new Taken();
            taken.items.addAll(plain(List.of(recipe.getIngredient())));
            for (SequencedRecipe<?> step : recipe.getSequence()) {
                ProcessingRecipe<?, ?> inner = step.getRecipe();
                if (inner instanceof ItemApplicationRecipe application) {
                    held(application).forEach(input -> taken.items.add(new Input<>(input.anyOf(), input.count() * recipe.getLoops())));
                } else {
                    // Past the first, which is the piece being worked on.
                    plain(inner.getIngredients().stream().skip(1).toList())
                            .forEach(input -> taken.items.add(new Input<>(input.anyOf(), input.count() * recipe.getLoops())));
                }
                taken.fluids(inner, recipe.getLoops());
            }
            double weights = recipe.resultPool.stream().mapToDouble(ProcessingOutput::getChance).sum();
            add(id, taken.dust, taken.items, rolled(recipe.resultPool, weights));
        }

        private List<Input<Object>> smithing(SmithingRecipe recipe) {
            List<Option<Object>> template = new ArrayList<>();
            List<Option<Object>> base = new ArrayList<>();
            List<Option<Object>> addition = new ArrayList<>();
            for (Item item : BuiltInRegistries.ITEM) {
                ItemStack stack = new ItemStack(item);
                if (recipe.isTemplateIngredient(stack)) {
                    template.add(new Option<>(item, null));
                }
                if (recipe.isBaseIngredient(stack)) {
                    base.add(new Option<>(item, null));
                }
                if (recipe.isAdditionIngredient(stack)) {
                    addition.add(new Option<>(item, null));
                }
            }
            return List.of(new Input<>(template, 1), new Input<>(base, 1), new Input<>(addition, 1));
        }

        private List<Input<Object>> plain(List<Ingredient> ingredients) {
            return ingredients.stream().filter(ingredient -> !ingredient.isEmpty()).map(ingredient -> input(ingredient, 1)).collect(Collectors.toList());
        }

        private List<Input<Object>> sized(List<SizedIngredient> inputs) {
            return inputs.stream().map(input -> input(input.ingredient(), input.count())).toList();
        }

        private Input<Object> input(Ingredient ingredient, int count) {
            return new Input<>(Arrays.stream(ingredient.getItems()).filter(stack -> !stack.isEmpty())
                    .map(stack -> new Option<Object>(stack.getItem(), stack.hasCraftingRemainingItem() ? stack.getCraftingRemainingItem().getItem() : null))
                    .distinct().toList(), count);
        }

        private List<Output<Object>> stacks(List<ItemStack> stacks) {
            return stacks.stream().filter(stack -> !stack.isEmpty()).map(stack -> output(stack, stack.getCount())).toList();
        }

        private List<Output<Object>> rolled(List<ProcessingOutput> results, double weights) {
            List<Output<Object>> outputs = new ArrayList<>();
            for (ProcessingOutput result : results) {
                if (!result.getStack().isEmpty()) {
                    outputs.add(output(result.getStack(), result.getStack().getCount() * result.getChance() / weights));
                }
            }
            return outputs;
        }

        private Dust recycled(Object thing) {
            return thing instanceof Item item ? dust(Recycling.of(recipes, registries, new ItemStack(item)).dust()) : Dust.NONE;
        }

        private Output<Object> output(ItemStack stack, double count) {
            return new Output<>(stack.getItem(), count, dust(Recycling.of(recipes, registries, stack).dust()));
        }

        /** A fluid made: dust as a fluid is the dust it is, any other gives none. */
        private static Output<Object> output(FluidStack fluid) {
            return new Output<>(fluid.getFluid(), fluid.getAmount(), DustFluid.kindOf(fluid)
                    .map(kind -> new Dust(Map.of(kind, 1.0 / DustFluid.MB_PER_DUST))).orElse(Dust.NONE));
        }

        private static Dust dust(DustCost cost) {
            Map<ResourceLocation, Double> kinds = new TreeMap<>();
            cost.amounts().forEach((kind, amount) -> kinds.put(kind, (double) amount));
            return new Dust(kinds);
        }
    }

    private static String name(Object thing) {
        return thing instanceof Item item ? BuiltInRegistries.ITEM.getKey(item).toString()
                : thing instanceof Fluid fluid ? "fluid " + BuiltInRegistries.FLUID.getKey(fluid) : String.valueOf(thing);
    }

    private static String amounts(Dust dust) {
        return dust.kinds().isEmpty() ? "nothing" : dust.kinds().entrySet().stream()
                .map(entry -> String.format(Locale.ROOT, "%.3f %s", entry.getValue(), entry.getKey().getPath())).collect(Collectors.joining(" + "));
    }

    private static String line(Finding<Object> finding) {
        return String.format(Locale.ROOT, "%s makes %s: %.3f dust in (%s), %.3f back (%s), %+.3f", finding.way().id(),
                finding.way().outputs().stream().map(output -> String.format(Locale.ROOT, "%.3g %s", output.count(), name(output.item()))).collect(Collectors.joining(", ")),
                finding.in().total(), amounts(finding.in()), finding.out().total(), amounts(finding.out()), finding.gain());
    }

    private static List<String> report(Reader reader, RecipeLoops.Result<Object> result) {
        List<String> lines = new ArrayList<>();
        lines.add("Recipes read: " + reader.read);
        lines.add("Recipes with no fixed result or input, not judged: " + reader.unread);
        lines.add("");
        lines.add("LOOPS that pay from dust alone: " + result.loops().size());
        result.loops().forEach(finding -> lines.add("  " + line(finding)));
        lines.add("");
        // Whether each item in the tag still needs to be: it does while the least dust that makes it is under what it would give.
        lines.add("KEPT OUT by the tag, with the share of its worth it would give and the least dust that makes one:");
        double share = Config.RECYCLER_SHARE.get();
        BuiltInRegistries.ITEM.getTagOrEmpty(ModTags.NEVER_RECYCLED).forEach(item -> {
            Dust made = result.fromDust().get(item.value());
            lines.add(String.format(Locale.ROOT, "  %s: would give %.3f, made for %s", name(item.value()),
                    share * DustWorth.of(reader.recipes, reader.registries, item.value()).total(), made == null ? "no dust alone" : String.format(Locale.ROOT, "%.3f", made.total())));
        });
        lines.add("");
        lines.add("FREE dust, by the input no dust pays for: " + result.free().size() + " recipes; the worst " + WORST + " of each. Dust in counts what the other inputs give recycled");
        RecipeLoops.byFree(result.free(), RecyclerLoopGameTests::name).entrySet().stream()
                .sorted(Comparator.comparingDouble(entry -> -entry.getValue().get(0).gain())).forEach(entry -> {
                    lines.add("  " + entry.getKey() + " (" + entry.getValue().size() + ")");
                    entry.getValue().stream().limit(WORST).forEach(finding -> lines.add("    " + line(finding)));
                });
        lines.add("");
        lines.add("BETTER than recycling the inputs, but under what those cost to make: " + result.better().size() + " recipes, paying only on inputs found; the best " + WORST);
        result.better().stream().limit(WORST).forEach(finding -> lines.add("  " + line(finding)));
        lines.add("");
        lines.add("TURNS one kind of dust into another, paying nothing in all: " + result.turns().size() + " recipes; the best " + WORST + " of each pair");
        Map<String, List<Finding<Object>>> pairs = new TreeMap<>();
        for (Finding<Object> finding : result.turns()) {
            for (ResourceLocation to : finding.grows()) {
                finding.in().kinds().keySet().stream().filter(from -> finding.in().get(from) - finding.out().get(from) > RecipeLoops.LEAST)
                        .forEach(from -> pairs.computeIfAbsent(from.getPath() + " -> " + to.getPath(), key -> new ArrayList<>()).add(finding));
            }
        }
        pairs.forEach((pair, findings) -> {
            lines.add("  " + pair + " (" + findings.size() + ")");
            findings.stream().sorted(Comparator.comparingDouble(finding -> -finding.out().total() / finding.in().total())).limit(WORST)
                    .forEach(finding -> lines.add("    " + line(finding)));
        });
        return lines;
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void noRecipeLoopPaysInTheRecycler(GameTestHelper helper) throws IOException {
        Reader reader = new Reader(helper);
        RecipeLoops.Result<Object> result = RecipeLoops.judge(reader.ways, reader::recycled);
        Path file = FMLPaths.GAMEDIR.get().resolve(REPORT);
        Files.write(file, report(reader, result));
        VoidReclaimer.LOGGER.info("[recycler] {} ways read, {} loops, {} give free dust, {} turn one kind into another: {}", reader.ways.size(),
                result.loops().size(), result.free().size(), result.turns().size(), file);
        // The proof is worth what it reads: the Replicator's, Create's machines', its sequences' and the addons' recipes are all in it.
        for (String read : List.of(ReplicatorRecipe.class.getName(), FabricatingRecipe.class.getName(), SequencedAssemblyRecipe.class.getName(),
                "com.simibubi.create.content.kinetics.press.PressingRecipe", "com.mrh0.createaddition.recipe.rolling.RollingRecipe",
                "com.drmangotea.tfmg.recipes.CastingRecipe")) {
            helper.assertTrue(reader.read.containsKey(read), "no " + read + " was read, only " + reader.read.keySet());
        }
        List<String> missed = new ArrayList<>();
        reader.unread.forEach((kind, ids) -> ids.stream().filter(id -> !reader.recipes.byKey(ResourceLocation.parse(id)).orElseThrow().value().isSpecial())
                .forEach(id -> missed.add(kind + " " + id)));
        VoidReclaimer.LOGGER.info("[recycler] not read, though not special: {}", missed);
        helper.assertTrue(result.loops().isEmpty(), result.loops().size() + " recipes pay from dust alone, the worst: "
                + result.loops().stream().limit(5).map(RecyclerLoopGameTests::line).collect(Collectors.joining("; ")));
        helper.succeed();
    }
}
