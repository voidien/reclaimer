package com.voidreclaimer.component;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.voidreclaimer.dust.DustKinds;
import com.voidreclaimer.replicator.DustCost;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

/**
 * The reprice's arithmetic (the owner's answers of 2026-11-05: dust stays the raw stuff, components stand in for it), held to the
 * Fabricator's own recipes and to the generated Replicator recipes that take components.
 */
class ComponentPricesTest {
    private static JsonObject recipe(String path) throws Exception {
        try (Reader in = new InputStreamReader(ComponentPricesTest.class.getResourceAsStream("/data/void_reclaimer/recipe/" + path + ".json"), StandardCharsets.UTF_8)) {
            return JsonParser.parseReader(in).getAsJsonObject();
        }
    }

    private static float dust(JsonObject cost, ResourceLocation kind) {
        return cost == null || !cost.has(kind.toString()) ? 0f : cost.get(kind.toString()).getAsFloat();
    }

    /** What a Fabricator recipe stands for in dust, read from its JSON: its own dust, and the dust of every component it takes, over what it makes. */
    private static DustCost standsFor(String kind) throws Exception {
        JsonObject recipe = recipe("fabricator/" + kind);
        DustCost.Builder total = DustCost.builder();
        for (ResourceLocation dust : DustKinds.BUILTIN.keySet()) {
            float amount = dust(recipe.getAsJsonObject("cost"), dust);
            // A recipe of dust alone (the plate) has no inputs at all.
            for (JsonElement element : recipe.has("inputs") ? recipe.getAsJsonArray("inputs") : new com.google.gson.JsonArray()) {
                JsonObject input = element.getAsJsonObject();
                // An ingredient that is a list of items (a motor's Create part: a Shaft or an Andesite Alloy) is no component.
                JsonObject ingredient = input.get("ingredient").isJsonObject() ? input.getAsJsonObject("ingredient") : new JsonObject();
                if (ingredient.has("tag") && ingredient.get("tag").getAsString().startsWith("void_reclaimer:components/")) {
                    ResourceLocation taken = ResourceLocation.fromNamespaceAndPath("void_reclaimer", ingredient.get("tag").getAsString().substring("void_reclaimer:components/".length()));
                    amount += ComponentPrices.equivalent(taken).get(dust) * input.get("count").getAsInt();
                }
            }
            total.add(dust, amount / recipe.getAsJsonObject("result").get("count").getAsInt());
        }
        return total.build();
    }

    /** A motor takes a Create part besides its plates, copper and redstone: a Shaft or an Andesite Alloy, one of them (the owner's answer of 2026-11-14). */
    @Test
    void aMotorTakesACreatePart() throws Exception {
        JsonObject motor = recipe("fabricator/motor");
        java.util.Set<String> serves = null;
        for (JsonElement element : motor.getAsJsonArray("inputs")) {
            JsonObject input = element.getAsJsonObject();
            if (input.get("ingredient").isJsonArray()) {
                serves = new java.util.TreeSet<>();
                for (JsonElement item : input.getAsJsonArray("ingredient")) {
                    serves.add(item.getAsJsonObject().get("item").getAsString());
                }
                assertEquals(1, input.get("count").getAsInt(), "one Create part");
            }
        }
        assertEquals(java.util.Set.of("create:andesite_alloy", "create:shaft"), serves, "the motor's Create part: a Shaft or an Andesite Alloy");
        assertEquals(4, motor.getAsJsonArray("inputs").size(), "plates, copper, redstone and the Create part");
    }

    @Test
    void theEquivalentsAgreeWithTheFabricatorsRecipes() throws Exception {
        for (ResourceLocation kind : ComponentKinds.BUILTIN.keySet()) {
            DustCost expected = standsFor(kind.getPath());
            for (ResourceLocation dust : DustKinds.BUILTIN.keySet()) {
                assertEquals(expected.get(dust), ComponentPrices.equivalent(kind).get(dust), 1.0E-4f, kind.getPath() + " in " + dust.getPath());
            }
        }
    }

    @Test
    void everyBuiltInKindHasAnEquivalent() {
        assertEquals(ComponentKinds.BUILTIN.keySet(), ComponentPrices.EQUIVALENT.keySet());
    }

    @Test
    void aPackKindWithNoEquivalentTakesNoDust() {
        assertTrue(ComponentPrices.equivalent(ResourceLocation.fromNamespaceAndPath("pack", "widget")).isFree());
    }

    @Test
    void aSwapTakesTheComponentsDustOffTheBase() {
        DustCost base = DustCost.of(40, 30, 10, 20);
        // A motor (8 Metallic, 2 Silicate), a circuit (4, 8) and two plates (2 each): 16 Metallic and 10 Silicate.
        DustCost left = ComponentPrices.swap(base, ComponentPrices.Take.none().motors(1).circuits(1).plates(2));
        assertEquals(24f, left.get(DustKinds.METALLIC));
        assertEquals(20f, left.get(DustKinds.SILICATE));
        assertEquals(10f, left.get(DustKinds.ICE));
        assertEquals(20f, left.get(DustKinds.CARBON));
    }

    @Test
    void aSwapOfNothingChangesNothing() {
        DustCost base = DustCost.of(40, 30, 10, 20);
        DustCost left = ComponentPrices.swap(base, ComponentPrices.Take.none());
        for (ResourceLocation dust : DustKinds.BUILTIN.keySet()) {
            assertEquals(base.get(dust), left.get(dust), dust.getPath());
        }
    }

    @Test
    void aTakeTooBigForTheRecipeIsRefused() {
        // A circuit stands for 8 Silicate and the recipe has 6.
        assertThrows(IllegalArgumentException.class, () -> ComponentPrices.swap(DustCost.of(8, 6, 2, 4), ComponentPrices.Take.none().circuits(1)));
    }

    @Test
    void aTakeOfZeroIsRefused() {
        assertThrows(IllegalArgumentException.class, () -> ComponentPrices.Take.none().plates(0));
    }

    /**
     * The Diver's shell is the owner's price (2026-12-22: 140 metallic, 90 silicate, 30 carbon, 20 ice), and a whole Diver made piece by
     * piece, with a Mk I core, two pods and two thrusters, comes to the same in dust alone. All of it opens at First Structure.
     */
    @Test
    void aDiverMadePieceByPieceCostsItsShell() throws Exception {
        Map<ResourceLocation, Float> owner = Map.of(DustKinds.METALLIC, 140f, DustKinds.SILICATE, 90f, DustKinds.CARBON, 30f, DustKinds.ICE, 20f);
        Map<String, Integer> body = new java.util.TreeMap<>(Map.of("diver_suit", 1, "diver_helmet", 1, "diver_arm", 2, "diver_leg", 2, "diver_tank", 2,
                "core_mk1", 1, "thruster_mk1", 2, "storage_mk1", 2));
        for (ResourceLocation kind : DustKinds.BUILTIN.keySet()) {
            assertEquals(owner.getOrDefault(kind, 0f), dust(recipe("replicator/diver_shell_parts").getAsJsonObject("cost"), kind), "the shell in " + kind.getPath());
            float pieces = 0f;
            for (Map.Entry<String, Integer> piece : body.entrySet()) {
                JsonObject made = recipe("replicator/" + piece.getKey());
                pieces += piece.getValue() * dust(made.getAsJsonObject(made.has("dust_only") ? "dust_only" : "cost"), kind);
            }
            assertEquals(owner.getOrDefault(kind, 0f), pieces, 0.01f, "its pieces in " + kind.getPath());
        }
        for (String made : List.of("diver_suit", "diver_helmet", "diver_arm", "diver_leg", "diver_tank", "diver_shell_cheap", "diver_shell_reduced",
                "diver_shell_parts", "diver_shell_premium")) {
            assertEquals("void_reclaimer:first_structure", recipe("replicator/" + made).get("milestone").getAsString(), made);
        }
    }

    /** The Runner is a cradle at a tank's price and a bot of two Rotor Arms, a Tool Claw and a Sensor Dome, and opens with the suit. */
    @Test
    void aRunnerCostsATankAndTheBotsParts() throws Exception {
        JsonObject runner = recipe("replicator/runner_pack");
        Map<String, Integer> parts = Map.of("diver_tank", 1, "rotor_arm", 2, "tool_claw", 1, "sensor_dome", 1);
        for (ResourceLocation kind : DustKinds.BUILTIN.keySet()) {
            float sum = 0f;
            for (Map.Entry<String, Integer> part : parts.entrySet()) {
                JsonObject made = recipe("replicator/" + part.getKey());
                sum += part.getValue() * dust(made.getAsJsonObject(made.has("dust_only") ? "dust_only" : "cost"), kind);
            }
            assertEquals(sum, dust(runner.getAsJsonObject("dust_only"), kind), 0.01f, kind.getPath());
        }
        assertEquals("void_reclaimer:first_structure", runner.get("milestone").getAsString());
    }

    /** The Lifter is a hinge block at a tank's price, two hands at a Tool Claw each and two arms at a Rotor Arm each, and opens with the suit. */
    @Test
    void aLifterCostsATankTwoClawsAndTwoArms() throws Exception {
        JsonObject lifter = recipe("replicator/lifter_pack");
        Map<String, Integer> parts = Map.of("diver_tank", 1, "rotor_arm", 2, "tool_claw", 2);
        for (ResourceLocation kind : DustKinds.BUILTIN.keySet()) {
            float sum = 0f;
            for (Map.Entry<String, Integer> part : parts.entrySet()) {
                JsonObject made = recipe("replicator/" + part.getKey());
                sum += part.getValue() * dust(made.getAsJsonObject(made.has("dust_only") ? "dust_only" : "cost"), kind);
            }
            assertEquals(sum, dust(lifter.getAsJsonObject("dust_only"), kind), 0.01f, kind.getPath());
        }
        assertEquals("void_reclaimer:first_structure", lifter.get("milestone").getAsString());
    }

    /** The Crew pack is a locker at a tank's price, a mast at a Rotor Arm's, and its lamps and its aerial at a Sensor Dome's each. */
    @Test
    void aCrewPackCostsATankAMastAndTwoDomes() throws Exception {
        JsonObject pack = recipe("replicator/crew_pack");
        Map<String, Integer> parts = Map.of("diver_tank", 1, "rotor_arm", 1, "sensor_dome", 2);
        for (ResourceLocation kind : DustKinds.BUILTIN.keySet()) {
            float sum = 0f;
            for (Map.Entry<String, Integer> part : parts.entrySet()) {
                JsonObject made = recipe("replicator/" + part.getKey());
                sum += part.getValue() * dust(made.getAsJsonObject(made.has("dust_only") ? "dust_only" : "cost"), kind);
            }
            assertEquals(sum, dust(pack.getAsJsonObject("dust_only"), kind), 0.01f, kind.getPath());
        }
        assertEquals("void_reclaimer:first_structure", pack.get("milestone").getAsString());
    }

    /** The Waker is a frame at a tank's price, a boom of two Rotor Arms with a Tool Claw at its end, and a coil at a motor's worth, 8 metallic and 2 silicate. */
    @Test
    void aWakerCostsATankABoomAndACoil() throws Exception {
        JsonObject waker = recipe("replicator/waker_pack");
        Map<String, Integer> parts = Map.of("diver_tank", 1, "rotor_arm", 2, "tool_claw", 1);
        for (ResourceLocation kind : DustKinds.BUILTIN.keySet()) {
            float sum = 0f;
            for (Map.Entry<String, Integer> part : parts.entrySet()) {
                JsonObject made = recipe("replicator/" + part.getKey());
                sum += part.getValue() * dust(made.getAsJsonObject(made.has("dust_only") ? "dust_only" : "cost"), kind);
            }
            float coil = kind.getPath().equals("metallic") ? 8f : kind.getPath().equals("silicate") ? 2f : 0f;
            assertEquals(sum + coil, dust(waker.getAsJsonObject("dust_only"), kind), 0.01f, kind.getPath());
        }
        assertEquals("void_reclaimer:first_structure", waker.get("milestone").getAsString());
    }

    /** At every setting of {@code link.shellPrices} a Diver's shell costs more than a Drone's and less than a Mech's, and takes longer and less long. */
    @Test
    void aDiverShellStandsBetweenADronesAndAMechs() throws Exception {
        for (String setting : List.of("cheap", "reduced", "parts", "premium")) {
            List<Float> totals = new java.util.ArrayList<>();
            List<Integer> ticks = new java.util.ArrayList<>();
            for (String size : List.of("drone", "diver", "mech")) {
                JsonObject shell = recipe("replicator/" + size + "_shell_" + setting);
                totals.add((float) DustKinds.BUILTIN.keySet().stream().mapToDouble(kind -> dust(shell.getAsJsonObject("cost"), kind)).sum());
                ticks.add(shell.get("ticks").getAsInt());
            }
            assertTrue(totals.get(0) < totals.get(1) && totals.get(1) < totals.get(2), setting + " dust " + totals);
            assertTrue(ticks.get(0) < ticks.get(1) && ticks.get(1) < ticks.get(2), setting + " ticks " + ticks);
        }
    }

    @Test
    void theMechTorsoTakesItsComponentsAndPaysTheRest() throws Exception {
        JsonObject torso = recipe("replicator/mech_torso");
        Map<String, Integer> taken = new java.util.TreeMap<>();
        for (JsonElement element : torso.getAsJsonArray("inputs")) {
            JsonObject input = element.getAsJsonObject();
            taken.put(input.getAsJsonObject("ingredient").get("tag").getAsString(), input.get("count").getAsInt());
        }
        assertEquals(Map.of("void_reclaimer:components/motor", 1, "void_reclaimer:components/circuit", 1, "void_reclaimer:components/plate", 2), taken);
        JsonObject cost = torso.getAsJsonObject("cost");
        // 40 / 30 / 10 / 20 before, less a motor, a circuit and two plates.
        assertEquals(24f, dust(cost, DustKinds.METALLIC));
        assertEquals(20f, dust(cost, DustKinds.SILICATE));
        assertEquals(10f, dust(cost, DustKinds.ICE));
        assertEquals(20f, dust(cost, DustKinds.CARBON));
    }

    /** The kinds a recipe takes, from its generated JSON: kind path to count. */
    private static Map<String, Integer> takenBy(JsonObject recipe) {
        Map<String, Integer> taken = new java.util.TreeMap<>();
        for (JsonElement element : recipe.getAsJsonArray("inputs")) {
            JsonObject input = element.getAsJsonObject();
            JsonObject ingredient = input.getAsJsonObject("ingredient");
            if (!ingredient.has("tag") || !ingredient.get("tag").getAsString().startsWith("void_reclaimer:components/")) {
                continue;
            }
            String tag = ingredient.get("tag").getAsString();
            taken.put(tag.substring("void_reclaimer:components/".length()), input.get("count").getAsInt());
        }
        return taken;
    }

    /** One line of a table of repriced recipes: what it cost in dust alone, and what it takes now. */
    private record Priced(int metallic, int silicate, int ice, int carbon, Map<String, Integer> takes) {}

    /**
     * The Starship's blocks (step 4c) take their components, and pay the rest: each recipe's generated JSON is the old price less what
     * the components stand for, with exactly the components named here.
     */
    @Test
    void theStarshipsBlocksTakeTheirComponentsAndPayTheRest() throws Exception {
        Map<String, Priced> table = Map.ofEntries(
                Map.entry("terraforming_spire", new Priced(60, 50, 40, 50, Map.of("power_cell", 2))),
                Map.entry("chemical_thruster", new Priced(60, 40, 30, 40, Map.of("motor", 2, "plate", 2))),
                Map.entry("ion_thruster", new Priced(50, 50, 40, 30, Map.of("power_cell", 1, "circuit", 1))),
                Map.entry("helm", new Priced(40, 30, 20, 50, Map.of("circuit", 2))),
                Map.entry("station_core", new Priced(80, 60, 40, 100, Map.of("power_cell", 1, "circuit", 2))),
                Map.entry("docking_clamp", new Priced(40, 30, 10, 60, Map.of("motor", 1, "plate", 2))),
                Map.entry("asteroid_tug", new Priced(50, 40, 10, 60, Map.of("motor", 2, "circuit", 1))),
                Map.entry("relay", new Priced(60, 45, 30, 60, Map.of("circuit", 2, "power_cell", 1))),
                Map.entry("probe_launcher", new Priced(200, 120, 60, 120, Map.of("power_cell", 1, "motor", 2, "plate", 4))),
                Map.entry("probe_casing", new Priced(30, 20, 0, 10, Map.of("plate", 4))));
        assertPriced(table);
    }

    /**
     * The Colossus's five pieces and its Core Kit take their components, and pay the rest (Colossus PR 1b). The kit is the Calls' price
     * (130/100/60/90 dust, 10 plates, a power cell and 2 circuits, 270 s) and takes what its three sections, the torso, the pelvis and the
     * head, take together, for no more dust than they do.
     */
    @Test
    void theColossusPiecesAndKitTakeTheirComponentsAndPayTheRest() throws Exception {
        Map<String, Priced> table = Map.ofEntries(
                Map.entry("colossus_torso", new Priced(70, 55, 32, 48, Map.of("plate", 6, "power_cell", 1))),
                Map.entry("colossus_pelvis", new Priced(40, 30, 18, 26, Map.of("plate", 4))),
                Map.entry("colossus_head", new Priced(36, 27, 16, 24, Map.of("circuit", 2))),
                Map.entry("colossus_hand", new Priced(14, 10, 6, 9, Map.of("plate", 2))),
                Map.entry("colossus_back_frame", new Priced(28, 22, 12, 18, Map.of("plate", 3, "circuit", 1))),
                Map.entry("colossus_core_kit", new Priced(130, 100, 60, 90, Map.of("plate", 10, "power_cell", 1, "circuit", 2))));
        assertPriced(table);
        assertEquals(270 * 20, recipe("replicator/colossus_core_kit").get("ticks").getAsInt(), "the kit takes 270 s, as the Calls said");

        List<String> parts = List.of("colossus_torso", "colossus_pelvis", "colossus_head");
        Map<String, Integer> sum = new java.util.TreeMap<>();
        for (String part : parts) {
            takenBy(recipe("replicator/" + part)).forEach((kind, count) -> sum.merge(kind, count, Integer::sum));
        }
        assertEquals(sum, takenBy(recipe("replicator/colossus_core_kit")), "the kit takes what its three sections take");
        for (ResourceLocation dust : DustKinds.BUILTIN.keySet()) {
            float singly = 0;
            for (String part : parts) {
                singly += dust(recipe("replicator/" + part).getAsJsonObject("cost"), dust);
            }
            assertTrue(dust(recipe("replicator/colossus_core_kit").getAsJsonObject("cost"), dust) <= singly, "the kit costs no more " + dust.getPath() + " than its sections");
        }
    }

    /**
     * The machines (step 4e) take their components and pay the rest: the Charging Pad and Solar Core Mk II at Expansion, the Launch
     * Controller at the Starship, and the Fabricator's Solar Tracker Mk II (its items first, then a motor and a circuit, no milestone).
     */
    @Test
    void theMachinesTakeTheirComponentsAndPayTheRest() throws Exception {
        assertPriced(Map.of(
                "charging_pad", new Priced(15, 10, 5, 15, Map.of("circuit", 1)),
                "solar_core_mk2", new Priced(60, 45, 20, 30, Map.of("power_cell", 1, "circuit", 1))), "void_reclaimer:expansion");
        assertPriced(Map.of("launch_controller", new Priced(90, 65, 20, 70, Map.of("circuit", 2, "power_cell", 1))));

        JsonObject tracker = recipe("fabricator/solar_tracker_mk2");
        assertEquals(Map.of("motor", 1, "circuit", 1), takenBy(tracker), "the Mk II tracker takes");
        assertTrue(!tracker.has("milestone"), "the Mk II tracker has no milestone of its own");
        JsonObject cost = tracker.getAsJsonObject("cost");
        assertEquals(28f, dust(cost, DustKinds.METALLIC));
        assertEquals(50f, dust(cost, DustKinds.SILICATE));
        assertEquals(0f, dust(cost, DustKinds.ICE));
        assertEquals(20f, dust(cost, DustKinds.CARBON));
        assertTrue(tracker.getAsJsonArray("inputs").size() > 2, "its tracker, sail and alloy come first");
    }

    /** The Dyson tier 2 parts (step 4f) take their components and pay the rest, and open at that tier. */
    @Test
    void theDysonPartsTakeTheirComponentsAndPayTheRest() throws Exception {
        assertPriced(Map.of(
                "solar_core_mk3", new Priced(180, 130, 80, 100, Map.of("power_cell", 2, "circuit", 2)),
                "cargo_railgun", new Priced(160, 80, 40, 80, Map.of("motor", 2, "power_cell", 1, "plate", 4)),
                "railgun_catcher", new Priced(120, 60, 30, 60, Map.of("motor", 1, "power_cell", 1, "plate", 2))), "void_reclaimer:dyson_tier_2");
    }

    /** Each recipe of the table takes exactly its components, pays the old dust less them, and opens at the Starship. */
    private static void assertPriced(Map<String, Priced> table) throws Exception {
        assertPriced(table, "void_reclaimer:starship");
    }

    /** The same, for recipes that open at the given milestone. */
    private static void assertPriced(Map<String, Priced> table, String milestone) throws Exception {
        for (var line : table.entrySet()) {
            JsonObject recipe = recipe("replicator/" + line.getKey());
            Priced priced = line.getValue();
            assertEquals(priced.takes(), takenBy(recipe), line.getKey() + " takes");
            ComponentPrices.Take take = ComponentPrices.Take.none();
            for (var kind : priced.takes().entrySet()) {
                take = take.of(ResourceLocation.fromNamespaceAndPath("void_reclaimer", kind.getKey()), kind.getValue());
            }
            DustCost expected = ComponentPrices.swap(DustCost.of(priced.metallic(), priced.silicate(), priced.ice(), priced.carbon()), take);
            JsonObject cost = recipe.getAsJsonObject("cost");
            for (ResourceLocation dust : DustKinds.BUILTIN.keySet()) {
                assertEquals(expected.get(dust), dust(cost, dust), line.getKey() + " in " + dust.getPath());
            }
            assertEquals(milestone, recipe.get("milestone").getAsString(), line.getKey());
        }
    }

    /** Every generated Replicator recipe that has inputs, by file name. */
    private static Map<String, JsonObject> replicatorRecipesWithInputs() throws Exception {
        Map<String, JsonObject> all = new java.util.TreeMap<>();
        java.nio.file.Path dir = java.nio.file.Path.of(ComponentPricesTest.class.getResource("/data/void_reclaimer/recipe/replicator").toURI());
        try (var files = java.nio.file.Files.list(dir)) {
            for (java.nio.file.Path file : files.toList()) {
                try (Reader in = java.nio.file.Files.newBufferedReader(file)) {
                    JsonObject recipe = JsonParser.parseReader(in).getAsJsonObject();
                    if (recipe.has("inputs")) {
                        all.put(file.getFileName().toString(), recipe);
                    }
                }
            }
        }
        return all;
    }

    /** Whether the recipe takes a component of this kind (by its tag, `void_reclaimer:components/<kind>`). */
    private static boolean takes(JsonObject recipe, String kind) {
        for (JsonElement element : recipe.getAsJsonArray("inputs")) {
            JsonObject ingredient = element.getAsJsonObject().getAsJsonObject("ingredient");
            if (ingredient.has("tag") && ingredient.get("tag").getAsString().equals("void_reclaimer:components/" + kind)) {
                return true;
            }
        }
        return false;
    }

    /**
     * The owner's answer of 2026-11-16 ("every recipe whose dust covers a component, tier by tier from Awakening") reprices the four early tiers
     * (the next four tests). They ask for plates and circuits only: a motor needs a Create part, a power cell opens at Expansion and a superconductor
     * at the Starship, so a body this early may hold none of them. Counting the recipes that take any keeps the rule from going unnoticed when a tier is repriced.
     */
    @Test
    void theEarlyTiersTakeOnlyPlatesAndCircuits() throws Exception {
        List<String> early = List.of("void_reclaimer:awakening", "void_reclaimer:first_dust", "void_reclaimer:first_structure", "void_reclaimer:diversified");
        int takers = 0;
        for (var entry : replicatorRecipesWithInputs().entrySet()) {
            JsonObject recipe = entry.getValue();
            if (!early.contains(recipe.get("milestone").getAsString())) {
                continue;
            }
            boolean takesAny = false;
            for (ResourceLocation kind : ComponentKinds.BUILTIN.keySet()) {
                if (takes(recipe, kind.getPath())) {
                    takesAny = true;
                    assertTrue(kind.getPath().equals("plate") || kind.getPath().equals("circuit"),
                            entry.getKey() + " opens at " + recipe.get("milestone").getAsString() + " and takes a " + kind.getPath());
                }
            }
            if (takesAny) {
                takers++;
            }
        }
        // 3 + 13 + 14 + 15 recipes were repriced; a recipe added to an early tier later may take a plate too, so this is a floor that keeps the scan honest.
        assertTrue(takers >= 3 + 13 + 14 + 15, "the four early tiers had 45 recipes that take a component, found " + takers);
    }

    /**
     * The Awakening tier (the first of the early tiers repriced): the Dust Sensor takes a circuit, the Mk I thruster 2 plates and the Rotor Arm a
     * plate, each paying the rest in dust and keeping its old dust as the second price; the Scaffold, whose dust covers no component, is as it was.
     * Only the first tier-1 kinds, which the Fabricator makes from the start, are asked for: no motor, power cell or superconductor.
     */
    @Test
    void theAwakeningTierTakesPlatesAndACircuitAndKeepsItsDustAlone() throws Exception {
        assertPriced(Map.of(
                "dust_sensor", new Priced(10, 15, 0, 5, Map.of("circuit", 1)),
                "thruster_mk1", new Priced(10, 5, 0, 0, Map.of("plate", 2)),
                "rotor_arm", new Priced(5, 2, 0, 0, Map.of("plate", 1))), "void_reclaimer:awakening");
        for (String name : List.of("dust_sensor", "thruster_mk1", "rotor_arm")) {
            JsonObject recipe = recipe("replicator/" + name);
            assertTrue(recipe.has("dust_only"), name + " keeps its old dust as the second price");
        }
        assertTrue(!recipe("replicator/scaffold").has("inputs"), "the Scaffold's dust covers no component, so it takes none");
        // 10 / 15 / 0 / 5 less a circuit (4 Metallic, 8 Silicate): the dust sensor's second price is the one it cost before
        JsonObject sensor = recipe("replicator/dust_sensor");
        assertEquals(10f, dust(sensor.getAsJsonObject("dust_only"), DustKinds.METALLIC));
        assertEquals(6f, dust(sensor.getAsJsonObject("cost"), DustKinds.METALLIC));
        assertEquals(7f, dust(sensor.getAsJsonObject("cost"), DustKinds.SILICATE));
    }

    /**
     * The First Dust tier (the second of the early tiers repriced): 13 recipes take plates or a circuit, each paying the rest in dust and keeping
     * its old dust as the second price. Plates and circuits only, as at Awakening: a motor needs a Create part this early. The Fabricator, which
     * makes the components, the Body Blueprint (a document) and the raw materials keep one price.
     */
    @Test
    void theFirstDustTierTakesPlatesAndCircuitsAndKeepsItsDustAlone() throws Exception {
        Map<String, Priced> table = Map.ofEntries(
                Map.entry("salvage_tool", new Priced(15, 5, 0, 0, Map.of("plate", 2))),
                Map.entry("nanite_swarm", new Priced(20, 10, 0, 10, Map.of("circuit", 1))),
                Map.entry("mechanical_drill", new Priced(25, 15, 0, 10, Map.of("plate", 2))),
                Map.entry("matter_harvester", new Priced(40, 25, 10, 20, Map.of("circuit", 1, "plate", 2))),
                Map.entry("backup_core", new Priced(30, 20, 10, 10, Map.of("circuit", 1))),
                Map.entry("heater", new Priced(20, 15, 5, 20, Map.of("plate", 2))),
                Map.entry("dust_tank", new Priced(25, 15, 0, 0, Map.of("plate", 4))),
                Map.entry("core_mk1", new Priced(15, 10, 0, 5, Map.of("circuit", 1))),
                Map.entry("storage_mk1", new Priced(8, 8, 0, 0, Map.of("plate", 2))),
                Map.entry("drone_hull", new Priced(20, 10, 0, 0, Map.of("plate", 4))),
                Map.entry("sensor_dome", new Priced(4, 4, 0, 0, Map.of("plate", 1))),
                Map.entry("tool_claw", new Priced(5, 3, 0, 0, Map.of("plate", 1))),
                Map.entry("drone_kit", new Priced(40, 20, 0, 0, Map.of("plate", 8))));
        assertPriced(table, "void_reclaimer:first_dust");
        for (var line : table.entrySet()) {
            Priced priced = line.getValue();
            JsonObject old = recipe("replicator/" + line.getKey()).getAsJsonObject("dust_only");
            assertTrue(old != null, line.getKey() + " keeps its old dust as the second price");
            assertEquals((float) priced.metallic(), dust(old, DustKinds.METALLIC), line.getKey() + " dust alone in Metallic");
            assertEquals((float) priced.silicate(), dust(old, DustKinds.SILICATE), line.getKey() + " dust alone in Silicate");
            assertEquals((float) priced.ice(), dust(old, DustKinds.ICE), line.getKey() + " dust alone in Ice");
            assertEquals((float) priced.carbon(), dust(old, DustKinds.CARBON), line.getKey() + " dust alone in Carbon");
        }
        // The Fabricator makes the components, so it is paid in dust; a blueprint is a document; raw materials are dust in another shape.
        for (String name : List.of("fabricator", "body_blueprint", "metallic_grains", "carbon_flakes", "silicon_grit", "raw_ice_shards", "oak_log", "oak_planks")) {
            JsonObject recipe = recipe("replicator/" + name);
            assertTrue(!recipe.has("inputs"), name + " takes no component");
            assertTrue(!recipe.has("dust_only"), name + " has one price");
        }
    }

    /**
     * The First Structure tier (the third of the early tiers repriced): all 14 recipes take plates or a circuit, each paying the rest in dust and
     * keeping its old dust as the second price. Plates and circuits only, as at Awakening and First Dust: a motor needs a Create part this early.
     * A batch recipe (the hull blocks, x8 or x4 or x2) takes one take for the whole batch.
     */
    @Test
    void theFirstStructureTierTakesPlatesAndCircuitsAndKeepsItsDustAlone() throws Exception {
        Map<String, Priced> table = Map.ofEntries(
                Map.entry("hull_plating", new Priced(6, 2, 0, 0, Map.of("plate", 2))),
                Map.entry("hazard_plating", new Priced(6, 2, 0, 1, Map.of("plate", 2))),
                Map.entry("hull_frame", new Priced(4, 1, 0, 0, Map.of("plate", 1))),
                Map.entry("hull_truss", new Priced(3, 0, 0, 0, Map.of("plate", 1))),
                Map.entry("deck_grating", new Priced(4, 0, 0, 0, Map.of("plate", 1))),
                Map.entry("viewport", new Priced(2, 4, 0, 0, Map.of("plate", 1))),
                Map.entry("hull_door", new Priced(4, 1, 0, 0, Map.of("plate", 1))),
                Map.entry("hull_hatch", new Priced(3, 0, 0, 0, Map.of("plate", 1))),
                Map.entry("brass_trim", new Priced(5, 0, 0, 0, Map.of("plate", 1))),
                Map.entry("tether_anchor", new Priced(15, 5, 0, 0, Map.of("plate", 2))),
                Map.entry("station_anchor", new Priced(30, 20, 10, 20, Map.of("circuit", 1, "plate", 2))),
                Map.entry("vessel_sensor", new Priced(30, 20, 10, 20, Map.of("circuit", 2))),
                Map.entry("compact_gyro", new Priced(30, 25, 0, 10, Map.of("circuit", 1, "plate", 2))),
                Map.entry("mag_boots", new Priced(40, 30, 0, 0, Map.of("circuit", 1, "plate", 2))));
        assertPriced(table, "void_reclaimer:first_structure");
        for (var line : table.entrySet()) {
            Priced priced = line.getValue();
            JsonObject old = recipe("replicator/" + line.getKey()).getAsJsonObject("dust_only");
            assertTrue(old != null, line.getKey() + " keeps its old dust as the second price");
            assertEquals((float) priced.metallic(), dust(old, DustKinds.METALLIC), line.getKey() + " dust alone in Metallic");
            assertEquals((float) priced.silicate(), dust(old, DustKinds.SILICATE), line.getKey() + " dust alone in Silicate");
            assertEquals((float) priced.ice(), dust(old, DustKinds.ICE), line.getKey() + " dust alone in Ice");
            assertEquals((float) priced.carbon(), dust(old, DustKinds.CARBON), line.getKey() + " dust alone in Carbon");
        }
    }

    /**
     * The Diversified tier (the last of the early tiers repriced): 15 of its 16 recipes take plates or circuits, each paying the rest in dust and
     * keeping its old dust as the second price. The Wired Conduit (x8) has 1 Metallic of dust a piece, which covers no component, so it keeps one
     * price, as the Scaffold did. The four machines (Holo Projector, Electrolyzer, Cloud Siphon, Spinner) are Replicator recipes behind a config
     * toggle, and a batch recipe takes one take for the whole batch.
     */
    @Test
    void theDiversifiedTierTakesPlatesAndCircuitsAndKeepsItsDustAlone() throws Exception {
        Map<String, Priced> table = Map.ofEntries(
                Map.entry("cloud_collector", new Priced(30, 25, 15, 20, Map.of("circuit", 1, "plate", 2))),
                Map.entry("sky_sensor", new Priced(15, 20, 5, 10, Map.of("circuit", 1))),
                Map.entry("holo_projector", new Priced(30, 40, 10, 20, Map.of("circuit", 2))),
                Map.entry("electrolyzer", new Priced(30, 20, 10, 10, Map.of("circuit", 1, "plate", 2))),
                Map.entry("cloud_siphon", new Priced(35, 25, 20, 25, Map.of("circuit", 1, "plate", 2))),
                Map.entry("spinner", new Priced(25, 15, 0, 15, Map.of("plate", 2))),
                Map.entry("running_lights", new Priced(8, 4, 0, 4, Map.of("plate", 1))),
                Map.entry("cogwheel_crown", new Priced(8, 0, 0, 4, Map.of("plate", 1))),
                Map.entry("wreck_finder", new Priced(20, 20, 10, 20, Map.of("circuit", 1))),
                Map.entry("hull_plating_mk1", new Priced(40, 20, 10, 0, Map.of("plate", 4))),
                Map.entry("solar_core_mk1", new Priced(25, 15, 5, 10, Map.of("circuit", 1))),
                Map.entry("sliding_hatch", new Priced(4, 1, 0, 1, Map.of("plate", 1))),
                Map.entry("hull_lamp", new Priced(2, 3, 0, 1, Map.of("plate", 1))),
                Map.entry("wired_hull_plate", new Priced(2, 8, 0, 2, Map.of("plate", 1))),
                Map.entry("hull_battery", new Priced(12, 6, 0, 10, Map.of("plate", 2))));
        assertPriced(table, "void_reclaimer:diversified");
        for (var line : table.entrySet()) {
            Priced priced = line.getValue();
            JsonObject old = recipe("replicator/" + line.getKey()).getAsJsonObject("dust_only");
            assertTrue(old != null, line.getKey() + " keeps its old dust as the second price");
            assertEquals((float) priced.metallic(), dust(old, DustKinds.METALLIC), line.getKey() + " dust alone in Metallic");
            assertEquals((float) priced.silicate(), dust(old, DustKinds.SILICATE), line.getKey() + " dust alone in Silicate");
            assertEquals((float) priced.ice(), dust(old, DustKinds.ICE), line.getKey() + " dust alone in Ice");
            assertEquals((float) priced.carbon(), dust(old, DustKinds.CARBON), line.getKey() + " dust alone in Carbon");
        }
        JsonObject conduit = recipe("replicator/wired_conduit");
        assertTrue(!conduit.has("inputs"), "the Wired Conduit takes no component");
        assertTrue(!conduit.has("dust_only"), "the Wired Conduit has one price");
        assertEquals("void_reclaimer:diversified", conduit.get("milestone").getAsString());
    }

    /** A superconductor is made at the Starship, so no recipe that takes one can open before it (or it would be locked behind a thing not yet makeable). */
    @Test
    void noRecipeTakesASuperconductorBeforeTheStarship() throws Exception {
        List<String> before = List.of("void_reclaimer:awakening", "void_reclaimer:first_dust", "void_reclaimer:first_structure", "void_reclaimer:diversified", "void_reclaimer:expansion");
        int takers = 0;
        for (var entry : replicatorRecipesWithInputs().entrySet()) {
            JsonObject recipe = entry.getValue();
            if (!takes(recipe, "superconductor")) {
                continue;
            }
            takers++;
            assertTrue(!before.contains(recipe.get("milestone").getAsString()), entry.getKey() + " takes a superconductor at " + recipe.get("milestone").getAsString());
        }
        assertTrue(takers >= 2, "the Ion Drive and Core Mk III take a superconductor, found " + takers);
    }

    /** The Light Ion Drive's price (row n1222y-q-small-ion) at the Starship: 60 / 46 / 40 / 35 in dust alone, less a motor (8, 2) and a superconductor (46, 44, 20, 30). */
    @Test
    void theLightIonDriveTakesAMotorAndASuperconductorAndPaysTheRest() throws Exception {
        JsonObject drive = recipe("replicator/light_ion_drive");
        assertEquals("void_reclaimer:starship", drive.get("milestone").getAsString());
        assertTrue(takes(drive, "motor") && takes(drive, "superconductor") && drive.getAsJsonArray("inputs").size() == 2, "it takes " + drive.get("inputs"));
        JsonObject alone = drive.getAsJsonObject("dust_only");
        JsonObject cost = drive.getAsJsonObject("cost");
        assertEquals(List.of(60f, 46f, 40f, 35f), List.of(dust(alone, DustKinds.METALLIC), dust(alone, DustKinds.SILICATE), dust(alone, DustKinds.ICE), dust(alone, DustKinds.CARBON)));
        assertEquals(List.of(6f, 0f, 20f, 5f), List.of(dust(cost, DustKinds.METALLIC), dust(cost, DustKinds.SILICATE), dust(cost, DustKinds.ICE), dust(cost, DustKinds.CARBON)));
    }

    @Test
    void theIonDriveTakesAMotorAndASuperconductorAndPaysTheRest() throws Exception {
        JsonObject drive = recipe("replicator/ion_drive");
        Map<String, Integer> taken = new java.util.TreeMap<>();
        for (JsonElement element : drive.getAsJsonArray("inputs")) {
            JsonObject input = element.getAsJsonObject();
            taken.put(input.getAsJsonObject("ingredient").get("tag").getAsString(), input.get("count").getAsInt());
        }
        assertEquals(Map.of("void_reclaimer:components/motor", 1, "void_reclaimer:components/superconductor", 1), taken);
        JsonObject cost = drive.getAsJsonObject("cost");
        // 90 / 70 / 50 / 60 before, less a motor (8, 2) and a superconductor (46, 44, 20, 30).
        assertEquals(36f, dust(cost, DustKinds.METALLIC));
        assertEquals(24f, dust(cost, DustKinds.SILICATE));
        assertEquals(30f, dust(cost, DustKinds.ICE));
        assertEquals(30f, dust(cost, DustKinds.CARBON));
    }
}
