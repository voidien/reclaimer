package com.voidreclaimer.marks.ar;

import com.voidreclaimer.marks.display.Displays;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.voidreclaimer.api.display.DisplayCapabilities;
import com.voidreclaimer.marks.ProgramRate;
import com.voidreclaimer.marks.display.DisplayChange;
import com.voidreclaimer.network.DisplayScenePayload;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

/**
 * The {@code world} display's own rules (the {@code ar-api} and {@code display-core} PRs; docs/CC_PERIPHERALS.md, "The display API"): what
 * its handle says it draws, the {@code unsupported} rule every display shares, Lua tables read into shapes and layer options with their
 * defaults, a table of the wrong types refused, the limits reached through tables, the rate of 20 a second, the refusals of the edits,
 * each change through the payload's codec, and the client's mirror following the server's scene change by change.
 */
class WorldDisplayTest {
    /** The config's defaults: 256 shapes, 8,192 triangles, 64 groups, 20 a second, 512 blocks. */
    private static final ArLimits LIMITS = new ArLimits(256, 8_192, 64, 20, 512);
    private static final String VESSEL = "c74ed503-57ff-432c-921b-8b5d283e9a22";

    /** A Lua table as CC hands it over: numbers as doubles, a list keyed from 1. */
    private static Map<Object, Object> table(Object... pairs) {
        Map<Object, Object> table = new HashMap<>();
        for (int i = 0; i < pairs.length; i += 2) {
            table.put(pairs[i], pairs[i + 1] instanceof Integer whole ? (double) whole : pairs[i + 1]);
        }
        return table;
    }

    private static Map<Object, Object> list(double... values) {
        Map<Object, Object> list = new HashMap<>();
        for (int i = 0; i < values.length; i++) {
            list.put((double) (i + 1), values[i]);
        }
        return list;
    }

    private static List<DisplayChange> sent = new ArrayList<>();

    private static String setGroup(ArScene scene, String name, ArGroup.Options options) {
        return ArEdits.setGroup(scene, 7, name, options, ArScene.BAD_GROUP, () -> null, LIMITS, sent::add);
    }

    /** The shape {@code table} reads as, or null. */
    private static ArShape shape(Map<Object, Object> table) {
        return ArTables.shape(table).value();
    }

    /** Why {@code table} reads as no shape, or null when it reads as one. */
    private static String noShape(Map<Object, Object> table) {
        ArTables.Read<ArShape> read = ArTables.shape(table);
        assertEquals(read.value() == null, read.why() != null, "a read with both or neither of a shape and a refusal");
        return read.why();
    }

    private static ArGroup.Options options(Map<Object, Object> table) {
        return ArTables.options(table).value();
    }

    private static String noOptions(Map<Object, Object> table) {
        ArTables.Read<ArGroup.Options> read = ArTables.options(table);
        assertEquals(read.value() == null, read.why() != null, "a read with both or neither of options and a refusal");
        return read.why();
    }

    @Test
    void theWorldSaysWhatItDraws() {
        DisplayCapabilities capabilities = new WorldDisplay().capabilities();
        assertEquals(new DisplayCapabilities(3, List.of("box", "sphere", "cylinder", "line", "arrow", "text", "mesh", "block", "item",
                        "feed"), List.of("world", "body", "head", "vessel"), List.of("blocks"), List.of("display_look", "display_click"), false), capabilities);
        assertEquals(List.of("dimensions", "kinds", "frames", "units", "events", "public"), List.copyOf(capabilities.table().keySet()));
        assertEquals(false, capabilities.table().get("public"));
        assertEquals("void_reclaimer:world", Displays.WORLD_ID.toString());
        Map<String, Object> limits = WorldDisplay.limits(LIMITS);
        assertEquals(List.of("objects", "triangles", "layers", "rate", "distance"), List.copyOf(limits.keySet()));
        assertEquals(List.of(256, 8_192, 64, 20, 512), List.copyOf(limits.values()));
        org.junit.jupiter.api.Assertions.assertThrows(IllegalArgumentException.class,
                () -> new DisplayCapabilities(4, List.of(), List.of(), List.of(), List.of(), false), "a display of 4 dimensions");
    }

    /** Every display's rule: a kind or frame it does not list is refused, never drawn as something else; one of the wrong type is the target's. */
    @Test
    void aKindOrFrameTheDisplayLacksIsUnsupported() {
        DisplayCapabilities world = new WorldDisplay().capabilities();
        DisplayCapabilities panel = new DisplayCapabilities(2, List.of("text", "rect"), List.of("cells"), List.of("cells"), List.of(), true);
        assertNull(Displays.unsupportedObject(world, table("kind", "box")));
        assertEquals(Displays.UNSUPPORTED, Displays.unsupportedObject(world, table("kind", "rect")), "a 2D kind on the world");
        assertEquals(Displays.UNSUPPORTED, Displays.unsupportedObject(panel, table("kind", "box")), "a 3D kind on a panel");
        assertNull(Displays.unsupportedObject(panel, table("kind", "rect")));
        assertNull(Displays.unsupportedObject(world, table("kind", 3)), "a kind of the wrong type is the target's to refuse");
        assertNull(Displays.unsupportedObject(world, table()), "no kind is the target's to refuse");
        for (String frame : List.of("world", "body", "head", "vessel")) {
            assertNull(Displays.unsupportedLayer(world, table("frame", frame)), frame);
        }
        assertEquals(Displays.UNSUPPORTED, Displays.unsupportedLayer(world, table("frame", "player")), "ar's old frame word");
        assertEquals(Displays.UNSUPPORTED, Displays.unsupportedLayer(world, table("frame", "projector")));
        assertEquals(Displays.UNSUPPORTED, Displays.unsupportedLayer(panel, table("frame", "world")));
        assertNull(Displays.unsupportedLayer(world, null));
        assertNull(Displays.unsupportedLayer(world, table("x", 1)));
        assertEquals(Displays.UNSUPPORTED, noShape(table("kind", "marker")), "the world's own reading of a kind it lacks");
        assertEquals(Displays.UNSUPPORTED, noOptions(table("frame", "cells")), "the world's own reading of a frame it lacks");
    }

    @Test
    void eachKindReadsFromItsTableWithItsDefaults() {
        assertEquals(new ArShape(new ArShape.Box(1, 2, 3, 4, 5, 6), 0x55FF55, 0.25f, true, true),
                shape(table("kind", "box", "x", 1, "y", 2, "z", 3, "w", 4, "h", 5, "d", 6, "colour", 0x55FF55, "alpha", 0.25,
                        "through", true, "interact", true)));
        assertEquals(ArShape.of(new ArShape.Box(0, 0, 0, 1, 1, 1)), shape(table("kind", "box")), "a bare box is no unit box at the middle");
        assertEquals(ArShape.of(new ArShape.Sphere(0, 1, 0, 2.5)), shape(table("kind", "sphere", "y", 1, "r", 2.5)));
        assertEquals(ArShape.of(new ArShape.Cylinder(0, 0, 0, 1, 3)), shape(table("kind", "cylinder", "h", 3)));
        assertEquals(ArShape.of(new ArShape.Line(0, 0, 0, 1, 2, 3, ArTables.WIDTH, false)),
                shape(table("kind", "line", "x2", 1, "y2", 2, "z2", 3)));
        assertEquals(ArShape.of(new ArShape.Line(1, 0, 0, 0, 0, 9, 0.5, true)),
                shape(table("kind", "arrow", "x", 1, "z2", 9, "width", 0.5)));
        assertEquals(ArShape.of(new ArShape.Text(0, 3, 0, "Dock here", ArTables.TEXT_SIZE)), shape(table("kind", "text", "y", 3, "text", "Dock here")));
        assertEquals(ArShape.of(new ArShape.Mesh(List.of(0f, 0f, 0f, 1f, 0f, 0f, 0f, 1f, 0.5f))),
                shape(table("kind", "mesh", "triangles", list(0, 0, 0, 1, 0, 0, 0, 1, 0.5))));
        assertEquals(ArShape.of(new ArShape.Block(0, 0, 0, ResourceLocation.withDefaultNamespace("oak_stairs"),
                        Map.of("facing", "north", "waterlogged", "false", "level", "3"))),
                shape(table("kind", "block", "id", "oak_stairs", "state", table("facing", "north", "waterlogged", false, "level", 3))));
        assertEquals(ArShape.of(new ArShape.Item(0, 0, 0, ResourceLocation.withDefaultNamespace("diamond"), ArTables.ITEM_SIZE)),
                shape(table("kind", "item", "id", "minecraft:diamond")));
        assertEquals(0.5f, shape(table("kind", "block", "id", "stone")).alpha(), "a ghost block is not half seen by default");
        assertEquals(0xFF0000 & ArShape.WHITE, shape(table("kind", "box", "colour", 0x7FFF0000L * 1.0)).colour(),
                "colour bits past 0xRRGGBB were not dropped");
        assertEquals(0x55FFFF, shape(table("kind", "box", "colour", "#55FFFF")).colour(), "a colour as text was not read");
    }

    @Test
    void aTableOfTheWrongTypesIsNoShape() {
        assertEquals(ArScene.BAD_SHAPE, noShape(table()), "a table with no kind");
        assertEquals(Displays.UNSUPPORTED, noShape(table("kind", "cube")), "a kind there is not");
        assertEquals(ArScene.BAD_SHAPE, noShape(table("kind", 3)), "a kind as a number");
        assertEquals(ArScene.BAD_SHAPE, noShape(table("kind", "box", "x", "1")), "a place as text");
        assertEquals(ArScene.BAD_SHAPE, noShape(table("kind", "box", "w", true)), "a size as a boolean");
        assertEquals(ArScene.BAD_SHAPE, noShape(table("kind", "box", "colour", 0.5)), "a colour that is no whole number");
        assertEquals(ArScene.BAD_SHAPE, noShape(table("kind", "box", "colour", "mauve-ish")), "a colour named nothing");
        assertEquals(ArScene.BAD_SHAPE, noShape(table("kind", "box", "alpha", "half")), "an alpha as text");
        assertEquals(ArScene.BAD_SHAPE, noShape(table("kind", "box", "through", 1)), "through as a number");
        assertEquals(ArScene.BAD_SHAPE, noShape(table("kind", "box", "interact", "yes")), "interact as text");
        assertEquals(ArScene.BAD_SHAPE, noShape(table("kind", "text")), "text with no text");
        assertEquals(ArScene.BAD_SHAPE, noShape(table("kind", "text", "text", 12)), "text as a number");
        assertEquals(ArScene.BAD_SHAPE, noShape(table("kind", "mesh")), "a mesh with no triangles");
        Map<Object, Object> gap = list(0, 0, 0, 1, 0, 0, 0, 1, 0);
        gap.remove(5.0);
        assertEquals(ArScene.BAD_SHAPE, noShape(table("kind", "mesh", "triangles", gap)), "a mesh list with a gap");
        Map<Object, Object> word = list(0, 0, 0, 1, 0, 0, 0, 1, 0);
        word.put(4.0, "one");
        assertEquals(ArScene.BAD_SHAPE, noShape(table("kind", "mesh", "triangles", word)), "a mesh with a word in it");
        assertEquals(ArScene.BAD_SHAPE, noShape(table("kind", "block")), "a block with no id");
        assertEquals(ArScene.BAD_SHAPE, noShape(table("kind", "block", "id", "Not An Id")), "a block id that is no id");
        assertEquals(ArScene.BAD_SHAPE, noShape(table("kind", "block", "id", "stone", "state", "north")), "a state that is no table");
        assertEquals(ArScene.BAD_SHAPE, noShape(table("kind", "block", "id", "stone", "state", table("level", 1.5))), "a state value that is no whole number");
        assertEquals(ArScene.BAD_SHAPE, noShape(table("kind", "item", "id", 5)), "an item id as a number");
    }

    @Test
    void optionsReadOnlyWhatIsGiven() {
        assertEquals(ArGroup.Options.NONE, ArTables.options(null).value());
        assertEquals(ArGroup.Options.NONE, options(table()));
        assertEquals(new ArGroup.Options(ArGroup.Frame.PLAYER, ArGroup.Anchor.HEAD, null, 1.0, null, -2.0, 90.0, null, 5.0, 2.0, false),
                options(table("frame", "head", "x", 1, "z", -2, "yaw", 90, "roll", 5, "scale", 2, "shown", false)));
        assertEquals(ArGroup.Options.NONE.withFrame(ArGroup.Frame.PLAYER).withAnchor(ArGroup.Anchor.BODY), options(table("frame", "body")));
        assertEquals(ArGroup.Options.NONE.withFrame(ArGroup.Frame.WORLD), options(table("frame", "world", "anchor", "head")),
                "ar's anchor key is no option of the display's");
        assertEquals(ArGroup.Options.NONE.withShown(true), options(table("shown", true)));
        assertEquals(ArGroup.Options.NONE.withVessel(ArGroup.Options.OWN_VESSEL), options(table("vessel", false)),
                "vessel = false is not the computer's own");
        assertEquals(ArGroup.Options.NONE.withFrame(ArGroup.Frame.VESSEL).withVessel(VESSEL), options(table("frame", "vessel", "vessel", VESSEL)));
        assertEquals(Displays.UNSUPPORTED, noOptions(table("frame", "ship")), "a frame there is not");
        assertEquals(ArScene.BAD_GROUP, noOptions(table("shown", 1)), "shown as a number");
        assertEquals(ArScene.BAD_GROUP, noOptions(table("vessel", true)), "vessel = true");
        assertEquals(ArScene.BAD_GROUP, noOptions(table("vessel", 12)), "a vessel as a number");
        assertEquals(ArScene.BAD_GROUP, noOptions(table("x", "here")), "a place as text");
        assertEquals(ArScene.BAD_GROUP, noOptions(table("frame", 1)), "a frame as a number");
    }

    /**
     * A camera feed ({@code cam-display-feed}): its camera's id, a whole number from 1, and its width (1.6 left out), its height the
     * picture's 9 to 16; a feed with no camera, a camera that is no whole number from 1, or no width, is no object. It counts 2 triangles,
     * and comes back through the payload whole.
     */
    @Test
    void aFeedNamesItsCameraAndIsAsHighAsAPictureOfItsWidth() {
        ArShape feed = shape(table("kind", "feed", "camera", 12, "z", 2));
        assertEquals(ArShape.of(new ArShape.Feed(0, 0, 2, 12, ArTables.FEED_WIDTH)), feed);
        assertEquals(0.9, ((ArShape.Feed) feed.form()).h(), 1e-9, "a feed 1.6 wide is not 0.9 high");
        assertEquals(new ArShape(new ArShape.Feed(1, 2, 3, 7, 3.2), 0x55FF55, 0.5f, true, true),
                shape(table("kind", "feed", "camera", 7, "x", 1, "y", 2, "z", 3, "w", 3.2, "colour", 0x55FF55, "alpha", 0.5, "through", true,
                        "interact", true)));
        assertEquals(1.8, ((ArShape.Feed) shape(table("kind", "feed", "camera", 7, "w", 3.2)).form()).h(), 1e-9);
        assertEquals(ArScene.BAD_SHAPE, noShape(table("kind", "feed")), "a feed with no camera");
        assertEquals(ArScene.BAD_SHAPE, noShape(table("kind", "feed", "camera", 0)), "camera 0, no camera's id");
        assertEquals(ArScene.BAD_SHAPE, noShape(table("kind", "feed", "camera", -3)), "a camera below 1");
        assertEquals(ArScene.BAD_SHAPE, noShape(table("kind", "feed", "camera", 1.5)), "a camera that is no whole number");
        assertEquals(ArScene.BAD_SHAPE, noShape(table("kind", "feed", "camera", "12")), "a camera as text");
        assertEquals(ArScene.BAD_SHAPE, noShape(table("kind", "feed", "camera", 3e10)), "a camera past an int");
        assertTrue(feed.valid(), "a feed read from its table is not valid");
        assertFalse(new ArShape(new ArShape.Feed(0, 0, 0, 12, 0), ArShape.WHITE, 1f, false, false).valid(), "a feed of no width");
        assertFalse(new ArShape(new ArShape.Feed(0, 0, 0, 0, 1), ArShape.WHITE, 1f, false, false).valid(), "a feed of camera 0");
        assertFalse(new ArShape(new ArShape.Feed(0, 0, 0, 12, 600), ArShape.WHITE, 1f, false, false).valid(), "a feed past 512 wide");
        assertEquals(2, feed.triangles(), "a feed counts other than its one quad");
        DisplayChange put = new DisplayChange.Put(Displays.WORLD_ID, 3, "cam", "view",
                new ArShape(new ArShape.Feed(1.5, -2, 3, 1_000_001, 2.4), 0x00FFAA, 0.8f, true, false));
        assertEquals(put, roundTrip(put));
    }

    @Test
    void theLimitsHoldForShapesReadFromTables() {
        ArScene scene = new ArScene();
        assertNull(setGroup(scene, "g", ArGroup.Options.NONE));
        for (int i = 0; i < 42; i++) {
            assertNull(ArEdits.add(scene, 7, "g", "ball" + i, shape(table("kind", "sphere", "x", i)), ArScene.BAD_SHAPE, LIMITS, sent::add));
        }
        assertEquals(ArScene.TOO_MANY_TRIANGLES, ArEdits.add(scene, 7, "g", "ball42", shape(table("kind", "sphere")), ArScene.BAD_SHAPE, LIMITS, sent::add),
                "a 43rd sphere went past 8,192 triangles");
        ArScene texts = new ArScene();
        assertNull(setGroup(texts, "g", ArGroup.Options.NONE));
        for (int i = 0; i < 256; i++) {
            assertNull(ArEdits.add(texts, 7, "g", "t" + i, shape(table("kind", "text", "text", "x")), ArScene.BAD_SHAPE, LIMITS, sent::add));
        }
        assertEquals(ArScene.FULL, ArEdits.add(texts, 7, "g", "one more", shape(table("kind", "text", "text", "x")), ArScene.BAD_SHAPE, LIMITS, sent::add),
                "a 257th shape was taken");
    }

    @Test
    void aComputerMayMakeTwentyChangesASecond() {
        ProgramRate rate = new ProgramRate();
        for (int i = 0; i < LIMITS.rate(); i++) {
            assertTrue(rate.allow(7, 100, LIMITS.rate()), "change " + (i + 1) + " in a tick was refused");
        }
        assertFalse(rate.allow(7, 100 + ProgramRate.WINDOW - 1, LIMITS.rate()), "a 21st change within the second was taken");
        assertTrue(rate.allow(8, 100, LIMITS.rate()), "another computer shares the first's rate");
        assertTrue(rate.allow(7, 100 + ProgramRate.WINDOW, LIMITS.rate()), "a change a second later was refused");
    }

    @Test
    void theEditsRefuseWhatTheyCannotDoAndSendNothingThen() {
        ArScene scene = new ArScene();
        sent.clear();
        assertEquals(ArScene.NO_SUCH_GROUP, ArEdits.add(scene, 7, "g", "box", shape(table("kind", "box")), ArScene.BAD_SHAPE, LIMITS, sent::add));
        assertEquals(ArScene.NO_SUCH_GROUP, ArEdits.add(scene, 7, "g", "box", null, ArScene.BAD_SHAPE, LIMITS, sent::add), "a bad shape in no group");
        assertEquals(ArScene.BAD_GROUP, setGroup(scene, "g", null), "options the API could not read");
        assertEquals(ArScene.UNNAMED, setGroup(scene, " ", null), "a blank name before the options");
        assertEquals(ProgramAr.NO_VESSEL, setGroup(scene, "g", ArGroup.Options.NONE.withFrame(ArGroup.Frame.VESSEL)),
                "a vessel's frame on no vessel");
        assertEquals(ArScene.NO_SUCH_GROUP, ArEdits.removeGroup(scene, 7, "g", sent::add));
        assertTrue(sent.isEmpty() && scene.isEmpty(), "a refused edit sent or kept something: " + sent);
        assertNull(setGroup(scene, "g", ArGroup.Options.NONE));
        sent.clear();
        assertEquals(ArScene.BAD_SHAPE, ArEdits.add(scene, 7, "g", "box", null, ArScene.BAD_SHAPE, LIMITS, sent::add), "a table that is no shape");
        assertEquals(ArScene.BAD_NAME, ArEdits.add(scene, 7, "g", "x".repeat(33), null, ArScene.BAD_SHAPE, LIMITS, sent::add), "a long name before the shape");
        assertEquals(ArScene.BAD_SHAPE, ArEdits.add(scene, 7, "g", "box", shape(table("kind", "box", "w", -1)), ArScene.BAD_SHAPE, LIMITS, sent::add));
        assertEquals(ArScene.NO_SUCH_SHAPE, ArEdits.remove(scene, 7, "g", "box", sent::add));
        assertEquals(ArScene.BAD_GROUP, setGroup(scene, "g", ArGroup.Options.NONE.withScale(0)));
        assertTrue(sent.isEmpty(), "a refused edit sent something: " + sent);
    }

    @Test
    void aVesselsFrameTakesTheComputersOwnVessel() {
        ArScene scene = new ArScene();
        List<DisplayChange> out = new ArrayList<>();
        assertNull(ArEdits.setGroup(scene, 7, "g", ArGroup.Options.NONE.withFrame(ArGroup.Frame.VESSEL), ArScene.BAD_GROUP, () -> VESSEL, LIMITS, out::add));
        assertEquals(VESSEL, scene.groups().get("g").vessel(), "the computer's own vessel was not kept as its id");
        assertEquals(VESSEL, ((DisplayChange.Layer) out.getLast()).place().vessel(), "the client was not sent the vessel's id");
        String other = "0a89fb70-437e-45d2-a200-39a999f09ad9";
        assertNull(ArEdits.setGroup(scene, 7, "g", ArGroup.Options.NONE.withVessel(other), ArScene.BAD_GROUP, () -> null, LIMITS, out::add));
        assertEquals(other, scene.groups().get("g").vessel(), "a vessel named by its id was not taken off the computer's vessel");
        assertNull(ArEdits.setGroup(scene, 7, "g", ArGroup.Options.NONE.withX(4), ArScene.BAD_GROUP, () -> null, LIMITS, out::add),
                "a move of a group with its vessel named asked for the computer's own");
        assertEquals(ProgramAr.NO_VESSEL, ArEdits.setGroup(scene, 7, "g", ArGroup.Options.NONE.withVessel(ArGroup.Options.OWN_VESSEL),
                ArScene.BAD_GROUP, () -> null, LIMITS, out::add), "vessel = false on a computer on no vessel");
        assertEquals(other, scene.groups().get("g").vessel(), "a refused change changed the group");
    }

    private static DisplayChange roundTrip(DisplayChange change) {
        ByteBuf buf = Unpooled.buffer();
        DisplayScenePayload.STREAM_CODEC.encode(buf, new DisplayScenePayload(change));
        DisplayChange back = DisplayScenePayload.STREAM_CODEC.decode(buf).change();
        assertEquals(0, buf.readableBytes(), "bytes left over after " + change);
        return back;
    }

    @Test
    void everyChangeComesBackThroughThePayload() {
        ResourceLocation world = Displays.WORLD_ID;
        ResourceLocation other = ResourceLocation.fromNamespaceAndPath("addon", "screen");
        ArGroup moved = ArGroup.NEW.update(new ArGroup.Options(ArGroup.Frame.VESSEL, ArGroup.Anchor.HEAD, VESSEL, 1.5, -2.25, 3.125, 10.0, -20.0,
                30.0, 2.5, false)).with("ball", ArShape.of(new ArShape.Sphere(0, 0, 0, 1)));
        DisplayChange.Layer layer = new DisplayChange.Layer(world, 12, "hull", moved);
        assertTrue(layer.place().shapes().isEmpty(), "a layer's place carries its shapes");
        assertFalse(roundTrip(layer) instanceof DisplayChange.Layer back && back.place().shown(), "a hidden layer came back shown");
        List<DisplayChange> changes = List.of(layer, new DisplayChange.RemoveLayer(other, 13, "old"),
                new DisplayChange.Put(world, 14, "hull", "mesh", new ArShape(new ArShape.Mesh(List.of(1f, 2f, 3f, 4f, 5f, 6f, 7f, 8f, 9.5f)), 0x123456, 0.75f, true, false)),
                new DisplayChange.Put(world, 15, "g", "ghost", new ArShape(new ArShape.Block(1, 2, 3, ResourceLocation.withDefaultNamespace("chest"),
                        Map.of("facing", "west")), 0xABCDEF, 0.5f, false, true)),
                new DisplayChange.Remove(world, 16, "hull", "ball"), new DisplayChange.Clear(other, 17), new DisplayChange.ClearAll(world));
        for (DisplayChange change : changes) {
            assertEquals(change, roundTrip(change));
        }
    }

    /** Each layer's name and its shapes' names, in their order (a map's equals leaves the order out). */
    private static List<String> order(Map<String, ArGroup> groups) {
        List<String> names = new ArrayList<>();
        groups.forEach((name, group) -> names.add(name + ":" + String.join(",", group.shapes().keySet())));
        return names;
    }

    /**
     * Random edits from two computers, each sent through the payload's codec to a mirror, with changes to another display between them:
     * after every one, the mirror holds each computer's layers exactly as its scene does, in the same order, shapes and shown too, a move
     * sends no shapes, and a change to another display changes nothing. A second mirror is read only now and then, as a frame reads what
     * several messages brought: it holds the same.
     */
    @Test
    void theClientsMirrorFollowsEveryScene() {
        Random random = new Random(1215);
        ArScene[] scenes = {new ArScene(), new ArScene()};
        ArMirror mirror = new ArMirror(Displays.WORLD_ID);
        ArMirror seldomRead = new ArMirror(Displays.WORLD_ID);
        ResourceLocation other = ResourceLocation.fromNamespaceAndPath("addon", "screen");
        List<DisplayChange> out = new ArrayList<>();
        ArLimits small = new ArLimits(12, 600, 4, 20, 512);
        int mostShapes = 0;
        int hiddenSteps = 0;
        for (int step = 0; step < 4_000; step++) {
            int computer = random.nextInt(2);
            ArScene scene = scenes[computer];
            String group = "g" + random.nextInt(5);
            String name = "s" + random.nextInt(6);
            out.clear();
            switch (random.nextInt(11)) {
                case 0, 1 -> ArEdits.setGroup(scene, computer, group, ArGroup.Options.NONE.withPlace(random.nextInt(9), 0, 0)
                        .withScale(1 + random.nextInt(3)).withShown(random.nextInt(4) > 0), ArScene.BAD_GROUP, () -> null, small, out::add);
                case 2 -> ArEdits.removeGroup(scene, computer, group, out::add);
                case 3, 4 -> ArEdits.remove(scene, computer, group, name, out::add);
                case 5 -> {
                    if (scene.clear()) {
                        out.add(new DisplayChange.Clear(Displays.WORLD_ID, computer));
                    }
                }
                case 6 -> out.add(switch (random.nextInt(3)) {
                    case 0 -> new DisplayChange.ClearAll(other);
                    case 1 -> new DisplayChange.Clear(other, computer);
                    default -> new DisplayChange.RemoveLayer(other, computer, group);
                });
                default -> ArEdits.add(scene, computer, group, name, random.nextBoolean()
                        ? ArShape.of(new ArShape.Box(random.nextInt(4), 0, 0, 1, 1, 1))
                        : ArShape.of(new ArShape.Sphere(0, random.nextInt(4), 0, 1)), ArScene.BAD_SHAPE, small, out::add);
            }
            for (DisplayChange change : out) {
                if (change instanceof DisplayChange.Layer layer) {
                    assertTrue(layer.place().shapes().isEmpty(), "a move sent its shapes");
                }
                mirror.apply(roundTrip(change));
                seldomRead.apply(change);
            }
            if (step % 7 == 6) {
                assertEquals(mirror.computers(), seldomRead.computers(), "a mirror read once in seven steps, after step " + step);
                for (int c = 0; c < 2; c++) {
                    assertEquals(order(mirror.groups(c)), order(seldomRead.groups(c)), "its order for computer " + c + " after step " + step);
                }
            }
            for (int c = 0; c < 2; c++) {
                assertEquals(List.copyOf(scenes[c].groups().entrySet()), List.copyOf(mirror.groups(c).entrySet()),
                        "computer " + c + " after step " + step);
                assertEquals(order(scenes[c].groups()), order(mirror.groups(c)), "the order of computer " + c + "'s shapes after step " + step);
            }
            mostShapes = Math.max(mostShapes, mirror.shapes());
            if (mirror.computers().values().stream().flatMap(groups -> groups.values().stream()).anyMatch(layer -> !layer.shown())) {
                hiddenSteps++;
            }
        }
        assertTrue(mostShapes >= 10, "the run never drew more than " + mostShapes + " shapes at once, so it proved little");
        assertTrue(hiddenSteps >= 100, "a layer was hidden after only " + hiddenSteps + " steps, so it proved little of shown");
        mirror.apply(new DisplayChange.ClearAll(Displays.WORLD_ID));
        assertTrue(mirror.computers().isEmpty(), "clearing all left " + mirror.computers());
    }

    @Test
    void aBrokenTargetGivesNoNamesAndNeverThrows() {
        assertEquals(List.of("world", "b"), Displays.listed(() -> java.util.Arrays.asList("world", null, "b")), "null names left out");
        assertNull(Displays.listed(() -> null), "a null list is a broken target");
        assertNull(Displays.listed(() -> {
            throw new IllegalStateException("addon bug");
        }), "a thrown exception is a broken target");
        assertNull(Displays.listed(() -> {
            throw new NoClassDefFoundError("a missing optional class");
        }), "an Error (a missing optional class) is a broken target too");
    }
}
