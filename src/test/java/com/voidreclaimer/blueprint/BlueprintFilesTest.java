package com.voidreclaimer.blueprint;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.nio.file.Path;
import org.junit.jupiter.api.Test;

/** Which schematic a client may ask the server for: a plain {@code .nbt} name in a plain owner's folder, nothing outside it. */
class BlueprintFilesTest {
    private static final Path ROOT = Path.of("game", "schematics", "uploaded").toAbsolutePath();

    @Test
    void anOwnersSchematicIsInItsFolder() {
        assertEquals(ROOT.resolve("Dev").resolve("held_deck_540000.nbt"), BlueprintFiles.inside(ROOT, "Dev", "held_deck_540000.nbt"));
        assertEquals(ROOT.resolve("Dev").resolve("my vessel.nbt"), BlueprintFiles.inside(ROOT, "Dev", "my vessel.nbt"));
    }

    @Test
    void nothingOutsideTheOwnersFolderCanBeNamed() {
        assertNull(BlueprintFiles.inside(ROOT, "Dev", "../Other/ship.nbt"), "a file in another owner's folder");
        assertNull(BlueprintFiles.inside(ROOT, "Dev", "..\\Other\\ship.nbt"), "a Windows path to another owner's folder");
        assertNull(BlueprintFiles.inside(ROOT, "..", "options.nbt"), "an owner that leaves the uploaded folder");
        assertNull(BlueprintFiles.inside(ROOT, "Dev/../..", "level.nbt"), "an owner with a path in it");
        assertNull(BlueprintFiles.inside(ROOT, ".", "ship.nbt"), "the uploaded folder itself as an owner");
        assertNull(BlueprintFiles.inside(ROOT, "Dev", "sub/ship.nbt"), "a file in a folder below");
    }

    @Test
    void onlyASchematicsNameIsTaken() {
        assertNull(BlueprintFiles.inside(ROOT, "Dev", "ship.txt"));
        assertNull(BlueprintFiles.inside(ROOT, "Dev", ".nbt.."));
        assertNull(BlueprintFiles.inside(ROOT, "Dev", ""));
        assertNull(BlueprintFiles.inside(ROOT, "", "ship.nbt"));
        assertNull(BlueprintFiles.inside(ROOT, null, "ship.nbt"));
        assertNull(BlueprintFiles.inside(ROOT, "Dev", null));
        assertNull(BlueprintFiles.inside(ROOT, "Dev", "ship\0.nbt"));
    }
}
