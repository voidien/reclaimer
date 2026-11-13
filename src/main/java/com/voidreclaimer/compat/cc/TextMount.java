package com.voidreclaimer.compat.cc;

import dan200.computercraft.api.filesystem.FileOperationException;
import dan200.computercraft.api.filesystem.Mount;
import java.io.IOException;
import java.nio.channels.SeekableByteChannel;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * A read-only CC mount of text files in memory, flat (one root, no folders): what a disk drive shows of a data core or a log shard (CC track,
 * item 5). It keeps its own copy of the bytes and never reaches back into the game, because a computer reads it off the server thread.
 */
final class TextMount implements Mount {
    private final Map<String, byte[]> files = new LinkedHashMap<>();

    TextMount(Map<String, String> text) {
        text.forEach((name, content) -> files.put(name, content.getBytes(StandardCharsets.UTF_8)));
    }

    @Override
    public boolean exists(String path) {
        return path.isEmpty() || files.containsKey(path);
    }

    @Override
    public boolean isDirectory(String path) {
        return path.isEmpty();
    }

    @Override
    public void list(String path, List<String> contents) throws IOException {
        if (!path.isEmpty()) {
            throw new FileOperationException(path, files.containsKey(path) ? "Not a directory" : "No such file");
        }
        contents.addAll(files.keySet());
    }

    @Override
    public long getSize(String path) throws IOException {
        return path.isEmpty() ? 0L : bytes(path).length;
    }

    @Override
    public SeekableByteChannel openForRead(String path) throws IOException {
        if (path.isEmpty()) {
            throw new FileOperationException(path, "Not a file");
        }
        return new BytesChannel(bytes(path));
    }

    private byte[] bytes(String path) throws IOException {
        byte[] bytes = files.get(path);
        if (bytes == null) {
            throw new FileOperationException(path, "No such file");
        }
        return bytes;
    }
}
