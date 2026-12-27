package com.voidreclaimer.compat.cc;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

/**
 * Where the functions a script can call are written, for the tests that read the sources: {@code compat/functions} (what any computer mod may
 * call) and {@code compat/cc} (what needs CC: Tweaked). A peripheral that inherits its functions is read together with them.
 */
final class LuaFunctionSources {
    static final String FUNCTIONS = "src/main/java/com/voidreclaimer/compat/functions";
    static final String CC = "src/main/java/com/voidreclaimer/compat/cc";

    private LuaFunctionSources() {}

    /** Every Java file of both folders. */
    static List<Path> all(Path root) throws IOException {
        List<Path> all = new ArrayList<>();
        for (String folder : List.of(FUNCTIONS, CC)) {
            try (Stream<Path> files = Files.walk(root.resolve(folder))) {
                files.filter(file -> file.toString().endsWith(".java")).sorted().forEach(all::add);
            }
        }
        return all;
    }

    /** The peripheral class a file's functions are called through: a {@code XFunctions} file's are {@code XPeripheral}'s. */
    static String peripheral(Path file) {
        return file.getFileName().toString().replace(".java", "").replaceFirst("Functions$", "Peripheral");
    }

    /** The source at {@code file} (from the repo's root), and for a peripheral the functions it inherits after it. */
    static String read(Path root, String file) throws IOException {
        String source = Files.readString(root.resolve(file));
        Path shared = root.resolve(file.replace(CC, FUNCTIONS).replace("Peripheral.java", "Functions.java"));
        return file.startsWith(CC) && file.endsWith("Peripheral.java") && Files.exists(shared) ? source + Files.readString(shared) : source;
    }
}
