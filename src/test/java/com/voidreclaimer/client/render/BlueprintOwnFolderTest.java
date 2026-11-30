package com.voidreclaimer.client.render;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Which blueprint holograms Create's client reads from its own {@code schematics/} folder, and which the server is asked for (L112): the
 * player's own blueprint whose file is there, and a name the folder would refuse, are left to Create; another player's blueprint of the
 * same name is asked for, since that file is theirs.
 */
class BlueprintOwnFolderTest {
    @TempDir
    Path folder;

    @Test
    void theOwnBlueprintWhoseFileIsThereIsReadFromTheFolder() throws IOException {
        Files.writeString(folder.resolve("tower.nbt"), "");
        assertTrue(BlueprintHolograms.readsOwnFolder(folder, "tower.nbt", true));
    }

    @Test
    void anotherPlayersBlueprintOfTheSameNameIsAskedFor() throws IOException {
        Files.writeString(folder.resolve("tower.nbt"), "");
        assertFalse(BlueprintHolograms.readsOwnFolder(folder, "tower.nbt", false));
    }

    @Test
    void aFileNotThereIsAskedForWhoeverMadeIt() {
        assertFalse(BlueprintHolograms.readsOwnFolder(folder, "tower.nbt", true));
        assertFalse(BlueprintHolograms.readsOwnFolder(folder, "tower.nbt", false));
    }

    @Test
    void aNameTheFolderWouldRefuseIsNeverAskedFor() {
        assertTrue(BlueprintHolograms.readsOwnFolder(folder, "../outside.nbt", false));
        assertTrue(BlueprintHolograms.readsOwnFolder(folder, "../outside.nbt", true));
    }
}
