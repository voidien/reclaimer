package com.voidreclaimer.debug;

import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import javax.annotation.Nullable;

/**
 * The play-test recorder's one writer thread ({@link PlaytestRecorder}): the server thread only builds each line and {@link #offer}s it;
 * this thread, a daemon named {@link #THREAD}, opens the folder and does every write and flush, so the recorder never touches the disk
 * on a tick (the owner, 2026-12-11). {@link #close} drains the queue with a bounded wait. A write that fails stops the writing, keeps the
 * error for {@code status}, and leaves the server alone.
 */
public final class PlaytestWriter {
    /** The writer thread's name. */
    public static final String THREAD = "void_reclaimer-record";

    /** Where the lines go; {@link #files} is the real one, a test passes its own. Called only on the writer thread. */
    public interface Sink {
        void open() throws IOException;

        void write(boolean samples, String line) throws IOException;

        void flush() throws IOException;

        void close() throws IOException;
    }

    private record Item(int kind, String line) {}

    private static final int SAMPLE = 0;
    private static final int EVENT = 1;
    private static final int FLUSH = 2;
    private static final int END = 3;

    private final LinkedBlockingQueue<Item> queue = new LinkedBlockingQueue<>();
    private final Sink sink;
    private final Thread thread;
    @Nullable
    private volatile String error;

    /** Starts the writer thread on {@code sink}; it opens the sink first. */
    public PlaytestWriter(Sink sink) {
        this.sink = sink;
        this.thread = new Thread(this::run, THREAD);
        thread.setDaemon(true);
        thread.start();
    }

    /** A line of {@code samples.csv}. Never blocks. */
    public void sample(String line) {
        queue.offer(new Item(SAMPLE, line));
    }

    /** A line of {@code events.jsonl}. Never blocks. */
    public void event(String line) {
        queue.offer(new Item(EVENT, line));
    }

    /** Asks for both files to be flushed once the lines before it are written. Never blocks. */
    public void flush() {
        queue.offer(new Item(FLUSH, ""));
    }

    /** Lines waiting to be written. */
    public int waiting() {
        return queue.size();
    }

    /** The first write error, or null. */
    @Nullable
    public String error() {
        return error;
    }

    /** Ends the writing after the lines already offered, waiting at most {@code waitMs} for it; whether it finished in that time. */
    public boolean close(long waitMs) {
        queue.offer(new Item(END, ""));
        try {
            thread.join(waitMs);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        return !thread.isAlive();
    }

    private void run() {
        boolean open = false;
        try {
            sink.open();
            open = true;
            while (true) {
                Item item = queue.poll(1, TimeUnit.MINUTES);
                if (item == null) {
                    continue;
                }
                switch (item.kind()) {
                    case SAMPLE -> sink.write(true, item.line());
                    case EVENT -> sink.write(false, item.line());
                    case FLUSH -> sink.flush();
                    default -> {
                        return;
                    }
                }
            }
        } catch (IOException e) {
            error = e.toString();
            com.voidreclaimer.VoidReclaimer.LOGGER.error("Play-test recorder stopped writing", e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } finally {
            if (open) {
                try {
                    sink.close();
                } catch (IOException e) {
                    if (error == null) {
                        error = e.toString();
                    }
                }
            }
            queue.clear();
        }
    }

    /** The real sink: {@code folder/samples.csv} (its first line {@code header}) and {@code folder/events.jsonl}, both new. */
    public static Sink files(Path folder, String header) {
        return new Sink() {
            @Nullable
            private BufferedWriter samples;
            @Nullable
            private BufferedWriter events;

            @Override
            public void open() throws IOException {
                Files.createDirectories(folder);
                samples = Files.newBufferedWriter(folder.resolve("samples.csv"), StandardCharsets.UTF_8, StandardOpenOption.CREATE_NEW,
                        StandardOpenOption.WRITE);
                events = Files.newBufferedWriter(folder.resolve("events.jsonl"), StandardCharsets.UTF_8, StandardOpenOption.CREATE_NEW,
                        StandardOpenOption.WRITE);
                samples.write(header);
                samples.newLine();
            }

            @Override
            public void write(boolean sample, String line) throws IOException {
                BufferedWriter to = sample ? samples : events;
                to.write(line);
                to.newLine();
            }

            @Override
            public void flush() throws IOException {
                samples.flush();
                events.flush();
            }

            @Override
            public void close() throws IOException {
                try {
                    samples.close();
                } finally {
                    events.close();
                }
            }
        };
    }
}
